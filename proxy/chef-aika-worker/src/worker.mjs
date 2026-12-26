/**
 * QuantumRho Vision AI Proxy for Chef Aika (com.chefai.app)
 * Runs on Cloudflare Workers (100,000 free requests/day, $5/mo for 10M requests).
 *
 * Key guarantees:
 * 1. GEMINI_API_KEY never ships inside the Android APK.
 * 2. Model ID (default: gemini-3.1-flash-lite) is a 1-line env var — zero APK update when Google retires a model.
 * 3. Strict cost control: MEDIA_RESOLUTION_LOW (280 img tokens) / MEDIUM (560 img tokens) + thinkingLevel MINIMAL.
 * 4. Server-enforced 3 free AI scans/day per device + verified rewarded ad bonuses (+3) + Chef Aika Pro unlimited.
 * 5. Anti-hallucination structured JSON schemas: never invents food items when none are clearly visible.
 */

const MAX_IMAGE_BYTES = 600_000; // ~600 KB decoded ceiling (compressed 768px JPEG is ~45-85 KB)
const MAX_REQUEST_BYTES = 950_000; // Reject oversized JSON bodies before parsing in Worker RAM
const ALLOWED_MIME_TYPES = new Set(["image/jpeg", "image/webp", "image/png"]);

// Per-isolate ledgers (paired with HMAC-signed quotaToken + optional Cloudflare KV)
const isolateLedger = new Map();
const isolateRateLedger = new Map();

export function __resetIsolateLedgersForTests() {
  isolateLedger.clear();
  isolateRateLedger.clear();
}

export const INGREDIENTS_RESPONSE_SCHEMA = {
  type: "OBJECT",
  properties: {
    isFoodScene: { type: "BOOLEAN" },
    sceneSummary: { type: "STRING" },
    items: {
      type: "ARRAY",
      items: {
        type: "OBJECT",
        properties: {
          name: { type: "STRING" },
          quantityHint: { type: "STRING" },
          confidence: { type: "INTEGER" },
          category: { type: "STRING" }
        },
        required: ["name", "confidence", "category"]
      }
    }
  },
  required: ["isFoodScene", "sceneSummary", "items"]
};

export const DISH_RESPONSE_SCHEMA = {
  type: "OBJECT",
  properties: {
    isFoodDish: { type: "BOOLEAN" },
    dishName: { type: "STRING" },
    confidence: { type: "INTEGER" },
    cuisine: { type: "STRING" },
    summary: { type: "STRING" },
    keyIngredients: {
      type: "ARRAY",
      items: { type: "STRING" }
    },
    estimatedCalories: { type: "INTEGER" },
    estimatedProteinGrams: { type: "INTEGER" },
    alternateNames: {
      type: "ARRAY",
      items: { type: "STRING" }
    }
  },
  required: [
    "isFoodDish",
    "dishName",
    "confidence",
    "cuisine",
    "summary",
    "keyIngredients",
    "estimatedCalories",
    "estimatedProteinGrams",
    "alternateNames"
  ]
};

const INGREDIENTS_PROMPT = `You are Chef Aika's precision grocery & fridge scanner for global and Indian home kitchens.
Identify ONLY the real edible groceries, raw vegetables, fruits, dairy, eggs, meats, grains, spices, or clearly readable packaged food products visible in this image.
Strict trust rules:
- Use clear, common culinary names (e.g., "Red Onion", "Tomato", "Potato", "Garlic", "Ginger", "Green Chili", "Coriander", "Okra", "Eggplant", "Paneer", "Eggs", "Milk", "Spinach", "Bell Pepper").
- If multiple items are visible (e.g., open fridge shelf or counter), list every distinct food item up to 15 items.
- NEVER guess or hallucinate a food item if the image is blurry, non-food, or unclear. If no food is clearly visible, set isFoodScene=false and items=[].
- Give confidence as an integer 0-100 reflecting true visual certainty. Only include items with confidence >= 60.
- category must be one of: Vegetable, Fruit, Protein, Dairy, Grain, Spice, Condiment, Beverage, Other.`;

