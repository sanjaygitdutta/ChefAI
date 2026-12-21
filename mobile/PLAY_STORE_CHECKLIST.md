# Chef Aika (`com.chefai.app`) — Google Play Store Launch Guide

This native Android app is **100% offline and on-device** (no backend server, no paid cloud APIs, no login, and no `INTERNET` permission in `AndroidManifest.xml`).

Bundled open-source on-device AI models (Apache 2.0):
- **Google AIY Vision Food V1 (`food_v1.tflite`)**: 2,024-class plated dish recognition.
- **Google EfficientNet-Lite0 INT8 (`produce_v1.tflite`)**: Exact fresh produce recognition.
- **Google ML Kit Text Recognition & Barcode Scanning**: Local label/menu OCR & barcode memory.

---

## 1. Local Build & Test Commands

Run inside `mobile/`:

```powershell
# Run all unit tests
.\gradlew.bat testDebugUnitTest

# Build debug APK (for local phone / emulator testing)
.\gradlew.bat assembleDebug

# Build signed Play Store Android App Bundle (.aab)
.\gradlew.bat bundleRelease
```

---

## 2. Generate Your Play Store Upload Keystore (One-Time)

Keep your keystore file (`chefai-upload.jks`) backed up safely — **never commit it to Git** (already ignored in `.gitignore`).

```powershell
keytool -genkey -v -keystore chefai-upload.jks -keyalg RSA -keysize 2048 -validity 10000 -alias chefai-upload
```

Then configure signing in `mobile/app/build.gradle.kts` (reading passwords from `keystore.properties` or environment variables) before running `.\gradlew.bat bundleRelease`.

---

## 3. Google Play Console Setup Checklist

### Account & Testing Track
- [ ] Register Google Play Developer Account ($25 one-time fee).
- [ ] Create app: **Chef Aika: Offline Fridge Chef** (`com.chefai.app`), Default language, Free app.
- [ ] **Closed Testing (Mandatory for personal accounts):** Invite at least **12 testers** who stay opted-in for **14 continuous days** before applying for Production access.

### Data Safety Form (Simple because v1.0 is 100% Offline!)
- **Does your app collect or share any of the required user data types?** → **No**
- Because there is **no `INTERNET` permission**, no cloud analytics SDK, and no user account/server:
  - Camera photos and microphone audio are processed strictly on-device (ML Kit + Android Speech) and never transmitted off the device.
  - Pantry items, recipes, and shopping lists are stored locally in Android Room/DataStore.
  - **No web account-deletion portal is required.**

### Pre-Launch Trust & Airplane-Mode QA Checklist (Test on a Real Phone!)
- [ ] Turn on **Airplane Mode** before opening Chef Aika.
- [ ] **Label / Receipt Scan**: Scan a spice packet, oats carton, or grocery receipt → verify exact OCR match & confidence badge.
- [ ] **Produce Scan**: Scan a fresh banana, broccoli, apple, lemon, or bell pepper with Flash toggle → verify Produce AI match; scan a blank carton back → verify it asks to flip to printed label instead of guessing wrong.
- [ ] **Dish AI Scan**: Snap a plated meal or restaurant menu → verify 2,024-class Food AI + Top-3 candidate switcher + matching recipes.
- [ ] **Barcode Memory**: Scan any packaged barcode once, name it, then re-scan → verify instant auto-recognition.
- [ ] **Cook-Along & Timers**: Start a step timer, lock the screen, and verify the live notification ticks down smoothly with zero crash.
- [ ] **Allergy Guard**: Set an allergy (e.g. `Egg` or `Dairy`) in Settings → verify blocked dishes disappear across Home, Recipes, and Dish AI.

### App Content & Permissions Declarations
- **Privacy Policy URL**: Host `docs/privacy-policy.html` via GitHub Pages (`https://sanjaygitdutta.github.io/ChefAI/privacy-policy.html`) stating that Chef Aika processes camera frames, voice commands, and pantry data strictly on-device and collects zero personal data.
- **Foreground Service Declaration (`specialUse`)**:
  - Subtype: Kitchen countdown timers (`KitchenTimerService`).
  - Video demo for Play reviewers: record a 15-second screen capture starting a recipe step timer and showing the live timer notification while backgrounded.
- **Content Rating**: Complete the IARC questionnaire (Everyone / PEGI 3).
- **Target Audience**: 13+ (or 18+ if you prefer to avoid Families policy review).

### Store Listing Graphics
- **App Icon**: 512 × 512 PNG (32-bit, no alpha).
- **Feature Graphic**: 1024 × 500 PNG/JPG.
- **Phone Screenshots**: 4–8 high-contrast screenshots showcasing:
  1. *Your Offline Fridge + Expiry Badges*
  2. *Offline ML Kit Camera & Barcode Scanner*
  3. *Instant Recipe Matches & Macro Breakdown*
  4. *Hands-Free Cook-Along with Chef Aika + Active Timers*
  5. *Smart Shopping List → Move to Fridge*

---

## 4. Roadmap: Adding On-Device LLM Packs (v1.1 — Still $0 API Cost!)

The app already includes `OnDeviceRecipeEngine` and `DeviceHardwareInspector` (`DeviceAiTier`). To upgrade Tier 2/3 devices (6 GB+ RAM) to generative on-device LLMs at **$0 hosting & $0 API cost**:
1. Add Google Play **On-Demand AI Asset Pack** (`play-asset-delivery`) targeted to 6 GB+ RAM devices.
2. Bundle a quantized **Gemma 3 1B / Gemma 3n** model inside the Play AI Pack (up to 1.5 GB free via Google Play).
3. Implement `LiteRtLmRecipeEngine : OnDeviceRecipeEngine` using **Google AI Edge LiteRT-LM**, falling back seamlessly to `OfflineRecipeGeneratorEngine` on Tier 1 devices.
