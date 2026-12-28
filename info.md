# ANSH — Complete Project Encyclopedia (`info.md`)

> Single source of truth for **ANSH** (`com.ansh.ai`), verified directly against the live repository at `d:\jarvis-main` (`main` @ `006b0d7`, `origin/main` @ `e8d5263`, ahead 2 local commits). Every version, file count, database, asset, permission, and status below comes from source code and config files — not assumptions.

---

## 1. Project Identity & Metadata

| Field | Value |
|---|---|
| Product Name | **ANSH** |
| Android Package (`applicationId` / `namespace`) | `com.ansh.ai` |
| Internal Plugin Package | `com.jarvis.phone` (`tauri-plugin-phone`, kept for ProGuard/Tauri/JNI compatibility) |
| Author / Developer | **Anshu Dubey** (Barnahal, Mainpuri, Uttar Pradesh, India) |
| Repository | `https://github.com/mastgamerz37-ux/ansh-mob` |
| Public Website | `https://ansh-ai.page.gd/` (`site/`) |
| Base Manifest Version (`package.json` / `tauri.conf.json`) | `3.2.0` (`versionCode: 3020004`) |
| Latest Published Signed Release on GitHub | **`v3.2.5`** (arm64 APK, `54.11 MB`, commit `e3dcd12`, `android-update.json` live) |
| Current Local HEAD | `006b0d7` (`main...origin/main [ahead 2]` — commits `71d9b90` + `006b0d7` not pushed yet) |
| Distribution Target (Developer Decision) | Website APK distribution only (no Play Store flavor split needed) |
| Final Architecture Target (Developer Decision) | **100% pure Kotlin + Jetpack Compose + Rust core (`jarvis-core`), zero React/WebView** |

---

## 2. Repository Structure & Verified File Counts

```text
d:\jarvis-main\
├── .github/workflows/           # build-apk.yml, ci.yml, pages.yml, release.yml, sign/verify-companion-apk.yml
├── contracts/                   # Shared protocol contracts (bundle.json, golden.json, manifest.json, task-states.json, host.json)
├── docs/                        # Release notes & design docs
├── scripts/                     # build-android-update.mjs, check-contracts.mjs, foundation-gate.mjs, build-android.ps1, emulator.ps1, check-hands-free.py
├── site/                        # Public landing page (https://ansh-ai.page.gd/)
├── jarvis-studio-gui/
│   ├── core/                    # Rust functional core (86 .rs files)
│   ├── src/
│   │   ├── brain/               # TS/JS AI brain & orchestration (301 files)
│   │   ├── components/          # React components (83 files)
│   │   ├── hud/                 # HUD screens & widgets (35 files)
│   │   ├── hooks/               # React hooks (14 root + 25 brain/ hooks)
│   │   └── **/*.test.*          # Vitest suite (175 test files)
│   └── src-tauri/
│       ├── src/                 # Tauri Rust host + core_jni.rs (Android JNI bridge)
│       ├── tauri-plugin-phone/  # Native Android plugin (80 Kotlin files, com.jarvis.phone)
│       ├── vendor/tauri-plugin-http/  # Patched pooled reqwest HTTP client
│       └── gen/android/app/     # Android app module (35 Kotlin files, com.ansh.ai)
└── *.md                         # README, CHANGELOG, ANSH_PRD_ARCHITECTURE, ANSH_4_0_*, NATIVE_MIGRATION_PLAN, FEATURE_PARITY_CHECKLIST, ARCHITECTURE, ANSH_4_0_DEVICE_GAP_REPORT, info.md
```

Root also contains `ANSH-debug.apk` and preview images `screenshot-chat.png`, `screenshot-home.png`, `screenshot-settings.png`.

---

## 3. Complete Verified Tech Stack & Pinned Versions

### A. Legacy / Coexisting WebView Frontend (`jarvis-studio-gui/package.json`)
| Tech | Version | Purpose |
|---|---|---|
| React / React DOM | `^18.3.1` | Classic HUD UI (default live release `v3.2.5`) |
| Vite | `^6.0.0` | Bundler & dev server (builds Rust core to WASM during build) |
| TypeScript | `^5.6.0` | Static typing across `src/brain/` |
| Tauri API / CLI | `~2.10.1` / `^2.0.0` | Native bridge & Android build pipeline |
| `@tauri-apps/plugin-http` | `^2.5.9` | Pooled Rust HTTP client (bypasses WebView CORS) |
| `@tauri-apps/plugin-biometric` | `^2.3.2` | BiometricPrompt bridge for WebView |
| `jsqr` | `^1.4.0` | QR code scanning for PC pairing |
| `katex` | `^0.16.47` | Math rendering in chat |
| `recharts` | `^2.13.0` | Charts inside responses |
| `@fontsource/{inter,orbitron,share-tech-mono}` | `5.2.8` / `5.2.8` / `5.2.7` | Bundled webfonts |
| Vitest / ESLint / Prettier | `^4.1.9` / `^10.6.0` / `^3.9.4` | Testing & code quality |
| `ajv` | `^6.15.0` | Contract/schema validation |