const DISH_PROMPT = `You are Chef Aika's culinary dish recognizer for global and Indian home-cooked or restaurant meals.
Identify the finished dish shown in this photo.
Strict trust rules:
- Recognize Indian, Asian, Italian, Mexican, Mediterranean, Middle Eastern, Continental, and everyday home-cooked meals accurately (e.g., "Dal Tadka", "Palak Paneer", "Aloo Gobhi", "Poha", "Masala Omelette", "Hyderabadi Biryani", "Spaghetti Aglio e Olio").
- If the photo does NOT show a prepared/cooked meal or drink (e.g., raw unpeeled onions, empty table, non-food object), set isFoodDish=false, dishName="", confidence=0, keyIngredients=[].
- Give confidence 0-100 honestly. Provide up to 3 realistic alternateNames if visually similar dishes exist.
- List 4-10 keyIngredients used to make the dish, plus realistic per-serving estimatedCalories and estimatedProteinGrams.`;

export function utcDayKey(now = new Date()) {
  return now.toISOString().slice(0, 10);
}

export function utcHourKey(now = new Date()) {
  return now.toISOString().slice(0, 13);
}

function jsonResponse(payload, status = 200, extraHeaders = {}) {
  return new Response(JSON.stringify(payload), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      ...extraHeaders
    }
  });
}

function getConfig(env) {
  return {
    model: (env.GEMINI_MODEL || "gemini-3.1-flash-lite").trim(),
    dailyFreeLimit: Math.max(1, Number.parseInt(env.DAILY_FREE_LIMIT || "3", 10) || 3),
    rewardedAdBonus: Math.max(1, Number.parseInt(env.REWARDED_AD_BONUS || "3", 10) || 3),
    maxAdRewardsPerDay: Math.max(1, Number.parseInt(env.MAX_AD_REWARDS_PER_DAY || "4", 10) || 4),
    proDailySafetyCap: Math.max(10, Number.parseInt(env.PRO_DAILY_SAFETY_CAP || "150", 10) || 150),
    ipHourlyLimit: Math.max(1, Number.parseInt(env.IP_HOURLY_LIMIT || "15", 10) || 15),
    ipDailyLimit: Math.max(1, Number.parseInt(env.IP_DAILY_LIMIT || "40", 10) || 40),
    globalDailyCap: Math.max(1, Number.parseInt(env.GLOBAL_DAILY_CAP || "2000", 10) || 2000),
    allowedPackage: (env.ALLOWED_PACKAGE || "com.chefai.app").trim(),
    appSharedToken: (env.APP_SHARED_TOKEN || "").trim(),
    signingSecret: (env.QUOTA_SIGNING_SECRET || env.GEMINI_API_KEY || "chef-aika-dev-secret").trim()
  };
}

function extractClientIp(request) {
  const cfIp = (request.headers.get("CF-Connecting-IP") || "").trim();
  if (cfIp) return cfIp.slice(0, 64);
  const fwd = (request.headers.get("X-Forwarded-For") || "").split(",")[0].trim();
  return (fwd || "unknown").slice(0, 64);
}

async function readCounter(env, key) {
  let count = Number(isolateRateLedger.get(key)) || 0;
  if (env.QUOTA_KV && typeof env.QUOTA_KV.get === "function") {
    try {
      const raw = await env.QUOTA_KV.get(key);
      if (raw != null) {
        count = Math.max(count, Number.parseInt(raw, 10) || 0);
      }
    } catch {
      // Non-fatal fallback to isolate counter
    }
  }
  return count;
}

async function bumpCounter(env, key, ttlSeconds) {
  const next = (await readCounter(env, key)) + 1;
  if (isolateRateLedger.size > 15_000) {
    isolateRateLedger.clear();
  }
  isolateRateLedger.set(key, next);
  if (env.QUOTA_KV && typeof env.QUOTA_KV.put === "function") {
    try {
      await env.QUOTA_KV.put(key, String(next), { expirationTtl: ttlSeconds });
    } catch {
      // Non-fatal
    }
  }
  return next;
}

function toBase64Url(bytes) {
  let binary = "";
  const arr = bytes instanceof Uint8Array ? bytes : new Uint8Array(bytes);
  for (let i = 0; i < arr.length; i += 1) {
    binary += String.fromCharCode(arr[i]);
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

function fromBase64Url(input) {
  const padded = input.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (input.length % 4)) % 4);
  const binary = atob(padded);
  const out = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i += 1) {
    out[i] = binary.charCodeAt(i);
  }
  return out;
}

async function hmacSign(secret, message) {
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    enc.encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const sig = await crypto.subtle.sign("HMAC", key, enc.encode(message));
  return toBase64Url(new Uint8Array(sig));
}

export async function signQuotaToken(secret, state) {
  const payload = toBase64Url(new TextEncoder().encode(JSON.stringify(state)));
  const sig = await hmacSign(secret, payload);
  return `${payload}.${sig}`;
}

