# Permission Matrix (Least Privilege)

| Permission / Access | Type | Required? | Used By | Purpose | If Denied |
|---|---|---|---|---|---|
| `INTERNET` / `ACCESS_NETWORK_STATE` | Normal | Yes (for AI) | `:ai` | Calls Firebase AI Logic proxy | Falls back to offline Hindi/Hinglish/English rules |
| `RECORD_AUDIO` | Runtime | Optional | `:voice` | Push-to-talk speech recognition | Text input works fully |
| `READ_CONTACTS` | Runtime | Optional | `:messaging`, `:calls` | Find recipient phone number on demand for WhatsApp draft | WhatsApp share-sheet handoff still works without contact lookup |
| `READ_PHONE_STATE` | Runtime | Optional | `:calls` | Read OS call state (Idle/Ringing/Active) | Reports permission missing honestly |
| `READ_CALL_LOG` | Runtime | Optional | `:calls` | Read last completed OS-provided caller number when idle (never queried during live `RINGING`) | Reports call state only |
| `POST_NOTIFICATIONS` | Runtime (API 33+) | Optional | `:floatingassistant`, `:screenvision` | Shown in Permission Dashboard with request button; displays visible Stop indicator | Foreground service notifications may be hidden by OS |
| `SYSTEM_ALERT_WINDOW` | Special Access | Optional | `:floatingassistant` | Draws draggable floating assistant bubble (turning off always allowed even without access) | App works fully without overlay |
| `Device Admin (force-lock)` | Special Access | Optional | `:phonecontrol` | Executes `lockNow()` strictly after L3 user confirmation | Opens Device Admin setup screen instead of faking lock |
| `MediaProjection` | Per-session Consent | Optional (Coming Soon) | `:screenvision` | Reserved for post-V1.0 Screen Vision OCR; disabled in V1.0 | No capture performed |

**Never requested:** `MANAGE_EXTERNAL_STORAGE`, `BIND_ACCESSIBILITY_SERVICE`, `READ_SMS`, `CALL_PHONE` (silent dialing), `CAPTURE_AUDIO_OUTPUT`, root/su access, or WhatsApp private storage.