### B. Rust Core & Tauri Host (`Cargo.toml`)
| Tech | Version | Purpose |
|---|---|---|
| Rust Edition | `2021` | `jarvis-core` (86 `.rs` files) + `jarvis-studio-gui` |
| `serde` / `serde_json` (`preserve_order`) | `1` | JSON bridge serialization preserving key order |
| `regex` (minimal Unicode tables) | `1` | Fast JS-translated regex engine |
| `unicode-segmentation` | `1` | Text segmentation |
| `tauri` (`tray-icon`) | `2` | App runtime |
| `tauri-plugin-http` (vendored patch) | `2` | Pooled `reqwest` client |
| `tauri-plugin-biometric` | `2` | Mobile biometric auth |
| `tauri-plugin-global-shortcut` | `2` | Desktop-only shortcut |
| `jni` | `0.21` | Android JNI door (`core_jni.rs` → `com.jarvis.phone.RustCore`) |
| `getrandom` | `0.2` | CSPRNG pairing tokens |
| `windows-sys` | `0.59` | Windows Job Object lifetime binding |
| Core Safety Lints | `deny` | `unsafe_code`, `unwrap_used`, `expect_used`, `panic` all **denied** |
| Release Profile | `opt-level = "s"`, `lto = true`, `codegen-units = 1`, `panic = "abort"`, `strip = true` | Small binary footprint |

### C. Android App Module (`gen/android/app/build.gradle.kts` — `:app`, `com.ansh.ai`)
| Tech | Version | Purpose |
|---|---|---|
| AGP / Kotlin Gradle Plugin | `8.11.0` / `1.9.25` | Android build system |
| `compileSdk` / `targetSdk` / `minSdk` | `36` / `36` / `24` | Android 7.0 – 16 support |
| Compose Compiler Extension | `1.5.15` | Exact match for Kotlin `1.9.25` |
| Jetpack Compose BOM | `2024.09.03` | `ui`, `ui-graphics`, `ui-tooling-preview`, `material3` (`1.3.0`), `material-icons-extended` |
| `androidx.activity:activity-compose` / `activity-ktx` | `1.10.1` | Edge-to-edge & Compose hosting |
| `androidx.navigation:navigation-compose` | `2.8.3` | 11-screen native Compose navigation graph |
| `androidx.lifecycle:lifecycle-{viewmodel,runtime}-compose` | `2.8.7` | Lifecycle-aware `StateFlow` collection |
| `kotlinx-coroutines-android` | `1.8.1` | Structured concurrency |
| `androidx.biometric:biometric` | `1.1.0` | Hardware-backed `BiometricPrompt` + PIN fallback |
| `androidx.camera:camera-{camera2,lifecycle,view}` | `1.4.2` | Native CameraX visual assistant |
| `com.google.android.gms:play-services-mlkit-text-recognition` | `19.0.1` | Unbundled Play Services OCR (zero `.so` bloat, 16 KB page safe) |
| `androidx.webkit:webkit` | `1.14.0` | Classic Tauri WebView host (to be removed in Phase 4) |
| `androidx.appcompat` / `material` | `1.7.1` / `1.12.0` | Base themes & compatibility |
| Release Minification | `isMinifyEnabled = true` | R8 shrinking + explicit ProGuard keeps |
| JVM Target / Gradle Heap | `1.8` / `-Xmx2048m` | `android.useAndroidX=true`, `nonTransitiveRClass=true` |

### D. Native Plugin Library (`tauri-plugin-phone/android/build.gradle.kts` — `com.jarvis.phone`)
| Tech | Version | Purpose |
|---|---|---|
| CameraX (`camera2`, `lifecycle`, `view`) | `1.4.2` | Hand gesture camera sessions |
| `com.google.mediapipe:tasks-vision` | `1.0.0` | Hand pose/gesture recognition (`gesture_recognizer.task`) |
| `androidx.room:room-{runtime,ktx,compiler}` | `2.6.1` | Local SQLite DBs (`AutonomyTaskDatabase`, `JarvisLogDatabase`) |
| `androidx.work:work-runtime-ktx` | `2.9.0` | Background update checks & recovery worker |
| `xyz.rementia:openwakeword` | `0.1.5` | On-device wake-word detection |
| `com.microsoft.onnxruntime:onnxruntime-android` | `1.22.0` | Forced 16 KB page-aligned ONNX Runtime (Android 15+) |
| `androidx.documentfile:documentfile` | `1.0.1` | SAF user-granted folder access |
| `dev.mobile:dadb` | `2.0.0` | Network ADB client for Android TV control |
| `androidx.lifecycle:lifecycle-service` | `2.8.7` | Lifecycle-aware foreground camera service |
| `org.json:json` (unit test) | `20240303` | JVM unit tests against real host-built `jarvis-core` |

### E. CI/CD & Build Infrastructure
- **GitHub Actions `ci.yml`:**
  - `test`: Node 24, Rust `wasm32-unknown-unknown`, `typecheck`, `lint`, `test:contracts`, `test:release-gate`, `vitest run`, `vite build`
  - `core`: `cargo fmt --check`, `cargo clippy` (native + WASM `-D warnings`), `cargo test`
  - `android-foundation`: Temurin JDK 17, Rust `x86_64-linux-android` + `wasm32`, `tauri android build --debug --apk --target x86_64`, `:tauri-plugin-phone:testDebugUnitTest`, Android API 34 emulator `connectedDebugAndroidTest`