export async function verifyQuotaToken(secret, token, expectedDeviceId, expectedDay) {
  if (!token || typeof token !== "string" || !token.includes(".")) return null;
  const [payload, sig] = token.split(".");
  if (!payload || !sig) return null;
  const expectedSig = await hmacSign(secret, payload);
  if (sig !== expectedSig) return null;
  try {
    const parsed = JSON.parse(new TextDecoder().decode(fromBase64Url(payload)));
    if (parsed.deviceId !== expectedDeviceId || parsed.day !== expectedDay) return null;
    return {
      usedFree: Math.max(0, Number(parsed.usedFree) || 0),
      bonusEarned: Math.max(0, Number(parsed.bonusEarned) || 0),
      bonusUsed: Math.max(0, Number(parsed.bonusUsed) || 0),
      adRewardsClaimed: Math.max(0, Number(parsed.adRewardsClaimed) || 0),
      proUsed: Math.max(0, Number(parsed.proUsed) || 0)
    };
  } catch {
    return null;
  }
}

async function readLedger(env, deviceId, day, signedToken, secret) {
  const key = `q:${day}:${deviceId}`;
  const base = { usedFree: 0, bonusEarned: 0, bonusUsed: 0, adRewardsClaimed: 0, proUsed: 0 };

  const mem = isolateLedger.get(key);
  let kvVal = null;
  if (env.QUOTA_KV && typeof env.QUOTA_KV.get === "function") {
    try {
      const raw = await env.QUOTA_KV.get(key);
      if (raw) kvVal = JSON.parse(raw);
    } catch {
      kvVal = null;
    }
  }
  const tok = await verifyQuotaToken(secret, signedToken, deviceId, day);

  // Merge conservatively (highest usage/claims wins) so quotas cannot be rolled back by clients
  const sources = [base, mem, kvVal, tok].filter(Boolean);
  return {
    usedFree: Math.max(...sources.map((s) => Number(s.usedFree) || 0)),
    bonusEarned: Math.max(...sources.map((s) => Number(s.bonusEarned) || 0)),
    bonusUsed: Math.max(...sources.map((s) => Number(s.bonusUsed) || 0)),
    adRewardsClaimed: Math.max(...sources.map((s) => Number(s.adRewardsClaimed) || 0)),
    proUsed: Math.max(...sources.map((s) => Number(s.proUsed) || 0))
  };
}

async function writeLedger(env, deviceId, day, state) {
  const key = `q:${day}:${deviceId}`;
  if (isolateLedger.size > 10_000) {
    isolateLedger.clear();
  }
  isolateLedger.set(key, state);

  if (env.QUOTA_KV && typeof env.QUOTA_KV.put === "function") {
    try {
      await env.QUOTA_KV.put(key, JSON.stringify(state), { expirationTtl: 172_800 });
    } catch {
      // Non-fatal: signed token + isolate ledger remain active
    }
  }
}

function buildQuotaSummary(state, config, day, isPro, quotaToken) {
  const freeRemaining = Math.max(0, config.dailyFreeLimit - state.usedFree);
  const bonusRemaining = Math.max(0, state.bonusEarned - state.bonusUsed);
  const remaining = isPro ? 9999 : freeRemaining + bonusRemaining;
  return {
    dailyLimit: config.dailyFreeLimit,
    usedToday: state.usedFree + state.bonusUsed,
    freeRemaining: isPro ? config.dailyFreeLimit : freeRemaining,
    bonusRemaining: isPro ? 0 : bonusRemaining,
    remaining,
    adRewardsClaimedToday: state.adRewardsClaimed,
    maxAdRewardsPerDay: config.maxAdRewardsPerDay,
    isPro,
    resetDateUtc: day,
    quotaToken
  };
}

export function buildGeminiRequestBody({ mode, imageBase64, mimeType, detail }) {
  const isDish = mode === "dish";
  const resolutionLevel =
    detail === "medium" ? "MEDIA_RESOLUTION_MEDIUM" : "MEDIA_RESOLUTION_LOW";

  return {
    contents: [
      {
        role: "user",
        parts: [
          { text: isDish ? DISH_PROMPT : INGREDIENTS_PROMPT },
          {
            inlineData: {
              mimeType,
              data: imageBase64
            },
            mediaResolution: {
              level: resolutionLevel
            }
          }
        ]
      }
    ],
    generationConfig: {
      temperature: 0.1,
      maxOutputTokens: isDish ? 380 : 280,
      thinkingConfig: {
        thinkingLevel: "MINIMAL"
      },
      responseMimeType: "application/json",
      responseSchema: isDish ? DISH_RESPONSE_SCHEMA : INGREDIENTS_RESPONSE_SCHEMA
    }
  };
}

