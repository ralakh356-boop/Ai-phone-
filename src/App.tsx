import { useMemo, useState } from 'react';
import {
  AlertTriangle,
  Check,
  Copy,
  FileCode2,
  FolderGit2,
  Layers,
  Lock,
  Search,
  ShieldAlert,
  ShieldCheck,
  Smartphone,
  Terminal,
} from 'lucide-react';

// Load the actual exported native Android project files from /android/ at build time.
// This UI is strictly a read-only source & documentation inspector — NOT a substitute web app.
const rawProjectFiles = import.meta.glob<string>(
  '../android/**/*.{kt,kts,xml,toml,md,properties,pro}',
  {
    query: '?raw',
    import: 'default',
    eager: true,
  },
);

type TabId = 'files' | 'security' | 'permissions' | 'limitations' | 'build';

interface FileEntry {
  path: string;
  module: string;
  content: string;
  lines: number;
}

const MODULES = [
  { name: ':app', role: 'Hilt root, Compose dark-navy UI, MainViewModel, ActionDispatcher, STOP ALL' },
  { name: ':core', role: 'Dispatchers, AppLanguage (HI/Hinglish/EN), AppResult, VijayAiPhoneTheme' },
  { name: ':domain', role: 'Allowlisted ActionType, RiskLevel L0–L3, contracts, ExecuteAssistantRequestUseCase' },
  { name: ':data', role: 'Room database (audit_events, memory_entries), DataStore preferences, redaction filter' },
  { name: ':ai', role: 'Firebase AI Logic + Schema structured output, rate limiter, offline rule fallback' },
  { name: ':voice', role: 'Push-to-talk SpeechRecognizer (hi-IN/en-IN) and TextToSpeech' },
  { name: ':phonecontrol', role: 'AppLauncher, SettingsPanelOpener, Battery/DeviceInfo, lock-only DeviceAdmin' },
  { name: ':calls', role: 'Legitimate call state & honest unknown/restricted caller handling' },
  { name: ':messaging', role: 'On-demand Contacts lookup & explicit-confirmation WhatsApp intent handoff' },
  { name: ':screenvision', role: 'Visible MediaProjection foreground service skeleton (consent per session)' },
  { name: ':floatingassistant', role: 'Optional draggable overlay bubble with hide/stop control' },
  { name: ':memory', role: 'WorkManager MemoryRetentionWorker for opt-in privacy retention' },
  { name: ':security', role: 'StrictActionValidator, RiskClassifier, PermissionChecker, Keystore helper' },
  { name: ':settings', role: 'Retention options & honest Android platform limitation catalog' },
  { name: ':creatorassistant', role: 'Reserved V1.1+ module stub (Coming Later)' },
  { name: ':testing', role: 'Shared fakes & JUnit tests for Hindi/Hinglish, injection, and duplicate guard' },
];

const PERMISSION_ROWS = [
  ['INTERNET / ACCESS_NETWORK_STATE', 'Normal', 'Calls Firebase AI Logic proxy; offline rules work without it.'],
  ['RECORD_AUDIO', 'Runtime (Optional)', 'Push-to-talk voice input only. Never background listening.'],
  ['READ_CONTACTS', 'Runtime (Optional)', 'On-demand lookup for WhatsApp draft preview only.'],
  ['READ_PHONE_STATE', 'Runtime (Optional)', 'OS-provided call state only (Idle/Ringing/Active).'],
  ['READ_CALL_LOG', 'Runtime (Optional)', 'Last OS-provided caller number if not private/restricted.'],
  ['POST_NOTIFICATIONS', 'Runtime API 33+', 'Visible indicator for active overlay or Screen Vision session.'],
  ['SYSTEM_ALERT_WINDOW', 'Special Access', 'Optional draggable floating assistant bubble.'],
  ['Device Admin (force-lock)', 'Special Access', 'Strictly for L3 user-confirmed Screen Lock (lockNow).'],
  ['MediaProjection', 'Per-session Consent', 'User-authorized Screen Vision session only.'],
];

const LIMITATION_ROWS = [
  ['Direct Power Off / Reboot', 'Unsupported', 'Requires system/root privileges. Use physical power button.'],
  ['Force-Stop Other Apps', 'Unsupported', 'Restricted to system apps. Opens App Info page instead.'],
  ['Wi-Fi / Bluetooth Toggle', 'Panel Only', 'Android 10+ opens official system panel instead of direct radio toggle.'],
  ['Secret Call Recording', 'Not Supported', 'Blocked by Android OS & privacy policy. Never implemented.'],
  ['Silent WhatsApp Send', 'Not Supported', 'Requires preview + explicit L2 confirmation + user tap in WhatsApp.'],
  ['Always-On Wake Word', 'Off by Default', 'Push-to-talk only in V1.0 to protect privacy and MIUI battery life.'],
];