- **GitHub Actions `release.yml`:** Triggers on push to `main` (ignoring `site/**`, `README.md`) or `v*` tag → auto-bumps version (`3.2.<run_number>`) → signs arm64 release APK using 3 GitHub Secrets → verifies cert pin & builds `android-update.json` via `scripts/build-android-update.mjs` → publishes GitHub Release.
- **GitHub Actions `pages.yml`:** Deploys static site.
- **Local Dev Machine Limits:** Windows PowerShell 5.1, Node + Git + Rust GNU (`stable-x86_64-pc-windows-gnu` + `wasm32-unknown-unknown`). **NO JDK, Android SDK, NDK, Gradle, ADB, emulator, or physical device locally.**

---

## 4. High-Level Architecture Diagrams

### A. Dual-Host Coexistence Architecture (Current State)
```mermaid
flowchart TD
    subgraph APP["com.ansh.ai (:app)"]
        MAIN["MainActivity (Classic Tauri WebView — Default Launcher v3.2.5)"]
        NAT["NativeMainActivity (FragmentActivity + Compose M3 — Shortcut & Notifs)"]
        NAV["AnshNavHost (11 Native Screens)"]
        VM["AnshViewModel (StateFlow / SharedFlow)"]
        VOICE["VoiceEngine (8-state + Whisper + VAD + Chunked Google TTS)"]
        VIS["VisionAnalyzer (ML Kit OCR + Gemini Vision)"]
        SCR["ScreenShareService (MediaProjection FGS API 34+)"]
        DEV["DeviceInfoProvider + BiometricHelper + AnshToolRegistry"]
        NOTIF["AnshNotificationManager + Templates + RemoteInput"]
    end

    subgraph BRAIN["WebView Frontend (Removed in Phase 4)"]
        REACT["React 18 HUD & Components (118 files)"]
        TS["src/brain/ (301 TS/JS files: Gemini Live, Tools, MCP, PC, TV)"]
        WASM["jarvis-core.wasm"]
    end

    subgraph PLUGIN["com.jarvis.phone (:tauri-plugin-phone, 80 Kotlin files)"]
        FACADE["AnshNativeFacade (public API bridge)"]
        SEC["SecureSecretStore (Android Keystore AES-256-GCM)"]
        ROOM["Room DBs: AutonomyTaskDatabase + JarvisLogDatabase"]
        A11Y["JarvisAccessibilityService + NativeOperator"]
        DIR["DirectActions (verified torch, DND, media, brightness, SMS/Call)"]
        ISL["DynamicIslandOverlay + AppFront"]
        UPD["AppUpdates (WorkManager + PackageInstaller)"]
        WAKE["WakeWordService + WakeWordManager (openWakeWord ONNX)"]
        ECO["DeviceLink + TvAdb + CastClient + TelegramBot + WhatsAppInbox"]
        RUSTKT["RustCore (JNI)"]
    end

    subgraph RUST["jarvis-core (86 .rs files)"]
        JNI["core_jni.rs → libjarvis_studio_gui_lib.so"]
        CORE["Pure Decisions: routing, language, schedule, policy, memory, tools"]
    end

    MAIN --> REACT --> TS --> WASM
    TS --> RUSTKT
    NAT --> NAV --> VM
    VM --> VOICE
    VM --> VIS
    VM --> SCR
    VM --> DEV
    VM --> NOTIF
    VM --> FACADE
    FACADE --> SEC
    FACADE --> A11Y
    FACADE --> DIR
    FACADE --> ISL
    FACADE --> UPD
    FACADE --> WAKE
    VM --> RUSTKT --> JNI --> CORE
    PLUGIN --> ROOM
    PLUGIN --> ECO
```

### B. Native Voice Pipeline (`VoiceEngine.kt`)
```mermaid
flowchart LR
    MIC["Mic (AudioRecord 16 kHz / SpeechRecognizer)"] --> VAD["Energy VAD + Adaptive Noise Floor (800ms / 1300ms)"]
    VAD --> STT{"STT Provider"}
    STT -->|Auto / Groq| WHISPER["Groq Whisper Large v3 (WAV, no lang bias for Hinglish)"]
    STT -->|Fallback / Google| GSR["Google SpeechRecognizer (en-IN / hi-IN)"]
    WHISPER --> LLM["ChatRepository Failover (Gemini → Groq → OpenRouter → Mistral → NVIDIA)"]
    GSR --> LLM
    LLM --> NORM["Normalize & Sentence Split"]
    NORM --> TTS["Google Speech Services TTS (AudioFocus, hi-IN / en-IN)"]
    TTS -->|Barge-In| INT["INTERRUPTED → Stop TTS + Abandon Focus + Re-Listen"]
```

---

## 5. Exhaustive Module & Feature Inventory