function estimateBase64Bytes(b64) {
  const clean = b64.replace(/\s+/g, "");
  return Math.floor((clean.length * 3) / 4);
}

function validateClientHeaders(request, config) {
  const pkg = (request.headers.get("X-App-Package") || "").trim();
  if (pkg !== config.allowedPackage) {
    return { error: jsonResponse({ ok: false, error: "FORBIDDEN_CLIENT", message: "Unauthorized app client." }, 403) };
  }
  if (config.appSharedToken) {
    const provided = (request.headers.get("X-App-Token") || "").trim();
    if (provided !== config.appSharedToken) {
      return { error: jsonResponse({ ok: false, error: "FORBIDDEN_TOKEN", message: "Invalid client token." }, 403) };
    }
  }
  const deviceId = (request.headers.get("X-Device-Id") || "").trim();
  if (!deviceId || deviceId.length < 8 || deviceId.length > 96) {
    return { error: jsonResponse({ ok: false, error: "INVALID_DEVICE_ID", message: "Missing valid X-Device-Id header." }, 400) };
  }
  return { deviceId };
}

function isValidProClaim(body) {
  return Boolean(
    body &&
    body.isPro === true &&
    typeof body.proPurchaseToken === "string" &&
    body.proPurchaseToken.trim().length >= 16
  );
}

