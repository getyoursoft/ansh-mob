# ANSH 4.0 — Native Android UI Migration Plan

> Incremental, zero-regression migration of **ANSH Mobile** (`com.ansh.ai`) from the React/WebView frontend inside Tauri 2 to a fully native **Kotlin + Jetpack Compose + Material 3 Expressive** Android UI, preserving the existing Rust core (`jarvis-core`), Kotlin Android services (`tauri-plugin-phone`), Android Keystore security (`SecureSecretStore`), and signed GitHub Releases auto-update pipeline.

## 1. Repository Audit Summary (Baseline: `v3.2.5`, commit `e8d5263`)

| Layer | Location | Actual Count / Tech | Notes |
|---|---|---|---|
| Android App Module | `jarvis-studio-gui/src-tauri/gen/android/app/` | `AGP 8.11.0`, `Kotlin 1.9.25`, `compileSdk 36`, `minSdk 24`, `targetSdk 36` | `applicationId = "com.ansh.ai"`, `isMinifyEnabled = true` in release, persistent PKCS12 signing keystore |
| Native Android Plugin | `jarvis-studio-gui/src-tauri/tauri-plugin-phone/android/src/main/java/` | **85 Kotlin files** (`com.jarvis.phone`) | Accessibility (`JarvisAccessibilityService`), `NativeOperator`, `DynamicIslandOverlay`, `WakeWordService`, `AppUpdates`, `SecureSecretStore`, `RoutineAlarms`, `ReminderAlarms`, `DirectActions`, `DeviceLink`, `TvAdb`, `CastClient`, `Decisions`, `BackgroundTurn`, `GestureCameraService`, `TalkTile`, `AlarmClash`, `Missions` |
| Rust Core | `jarvis-studio-gui/core/src/` | Pure functional Rust decision engine | Exposed to Kotlin via JNI (`src-tauri/src/core_jni.rs` → `com.jarvis.phone.RustCore.call(json)`) and to WebView via WASM |
| WebView Frontend | `jarvis-studio-gui/src/hud/`, `src/components/` | React + Vite + CSS (70+ components) | `PhoneHome`, `VoiceOverlay`, `StandbyView`, `DynamicIsland`, `HudApp`, `Settings`, `MissionsWidget`, `LaterRemindersWidget`, `Artifacts`, `LocalFeatures`, `UpdateDialog`, etc. |
| AI Brain / Orchestration | `jarvis-studio-gui/src/brain/` | **301 TS/JS files** | Full agent loop, Gemini Live API (`BidiGenerateContent`), tool calling, MCP client, PC link, TV/Cast orchestration, quota routing, Groq Whisper REST, streaming chat, diagnostics |
| Build & Verification | `.github/workflows/{ci,release}.yml` | `ubuntu-latest`, Temurin JDK 17, Gradle 8.14.3, NDK 30 | Local Windows dev machine has Node + Rust GNU only (no JDK/Android SDK/ADB/device) |

### Key Findings Affecting Migration Safety

1. **The 301-file AI brain currently lives in TypeScript, not Rust.** Removing React/Tauri/WebView immediately before porting the remaining agent/tool/MCP/Gemini Live WS stack to Kotlin would break unattended phone automation, MCP servers, PC pairing, TV ADB, and self-update dialogs.
2. **Several plugin objects in `com.jarvis.phone` are `internal`:** `SecureSecretStore`, `AppUpdates`, `DynamicIslandOverlay`, and `DirectActions` cannot be accessed directly from `:app` (`com.ansh.ai`) without a small `public` facade (`AnshNativeFacade.kt`).
3. **Foreground detection was hardcoded to `MainActivity`:** `AppFront.kt` and `AppUpdates.kt` only recognized `com.ansh.ai.MainActivity`. Both are updated to also recognize `com.ansh.ai.NativeMainActivity` so the floating overlay never duplicates and in-app update installs work in native mode.
4. **Old navy splash/window background:** `res/values/themes.xml` and `res/values-night/themes.xml` still used `#04070D` instead of the ANSH native matte-black background `#101114`.
5. **Missing monochrome notification icon:** Existing `RoutineAlarms`, `ReminderAlarms`, and `AppUpdates` fell back to generic `android.R.drawable.*` icons. A dedicated monochrome dot-matrix `A` vector (`res/drawable/ic_stat_ansh.xml`) is introduced.
6. **Known wake-word model mismatch (unchanged):** Bundled `hey_jarvis.onnx` (1.27 MB) still targets `"Hey Jarvis"` phonemes while `wakeword.ts` verifies `"Hey Ansh"`.

---

## 2. Migration Strategy (Coexist → Parity → Delete WebView)

We follow an **incremental, always-buildable** migration instead of a destructive rewrite:

### Phase 1 — Audit & Migration Architecture *(Complete)*
- Inspect Gradle, manifests, Kotlin visibility, Rust JNI bridge, notification channels, and CI pipelines.
- Publish `NATIVE_MIGRATION_PLAN.md`, `FEATURE_PARITY_CHECKLIST.md`, and `ARCHITECTURE.md`.