### A. Native Kotlin + Jetpack Compose (`com.ansh.ai`, 35 Kotlin files — local commits `71d9b90` + `006b0d7`)
- **Host & Navigation:** `MainActivity.kt` (Tauri legacy), `NativeMainActivity.kt` (`FragmentActivity`, edge-to-edge, permission & `MediaProjection` launchers), `AnshDestinations.kt`, `AnshNavHost.kt` (11 routes + confirmation dialog).
- **Design System:** `Color.kt`, `Type.kt`, `Theme.kt` (Material 3 + Android 12+ Dynamic Color + dark/light/system), `EdgeToEdge.kt` (transparent status/gesture nav, cutout short-edges), `AnshComponents.kt` (`AnshVoiceOrb` state-driven Canvas, `AnshSurfaceCard`, `AnshTopBar`, `AnshBottomBar`, `AnshStatusChip`, `AnshActionTile`).
- **11 Screens (`features/`):**
  1. `HomeScreen.kt` — greeting, live status, orb, `Island & Screen`, `Camera Vision`, `Set Timer`, `Diagnostics`, header shortcuts (`Artifacts`, `Standby`, `Settings`), composer pill.
  2. `VoiceScreen.kt` — 8-state orb, language chips (`Hinglish`, `Hindi`, `English (India)`), STT/TTS/latency readout, live transcript, mute/stop/speak/test TTS controls.
  3. `ChatScreen.kt` — multi-provider failover REST chat, code block copy & save-to-artifact, `imePadding()`, auto-scroll, clear history.
  4. `MemoryScreen.kt` — category + content memories, search, add dialog, delete, persisted & injected into system prompt.
  5. `RoutinesScreen.kt` — reads real `RoutineAlarms` & `ReminderAlarms`, quick 15m Clock timer & alarms launcher.
  6. `SettingsScreen.kt` — language, STT provider (`Auto`, `Groq v3`, `Google`), auto-speak, TTS test, Theme + Material You toggle, Biometric lock toggle, Keystore API keys (`geminiKey`, `groqKey`, `openrouterKey`, `mistralKey`, `nvidiaKey`, `tavilyKey`), permissions, notification verification (`Verify reply`, `Verify progress`), GitHub signed update check/install, App info, Classic HUD switch.
  7. `StandbyScreen.kt` — live minute-ticking clock, real battery %, next routine & reminder cards, tap-to-talk orb.
  8. `ArtifactsScreen.kt` — saved snippets/notes, copy, Android `ACTION_SEND` share, delete.
  9. `AutomationScreen.kt` — Emergency STOP, `MediaProjection` Start/Analyze/Stop, Camera button, verified device actions (`Torch On/Off`, `Play/Pause`, `DND Confirm`, `Wi-Fi Panel`, `Lock Confirm`), Dynamic Island preview switch, Accessibility status + password-excluded screen summary, Overlay, Notification Listener, Wake Word stop.
  10. `CameraAssistantScreen.kt` — CameraX `1.4.2` preview, front/rear flip, flash toggle, explicit capture-only OCR + Gemini Vision analysis, lifecycle auto-unbind.
  11. `DeviceDiagnosticsScreen.kt` — full hardware/system sections, voice latency telemetry, tool support matrix (`Direct` / `Confirm` / `System Settings` / `OS Restricted`), recent tool history, Test TTS & Test Biometric.
- **Data, Platform & Notifications:**
  - `AnshModels.kt`, `AnshPreferences.kt`, `AnshRepositories.kt`, `AnshViewModel.kt`, `RustBridge.kt`
  - `VoiceEngine.kt`, `DeviceInfoProvider.kt`, `BiometricHelper.kt`, `VisionAnalyzer.kt`, `ScreenShareService.kt`, `AnshToolRegistry.kt`
  - `NotificationChannels.kt`, `NotificationTemplates.kt`, `NotificationActions.kt`, `AnshNotificationManager.kt`

### B. Native Android Plugin (`com.jarvis.phone`, 80 Kotlin files)
| Group | Kotlin Files |
|---|---|
| Core / Bridge / Facade | `PhonePlugin.kt`, `RustCore.kt`, `AnshNativeFacade.kt`, `SecureSecretStore.kt`, `EcosystemHealth.kt`, `EventLog.kt`, `EventLogPolicy.kt` |
| Accessibility & Operator | `JarvisAccessibilityService.kt`, `NativeOperator.kt`, `OperatorCore.kt`, `OperatorTrace.kt`, `OperatorTraceStore.kt`, `NavigationWaitGate.kt`, `AutonomySupervisorService.kt`, `AutonomyTaskStore.kt`, `AutonomyRecoveryWorker.kt`, `AutonomyBootReceiver.kt`, `ActiveTaskRegistry.kt`, `RoutePacer.kt` |
| Direct Actions & Matchers | `DirectActions.kt`, `DirectMatch.kt`, `TimerControl.kt`, `FileText.kt`, `MediaPick.kt`, `PaperSize.kt`, `ArtifactViewer.kt`, `ShareInbox.kt`, `AssistInbox.kt`, `TalkTile.kt` |
| Dynamic Island / Overlays | `DynamicIslandOverlay.kt`, `AppFront.kt`, `CompanionOverlay.kt`, `CompanionMood.kt` |
| Wake Word & Audio | `WakeWordService.kt`, `WakeWordManager.kt`, `WakePreRoll.kt`, `WakeSensitivity.kt`, `AudioRoute.kt`, `SpeechChunks.kt` |
| Scheduling, Routines & Background | `RoutineAlarms.kt`, `RoutineBrief.kt`, `ReminderAlarms.kt`, `AlarmClash.kt`, `AlarmClashCore.kt`, `ArrivalWatcher.kt`, `Missions.kt`, `MissionCore.kt`, `BackgroundCore.kt`, `BackgroundTurn.kt`, `PlanCore.kt`, `PlanRunner.kt`, `WorkflowCore.kt`, `WorkflowRunner.kt`, `Decisions.kt`, `OvernightDigest.kt`, `StandingIntents.kt`, `Outbox.kt` |
| Gestures & Learning | `GestureCameraService.kt`, `GestureRecognition.kt`, `DemoRecorder.kt`, `DemoMatching.kt`, `SelfTestNight.kt`, `SelfTestNightCore.kt` |
| Messaging & Notifications | `JarvisNotificationListener.kt`, `NotificationButtons.kt`, `WhatsAppDirectory.kt`, `WhatsAppInbox.kt`, `TelegramBot.kt`, `TelegramQueue.kt` |
| PC Link, TV & Casting | `DeviceIdentityManager.kt`, `DeviceLink.kt`, `WakeOnLan.kt`, `TvAdb.kt`, `TvFrame.kt`, `CastClient.kt`, `CastDiscovery.kt`, `CastProtocol.kt` |
| Routing & Updates | `ModelPlan.kt`, `AppUpdates.kt`, `UpdateManifest.kt` |

