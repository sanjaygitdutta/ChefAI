import test, { beforeEach } from "node:test";
import assert from "node:assert/strict";
import worker, { buildGeminiRequestBody, __resetIsolateLedgersForTests } from "../src/worker.mjs";

beforeEach(() => {
  __resetIsolateLedgersForTests();
});

const SAMPLE_B64 = "A".repeat(400);

function makeEnv(overrides = {}) {
  const kvStore = new Map();
  return {
    GEMINI_API_KEY: "test-secret-key",
    GEMINI_MODEL: "gemini-3.1-flash-lite",
    DAILY_FREE_LIMIT: "3",
    REWARDED_AD_BONUS: "3",
    MAX_AD_REWARDS_PER_DAY: "4",
    ALLOWED_PACKAGE: "com.chefai.app",
    QUOTA_SIGNING_SECRET: "unit-test-hmac-secret",
    QUOTA_KV: {
      async get(k) { return kvStore.get(k) ?? null; },
      async put(k, v) { kvStore.set(k, v); }
    },
    ...overrides
  };
}

function makeScanRequest(deviceId, body) {
  return new Request("https://api.quantumrho.com/v1/vision/scan", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "X-App-Package": "com.chefai.app",
      "X-Device-Id": deviceId
    },
    body: JSON.stringify({
      mode: "ingredients",
      mimeType: "image/jpeg",
      detail: "low",
      imageBase64: SAMPLE_B64,
      ...body
    })
  });
}

test("buildGeminiRequestBody enforces Gemini 3.1 Flash-Lite low-cost settings", () => {
  const body = buildGeminiRequestBody({
    mode: "ingredients",
    imageBase64: SAMPLE_B64,
    mimeType: "image/jpeg",
    detail: "low"
  });
  assert.equal(body.contents[0].parts[1].mediaResolution.level, "MEDIA_RESOLUTION_LOW");
  assert.equal(body.generationConfig.thinkingConfig.thinkingLevel, "MINIMAL");
  assert.equal(body.generationConfig.responseMimeType, "application/json");
  assert.equal(body.generationConfig.responseSchema.type, "OBJECT");

  const fridgeBody = buildGeminiRequestBody({
    mode: "ingredients",
    imageBase64: SAMPLE_B64,
    mimeType: "image/jpeg",
    detail: "medium"
  });
  assert.equal(fridgeBody.contents[0].parts[1].mediaResolution.level, "MEDIA_RESOLUTION_MEDIUM");
});

test("GET /health reports model and quota defaults", async () => {
  const res = await worker.fetch(new Request("https://api.quantumrho.com/health"), makeEnv());
  assert.equal(res.status, 200);
  const data = await res.json();
  assert.equal(data.ok, true);
  assert.equal(data.model, "gemini-3.1-flash-lite");
  assert.equal(data.dailyFreeLimit, 3);
});

