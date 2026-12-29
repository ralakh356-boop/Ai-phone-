# Known Android Limitations & Redmi Note 10S Notes

## Honest Platform Limitations (No Fake Controls)
| Requested Action | Status in V1.0 | Reason | What VIJAY AI Does Instead |
|---|---|---|---|
| Direct Power Off / Reboot | Unsupported | Requires system/root privileges | States limitation clearly; advises using hardware button |
| Force-Stop Other Apps | Unsupported | Restricted to system signature apps | Offers to open the app's System Info page |
| Direct Wi-Fi / Bluetooth Toggle | Panel Only | Restricted on Android 10+ (API 29+) | Opens official Android Wi-Fi Panel / Bluetooth Settings |
| Secret Call Recording | Not Supported | Blocked by Android OS & privacy policy | Refuses explicitly |
| Silent WhatsApp Send | Not Supported | Security boundary & explicit L2 rule | Shows recipient/message preview, requires Confirm, opens WhatsApp |
| Silent Screen Capture / OCR | **Coming Soon** (Disabled in V1.0) | Full MediaProjection + OCR safety pipeline deferred | Reports `Coming Soon` honestly; `STOP ALL` stops service |
| Live Incoming Caller ID | Call State Only | One-shot `TelephonyManager` does not expose active incoming number without `CallScreeningService` role | Reports `Ringing` honestly; never shows previous `CallLog` entry as live caller |
| Always-On Background Wake Word | Off by Default | Privacy & MIUI battery killer restrictions | Uses push-to-talk only in V1.0 |

## Redmi Note 10S (MIUI / HyperOS) Notes
1. **Battery Saver / Autostart:** If you enable the optional floating assistant bubble, MIUI/HyperOS may terminate it in the background unless you allow *No restrictions* under App Battery Saver.
2. **Overlay Permission & Android 13+ Notifications:** Xiaomi devices sometimes show an extra countdown prompt under *Display pop-up windows while running in the background*. Grant optional `POST_NOTIFICATIONS` on Android 13+ so the foreground bubble shows a persistent Stop control.
3. **Speech Recognition Offline Pack:** Install **Hindi (India)** and **English (India)** offline speech packs in Google Settings for smoother push-to-talk when offline.
4. **Device Admin Removal:** To uninstall after enabling Screen Lock, disable *VIJAY AI Screen Lock* in Settings -> Security -> Device Admin apps first.