### C. TypeScript AI Brain (`jarvis-studio-gui/src/brain/`, 301 files — runs in Classic WebView until Phase 4)
| Subfolder | File Count | Responsibility |
|---|---|---|
| `tools/` | 45 | Tool definitions, dispatch, validation, phone/PC/TV/web actions |
| `remote/` | 35 | PC link (ECDSA handshake + WS), Android TV ADB, Cast, MCP client |
| `memory/` | 29 | Semantic memory, procedural skills, contacts, approvals, digests |
| `platform/` | 25 | `stt.ts`, `webspeech.ts`, `wakeword.ts`, `bargeIn.ts`, `update.ts`, audio capture |
| `requests/` | 13 | System prompt builder, request shaping |
| `providers/` | 12 | Gemini, Groq, OpenRouter, Mistral, NVIDIA, Vertex AI adapters |
| `schedule/` | 12 | Routines, alarms, agenda, missions |
| `realtime/` | 10 | Gemini Live API (`BidiGenerateContent`) full-duplex WebSocket engine |
| `turn/` | 9 | Turn lifecycle, timing, cancellation |
| `operator/` | 6 | Multi-step UI operator loop |
| `diagnostics/` | 4 | Telemetry, performance metrics, error classifier |
| `replay/` | 4 | Offline evaluation & replay tests |
| `mobile/` | 3 | Mobile bridge helpers |
| `voice/` | 1 | `VoiceSessionMachine.ts` |
| Root `brain/*.ts` | 93 | `ask.ts`, `loop.ts`, `directCommands.ts`, `modelRanker.ts`, `quota.ts`, `agents.ts`, `artifacts.ts`, `whatsapp.ts`, `workflow.ts`, etc. |

### D. Classic React HUD, Components & Hooks (`src/hud/`, `src/components/`, `src/hooks/`)
- **HUD (`35` files):** `PhoneHome`, `VoiceOverlay`, `StandbyView`, `DynamicIsland`, `HudApp`, `HudPanels`, `Orb`, `Reactor`, `Depth`, `HeaderTools`, `MissionsWidget`, `LaterRemindersWidget`, `WaitingWidget`, `LearnFromTasks`, `TeachByShowing`.
- **Components (`83` files):** `Settings`, `VoicePicker`, `VoiceDiagnosticsCard`, `UpdateDialog`, `UpdateSettings`, `AssistSheet`, `Artifacts`, `BrowserPanel`, `CastDevicesGroup`, `ControlOverlay`, `DeviceLinkSettings`, `EcosystemHealth`, `EventLogSettings`, `GestureControls`, `LocalFeatures`, `McpSettings`, `MobileOnboarding`, `MobileQuickControls`, `MobileRemotePC`, `PcToolsSettings`, `QrScanner`, `QuickStart`, `RemoteDesktop`, `ResponseRenderer`, `Markdown`, `CodeBlock`, `MathTex`, `ChartBlock`, `SelfTest`, `SetupProgress`, `TaskPasskeyPrompt`, `TopBarEditor`, `Customize`, `AboutYou`.
- **Hooks (`39` files):** `useVoice`, `useStoredConfig`, `useChatTurns`, `useConversations`, `useAppUpdate`, `useAutoTurns`, `useBackgroundTurns`, `useHandsFree`, `useMemorySync`, `useModels`, `usePcLink`, `useRemoteScreen`, `useTvLink`, `useCastLink`, `useTelegram`, `useWhatsApp`, `useTaskCenter`, `useTaskStops`, `useGestureControls`, `useAndroidBack`, `useWebSocket`, etc.

### E. Rust Functional Core (`jarvis-studio-gui/core/src/`, 86 `.rs` files)
Modules: `background`, `bridge`, `content` (`artifacts`, `attachments`, `tv`), `hud`, `info` (`fmt`, `geo`, `host`, `html`, `image`, `news`, `places`, `search`, `soft`, `weather`), `js`, `language` (`agents`, `conversation`, `direct_commands`, `one_step`, `reply_checks`, `task_guidance`), `memory` (`approvals`, `atlas`, `contacts`, `demonstration`, `digest`, `keyword`, `procedural`, `profile`, `skills`), `pet`, `policy` (`intent`), `providers` (`catalog`, `gemini`, `openai`), `remote` (`cast`, `devices`, `mcp`, `pc_tools`), `routing` (`catalog`, `errors`, `failure`, `ladder`, `quota`, `rank`, `remap`, `tier`, `wire`), `schedule` (`agenda`, `alarm_clash`, `intents`, `mission`, `plan`, `routines`), `setup` (`self_test`), `tools` (`activity`, `announce`, `operations`, `orchestration`, `perf`, `repeat`, `results`, `validation`), `voice`, `wasm`.

