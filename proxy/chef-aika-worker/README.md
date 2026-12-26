# QuantumRho Vision AI Proxy (`chef-aika-vision-proxy`)

Ultra-low-cost Cloudflare Worker proxy for **Chef Aika** (`com.chefai.app`).

- **Hosting Cost:** **\$0/month** up to **100,000 requests/day** (3,000,000/month) on Cloudflare Workers Free Tier; flat **\$5/month** for 10M requests/month when scaling, with **\$0 egress bandwidth**.
- **AI Model Cost:** Uses **`gemini-3.1-flash-lite`** with `MEDIA_RESOLUTION_LOW` (280 image tokens) / `MEDIUM` (560 image tokens) and `thinkingLevel: "MINIMAL"` — roughly **\$1.70–\$2.40 per 10,000 scans**.
- **Zero-APK-Update Model Upgrades:** When Google launches a newer/cheaper model or deprecates an older one, edit `GEMINI_MODEL` in `wrangler.toml` and run `npx wrangler deploy`. Existing Android installs keep working immediately.
- **Built-in Profit Protection:** Enforces **3 free AI scans/day** per device, **+3 bonus scans** via Rewarded Ads (capped at 4 rewards/day), and **Unlimited AI scans** for **Chef Aika Pro** subscribers.

## 5-Minute Deployment Steps

```bash
cd proxy/chef-aika-worker

# 1. Sign in to your Cloudflare account
npx wrangler login

# 2. Add your Google AI Studio Gemini API key as an encrypted Worker secret
npx wrangler secret put GEMINI_API_KEY

# 3. Add a random secret for HMAC quota token signing (any 32+ char random string)
npx wrangler secret put QUOTA_SIGNING_SECRET

# 4. (Recommended for production scale) Create a KV namespace for persistent quota storage
npx wrangler kv namespace create QUOTA_KV
# Paste the returned id into wrangler.toml under [[kv_namespaces]]

# 5. Deploy globally!
npx wrangler deploy
```

## Connect Your Custom Domain (`api.quantumrho.com`)
1. In Cloudflare Dashboard → **Workers & Pages** → **`chef-aika-vision-proxy`** → **Settings → Domains & Routes**.
2. Add Custom Domain: `api.quantumrho.com` (or use the instant `*.workers.dev` URL while testing).
3. Test your live proxy:
   ```bash
   curl https://api.quantumrho.com/health
   ```
4. Configure the URL in Android (`mobile/local.properties` or GitHub Actions secret `CHEF_AIKA_VISION_URL`):
   ```properties
   CHEF_AIKA_VISION_URL=https://api.quantumrho.com
   ```

## Run Automated Tests Locally
```bash
node --test test/worker.test.mjs
```