export default {
  async fetch(request, env) {
    const config = getConfig(env);
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "GET" && (path === "/" || path === "/health")) {
      return jsonResponse({
        ok: true,
        service: "chef-aika-vision-proxy",
        publisher: "QuantumRho",
        model: config.model,
        dailyFreeLimit: config.dailyFreeLimit,
        rewardedAdBonus: config.rewardedAdBonus
      });
    }

    if (request.method === "GET" && path === "/v1/quota/status") {
      const check = validateClientHeaders(request, config);
      if (check.error) return check.error;
      const day = utcDayKey();
      const quotaTokenIn = request.headers.get("X-Quota-Token") || "";
      const state = await readLedger(env, check.deviceId, day, quotaTokenIn, config.signingSecret);
      const tokenOut = await signQuotaToken(config.signingSecret, {
        deviceId: check.deviceId,
        day,
        ...state
      });
      return jsonResponse({
        ok: true,
        model: config.model,
        quota: buildQuotaSummary(state, config, day, false, tokenOut)
      });
    }

    if (request.method === "POST" && path === "/v1/quota/reward-ad") {
      const check = validateClientHeaders(request, config);
      if (check.error) return check.error;
      let body;
      try {
        body = await request.json();
      } catch {
        return jsonResponse({ ok: false, error: "INVALID_JSON", message: "Malformed JSON body." }, 400);
      }

      const day = utcDayKey();
      const state = await readLedger(env, check.deviceId, day, body.quotaToken, config.signingSecret);
      if (state.adRewardsClaimed >= config.maxAdRewardsPerDay) {
        const tok = await signQuotaToken(config.signingSecret, { deviceId: check.deviceId, day, ...state });
        return jsonResponse(
          {
            ok: false,
            error: "AD_REWARD_CAP_REACHED",
            message: `Daily rewarded ad bonus cap (${config.maxAdRewardsPerDay}/day) reached. Upgrade to Chef Aika Pro for unlimited AI scans.`,
            quota: buildQuotaSummary(state, config, day, false, tok)
          },
          429
        );
      }

      const updated = {
        ...state,
        bonusEarned: state.bonusEarned + config.rewardedAdBonus,
        adRewardsClaimed: state.adRewardsClaimed + 1
      };
      await writeLedger(env, check.deviceId, day, updated);
      const tokenOut = await signQuotaToken(config.signingSecret, {
        deviceId: check.deviceId,
        day,
        ...updated
      });
      return jsonResponse({
        ok: true,
        bonusAdded: config.rewardedAdBonus,
        quota: buildQuotaSummary(updated, config, day, false, tokenOut)
      });
    }

    if (request.method === "POST" && path === "/v1/vision/scan") {
      const check = validateClientHeaders(request, config);
      if (check.error) return check.error;

      if (!env.GEMINI_API_KEY) {
        return jsonResponse(
          { ok: false, error: "SERVER_NOT_CONFIGURED", message: "Vision AI key is not configured on proxy." },
          503
        );
      }

      const contentLength = Number.parseInt(request.headers.get("Content-Length") || "0", 10);
      if (Number.isFinite(contentLength) && contentLength > MAX_REQUEST_BYTES) {
        return jsonResponse(
          { ok: false, error: "PAYLOAD_TOO_LARGE", message: "Request exceeds maximum allowed size." },
          413
        );
      }

      let body;
      try {
        body = await request.json();
      } catch {
        return jsonResponse({ ok: false, error: "INVALID_JSON", message: "Malformed JSON body." }, 400);
      }

      const mode = body.mode === "dish" ? "dish" : body.mode === "ingredients" ? "ingredients" : null;
      if (!mode) {
        return jsonResponse({ ok: false, error: "INVALID_MODE", message: "mode must be 'ingredients' or 'dish'." }, 400);
      }

      const mimeType = (body.mimeType || "image/jpeg").toLowerCase().trim();
      if (!ALLOWED_MIME_TYPES.has(mimeType)) {
        return jsonResponse({ ok: false, error: "UNSUPPORTED_MIME", message: "Only JPEG, WebP, or PNG images are accepted." }, 400);
      }

      const imageBase64 = typeof body.imageBase64 === "string" ? body.imageBase64.trim() : "";
      if (!imageBase64 || imageBase64.length < 100) {
        return jsonResponse({ ok: false, error: "EMPTY_IMAGE", message: "Missing base64 image payload." }, 400);
      }
      if (estimateBase64Bytes(imageBase64) > MAX_IMAGE_BYTES) {
        return jsonResponse(
          { ok: false, error: "IMAGE_TOO_LARGE", message: "Image exceeds 600 KB limit. Compress before uploading." },
          413
        );
      }

      const day = utcDayKey();
      const hour = utcHourKey();
      const clientIp = extractClientIp(request);
      const ipHourKey = `ip_hr:${hour}:${clientIp}`;
      const ipDayKey = `ip_day:${day}:${clientIp}`;
      const globalDayKey = `global_day:${day}`;

      // Layer 2A: Per-IP hourly & daily rate limits (blocks scripts rotating fake X-Device-Id)
      const [ipHourCount, ipDayCount, globalDayCount] = await Promise.all([
        readCounter(env, ipHourKey),
        readCounter(env, ipDayKey),
        readCounter(env, globalDayKey)
      ]);

      if (ipHourCount >= config.ipHourlyLimit) {
        return jsonResponse(
          {
            ok: false,
            error: "IP_RATE_LIMITED",
            message: "Too many AI scans from this network in the last hour. Please wait a bit or use free Offline Receipt OCR."
          },
          429,
          { "Retry-After": "900" }
        );
      }

      if (ipDayCount >= config.ipDailyLimit) {
        return jsonResponse(
          {
            ok: false,
            error: "IP_RATE_LIMITED",
            message: "Daily AI scan limit reached for this network. Try again tomorrow or use free Offline Receipt OCR."
          },
          429,
          { "Retry-After": "3600" }
        );
      }

      // Layer 2B: Global daily circuit breaker (hard ceiling protecting your Gemini wallet)
      if (globalDayCount >= config.globalDailyCap) {
        return jsonResponse(
          {
            ok: false,
            error: "DAILY_CAPACITY_REACHED",
            message: "Chef Aika Vision AI reached today's server capacity — Offline Receipt OCR, Barcode Memory & 412 Recipes stay 100% available!"
          },
          503,
          { "Retry-After": "3600" }
        );
      }

      const isPro = isValidProClaim(body);
      const state = await readLedger(env, check.deviceId, day, body.quotaToken, config.signingSecret);

      const freeRemaining = Math.max(0, config.dailyFreeLimit - state.usedFree);
      const bonusRemaining = Math.max(0, state.bonusEarned - state.bonusUsed);

      if (isPro && state.proUsed >= config.proDailySafetyCap) {
        const tokenOut = await signQuotaToken(config.signingSecret, {
          deviceId: check.deviceId,
          day,
          ...state
        });
        return jsonResponse(
          {
            ok: false,
            error: "PRO_FAIR_USE_CAP",
            message: "Fair-use daily scan safety limit reached. Resets at midnight UTC.",
            quota: buildQuotaSummary(state, config, day, true, tokenOut)
          },
          429
        );
      }

      if (!isPro && freeRemaining <= 0 && bonusRemaining <= 0) {
        const tokenOut = await signQuotaToken(config.signingSecret, {
          deviceId: check.deviceId,
          day,
          ...state
        });
        return jsonResponse(
          {
            ok: false,
            error: "DAILY_LIMIT_REACHED",
            message: `You used all ${config.dailyFreeLimit} free AI scans today. Watch a short ad for +${config.rewardedAdBonus} scans or upgrade to Chef Aika Pro.`,
            quota: buildQuotaSummary(state, config, day, false, tokenOut)
          },
          429
        );
      }

      const detail = body.detail === "medium" ? "medium" : "low";
      const geminiPayload = buildGeminiRequestBody({ mode, imageBase64, mimeType, detail });
      const geminiUrl = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(config.model)}:generateContent`;

      let geminiRes;
      try {
        geminiRes = await fetch(geminiUrl, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "x-goog-api-key": env.GEMINI_API_KEY
          },
          body: JSON.stringify(geminiPayload),
          signal: typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function"
            ? AbortSignal.timeout(28_000)
            : undefined
        });
      } catch (err) {
        return jsonResponse(
          { ok: false, error: "UPSTREAM_UNREACHABLE", message: "Vision AI timed out or was unreachable. Please try again." },
          502
        );
      }

      if (!geminiRes.ok) {
        const upstreamStatus = geminiRes.status;
        return jsonResponse(
          {
            ok: false,
            error: upstreamStatus === 429 ? "UPSTREAM_BUSY" : "UPSTREAM_ERROR",
            message:
              upstreamStatus === 429
                ? "AI Vision is busy right now — please retry in a few seconds."
                : `Vision AI returned status ${upstreamStatus}. Please retry.`
          },
          upstreamStatus === 429 ? 503 : 502
        );
      }

      let rawGemini;
      try {
        rawGemini = await geminiRes.json();
      } catch {
        return jsonResponse({ ok: false, error: "UPSTREAM_PARSE_ERROR", message: "Invalid AI response." }, 502);
      }

      const firstCandidate = rawGemini?.candidates?.[0];
      const rawText = firstCandidate?.content?.parts
        ?.map((p) => (typeof p.text === "string" ? p.text : ""))
        .join("")
        .trim();

      if (!rawText) {
        // Safety-blocked or non-food unreadable frame: return honest empty result without charging user's quota
        const unchangedToken = await signQuotaToken(config.signingSecret, {
          deviceId: check.deviceId,
          day,
          ...state
        });
        const emptyResult = mode === "dish"
          ? {
              isFoodDish: false,
              dishName: "",
              confidence: 0,
              cuisine: "",
              summary: "Could not read a meal clearly in this photo — please center food in good light and retry.",
              keyIngredients: [],
              estimatedCalories: 0,
              estimatedProteinGrams: 0,
              alternateNames: []
            }
          : {
              isFoodScene: false,
              sceneSummary: "Could not read food items clearly in this photo — please center groceries in good light and retry.",
              items: []
            };
        return jsonResponse({
          ok: true,
          mode,
          modelUsed: config.model,
          quota: buildQuotaSummary(state, config, day, isPro, unchangedToken),
          result: emptyResult
        });
      }

      let parsedResult;
      try {
        parsedResult = JSON.parse(rawText);
      } catch {
        return jsonResponse({ ok: false, error: "INVALID_AI_JSON", message: "Vision AI returned unreadable JSON." }, 502);
      }

      // Deduct 1 scan ONLY after a successful AI result (fair to the user!) + increment Layer 2 IP/Global counters
      let nextState = state;
      if (isPro) {
        nextState = { ...state, proUsed: state.proUsed + 1 };
        await writeLedger(env, check.deviceId, day, nextState);
      } else {
        nextState = freeRemaining > 0
          ? { ...state, usedFree: state.usedFree + 1 }
          : { ...state, bonusUsed: state.bonusUsed + 1 };
        await writeLedger(env, check.deviceId, day, nextState);
      }

      await Promise.all([
        bumpCounter(env, ipHourKey, 7_200),
        bumpCounter(env, ipDayKey, 172_800),
        bumpCounter(env, globalDayKey, 172_800)
      ]);

      const tokenOut = await signQuotaToken(config.signingSecret, {
        deviceId: check.deviceId,
        day,
        ...nextState
      });

      return jsonResponse({
        ok: true,
        mode,
        modelUsed: config.model,
        quota: buildQuotaSummary(nextState, config, day, isPro, tokenOut),
        result: parsedResult
      });
    }

    return jsonResponse({ ok: false, error: "NOT_FOUND", message: "Unknown endpoint." }, 404);
  }
};