---

## 6. Databases, Storage & Bundled ML Assets

### Local Databases & Storage
| Store | Location / Tech | Contents |
|---|---|---|
| `AutonomyTaskDatabase` | Room (`AutonomyTaskStore.kt`) | Persistent autonomous task records & checkpoints |
| `JarvisLogDatabase` v3 | Room (`EventLog.kt` + `EventLogPolicy.kt` + `Decisions.kt`) | `LifeEventEntity`, `DecisionEntity`, `ForgetEntity` |
| `SecureSecretStore` | Android Keystore (`AES/GCM/NoPadding`, 256-bit, AAD-bound) | `geminiKey`, `groqKey`, `vertexSaJson`, `openrouterKey`, `mistralKey`, `nvidiaKey`, `tavilyKey`, `keenableKey`, `telegramToken`, `mcpToken_<16 hex>` |
| `ansh_native_ui_prefs_v1` | `SharedPreferences` (`AnshPreferences.kt`) | Theme, Dynamic Color, user name, speech language, STT provider, auto-speak, notifications, biometric lock, chat (max 120), memory (max 200), artifacts (max 100) |
| `jarvis_routine_alarms` / `jarvis_reminder_alarms` / `jarvis_wake` / `app_updates_v1` | `SharedPreferences` | Alarms, reminders, wake sensitivity, update state & ETag |

### Bundled ML Assets (`tauri-plugin-phone/android/src/main/assets/`)
| File | Size | Purpose |
|---|---|---|
| `gesture_recognizer.task` | `8,373,440` B | MediaPipe hand gesture recognizer |
| `embedding_model.onnx` | `1,326,578` B | openWakeWord audio embedding |
| `hey_jarvis.onnx` | `1,271,370` B | **Wake phrase model (targets `"Hey Jarvis"` phonemes — mismatch with `"Hey Ansh"`)** |
| `melspectrogram.onnx` | `1,087,958` B | openWakeWord mel-spectrogram extractor |

---

## 7. AI Providers, Models & External Endpoints (CSP & Source Verified)

| Provider | Role | Verified Endpoints |
|---|---|---|
| **Google Gemini** | Primary Chat, Vision, Gemini Live (`BidiGenerateContent`), optional Neural TTS | `https://generativelanguage.googleapis.com` (`gemini-2.0-flash`, auth via `x-goog-api-key` header in native) |
| **Groq** | Fast LLM failover + Whisper Large v3 STT (`whisper-large-v3`) | `https://api.groq.com` (`llama-3.3-70b-versatile`, `/openai/v1/audio/transcriptions`) |
| **OpenRouter** | Multi-model fallback | `openrouter.ai` (`google/gemini-2.0-flash-001` in native) |
| **Mistral** | Reasoning fallback | `api.mistral.ai` (`mistral-small-latest` in native) |
| **NVIDIA NIM** | Additional Llama fallback | `integrate.api.nvidia.com` (`meta/llama-3.1-70b-instruct` in native) |
| **Vertex AI / Chirp** | Enterprise Gemini / Chirp STT (Classic WebView) | `https://oauth2.googleapis.com`, `*.aiplatform.googleapis.com`, `*.speech.googleapis.com` |
| **Info / Search / Maps** | Weather, air quality, IP geo, geocoding, routing, news | `api.open-meteo.com`, `air-quality-api.open-meteo.com`, `ipwho.is`, `ipapi.co`, `nominatim.openstreetmap.org`, `router.project-osrm.org`, `overpass-api.de`, `maps.mail.ru`, `news.google.com` |
| **QR / Media / Bots** | Pairing QR, Telegram Bot, MCP servers | `api.qrserver.com`, Telegram API, user-configured MCP endpoints |

---

## 8. Native Android Notification System (`com.ansh.ai.notifications`)

| Channel ID | Importance | Purpose |
|---|---|---|
| `ansh_assistant` | `DEFAULT` | Summaries, reminders, quick actions |
| `ansh_replies` | `HIGH` | Direct AI replies with `RemoteInput` inline typing (`FLAG_MUTABLE` on API 31+) |
| `ansh_progress` | `LOW` | Determinate/indeterminate progress with `Cancel` action |
| `ansh_alerts` | `DEFAULT` | Rich alerts & `BigPictureStyle` (real bitmap only; fallback `BigTextStyle`) |
| `ansh_calls` | `HIGH` | `CallStyle` hook for legitimate incoming/ongoing calls only (no fake calls) |
| `ansh_screen_share` | `LOW` | Persistent `MediaProjection` notification with **Stop Sharing** action |

