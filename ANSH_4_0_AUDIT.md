# ANSH 4.0 — Phase 1 Repository Audit & Baseline

> **Audited Version:** ANSH Mobile `v3.2.3` (`com.ansh.ai`, commit `d59d5dc`)  
> **Target Upgrade:** ANSH `4.0` (Full-Duplex Realtime Voice + Unified State Machine + Diagnostics + Hardened Fallback)  
> **Date:** December 2026  

---

## 1. Existing Architecture Diagram (Verified from Source)

```mermaid
flowchart TD
    UI["React 18 + TS HUD (PhoneHome, VoiceOverlay, StandbyView, DynamicIsland, Settings)"]
    HOOKS["Voice & Config Hooks (useVoice.js, useStoredConfig.js, useChatTurns.js, useAppUpdate.js)"]
    BRAIN["TS Brain (ask.ts, directCommands.ts, modelRanker.ts, quota.ts, formatting.ts)"]
    PLATFORM["Platform Adapters (stt.ts, webspeech.ts, wakeword.ts, bargeIn.ts, update.ts)"]
    IPC["Tauri 2 IPC + Capabilities (tauri-plugin-phone)"]
    CORE["Rust Core (jarvis-core: WASM + Android JNI)"]
    KT["Kotlin Plugin (PhonePlugin.kt, DynamicIslandOverlay.kt, JarvisAccessibilityService.kt, NativeOperator.kt, WakeWordService.kt, AppUpdates.kt)"]
    ASSETS["Bundled ONNX Assets (hey_jarvis.onnx, embedding_model.onnx, melspectrogram.onnx)"]
    CLOUD["Direct HTTPS: Gemini / Groq / OpenRouter / NVIDIA / Mistral / Vertex / GitHub Releases"]

    UI --> HOOKS
    HOOKS --> BRAIN
    HOOKS --> PLATFORM
    BRAIN --> PLATFORM
    PLATFORM --> IPC
    BRAIN --> IPC
    IPC --> CORE
    IPC --> KT
    KT --> ASSETS
    BRAIN --> CLOUD
    PLATFORM --> CLOUD
```

---

## 2. Major Modules Verified

| Layer | Key Files Verified | Role |
|---|---|---|
| **Config / Build** | `jarvis-studio-gui/package.json` (`3.2.0`), `src-tauri/tauri.conf.json` (`productName: "ANSH"`, `identifier: "com.ansh.ai"`, `versionCode: 3020004`), `src-tauri/Cargo.toml` (`lto = true`, `opt-level = "s"`, `vendor/tauri-plugin-http` pooled client) | Build config, CSP, release profile |
| **Voice Input** | `src/brain/platform/stt.ts`, `src/brain/platform/wakeword.ts`, `src/brain/platform/bargeIn.ts`, `src/hooks/brain/useVoice.js`, `WakeWordService.kt`, `WakePreRoll.kt` | MediaRecorder VAD, Groq Whisper Large v3 / Vertex Chirp, openWakeWord foreground service, earbud barge-in |
| **Voice Output** | `src/brain/platform/webspeech.ts`, `src/brain/formatting.ts`, `src/components/VoicePicker.jsx`, `PhonePlugin.kt` | Optional Gemini REST TTS (`gemini-2.5-flash-preview-tts`), native `com.google.android.tts` with `en-IN`/`hi-IN` & `AudioFocus`, emoji/markdown sanitizer |
| **AI Routing** | `src/brain/ask.ts`, `src/brain/directCommands.ts`, `src/brain/modelRanker.ts`, `src/brain/quota.ts`, `src/brain/requests/systemPrompt.ts` | Multi-provider ladder, `3 s` hedging, route benching, direct fast-path |
| **Native UI & Control** | `DynamicIsland.jsx`, `DynamicIslandOverlay.kt`, `AppFront.kt`, `JarvisAccessibilityService.kt`, `NativeOperator.kt`, `DirectActions.kt` | Cross-app notch pill/card, screenshot + UI node tree, receipt-verified gestures |
| **Updates & CI** | `AppUpdates.kt`, `UpdateManifest.kt`, `scripts/build-android-update.mjs`, `.github/workflows/release.yml`, `.github/workflows/ci.yml` | 15-min poll, Wi-Fi auto-DL, SHA-256 + cert pin, signed releases |

---

## 3. Existing Voice Pipeline (As-Is)

1. User taps orb or triggers assistant gesture (or wake word).
2. `MicRecorder` opens WebView `getUserMedia` + `new AudioContext()` + `MediaRecorder` (`250 ms` timeslices).
3. Energy VAD (`speechEnd`) polls RMS every `100 ms`; ends after `800 ms` silence (`1300 ms` after resume, `5000 ms` no-speech).
4. Entire audio blob is base64-encoded / multipart-uploaded to Groq Whisper Large v3 (or Vertex Chirp).
5. `ask.ts` runs direct command check or walks the multi-model HTTP ladder (`3 s` hedge).
6. Full reply (or final turn text) passes through `speechText()` → `PhonePlugin.speak()` (`com.google.android.tts`) or optional Gemini REST TTS.
7. In conversation/hands-free mode, `onReplySpoken` re-opens `MicRecorder` for `5 s`.

