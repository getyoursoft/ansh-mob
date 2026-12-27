# Changelog

## [4.0.0] — 2026-12-27

### Added
- **Gemini Live API Realtime Voice Engine** (`src/brain/realtime/`):
  - Provider abstraction (`RealtimeProvider.ts`), official `BidiGenerateContent` WebSocket provider (`GeminiLiveProvider.ts`, 16 kHz PCM16 in / 24 kHz PCM16 out, live transcripts, tool calls, model rotation).
  - Bounded audio capture & playback (`RealtimeAudio.ts`) with drop-oldest backpressure and instant barge-in `flush()`.
  - Turn & cancellation tracking (`RealtimeSession.ts`), bounded backoff/jitter & cooldown fallback (`RealtimeFallback.ts`), unified coordinator (`RealtimeManager.ts`).
- **Authoritative Voice Session State Machine** (`src/brain/voice/VoiceSessionMachine.ts`): `idle`, `connecting`, `ready`, `listening`, `processing`, `speaking`, `interrupted`, `reconnecting`, `fallback`, `error`.
- **Voice Diagnostics & Error Classification** (`src/brain/diagnostics/`): secret-redacting `ErrorClassifier.ts`, bounded 40-sample `PerformanceMetrics.ts`, `VoiceDiagnostics.ts`, `DiagnosticsManager.ts`, and `src/components/VoiceDiagnosticsCard.jsx`.
- **Settings ▸ Voice**: opt-in `Realtime full-duplex voice (Gemini Live)` toggle + live diagnostics readout.
- **Unit tests**: `src/brain/realtime/realtime.test.ts` covering state machine, error classifier, secret redaction, rolling metrics, audio downsampling/round-trip, fallback backoff, and manager lifecycle.
- **Documentation**: `ANSH_4_0_AUDIT.md`, `ANSH_4_0_ARCHITECTURE.md`, `ANSH_4_0_REALTIME_VOICE.md`, `ANSH_4_0_PERFORMANCE_REPORT.md`, `ANSH_4_0_TEST_REPORT.md`, `ANSH_PRD_ARCHITECTURE.md`.

### Fixed
- **Hinglish STT default:** Changed fresh/unset `speechLanguages` default from `"en"` to `"en-hi"` across `useBrain.js`, `useVoice.js`, `Settings.jsx`, and `stt.ts` (`DEFAULT_SPEECH_LANGUAGES`), preserving explicit user choices.
- **`AudioContext` cleanup:** `MicRecorder` now immediately clears level intervals and closes `AudioContext` inside `cleanup()`.
- **Dynamic Island dedupe:** Added JSON payload deduplication in `DynamicIsland.jsx` and state equality guard in `DynamicIslandOverlay.kt` to avoid redundant IPC and `WindowManager` view rebuilds.
- **Native Dynamic Island labels:** Added status labels for `connecting`, `reconnecting`, `interrupted`, `fallback`, `error`, and `processing`.
- **Bundle metadata:** Updated remaining Windows metadata descriptions in `src-tauri/tauri.conf.json` from JARVIS to ANSH.

### Known Limitations
- Bundled wake-word asset `hey_jarvis.onnx` still targets `"Hey Jarvis"` phonemes while `wakeword.ts` verifies `"Hey Ansh"`. Custom `"Hey Ansh"` model training is documented for a follow-up milestone.

## [3.2.3] — 2026-12-27
- Cross-app native `DynamicIslandOverlay.kt` with `TYPE_ACCESSIBILITY_OVERLAY` / `TYPE_APPLICATION_OVERLAY` fallback.
- Android 11–16 `<queries>` visibility for `com.google.android.tts`, Hinglish `en-IN`/`hi-IN` selection, `AudioFocus` ducking, voice caching, emoji stripping, and `Test voice` button.
- Explicit *"See my screen"* & touch-anywhere instructions in `systemPrompt.ts` and `phone.ts`.
- Redesigned ANSH matte-black + amber website (`site/`) with instant latest `.apk` download links.
- Fixed 5 rebrand CI test mismatches (`RouteChip`, `AssistSheet`, `UpdateDialog`, `http`, `missions`).