Icon: monochrome dot-matrix `A` vector [ic_stat_ansh.xml](file:///d:/jarvis-main/jarvis-studio-gui/src-tauri/gen/android/app/src/main/res/drawable/ic_stat_ansh.xml), accent `#F5A623`. Legacy plugin channels also exist (`jarvis_wakeword`, `jarvis_app_updates`, `Decisions`, `REMINDER_CHANNEL_ID`, `AutonomySupervisorService`).

---

## 9. Complete Merged Android Permissions Matrix

- **App Manifest (`:app`):** `INTERNET`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `CAMERA`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `USE_BIOMETRIC`, `BLUETOOTH` (`<=30`), `BLUETOOTH_CONNECT` (`31+`).
- **Plugin Manifest (`:tauri-plugin-phone`):** `SET_ALARM`, `CAMERA`, `FOREGROUND_SERVICE_CAMERA`, `SYSTEM_ALERT_WINDOW`, `MODIFY_AUDIO_SETTINGS`, `SCHEDULE_EXACT_ALARM` (`<=32`), `USE_EXACT_ALARM`, `READ_CALENDAR`, `WRITE_CALENDAR`, `POST_NOTIFICATIONS`, `REQUEST_INSTALL_PACKAGES`, `RECEIVE_BOOT_COMPLETED`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `VIBRATE`, `READ_CONTACTS`, `SEND_SMS`, `CALL_PHONE`, `ACCESS_NOTIFICATION_POLICY`, `WRITE_SETTINGS`.
- **Android `<queries>` (API 30+):** `MAIN`/`LAUNCHER`, Clock intents, Calendar `INSERT`/`VIEW`, `MEDIA_PLAY_FROM_SEARCH`, `SENDTO smsto:`, `DIAL tel:`, **`com.google.android.tts`**, `TTS_SERVICE`.
- **Special Services/Receivers:** `JarvisAccessibilityService`, `JarvisNotificationListener`, `WakeWordService` (`microphone`), `GestureCameraService` (`camera`), `ScreenShareService` (`mediaProjection`), `AutonomySupervisorService` (`specialUse`), `TalkTile` (Quick Settings), `RoutineAlarmReceiver`, `ReminderAlarmReceiver`, `AlarmClashReceiver`, `MissionAlarmReceiver`, `ArrivalReceiver`, `AutonomyBootReceiver`, `AppUpdateDownloadReceiver`, `NotificationActions` (`exported="false"`).
- **Hard Android OS Limits (Unavailable to third-party apps):** raw fingerprint images/templates, silent Wi-Fi/mobile data/airplane toggles, `FLAG_SECURE` banking/DRM screenshots, silent background camera/mic capture without foreground notification & consent, arbitrary shell execution.

---

## 10. Security, Privacy & Release Signing

- `android:allowBackup="false"` preserved.
- API keys encrypted in **Android Keystore AES-256-GCM** (`SecureSecretStore`); never stored in plain `SharedPreferences` or logged; Gemini keys passed via `x-goog-api-key` HTTP header.
- Release signing keystore stored outside repo (`C:\Users\kumar\.ansh-signing\ansh-release.keystore`, alias `ansh`, RSA-2048 PKCS12) + 3 GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`).
- `proguard-rules.pro` keeps `ai.onnxruntime.**`, `com.rementia.openwakeword.**`, and `com.jarvis.phone.**`.
- `usesCleartextTraffic="true"` in release allows plain `ws://` inside Tailscale WireGuard tunnels for PC pairing (ECDSA device handshake provides auth).
- **Security reminder:** revoke the GitHub PAT previously pasted in chat when convenient, and keep an offline backup of `C:\Users\kumar\.ansh-signing\`.

---

## 11. Website (`site/`) & Scripts (`scripts/`)

- **Website (`https://ansh-ai.page.gd/`):** `index.html`, `style.css`, `set.js`, `stage.js`, `screens.js`, `talk.js`, `favicon.svg`, `og.jpg`, `robots.txt`, `sitemap.xml` (matte-black + white + amber, WebGL 3D scene, mobile responsive, instant latest `.apk` resolver, Barnahal/Mainpuri SEO/JSON-LD, no visible GitHub/PC/Vercel links).
- **Scripts:** `build-android-update.mjs` (+ test), `check-contracts.mjs`, `foundation-gate.mjs` (+ test), `build-android.ps1`, `emulator.ps1`, `check-hands-free.py`.

---

## 12. Verified Feature Status Matrix

| Feature | Status | Evidence |
|---|---|---|
| Classic React WebView App (`v3.2.5`) | `WORKING` | CI 3/3 green + signed release live (`54.11 MB`) |
| Signed GitHub Auto-Updater (`AppUpdates`) | `WORKING` | Verified live (`v3.2.2` → `v3.2.5`) |
| Cross-App Dynamic Island (`DynamicIslandOverlay`) | `WORKING` | Verified in `v3.2.3+`; `AppFront.kt` updated for `NativeMainActivity` |
| Google TTS `<queries>` + `en-IN`/`hi-IN` | `WORKING` | Added in `aa79546`; new chunked TTS awaits CI/device test |
| Gemini Live WS Engine (`src/brain/realtime/`) | `WORKING` (WebView) / `NOT IMPLEMENTED` (Native Kotlin) | Built & unit-tested in `e3dcd12`; Kotlin port pending |
| Native Compose UI (11 screens, 35 `.kt` files) | `NEEDS VERIFICATION` | Local commits `71d9b90` + `006b0d7`; XML & static scan OK, NOT yet compiled by Gradle/CI |
| Native `VoiceEngine` (8-state, Groq Whisper VAD, chunked TTS) | `NEEDS VERIFICATION` | Written in `006b0d7`; awaits CI compile + device speech tests |
| Native `ScreenShareService` (`MediaProjection` API 34+) | `NEEDS VERIFICATION` | Written in `006b0d7`; awaits CI compile + device consent test |
| Native `CameraAssistantScreen` (CameraX + ML Kit OCR + Vision) | `NEEDS VERIFICATION` | Written in `006b0d7`; awaits CI compile + device test |
| Native `BiometricHelper` + `DeviceInfoProvider` + `AnshToolRegistry` | `NEEDS VERIFICATION` | Written in `006b0d7`; awaits CI compile + device test |
| Wake Word (`"Hey Ansh"`) | `PARTIALLY WORKING` | Confirmed mismatch: `hey_jarvis.onnx` detects `"Hey Jarvis"` phonemes |
| Native MCP / PC Link / TV ADB / Cast / Hand Gesture UI | `NOT IMPLEMENTED` (Compose) / `WORKING` (Classic plugin/WebView) | Plugin Kotlin backends exist; Compose screens pending |
| Full React/WebView Removal | `NOT IMPLEMENTED` | Blocked until remaining TS brain modules are ported to Kotlin |

---

## 13. Developer Interview Decisions Recorded (Categories A–E Complete)

| Category | Recorded Decision |
|---|---|
| **A1 — Target Audience** | Public consumer Android app (clarified in D3: **website APK distribution only**) |
| **A2 — Core Identity** | Full-duplex realtime conversational voice companion first |
| **A3 — Autonomy** | High autonomy — execute most phone/app actions automatically |
| **B1/B2/B3 — Features** | **Keep ALL** core, device, and power-user/ecosystem features (*"sare features kuch na bache full power"*) |
| **B4 — Final Stack** | **100% pure Kotlin + Jetpack Compose + Rust core, zero React/WebView** |
| **C1 — Voice Style** | Energetic, youthful friend-like Hinglish voice |
| **C2–C4** | *Skipped / Open TBD* (language rule, wake model choice, offline/bg mic behavior) |
| **D1 — Phone Control** | Full phone control (all documented Android APIs + Accessibility + DirectActions + NotificationListener) |
| **D2 — Screen Sharing** | Keep `MediaProjection` session active until user taps **Stop Sharing** |
| **D3 — Distribution** | **Website APK distribution only** (skip Play Store restrictions) |
| **E1 — Visual Direction** | **Material 3 Expressive with full wallpaper Dynamic Color by default** *(delta vs current `dynamicColor = false` default in `AnshPreferences.kt`)* |
| **E2 — Theme Behavior** | Dark mode default + optional Light / System / Dynamic Color toggle |
| **E3 — Navigation** | Clean 4–5 tab bottom nav (`Home`, `Chat`, `Voice`, `Memory`, `Routines`) + top-bar Settings/Control |
| **F–I (AI/Keys, Security, Performance, Future)** | *Not yet interviewed (TBD)* |

---

## 14. Known Gaps, Bugs & Technical Debt

1. **Unpushed Local Commits:** `71d9b90` & `006b0d7` (`35` Kotlin files) have NOT been compiled on Gradle/CI or tested on hardware yet.
2. **Wake-Word Model Mismatch:** `hey_jarvis.onnx` targets `"Hey Jarvis"`, while transcript verification targets `"Hey Ansh"`.
3. **Default `dynamicColor` Mismatch:** Developer picked **Dynamic Color ON by default (E1)**, whereas `AnshPreferences.kt` currently defaults to `false`.
4. **301-File TS Brain Not Yet Ported:** Gemini Live WS, multi-step `phone_task` operator loop, MCP client, PC Link / Remote Desktop, TV ADB / Cast, MediaPipe gesture UI, Teach-by-showing, Missions editor, and Self-Test UI still live in TypeScript/WebView.
5. **No Local Android Build Toolchain:** All Gradle/Compose/R8/emulator tests require GitHub Actions.
6. **Gradle Heap:** `gradle.properties` is `-Xmx2048m`; may need `-Xmx3072m` on CI if R8 with `material-icons-extended` + Compose + MediaPipe + ONNX spikes RAM.
7. **Uncommitted Noise:** `site/sitemap.xml` has a trailing-newline diff only (left unstaged).

---

## 15. Next Implementation Roadmap

1. **Verify Foundation on CI:** Push `71d9b90` + `006b0d7` to `origin/main` → fix any Kotlin/Compose/R8/emulator issues until `CI` + `Release` pass green.
2. **Apply Decision E1 Delta:** Flip `dynamicColor` default to `true` (Android 12+) with ANSH `#101114` / `#F5A623` fallback, and update voice persona prompt to energetic, youthful friend-like Hinglish (C1).
3. **Complete Remaining Native Kotlin Ports (Phase 3):**
   - Gemini Live API (`BidiGenerateContent`) full-duplex Kotlin WebSocket (`AudioRecord` PCM16 16 kHz → `AudioTrack` PCM16 24 kHz)
   - Multi-step Kotlin tool-calling operator loop (`JarvisAccessibilityService` + `NativeOperator` + `DirectActions`)
   - Native Compose screens for PC Link / Remote Desktop, Android TV ADB / Cast, MCP Servers, Hand Gestures, Missions Editor, Teach-by-Showing, Onboarding, Self-Test
   - Train & bundle real `hey_ansh.onnx` model (once decided in C3)
4. **Finish Developer Interview (Optional):** Categories F–I (BYOK vs backend proxy, model routing priority, privacy/confirmation thresholds, RAM/battery targets, future features).
5. **Delete React / Vite / WebView (Phase 4):** Switch `MAIN`/`LAUNCHER` from `MainActivity` to `NativeMainActivity`, remove `src/`, `package.json`, `androidx.webkit`, keep `com.ansh.ai`, `allowBackup="false"`, Rust `core_jni.rs`, and persistent signing keystore intact.