test("enforces 3 free daily scans, unlocks +3 via rewarded ad, and allows Pro unlimited", async () => {
  const env = makeEnv();
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () =>
    new Response(
      JSON.stringify({
        candidates: [
          {
            content: {
              parts: [
                {
                  text: JSON.stringify({
                    isFoodScene: true,
                    sceneSummary: "Two red onions",
                    items: [{ name: "Red Onion", quantityHint: "2 bulbs", confidence: 98, category: "Vegetable" }]
                  })
                }
              ]
            }
          }
        ]
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );

  try {
    const dev = "device-test-0001";
    let quotaToken = "";

    // Scans 1, 2, 3 succeed
    for (let i = 1; i <= 3; i += 1) {
      const res = await worker.fetch(makeScanRequest(dev, { quotaToken }), env);
      assert.equal(res.status, 200);
      const data = await res.json();
      assert.equal(data.result.items[0].name, "Red Onion");
      assert.equal(data.quota.remaining, 3 - i);
      quotaToken = data.quota.quotaToken;
    }

    // Scan 4 is blocked with 429 DAILY_LIMIT_REACHED
    const blocked = await worker.fetch(makeScanRequest(dev, { quotaToken }), env);
    assert.equal(blocked.status, 429);
    const blockedData = await blocked.json();
    assert.equal(blockedData.error, "DAILY_LIMIT_REACHED");
    assert.equal(blockedData.quota.remaining, 0);

    // Rewarded ad grants +3 bonus scans
    const adRes = await worker.fetch(
      new Request("https://api.quantumrho.com/v1/quota/reward-ad", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-App-Package": "com.chefai.app",
          "X-Device-Id": dev
        },
        body: JSON.stringify({ quotaToken })
      }),
      env
    );
    assert.equal(adRes.status, 200);
    const adData = await adRes.json();
    assert.equal(adData.quota.remaining, 3);
    quotaToken = adData.quota.quotaToken;

    // Scan after rewarded ad succeeds!
    const bonusScan = await worker.fetch(makeScanRequest(dev, { quotaToken }), env);
    assert.equal(bonusScan.status, 200);
    const bonusData = await bonusScan.json();
    assert.equal(bonusData.quota.remaining, 2);

    // Pro subscriber bypasses daily cap
    const proScan = await worker.fetch(
      makeScanRequest("device-pro-0002", {
        isPro: true,
        proPurchaseToken: "play_sub_token_valid_1234567890"
      }),
      env
    );
    assert.equal(proScan.status, 200);
    const proData = await proScan.json();
    assert.equal(proData.quota.isPro, true);
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("rejects oversized images and unauthorized clients", async () => {
  const env = makeEnv();
  const badClient = await worker.fetch(
    new Request("https://api.quantumrho.com/v1/vision/scan", {
      method: "POST",
      headers: { "Content-Type": "application/json", "X-App-Package": "com.fake.app", "X-Device-Id": "123456789" },
      body: JSON.stringify({ mode: "ingredients", imageBase64: SAMPLE_B64 })
    }),
    env
  );
  assert.equal(badClient.status, 403);

  const huge = await worker.fetch(
    makeScanRequest("device-big-0003", { imageBase64: "A".repeat(900_000) }),
    env
  );
  assert.equal(huge.status, 413);

  const hugeHeader = await worker.fetch(
    new Request("https://api.quantumrho.com/v1/vision/scan", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "Content-Length": "2000000",
        "X-App-Package": "com.chefai.app",
        "X-Device-Id": "device-big-0004"
      },
      body: JSON.stringify({ mode: "ingredients", imageBase64: SAMPLE_B64 })
    }),
    env
  );
  assert.equal(hugeHeader.status, 413);
});

test("enforces Pro fair-use daily safety cap to protect against token spoofing", async () => {
  const env = makeEnv({ PRO_DAILY_SAFETY_CAP: "10" });
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () =>
    new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: JSON.stringify({ isFoodScene: true, sceneSummary: "Tomato", items: [{ name: "Tomato", confidence: 99, category: "Vegetable" }] }) }] } }]
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );

  try {
    let tok = "";
    for (let i = 0; i < 10; i += 1) {
      const res = await worker.fetch(
        makeScanRequest("device-pro-cap-001", { isPro: true, proPurchaseToken: "play_sub_token_valid_1234567890", quotaToken: tok }),
        env
      );
      assert.equal(res.status, 200);
      tok = (await res.json()).quota.quotaToken;
    }
    const capped = await worker.fetch(
      makeScanRequest("device-pro-cap-001", { isPro: true, proPurchaseToken: "play_sub_token_valid_1234567890", quotaToken: tok }),
      env
    );
    assert.equal(capped.status, 429);
    assert.equal((await capped.json()).error, "PRO_FAIR_USE_CAP");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Layer 2A blocks bot scripts rotating random X-Device-Id from the same IP", async () => {
  const env = makeEnv({ IP_HOURLY_LIMIT: "3", IP_DAILY_LIMIT: "10", GLOBAL_DAILY_CAP: "500" });
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () =>
    new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: JSON.stringify({ isFoodScene: true, sceneSummary: "Onion", items: [{ name: "Red Onion", confidence: 98, category: "Vegetable" }] }) }] } }]
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );

  try {
    for (let i = 1; i <= 3; i += 1) {
      const req = new Request("https://api.quantumrho.com/v1/vision/scan", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-App-Package": "com.chefai.app",
          "X-Device-Id": `bot-rotated-device-${i}`,
          "CF-Connecting-IP": "203.0.113.77"
        },
        body: JSON.stringify({ mode: "ingredients", mimeType: "image/jpeg", detail: "low", imageBase64: SAMPLE_B64 })
      });
      const res = await worker.fetch(req, env);
      assert.equal(res.status, 200);
    }

    // 4th request with a BRAND NEW fake device ID from the same IP is blocked!
    const blockedReq = new Request("https://api.quantumrho.com/v1/vision/scan", {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "X-App-Package": "com.chefai.app",
        "X-Device-Id": "bot-rotated-device-999",
        "CF-Connecting-IP": "203.0.113.77"
      },
      body: JSON.stringify({ mode: "ingredients", mimeType: "image/jpeg", detail: "low", imageBase64: SAMPLE_B64 })
    });
    const blocked = await worker.fetch(blockedReq, env);
    assert.equal(blocked.status, 429);
    assert.equal((await blocked.json()).error, "IP_RATE_LIMITED");
  } finally {
    globalThis.fetch = originalFetch;
  }
});

test("Layer 2B trips global daily circuit breaker to cap maximum API spend", async () => {
  const env = makeEnv({ IP_HOURLY_LIMIT: "50", IP_DAILY_LIMIT: "50", GLOBAL_DAILY_CAP: "2" });
  const originalFetch = globalThis.fetch;
  globalThis.fetch = async () =>
    new Response(
      JSON.stringify({
        candidates: [{ content: { parts: [{ text: JSON.stringify({ isFoodScene: true, sceneSummary: "Egg", items: [{ name: "Eggs", confidence: 99, category: "Protein" }] }) }] } }]
      }),
      { status: 200, headers: { "Content-Type": "application/json" } }
    );

  try {
    // Use distinct IPs so only the global daily cap trips
    for (let i = 1; i <= 2; i += 1) {
      const req = new Request("https://api.quantumrho.com/v1/vision/scan", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-App-Package": "com.chefai.app",
          "X-Device-Id": `global-dev-${i}`,
          "CF-Connecting-IP": `198.51.100.${i}`
        },
        body: JSON.stringify({ mode: "ingredients", mimeType: "image/jpeg", detail: "low", imageBase64: SAMPLE_B64 })
      });
      const res = await worker.fetch(req, env);
      assert.equal(res.status, 200);
    }

    const tripped = await worker.fetch(
      new Request("https://api.quantumrho.com/v1/vision/scan", {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "X-App-Package": "com.chefai.app",
          "X-Device-Id": "global-dev-3",
          "CF-Connecting-IP": "198.51.100.3"
        },
        body: JSON.stringify({ mode: "ingredients", mimeType: "image/jpeg", detail: "low", imageBase64: SAMPLE_B64 })
      }),
      env
    );
    assert.equal(tripped.status, 503);
    assert.equal((await tripped.json()).error, "DAILY_CAPACITY_REACHED");
  } finally {
    globalThis.fetch = originalFetch;
  }
});