**Key Limitation:** Strictly **half-duplex turn-by-turn**; zero bidirectional WebSocket audio streaming (`BidiGenerateContent`).

---

## 4. Verified Findings & Priority Classification

| ID | Priority | Evidence (Source File & Line) | Impact | Recommended Fix |
|---|---|---|---|---|
| **F-01** | **P0** | `src-tauri/tauri-plugin-phone/android/src/main/assets/hey_jarvis.onnx` (`1,271,370` bytes) vs `src/brain/platform/wakeword.ts:26` (`WAKE_PHRASE` requires `"Hey Ansh"` / `"हे अंश"`) | Acoustic model is still trained on **"Hey Jarvis"** while transcript check rejects anything without **"Hey Ansh"**. Wake word fails for both phrases. | **Document honestly**; custom `"Hey Ansh"` ONNX model must be trained & verified on hardware (do not fake). Ensure tap-to-talk, assistant gesture, and continuous Realtime session work seamlessly in the meantime. |
| **F-02** | **P0** | `src/components/Settings.jsx:406` (`sysInfo.speech_languages \|\| "en"`), `src/brain/platform/stt.ts:52` (`whisperLanguage: auto ? null : "en"`) | Fresh installs default to `"en"`, forcing Groq Whisper to transcribe Hindi/Hinglish as broken English. | Default new/unset `speechLanguages` to `"en-hi"` (preserving explicit saved `"en"` / `"auto"` preferences). |
| **F-03** | **P0** | Repo-wide search for `BidiGenerateContent` / `gemini-.*-live` returned **0 matches** | No true full-duplex realtime voice engine exists; users experience full STT + LLM + TTS sequential latency on every turn. | Add `src/brain/realtime/` provider abstraction + official **Gemini Live API** WebSocket (`BidiGenerateContent`, 16 kHz PCM16 in / 24 kHz PCM16 out, live interruption, transcripts, fallback to STT+LLM+TTS). |
| **F-04** | **P1** | `src/hooks/brain/useVoice.js` coordinates 7+ refs (`busyRef`, `listeningRef`, `listenStartingRef`, `wakeCaptureRef`, `chainRef`, `followUpRef`, `cutInRef`) + ad-hoc `setStatus` calls | No single authoritative state machine; harder to reason about `connecting`, `interrupted`, `reconnecting`, `fallback`, `error`, or stale turn cancellation across Realtime + Legacy modes. | Introduce `VoiceSessionMachine` (`idle`, `connecting`, `ready`, `listening`, `processing`, `speaking`, `interrupted`, `reconnecting`, `fallback`, `error`) with `sessionId` / `turnId` & transition guards. |
| **F-05** | **P1** | `src/hud/DynamicIsland.jsx` `useEffect` invokes `plugin:phone|island_state` whenever deps change; `DynamicIslandOverlay.kt:159` calls `removeOverlay()` + `wm.addView()` unconditionally | Duplicate identical IPC calls & unnecessary native View rebuild/flicker on `WindowManager`. | Dedupe identical payloads in JS (`lastSentRef`) and skip native rebuild in `DynamicIslandOverlay.kt` when visual state is unchanged (only reset auto-hide timer when needed). |
| **F-06** | **P1** | `src/brain/platform/stt.ts:207` creates a new `AudioContext()` on every `onLevels()` call | Risk of hitting WebView `AudioContext` limits and GC churn during rapid follow-up turns. | Reuse bounded `AudioContext` cleanly or ensure guaranteed `close()` on every exit path, and keep Realtime PCM capture in a dedicated bounded ring/queue (`RealtimeAudio.ts`). |
| **F-07** | **P1** | `src-tauri/tauri.conf.json` CSP `connect-src` allows `wss:` globally (`ws: wss:`), OK for Gemini Live, but no diagnostics track WS connect time, TTFA, reconnects, or fallback reasons | Users cannot see whether ANSH is using Realtime Gemini Live, Google TTS fallback, offline, bad key, or rate limit. | Add `src/brain/diagnostics/` (`DiagnosticsManager.ts`, `PerformanceMetrics.ts`, `VoiceDiagnostics.ts`, `ErrorClassifier.ts`) + concise Settings readout. |
| **F-08** | **P2** | `src/hooks/brain/useVoice.js:482` polls `pollAssist()` every `500 ms` whenever app is visible | Minor steady wakeups on WebView JS thread (already skips when hidden). | Keep lightweight; avoid adding any new polling loops for Realtime or Dynamic Island (pure event-driven). |
| **F-09** | **P2** | `src-tauri/tauri.conf.json:77-88` still has `"JARVIS"` in Windows bundle metadata (`shortDescription`, `longDescription`, `copyright`, `startMenuFolder`) | Branding inconsistency only (no Android runtime impact). | Update metadata cleanly to `ANSH` without touching `identifier` or `signingConfigs`. |
| **F-10** | **P2** | Gemini Live WebSocket API authentication without a backend requires `?key=` or ephemeral `&access_token=` | Client-side API key in WS URL carries standard BYOK tradeoff (protected at rest in Android Keystore, never logged). | Prefer `access_token` when an ephemeral token is provided; otherwise use the user's Keystore-stored Gemini key directly over WSS with **zero logging** of URL/key; document clearly in `ANSH_4_0_REALTIME_VOICE.md`. |
| **F-11** | **P3** | `jarvis-studio-gui/core/` Rust core retains internal `"JARVIS"` wording in `mission.rs` | Cosmetic only; covered by `missions.test.ts`. | Leave untouched to avoid unnecessary WASM regression risk. |

