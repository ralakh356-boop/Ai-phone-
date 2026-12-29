# VIJAY AI PHONE — Native Kotlin Android Project

> **Tagline:** Your Voice. Your Phone. Your Control.  
> **Target Device:** Redmi Note 10S (Android 11/12/13+ MIUI/HyperOS) & broader Android 8.0+ (API 26–35/36)

## Environment Disclosure
This project was authored inside a **Node.js / Web-only cloud container** that does **not** have JDK, Gradle, Kotlin compiler, or the Android SDK installed. Therefore:
- No APK binary was compiled or signed in this environment.
- No JUnit or Compose instrumentation tests were executed here.
- Every Kotlin module, Gradle script, version catalog, manifest, XML resource, test suite, and security doc is **ready to export and open directly in Android Studio**.

## Module Architecture (16 Gradle Modules)
- `:app` — Application shell (`VijayAiApplication`, Hilt DI graph, `MainActivity`, Jetpack Compose dark-navy UI, `AndroidActionDispatcher`, Confirmation dialog, `STOP ALL`).
- `:core` — Dispatchers, `AppLanguage` (`EN`, `HINGLISH`, `HI`), `AppResult` / `AppError`, `SensitiveDataRedactor` (English/Hindi OTP/MPIN/PIN/PAN/Aadhaar/card blocking), `VijayAiPhoneTheme`.
- `:domain` — Strict allowlisted `ActionType`, `RiskLevel` (L0/L1/L2/L3), `ActionPlan`, `AuditEvent`, `MemoryEntry`, contracts, and `ExecuteAssistantRequestUseCase` (with pre-confirmation WhatsApp contact disambiguation & stop-overlay exemption).
- `:data` — Room database (`VijayDatabase`, `AuditEventDao`, `MemoryDao` with active expiry filtering), `UserPreferencesStore` (DataStore), repositories redacting audit summaries and blocking sensitive memory patterns.
- `:ai` — `FirebaseAiLogicProvider` (`Firebase.ai` + `Schema` structured output, `maxOutputTokens=1024`, rate limiter, timeout, retry), `ActionPlanJsonParser` (handles nullable params), `OfflineRuleBasedIntentProvider` (Hindi/Hinglish/English rule ordering fixes), `ResilientAiIntentRouter`.
- `:voice` — Main-thread-safe push-to-talk `AndroidSpeechRecognizerEngine` (`hi-IN`, `en-IN`), race-safe `AndroidTextToSpeechEngine` (`STOP ALL` generation token).
- `:phonecontrol` — `AndroidAppLauncher` (real labels + Google Dialer alias), `AndroidSettingsPanelOpener` (`ACTION_ADD_DEVICE_ADMIN`), `AndroidDeviceInfoProvider`, lock-only `DeviceAdminScreenLockController`.
- `:calls` — `AndroidCallStateProvider` (legitimate OS APIs only; never shows stale `CallLog` during `CALL_STATE_RINGING`; honest unavailable handling; zero call recording).
- `:messaging` — `AndroidContactsFinder` (SQL `LIKE` wildcard escaping) and intent-based `AndroidWhatsAppHandoff` (WhatsApp/Business targeting, Indian 10-digit normalization, `Uri.encode`).
- `:screenvision` — `ScreenVisionForegroundService` (`foregroundServiceType="mediaProjection"`, real `stopService` via `STOP ALL`). **Coming Soon:** full MediaProjection capture & OCR are disabled in V1.0.
- `:floatingassistant` — Optional draggable `FloatingAssistantService` (`specialUse` foreground service, safe `startForeground` order, API 31+ exception handling, touch-slop drag).
- `:memory` — Opt-in retention cleanup via `WorkManager` (`MemoryRetentionWorker`).
- `:security` — `StrictActionValidator`, `DefaultRiskClassifier`, `AndroidPermissionChecker` (includes `POST_NOTIFICATIONS` on API 33+), `DefaultKillSwitchController`, `KeystoreSecretHelper`.
- `:settings` — Retention options & honest `PlatformLimitationItem` catalog.
- `:creatorassistant` — Reserved extensible module for V1.1+ ("Coming Later").
- `:testing` — Shared fakes (including `FakeContactsFinder`) and expanded JUnit pipeline/redactor/offline-parser unit tests.

## Quick Build in Android Studio
1. Copy the entire `/android` directory to your computer.
2. Open it in **Android Studio** (JDK 17+ bundled).
3. Run **Gradle Sync** (genuine Gradle 8.13.0 wrapper included + AGP 8.13.0 + Kotlin 2.2.21 + KSP 2.2.21-2.0.5 + `compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }`).
4. **Offline-first smoke build (works immediately without Firebase):**
   ```bash
   ./gradlew :app:assembleDebug
   ```
5. **Enable live Gemini via Firebase AI Logic + App Check:**
   - See `docs/SECURITY_AND_GEMINI.md`.
   - Register **both** `com.vijay.aiphone.debug` (debug builds) and `com.vijay.aiphone` (release builds) in Firebase Console and place your real `google-services.json` inside `app/`.
   - The `com.google.gms.google-services` plugin activates automatically when `app/google-services.json` exists.
6. **Run tests:**
   ```bash
   ./gradlew :testing:testDebugUnitTest
   ./gradlew :app:connectedDebugAndroidTest   # requires connected Redmi Note 10S or emulator
   ```