function inferModule(path: string): string {
  const parts = path.split('/');
  if (parts.length <= 2) return 'root';
  if (parts[1] === 'gradle') return 'gradle';
  if (parts[1] === 'docs') return 'docs';
  return `:${parts[1]}`;
}

export default function App() {
  const [activeTab, setActiveTab] = useState<TabId>('files');
  const [query, setQuery] = useState('');
  const [copied, setCopied] = useState(false);

  const files = useMemo<FileEntry[]>(() => {
    return Object.entries(rawProjectFiles)
      .map(([rawPath, content]) => {
        const cleanPath = rawPath.replace(/^\.\.\//, '');
        return {
          path: cleanPath,
          module: inferModule(cleanPath),
          content,
          lines: content.split('\n').length,
        };
      })
      .sort((a, b) => a.path.localeCompare(b.path));
  }, []);

  const filteredFiles = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return files;
    return files.filter(
      (f) => f.path.toLowerCase().includes(q) || f.module.toLowerCase().includes(q),
    );
  }, [files, query]);

  const [selectedPath, setSelectedPath] = useState<string>(
    () => files.find((f) => f.path.endsWith('MainActivity.kt'))?.path ?? files[0]?.path ?? '',
  );

  const activeFile = useMemo(
    () => files.find((f) => f.path === selectedPath) ?? filteredFiles[0] ?? null,
    [files, filteredFiles, selectedPath],
  );

  const copyContent = async (text: string) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  const tabs: { id: TabId; label: string; icon: typeof FileCode2 }[] = [
    { id: 'files', label: `Source (${files.length})`, icon: FileCode2 },
    { id: 'security', label: 'Gemini & Security', icon: ShieldCheck },
    { id: 'permissions', label: 'Permissions', icon: Lock },
    { id: 'limitations', label: 'Limitations & MIUI', icon: ShieldAlert },
    { id: 'build', label: 'Android Studio Build', icon: Terminal },
  ];

  return (
    <div className="min-h-screen bg-[#070c1a] text-slate-100">
      {/* Top Header */}
      <header className="border-b border-[#233258] bg-[#0e162b]">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4 px-5 py-4">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-blue-500 to-violet-600 shadow-lg shadow-blue-900/40">
              <Smartphone className="h-5 w-5 text-white" />
            </div>
            <div>
              <h1 className="text-lg font-bold tracking-tight text-white">VIJAY AI PHONE</h1>
              <p className="text-xs text-blue-300">
                Your Voice. Your Phone. Your Control. · Native Kotlin Android Source Export
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 rounded-lg border border-amber-500/40 bg-amber-500/10 px-3 py-1.5 text-xs text-amber-200">
            <AlertTriangle className="h-4 w-4 shrink-0 text-amber-400" />
            <span>
              Web-only container: no JDK/Gradle/Android SDK. Export <code className="font-mono text-amber-100">/android</code> to Android Studio to build the APK.
            </span>
          </div>
        </div>

        {/* Navigation Tabs */}
        <nav className="mx-auto flex max-w-7xl gap-1 overflow-x-auto px-5">
          {tabs.map(({ id, label, icon: Icon }) => {
            const isActive = activeTab === id;
            return (
              <button
                key={id}
                onClick={() => setActiveTab(id)}
                className={`flex items-center gap-2 whitespace-nowrap border-b-2 px-4 py-2.5 text-sm font-medium transition-colors ${
                  isActive
                    ? 'border-blue-500 text-white'
                    : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                <Icon className="h-4 w-4" />
                {label}
              </button>
            );
          })}
        </nav>
      </header>

      <main className="mx-auto max-w-7xl px-5 py-6">
        {activeTab === 'files' && (
          <div className="space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-[#233258] bg-[#0e162b] p-4">
              <div className="flex items-center gap-3">
                <FolderGit2 className="h-5 w-5 text-blue-400" />
                <div className="text-sm">
                  <span className="font-semibold text-white">16 Gradle Modules</span>{' '}
                  <span className="text-slate-400">
                    · Kotlin 2.2.21 · AGP 8.13.0 · Gradle 8.13 · Jetpack Compose · Hilt 2.58 · Room 2.8.0 · Firebase AI Logic + App Check
                  </span>
                </div>
              </div>
              <span className="text-xs text-slate-400">
                Read-only source inspector (not a web substitute for the native APK)
              </span>
            </div>

            <div className="grid gap-4 lg:grid-cols-[320px_1fr]">
              {/* File Tree */}
              <div className="flex max-h-[68vh] flex-col rounded-xl border border-[#233258] bg-[#0e162b]">
                <div className="border-b border-[#233258] p-3">
                  <div className="relative">
                    <Search className="pointer-events-none absolute left-2.5 top-2.5 h-4 w-4 text-slate-500" />
                    <input
                      type="text"
                      value={query}
                      onChange={(e) => setQuery(e.target.value)}
                      placeholder="Filter files or :module..."
                      className="w-full rounded-lg border border-[#233258] bg-[#070c1a] py-1.5 pl-8 pr-3 text-sm text-slate-100 placeholder-slate-500 focus:border-blue-500 focus:outline-none"
                    />
                  </div>
                </div>
                <div className="flex-1 overflow-y-auto p-2">
                  {filteredFiles.map((file) => {
                    const selected = activeFile?.path === file.path;
                    const fileName = file.path.split('/').pop() ?? file.path;
                    return (
                      <button
                        key={file.path}
                        onClick={() => setSelectedPath(file.path)}
                        className={`mb-1 flex w-full flex-col rounded-lg px-2.5 py-2 text-left transition-colors ${
                          selected
                            ? 'bg-blue-500/20 text-white'
                            : 'text-slate-300 hover:bg-[#15203c]'
                        }`}
                      >
                        <div className="flex items-center justify-between gap-2">
                          <span className="truncate font-mono text-xs font-medium">{fileName}</span>
                          <span className="shrink-0 text-[10px] text-slate-500">{file.lines}L</span>
                        </div>
                        <span className="truncate font-mono text-[10px] text-slate-500">
                          {file.path}
                        </span>
                      </button>
                    );
                  })}
                </div>
              </div>

              {/* Code Viewer */}
              <div className="flex max-h-[68vh] flex-col overflow-hidden rounded-xl border border-[#233258] bg-[#0e162b]">
                {activeFile ? (
                  <>
                    <div className="flex items-center justify-between gap-3 border-b border-[#233258] px-4 py-2.5">
                      <div className="min-w-0">
                        <div className="truncate font-mono text-xs font-semibold text-blue-300">
                          {activeFile.path}
                        </div>
                        <div className="text-[11px] text-slate-500">
                          Module {activeFile.module} · {activeFile.lines} lines
                        </div>
                      </div>
                      <button
                        onClick={() => copyContent(activeFile.content)}
                        className="flex shrink-0 items-center gap-1.5 rounded-lg border border-[#233258] bg-[#15203c] px-3 py-1.5 text-xs font-medium text-slate-200 hover:border-blue-500"
                      >
                        {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
                        {copied ? 'Copied' : 'Copy'}
                      </button>
                    </div>
                    <pre className="flex-1 overflow-auto bg-[#070c1a] p-4 font-mono text-xs leading-relaxed text-slate-200">
                      <code>{activeFile.content}</code>
                    </pre>
                  </>
                ) : (
                  <div className="p-8 text-sm text-slate-400">No files matched your filter.</div>
                )}
              </div>
            </div>

            {/* Module Matrix */}
            <section className="rounded-xl border border-[#233258] bg-[#0e162b] p-5">
              <div className="mb-3 flex items-center gap-2">
                <Layers className="h-4 w-4 text-violet-400" />
                <h2 className="text-sm font-semibold text-white">Module Architecture (Clean Architecture + MVVM)</h2>
              </div>
              <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-4">
                {MODULES.map((m) => (
                  <div key={m.name} className="rounded-lg border border-[#233258] bg-[#070c1a] p-3">
                    <div className="font-mono text-xs font-semibold text-blue-300">{m.name}</div>
                    <p className="mt-1 text-xs leading-snug text-slate-400">{m.role}</p>
                  </div>
                ))}
              </div>
            </section>
          </div>
        )}

        {activeTab === 'security' && (
          <div className="grid gap-5 lg:grid-cols-2">
            <div className="rounded-xl border border-[#233258] bg-[#0e162b] p-5 space-y-4">
              <h2 className="text-base font-semibold text-white">
                Gemini Security Evaluation: Firebase AI Logic + App Check
              </h2>
              <p className="text-sm text-slate-300">
                Selected as the simplest officially supported secure architecture for native Android.
                No unrestricted Gemini API key is ever bundled inside the APK, source control, or BuildConfig.
              </p>
              <div className="space-y-3 text-sm">
                <div className="rounded-lg border border-red-500/30 bg-red-500/10 p-3">
                  <div className="font-semibold text-red-300">Rejected: Raw Gemini API key in APK</div>
                  <div className="text-xs text-slate-300">Trivially extractable via jadx or strings; exposes quota & billing.</div>
                </div>
                <div className="rounded-lg border border-emerald-500/30 bg-emerald-500/10 p-3">
                  <div className="font-semibold text-emerald-300">Selected: Firebase AI Logic + App Check (Play Integrity)</div>
                  <div className="text-xs text-slate-300">
                    Requests attach an App Check token verified before reaching Gemini 2.5 Flash. Zero custom server to maintain.
                    Automatically falls back to local Hindi/Hinglish/English rules when offline or unconfigured.
                  </div>
                </div>
                <div className="rounded-lg border border-blue-500/30 bg-blue-500/10 p-3">
                  <div className="font-semibold text-blue-300">Alternative: Self-hosted HTTPS Backend Proxy</div>
                  <div className="text-xs text-slate-300">
                    Viable behind the existing <code className="font-mono">AiIntentProvider</code> interface if you prefer zero Firebase dependencies.
                  </div>
                </div>
              </div>
            </div>

            <div className="rounded-xl border border-[#233258] bg-[#0e162b] p-5 space-y-4">
              <h2 className="text-base font-semibold text-white">Mandatory Action Execution Pipeline</h2>
              <ol className="space-y-2 text-xs text-slate-300">
                {[
                  '1. Voice/Text input (push-to-talk hi-IN / en-IN or typed fallback)',
                  '2. ResilientAiIntentRouter -> Firebase AI Logic (schema-locked JSON) or Offline Rules',
                  '3. ActionPlanJsonParser -> rejects malformed JSON & unknown action names',
                  '4. StrictActionValidator -> allowlist params, length bounds, prompt-injection neutralization',
                  '5. DefaultRiskClassifier -> L0 info, L1 app launch, L2 external side-effect, L3 sensitive system',
                  '6. PermissionChecker -> pre-check before preview & re-check immediately before execution',
                  '7. Confirmation Dialog -> mandatory explicit Confirm/Cancel for all L2 & L3 actions',
                  '8. Duplicate Guard -> prevents double-tap / replayed requestId execution',
                  '9. AndroidActionDispatcher -> executes only supported Android APIs & reports real outcome',
                  '10. Room Audit Log -> persisted locally with allowBackup="false"',
                ].map((step) => (
                  <li key={step} className="rounded-md border border-[#233258] bg-[#070c1a] px-3 py-2 font-mono">
                    {step}
                  </li>
                ))}
              </ol>
            </div>
          </div>
        )}

        {activeTab === 'permissions' && (
          <div className="overflow-hidden rounded-xl border border-[#233258] bg-[#0e162b]">
            <div className="border-b border-[#233258] px-5 py-4">
              <h2 className="text-base font-semibold text-white">Least-Privilege Permission Matrix</h2>
              <p className="text-xs text-slate-400">
                Never requests MANAGE_EXTERNAL_STORAGE, BIND_ACCESSIBILITY_SERVICE, READ_SMS, silent CALL_PHONE, or root.
              </p>
            </div>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="bg-[#070c1a] text-xs uppercase text-slate-400">
                  <tr>
                    <th className="px-5 py-3">Permission / Access</th>
                    <th className="px-5 py-3">Type</th>
                    <th className="px-5 py-3">Feature-Specific Rationale</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-[#233258]">
                  {PERMISSION_ROWS.map(([perm, type, rationale]) => (
                    <tr key={perm} className="hover:bg-[#15203c]/60">
                      <td className="px-5 py-3 font-mono text-xs text-blue-300">{perm}</td>
                      <td className="px-5 py-3 text-xs text-slate-300">{type}</td>
                      <td className="px-5 py-3 text-xs text-slate-400">{rationale}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        )}

        {activeTab === 'limitations' && (
          <div className="space-y-5">
            <div className="overflow-hidden rounded-xl border border-[#233258] bg-[#0e162b]">
              <div className="border-b border-[#233258] px-5 py-4">
                <h2 className="text-base font-semibold text-white">Honest Android Limitations (No Fake Controls)</h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="bg-[#070c1a] text-xs uppercase text-slate-400">
                    <tr>
                      <th className="px-5 py-3">Action</th>
                      <th className="px-5 py-3">V1.0 Status</th>
                      <th className="px-5 py-3">Actual Behavior</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[#233258]">
                    {LIMITATION_ROWS.map(([action, status, note]) => (
                      <tr key={action} className="hover:bg-[#15203c]/60">
                        <td className="px-5 py-3 text-xs font-medium text-white">{action}</td>
                        <td className="px-5 py-3 text-xs text-amber-300">{status}</td>
                        <td className="px-5 py-3 text-xs text-slate-400">{note}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>

            <div className="rounded-xl border border-[#233258] bg-[#0e162b] p-5 space-y-2 text-sm text-slate-300">
              <h3 className="font-semibold text-white">Redmi Note 10S (MIUI / HyperOS) Setup Notes</h3>
              <p className="text-xs text-slate-400">
                1. Set App Battery Saver to <strong className="text-slate-200">No restrictions</strong> only if you enable the optional floating assistant bubble.
              </p>
              <p className="text-xs text-slate-400">
                2. Install <strong className="text-slate-200">Hindi (India)</strong> and <strong className="text-slate-200">English (India)</strong> offline speech packs for smoother push-to-talk without network.
              </p>
              <p className="text-xs text-slate-400">
                3. If you enable Screen Lock Device Admin, disable it under Settings → Security → Device Admin apps before uninstalling.
              </p>
            </div>
          </div>
        )}

        {activeTab === 'build' && (
          <div className="grid gap-5 lg:grid-cols-2">
            <div className="rounded-xl border border-[#233258] bg-[#0e162b] p-5 space-y-3">
              <h2 className="text-base font-semibold text-white">Exact Android Studio Build Steps</h2>
              <ol className="space-y-2 text-xs text-slate-300">
                <li>1. Export/copy the <code className="font-mono text-blue-300">/android</code> directory to your machine.</li>
                <li>2. Open <code className="font-mono text-blue-300">/android</code> in Android Studio (JDK 17+ bundled).</li>
                <li>3. Run Gradle Sync (Gradle 8.13, AGP 8.13.0, Kotlin 2.2.21, compileSdk 36, targetSdk 35, minSdk 26).</li>
                <li>4. Build offline-capable debug APK immediately (no Firebase required to compile):</li>
              </ol>
              <pre className="rounded-lg bg-[#070c1a] p-3 font-mono text-xs text-emerald-300">
{`./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk`}
              </pre>
              <ol className="space-y-2 text-xs text-slate-300" start={5}>
                <li>5. Run unit & instrumentation tests locally:</li>
              </ol>
              <pre className="rounded-lg bg-[#070c1a] p-3 font-mono text-xs text-blue-300">
{`./gradlew :testing:testDebugUnitTest
./gradlew :app:connectedDebugAndroidTest`}
              </pre>
            </div>

            <div className="rounded-xl border border-[#233258] bg-[#0e162b] p-5 space-y-3">
              <h2 className="text-base font-semibold text-white">Enable Live Gemini (Firebase AI Logic)</h2>
              <ol className="space-y-2 text-xs text-slate-300">
                <li>1. Create a Firebase project and register Android package <code className="font-mono text-blue-300">com.vijay.aiphone.debug</code> with your SHA-256 fingerprint.</li>
                <li>2. Download <code className="font-mono text-blue-300">google-services.json</code> into <code className="font-mono text-blue-300">android/app/</code>. Gradle auto-enables the Google Services plugin.</li>
                <li>3. Enable <strong>AI Logic</strong> (Gemini Developer API backend) and <strong>App Check</strong> (Play Integrity for release; register Logcat debug token for local debug).</li>
                <li>4. Set daily/minute quotas and billing alerts before toggling App Check <strong>Enforce</strong>.</li>
              </ol>
              <div className="rounded-lg border border-amber-500/30 bg-amber-500/10 p-3 text-xs text-amber-200">
                Honest status: APK build, Gradle sync, JUnit tests, and device instrumentation tests have NOT been executed in this web-only container because JDK/Gradle/Android SDK are absent.
              </div>
            </div>
          </div>
        )}
      </main>
    </div>
  );
}
