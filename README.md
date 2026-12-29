# VIJAY AI PHONE

> **Your Voice. Your Phone. Your Control.**

Native Kotlin + Jetpack Compose Android phone assistant targeting personal installation on **Redmi Note 10S** (Android 11/12/13+ MIUI/HyperOS) and broader Android 8.0+ (API 26–35/36) devices.

- **Debug package ID:** `com.vijay.aiphone.debug`
- **Release package ID:** `com.vijay.aiphone`
- **Native Android project root:** `/android/` (16 Gradle modules)
- **Web root (`src/`):** Read-only source inspector only (NOT a substitute for the native Kotlin app)

## Build Verification Status (Honest Disclosure)
- **APK Generated in this workspace:** **No** (no JDK / Gradle / Android SDK available in the web container).
- **Unit / Instrumentation Tests Executed:** **No** (ready to execute in GitHub Actions or Android Studio).
- **CI Pipeline Prepared:** `.github/workflows/android-debug-apk.yml` (runs Gradle wrapper check, `:testing:testDebugUnitTest`, `:app:assembleDebug`, `:app:lintDebug`, SHA-256 verification, and uploads `VIJAY_AI_PHONE_DEBUG_APK`).

## Key Features
- **Voice Intelligence:** Push-to-talk `SpeechRecognizer` and `TextToSpeech` for **Hindi, Hinglish, and English** (no silent background/always-on listening).
- **Resilient AI + Offline Fallback:** Firebase AI Logic (Gemini 2.5 Flash + App Check) when configured; deterministic local Hindi/Hinglish/English rules when offline or unconfigured.
- **Safety Pipeline (L0–L3):** Strict JSON schema parsing, allowlist validation, prompt-injection filtering, permission pre-check & re-check, mandatory confirmation dialogs for L2/L3, duplicate-execution prevention, and global **STOP ALL**.
- **WhatsApp Assistant:** On-demand contact lookup (SQL `LIKE` escaped), explicit contact disambiguation picker when multiple numbers match, recipient/phone/message confirmation before opening WhatsApp (`com.whatsapp` / `com.whatsapp.w4b`) with Indian 10-digit normalization.
- **Phone Control:** Launch installed apps via supported intents, open system settings panels (including `ACTION_ADD_DEVICE_ADMIN`), read battery/permitted device details, lock screen strictly via user-enabled lock-only `DeviceAdminReceiver`.
- **Call Intelligence:** Legitimate OS APIs only (`READ_PHONE_STATE`, optional `READ_CALL_LOG` when idle). Never misidentifies stale `CallLog` entries during live ringing calls; zero call recording.
- **Privacy, Memory & Audit Log:** Local Room storage (`allowBackup="false"`, `fallbackToDestructiveMigration(false)`), opt-in Memory (off by default, active expiry filtering, add/edit/delete UI), timestamped Audit History, and `SensitiveDataRedactor` blocking English/Hindi OTP/MPIN/PIN/PAN/Aadhaar/card patterns.
- **Floating Assistant:** Optional draggable `specialUse` foreground bubble with visible Stop action, safe startup ordering, and API 31+ exception handling.
- **Screen Vision:** Intentionally disabled and visibly labeled **Coming Soon** in V1.0 until a complete consent-based MediaProjection + OCR safety flow is verified on device.

## Architecture (16 Gradle Modules under `/android/`)
`:app`, `:core`, `:domain`, `:data`, `:ai`, `:voice`, `:phonecontrol`, `:calls`, `:messaging`, `:screenvision`, `:floatingassistant`, `:memory`, `:security`, `:settings`, `:creatorassistant`, `:testing`

**Toolchain:** Gradle **8.13.0** wrapper (official binary files), AGP **8.13.0**, Kotlin **2.2.21**, KSP **2.2.21-2.0.5**, JDK **17**, `compileSdk 36`, `targetSdk 35`, `minSdk 26`, Compose BoM **2025.07.00**, Hilt **2.58**, Room **2.8.0**, Firebase BoM **34.7.0**.

## Build Instructions

### Option A — GitHub Actions (No Local Android Studio Required)
1. Push this repository to your own GitHub repository.
2. Open the **Actions** tab → **Android Debug APK** → **Run workflow**.
3. Wait for the workflow to run unit tests and build `android/app/build/outputs/apk/debug/app-debug.apk`.
4. Download the artifact **`VIJAY_AI_PHONE_DEBUG_APK`** and check the step summary for APK size and SHA-256 checksum.

Full setup and **Hindi Redmi Note 10S installation guide**: [`docs/GITHUB_APK_BUILD_GUIDE.md`](docs/GITHUB_APK_BUILD_GUIDE.md).

### Option B — Local Android Studio / CLI (JDK 17+)
```bash
# From repository root:
android/gradlew -p android --version
android/gradlew -p android :testing:testDebugUnitTest
android/gradlew -p android :app:assembleDebug
android/gradlew -p android :app:lintDebug

# Install on connected Redmi Note 10S:
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
```

## Optional Firebase Setup (Live Gemini)
The debug APK works completely **offline** without Firebase. To enable cloud Gemini securely (zero unrestricted API keys inside the APK):
1. Create a Firebase project at `console.firebase.google.com`.
2. Register **both** package IDs in the same Firebase project:
   - Debug: `com.vijay.aiphone.debug` (debug SHA-256)
   - Release: `com.vijay.aiphone` (release SHA-256)
3. Enable **Firebase AI Logic** and **App Check** (Play Integrity + Debug token).
4. **Local build:** Save your real `google-services.json` to `android/app/google-services.json` (git-ignored).
5. **GitHub Actions:** Base64-encode `google-services.json` and store it in repository Secret `GOOGLE_SERVICES_JSON_BASE64`. The workflow decodes it temporarily and deletes it after the build without printing it.

**Never commit** `google-services.json`, `local.properties`, keystores (`.jks`/`.keystore`), signing passwords, or service account keys.

## Permission & Platform Limitations
- **Direct Power Off / Reboot:** Unsupported (system/root privilege only).
- **Force-Stop Other Apps:** Unsupported (opens App Info settings instead).
- **Direct Wi-Fi / Bluetooth Radio Toggle:** Panel only on Android 10+ (opens official settings panel).
- **Call Recording:** Not supported / prohibited.
- **Silent WhatsApp Send:** Not supported (always previews recipient, phone, and message for L2 confirmation).
- **Live Incoming Caller ID:** One-shot `TelephonyManager` reports `Ringing` honestly without showing stale call log entries.
- **Screen Vision OCR:** Disabled and labeled **Coming Soon** in V1.0.
- **MIUI / HyperOS:** Battery saver may stop the optional floating bubble unless *No restrictions* is selected; grant optional `POST_NOTIFICATIONS` on Android 13+ for persistent Stop controls.