### Phase 2 — Native Foundation & Coexistence *(Current Pass)*
- Add `AnshNativeFacade.kt` in `com.jarvis.phone` (exposing Keystore secret checks/writes, permissions, `AppUpdates`, `DynamicIslandOverlay`, `WakeWordService`, `RoutineAlarms`/`ReminderAlarms` JSON state without changing existing plugin APIs).
- Update `AppFront.kt` and `AppUpdates.kt` to track `NativeMainActivity` alongside `MainActivity`.
- Enable Jetpack Compose in `:app` (`Kotlin 1.9.25` + Compose Compiler `1.5.15`, Compose BOM `2024.09.03`, Material 3 `1.3.0`, Navigation Compose `2.8.3`, Lifecycle `2.8.7`).
- Add ANSH Material 3 Expressive theme (`#101114` / `#1A1C21` / `#292C33` / `#F5A623` / `#B9A7FF` / `#F5F5F5` / `#A7A9B0`) + Android 12+ Dynamic Color toggle + light/dark/system mode.
- Update `themes.xml` / `values-night/themes.xml` (`#101114`) and add monochrome `ic_stat_ansh.xml`.
- Build complete **native Android Notification System** (`NotificationChannels`, `NotificationTemplates` with Collapsed, Expanded `BigTextStyle`, `BigPictureStyle`, `CallStyle` for real call states only, Progress determinate/indeterminate, real Actions, `RemoteInput` inline reply, `NotificationActions` receiver, `AnshNotificationManager`).
- Build real Kotlin repositories (`RustBridge`, `SecretKeyRepository`, `DeviceStatusRepository`, `ScheduleRepository`, `ChatRepository` with real Gemini/Groq/OpenRouter/Mistral/NVIDIA REST + failover, `VoiceEngine` with real Android `SpeechRecognizer` + Google `TextToSpeech` + `AudioFocus` + Hinglish `en-IN`/`hi-IN` + instant barge-in).
- Build **all 9 native Jetpack Compose screens** under `com.ansh.ai.features.*` wired to `AnshViewModel` (`StateFlow`/`SharedFlow`), proper `enableEdgeToEdge()`, transparent gesture bar, display cutout insets, `imePadding()`, accessibility semantics, and stable `LazyColumn` keys.
- Register `NativeMainActivity` in `AndroidManifest.xml` (accessible via explicit launch button/intent from settings; `MainActivity` remains default launcher until Phase 4 completes).

### Phase 3 — Deep AI Brain Port (TS `src/brain/` → Kotlin + Rust) *(Next)*
1. Port **Gemini Live API (`BidiGenerateContent`)** WebSocket full-duplex audio (`AudioRecord` PCM16 16 kHz → `AudioTrack` PCM16 24 kHz) into `com.ansh.ai.platform.audio.RealtimeVoiceClient`.
2. Port **multi-step tool-calling agent loop** (`ask.ts`, `directCommands.ts`, `modelRanker.ts`, `quota.ts`) calling `JarvisAccessibilityService` & `NativeOperator` directly from Kotlin.
3. Port **Groq Whisper / Vertex Chirp STT** REST upload and **Gemini Neural TTS** optional provider.
4. Port **MCP client**, **DeviceLink PC pairing (ECDSA + WebSocket)**, **TvAdb / CastClient** UI screens, **Missions / TeachByShowing / LearnFromTasks / SelfTest** native screens.
5. Switch `MAIN` + `LAUNCHER` + `ASSIST` + `SEND` intent filters from `MainActivity` to `NativeMainActivity` once device tests confirm 100% parity.

### Phase 4 — Complete React / Tauri / WebView Removal *(Final)*
Only after Phase 3 passes physical Android device validation & CI:
- Remove `jarvis-studio-gui/src/` React/TS frontend, `package.json`, `vite.config.*`, `tsconfig.*`, `androidx.webkit:webkit`, `MainActivity.kt` WebView host, and Tauri WebView bundling.
- Switch root Gradle build to pure Android + Cargo NDK (`core_jni.rs` → `libjarvis_studio_gui_lib.so`), keeping `applicationId = "com.ansh.ai"`, `allowBackup="false"`, and the exact persistent release signing keystore so installed devices auto-update seamlessly.

---

## 3. Non-Negotiable Safety Constraints

- **Identity & Update Continuity:** `applicationId = "com.ansh.ai"`, `com.jarvis.phone` ProGuard keep rules, `allowBackup="false"`, and persistent release keystore remain untouched.
- **No Mock Backend:** Every key write hits Android Keystore; every AI reply calls a real provider API with Keystore-encrypted credentials; every permission/alarm/update readout reflects real OS state.
- **No Fake Call Notifications:** `CallStyle` template helper is implemented cleanly for real incoming/ongoing call integrations only; the Settings UI never triggers fake incoming call alerts.
- **No Unverified Claims:** All Kotlin/Compose compilation and unit/instrumentation checks must be verified in GitHub Actions (`.github/workflows/ci.yml` + `release.yml`) and on physical Android hardware.