---

## 5. Verified Official Gemini Live API Protocol (via `ai.google.dev`)

- **WebSocket URL:**  
  `wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent`  
  Auth query param: `?key=<GEMINI_API_KEY>` or `?access_token=<EPHEMERAL_TOKEN>`.
- **Configurable Live Model IDs:** User-configurable override, defaulting to verified Live identifiers (`models/gemini-2.5-flash-native-audio-preview-09-2025` / fallback `models/gemini-live-1`).
- **Input audio:** Raw 16-bit signed PCM, little-endian, mono, **16,000 Hz** (`audio/pcm;rate=16000`) via `realtimeInput.audio`.
- **Output audio:** Raw 16-bit signed PCM, little-endian, mono, **24,000 Hz** via `serverContent.modelTurn.parts[].inlineData`.
- **Live transcripts:** Enable `inputAudioTranscription: {}` & `outputAudioTranscription: {}` in `setup`.
- **Interruption / Barge-in:** `serverContent.interrupted: true` → flush playback buffer immediately and transition turn state.
- **Turn end:** `serverContent.turnComplete: true`.

---

## 6. Baseline Verification (Pre-4.0)

- Last full CI run (`52114735195`, commit `aa79546`): **`core` ✅**, **`android-foundation` ✅**, **`test` (174 suites + build) ✅**.
- Local environment: Windows PowerShell 5.1, Node `v26.15.1`, Rust `stable-x86_64-pc-windows-gnu` + `wasm32-unknown-unknown`. **No Java / Android SDK / physical Android device / live Gemini API key attached locally** — Kotlin compilation, signing, and real-device latency/audio profiling must be verified via GitHub Actions and on-device testing.

---

## 7. Phased Implementation Plan

1. **Phase 2 — Stability Foundation:** Default `speechLanguages` to `"en-hi"` (preserving explicit choices), create authoritative `VoiceSessionMachine`, dedupe `DynamicIsland` IPC & native overlay rebuilds, harden `MicRecorder` `AudioContext` cleanup.
2. **Phase 3 — Realtime Engine:** Create `src/brain/realtime/` (`RealtimeTypes.ts`, `RealtimeConfig.ts`, `RealtimeEvents.ts`, `RealtimeProvider.ts`, `RealtimeSession.ts`, `RealtimeAudio.ts`, `GeminiLiveProvider.ts`, `RealtimeFallback.ts`, `RealtimeManager.ts`).
3. **Phase 4 — Unified Fallback & Wiring:** Wire `RealtimeManager` + legacy STT/LLM/Google TTS fallback into `useVoice.js` & `useStoredConfig.js` with bounded exponential backoff + jitter + context preservation.
4. **Phase 5 — Dynamic Island & UI Sync:** Extend `DynamicIsland.jsx`, `DynamicIslandOverlay.kt`, `VoiceOverlay.jsx`, and `Settings.jsx` (Realtime toggle, Live model selector, local Voice Diagnostics readout).
5. **Phase 6 — Diagnostics & Performance:** Create `src/brain/diagnostics/` (`ErrorClassifier.ts`, `PerformanceMetrics.ts`, `VoiceDiagnostics.ts`, `DiagnosticsManager.ts`).
6. **Phase 7 — Docs, Tests & Release Verification:** Write full unit tests + `ANSH_4_0_ARCHITECTURE.md`, `ANSH_4_0_REALTIME_VOICE.md`, `ANSH_4_0_PERFORMANCE_REPORT.md`, `ANSH_4_0_TEST_REPORT.md`, `CHANGELOG.md`, update `README.md`, run `typecheck`, `eslint .`, `vitest`, and `vite build`.
