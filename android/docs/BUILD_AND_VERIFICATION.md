# Build & Verification Report

## Environment Inspection (2026-12-29)
- **Container OS:** Linux x86_64 (gVisor)
- **Node.js / npm:** v22.24.0 / 10.9.9
- **JDK (`java` / `javac`):** NOT INSTALLED
- **Gradle (`gradle`):** NOT INSTALLED
- **Android SDK (`ANDROID_HOME`, `sdkmanager`, `adb`):** NOT INSTALLED
- **Kotlin compiler (`kotlinc`):** NOT INSTALLED

## Verification Status (Honest Disclosure)
- **APK Generated:** No (cannot compile Android APK without JDK/Gradle/Android SDK).
- **Gradle Wrapper Added:** Yes — official Gradle 8.13.0 `gradlew`, `gradlew.bat`, and `gradle/wrapper/gradle-wrapper.jar` downloaded from `gradle/gradle` `v8.13.0` (verified non-placeholder via SHA-256).
- **KSP Version & DSL Fixed:** `ksp = "2.2.21-2.0.5"` (verified HTTP 200 on Maven/Google repos); all 16 modules migrated to Kotlin 2.2 `compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }`.
- **Gradle Sync Verified:** No (run in Android Studio with JDK 17+).
- **Unit Tests Executed:** No (expanded tests written in `:testing/src/test`, ready for `./gradlew :testing:testDebugUnitTest`).
- **Device/Emulator Tests Executed:** No (expanded Compose tests written in `:app/src/androidTest`, ready for Redmi Note 10S).
- **Web Export Viewer Verified:** Verified separately via `tsc --noEmit` and `vite build` inside this container.

## Exact Android Studio Build Checklist
1. Open `/android` in Android Studio (JDK 17 bundled).
2. Let Gradle 8.13.0 download dependencies from `gradle/libs.versions.toml`.
   - *Note:* If your Android Studio ships a newer stable Firebase BoM or AGP patch, accept minor patch bumps only if sync requests it.
3. Build debug APK (offline fallback works without Firebase):
   ```bash
   ./gradlew :app:assembleDebug
   ```
   Output APK path: `app/build/outputs/apk/debug/app-debug.apk`
4. Install on Redmi Note 10S over USB debugging:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
5. Verify V1.0 acceptance checklist on device:
   - App launches cleanly with dark navy UI, edge-to-edge status bar padding, and Hindi/Hinglish/English labels.
   - Push-to-talk mic prompts for `RECORD_AUDIO` and handles denial gracefully.
   - Text input runs offline commands (`battery status`, `battery settings`, `YouTube kholo`, `Wi-Fi settings`, `lock screen`, `राहुल को व्हाट्सएप करो नमस्ते`).
   - WhatsApp draft resolves contacts BEFORE L2 confirmation and shows contact picker dialog if multiple numbers match.
   - Unsupported commands (`power off`, `force stop`, `record call`) respond honestly; Screen Vision shows `Coming Soon`.
   - `STOP ALL` stops voice, TTS (including pending async init), overlay, screen vision service, and pending confirmations/contact pickers.
   - Audit log records timestamped, redacted summaries and outcomes locally in Room.
6. Link Firebase (`google-services.json` containing **both** `com.vijay.aiphone.debug` and `com.vijay.aiphone` + App Check Play Integrity + Debug token) for live Gemini intent parsing.
