# GitHub Actions APK Build & Redmi Note 10S Installation Guide

> Note: No GitHub repository URL is hardcoded here, and files have **not** been pushed to GitHub automatically. Follow the steps below to push to your own repository and build your debug APK safely.

---

## Part 1 — Push Project to Your Own GitHub Repository

1. Create a new **Private** (recommended for personal use) repository on GitHub.
2. Verify before pushing that **no secrets** are staged (`.gitignore` already blocks `local.properties`, `google-services.json`, `*.jks`, `*.keystore`, `signing.properties`, `keystore.properties`, and `secrets.properties`).
3. From your local project folder:
   ```bash
   git init
   git status
   git add .
   git commit -m "Prepare VIJAY AI PHONE Android project and GitHub Actions APK workflow"
   git branch -M main
   git remote add origin https://github.com/<YOUR_USERNAME>/<YOUR_REPO_NAME>.git
   git push -u origin main
   ```
   *(If you use AI Studio's built-in GitHub sync button, confirm `.gitignore` keeps private files excluded.)*

---

## Part 2 — Optional Firebase Secret for Live Gemini (`GOOGLE_SERVICES_JSON_BASE64`)

Skip this section if you want an **offline-only debug APK** first (recommended for your first build check).

When you are ready for live Gemini:
1. In Firebase Console, create a project and register **both** Android apps inside it:
   - Debug: `com.vijay.aiphone.debug` (add your debug SHA-256)
   - Release: `com.vijay.aiphone` (add your release SHA-256)
2. Download your real `google-services.json`. **Do not commit it to GitHub.**
3. Enable **Firebase AI Logic** and **App Check** (Play Integrity + Debug token).
4. Base64-encode the file locally:
   - **macOS / Linux:** `base64 -w 0 google-services.json` (on macOS use `base64 -i google-services.json | tr -d '\n'`)
   - **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("google-services.json"))`
5. On GitHub: open **Settings → Secrets and variables → Actions → New repository secret**:
   - Name: `GOOGLE_SERVICES_JSON_BASE64`
   - Value: paste the single-line base64 string.
6. The workflow writes `android/app/google-services.json` silently during the build and removes it immediately afterward (`if: always()`).

---

## Part 3 — GitHub Actions Workflow Details

File: `.github/workflows/android-debug-apk.yml`

- **Triggers:** `workflow_dispatch` (manual), `push` to `main`, `push` to `master`.
- **Permissions:** Minimal (`contents: read`).
- **Runner & Timeout:** `ubuntu-latest`, `30` minutes.
- **SDK & Tools:** JDK 17 (Temurin), Android SDK (`platform-tools`, `platforms;android-36`, `platforms;android-35`, `build-tools;36.0.0`, `build-tools;35.0.0`), Gradle wrapper verified non-placeholder.
- **Artifacts:**
  - `VIJAY_AI_PHONE_DEBUG_APK` — verified `app-debug.apk` (with size & SHA-256 printed in job summary).
  - `VIJAY_AI_PHONE_UNIT_TEST_REPORTS` — JUnit XML/HTML reports from `:testing:testDebugUnitTest`.
  - `VIJAY_AI_PHONE_LINT_REPORTS` — diagnostic Android Lint output.
  - `VIJAY_AI_PHONE_BUILD_LOGS` — preserved automatically whenever any step fails or warns.
- **Quality Gate:** If unit tests OR APK build fails, the workflow **visibly fails** (never hides errors).

---

## Part 4 — Redmi Note 10S के लिए सरल हिन्दी APK इंस्टॉलेशन गाइड

### 1. GitHub Repository खोलें
- अपने फ़ोन या कंप्यूटर के ब्राउज़र में अपना GitHub अकाउंट लॉग-इन करें और अपनी **VIJAY AI PHONE** रिपॉज़िटरी खोलें।

### 2. Actions टैब खोलें
- रिपॉज़िटरी पेज के ऊपर मौजूद **Actions** टैब पर टैप/क्लिक करें।

### 3. Android Debug APK Workflow चलाएँ
- बाईं सूची में **Android Debug APK** चुनें।
- अगर आपने हाल ही में push किया है तो वह अपने आप शुरू हो सकता है। मैनुअली चलाने के लिए **Run workflow** → ब्रांच (`main`) चुनें → **Run workflow** दबाएँ।

### 4. Workflow का रिज़ल्ट देखें
- बिल्ड पूरा होने का इंतज़ार करें (आमतौर पर 5–15 मिनट)।
- **हरा टिक (Green ✅)** का मतलब है यूनिट टेस्ट और APK बिल्ड दोनों सफल हुए।
- **लाल क्रॉस (Red ❌)** होने पर रन को खोलकर **Summary** और **VIJAY_AI_PHONE_BUILD_LOGS** / **VIJAY_AI_PHONE_UNIT_TEST_REPORTS** डाउनलोड करें ताकि असली एरर दिख सके।

### 5. `VIJAY_AI_PHONE_DEBUG_APK` डाउनलोड करें
- सफल (या डायग्नोस्टिक) रन पर नीचे **Artifacts** सेक्शन में जाएँ।
- **`VIJAY_AI_PHONE_DEBUG_APK`** पर टैप/क्लिक करके डाउनलोड करें।

### 6. ZIP से `app-debug.apk` निकालें (Extract करें)
- GitHub Artifacts हमेशा `.zip` फ़ाइल के रूप में डाउनलोड होते हैं।
- फ़ोन के **File Manager** ऐप (या कंप्यूटर) में `VIJAY_AI_PHONE_DEBUG_APK.zip` पर टैप करें और **Extract / Unzip** करें।
- अंदर आपको **`app-debug.apk`** फ़ाइल मिलेगी।

### 7. Redmi Note 10S में ट्रांसफ़र / इंस्टॉल करें
- अगर आपने कंप्यूटर पर डाउनलोड किया है तो USB केबल या सुरक्षित लोकल ट्रांसफ़र से `app-debug.apk` को फ़ोन के `Download` फ़ोल्डर में कॉपी करें।
- फ़ोन के File Manager से **`app-debug.apk`** पर टैप करें।

### 8. Android इंस्टॉलेशन अनुमति की समीक्षा करें
- Android के सुरक्षा प्रॉम्प्ट को ध्यान से पढ़ें। सिस्टम की किसी भी ग्लोबल सुरक्षा सेटिंग को बंद **न करें**।
- अगर सिस्टम पूछे, तो केवल **उसी File Manager ऐप** के लिए **Install from this source** की अस्थायी अनुमति देकर **Install** पर टैप करें। इंस्टॉल पूरा होने के बाद आप चाहें तो उस ऐप की यह अनुमति वापस बंद कर सकते हैं।
- अगर Play Protect कोई चेतावनी दिखाए, तो पहले GitHub Summary में दिए गए **SHA-256** को अपनी डाउनलोड की गई फ़ाइल से मिला कर पुष्टि करें कि APK आपकी अपनी रिपॉज़िटरी से बना है।

### 9. ऐप खोलें और बेसिक टेस्ट करें
- ऐप ड्रॉअर से **VIJAY AI PHONE** (`com.vijay.aiphone.debug`) खोलें।
- ऊपर दाएँ कोने में **STOP ALL** बटन और स्टेटस बार पैडिंग सही दिखनी चाहिए।
- ये बेसिक कमांड लिखकर या बोलकर जाँचें:
  1. `battery status` या `बैटरी बताओ`
  2. `open battery settings`
  3. `Wi-Fi settings`
  4. `YouTube kholo`
  5. `device info`
  6. `phone switch off` (ईमानदार सीमा संदेश आना चाहिए, नकली पावर-ऑफ़ नहीं)
  7. **Screen Vision** कार्ड पर `Coming Soon` लिखा होना चाहिए।
  8. **Security** टैब में केवल वही वैकल्पिक अनुमतियाँ दें जिनकी आपको ज़रूरत है (`RECORD_AUDIO`, `READ_CONTACTS`, `POST_NOTIFICATIONS`, आदि)।
  9. **Settings** टैब में भाषा (`English` / `Hinglish` / `हिन्दी`) और ऑप्ट-इन मेमोरी जोड़ने/एडिट/डिलीट करने की जाँच करें।

### 10. Debug बिल्ड अनइंस्टॉल कैसे करें
- अगर आपने **Screen Lock (Device Admin)** चालू किया था, तो अनइंस्टॉल करने से पहले **Settings → Security / Privacy → Device Admin apps → VIJAY AI Screen Lock** को बंद करें।
- फिर **Settings → Apps → VIJAY AI PHONE → Uninstall** चुनें।
