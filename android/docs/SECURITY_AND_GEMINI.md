# Gemini Security Architecture Evaluation

## Decision: Firebase AI Logic + Firebase App Check (Recommended Primary Path)

### Options Evaluated
1. **Direct Gemini Developer API key in APK** — **REJECTED.** Any key bundled in an APK or `BuildConfig` can be extracted in minutes with `jadx` or `strings`, exposing quota and billing.
2. **Self-hosted HTTPS Backend Proxy (Cloud Run / Express)** — **Valid Alternative.** Best if you refuse any Firebase dependency and want custom server-side auth, logging, or database routing. However, it adds server hosting, auth token management, TLS monitoring, and deployment overhead for a single-user personal Android APK.
3. **Firebase AI Logic (`com.google.firebase:firebase-ai`) + Firebase App Check** — **SELECTED.** Simplest officially supported secure native Android architecture. Requires zero custom server maintenance while keeping Gemini credentials off the APK.

## Data Flow
```
User Voice / Text (HI / Hinglish / EN)
  └─> Local Push-to-Talk SpeechRecognizer (never background always-on)
        └─> ResilientAiIntentRouter
              ├─> [Primary] FirebaseAiLogicProvider
              │     └─> Firebase SDK attaches App Check token (Play Integrity / Debug)
              │           └─> Firebase AI Logic Proxy (validates App Check & quota)
              │                 └─> Gemini 2.5 Flash (structured JSON responseSchema)
              └─> [Fallback] OfflineRuleBasedIntentProvider (no network required)
                    └─> ActionPlanJsonParser (strict schema, rejects unknown keys/actions)
                          └─> StrictActionValidator (allowlist + prompt-injection filter)
                                └─> DefaultRiskClassifier (L0 / L1 / L2 / L3)
                                      └─> PermissionChecker (pre-check & re-check)
                                            └─> Confirmation Dialog (L2 & L3 mandatory)
                                                  └─> AndroidActionDispatcher
                                                        └─> Verified Result + Room Audit Log
```

## Authentication, Abuse Protection & Quota Controls
- **No Unrestricted API Secret:** `google-services.json` contains a project-scoped Firebase identifier, not an unrestricted Gemini API key.
- **App Check Enforcement:** Release builds use `PlayIntegrityAppCheckProviderFactory`; debug builds dynamically load `DebugAppCheckProviderFactory`. Register the debug token in Firebase Console -> App Check, then toggle **Enforce** on AI Logic.
- **Optional User Auth:** For multi-user or public distribution later, add Firebase Auth (anonymous or Google Sign-In) and enforce per-UID rate rules.
- **Client-Side Rate Limiter:** `FirebaseAiLogicProvider` caps outbound calls at 15 requests / 60 seconds with 12s timeout and max 2 attempts.
- **Cloud Quota Controls:** Set daily/per-minute quotas and billing budget alerts in Google Cloud Console before enabling Enforcement.

## Privacy Implications
- **Sent to Gemini only on explicit user action:** the typed/spoken request text, selected language code, and (only if the user enabled opt-in Memory) up to 4 non-sensitive preference lines.
- **Never sent automatically:** Contacts list, call logs, WhatsApp databases, microphone background audio, or Screen Vision frames.
- **Local-only retention:** `allowBackup="false"` and `data_extraction_rules.xml` keep Room audit logs and opt-in memories strictly on device.
- **Sensitive Data Blocking & Redaction:** `SensitiveDataRedactor` blocks OTP, MPIN, UPI PIN, PIN, password, passcode, CVV, secret, API key, token, PAN, Aadhaar/12-digit ID, card-number patterns, and Hindi equivalents (`ओटीपी`, `एमपिन`, `पिन`, `पासवर्ड`, `सीवीवी`, `गुप्त कोड`) in `RoomMemoryRepository` and redacts summaries/details in `ExecuteAssistantRequestUseCase` and `RoomAuditLogger`.
- **Active Memory Expiry Filtering:** Expired memory rows are filtered immediately at query time (`expiresAtMs IS NULL OR expiresAtMs > :nowMs`), not only during periodic WorkManager cleanup.

## Firebase Setup Steps (When Ready for Cloud Gemini)
1. Create a Firebase project at `console.firebase.google.com`.
2. Add **both** Android app package names inside the same Firebase project (required for a single `google-services.json` covering both build types):
   - Debug: `com.vijay.aiphone.debug` (with your debug SHA-256 fingerprint)
   - Release: `com.vijay.aiphone` (with your release SHA-256 fingerprint)
3. Download the combined `google-services.json` into `/android/app/google-services.json`.
4. Enable **AI Logic** (Gemini Developer API backend) in Firebase Console.
5. Enable **App Check** with **Play Integrity** (and register your debug token from Logcat for local debug runs).
6. Toggle **Enforce** for AI Logic once verified.
