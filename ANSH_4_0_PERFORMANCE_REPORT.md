# ANSH 4.0 — Performance Report (Baseline vs Implemented Optimizations)

> **Honest measurement notice:** This build environment (Windows PowerShell, no attached Android phone, no Java/Android SDK, no live Gemini/Groq keys) cannot collect real-device Android CPU/battery/FPS/WS latency traces. Only code-level verified optimizations and local build/test metrics are reported below.

## Implemented Optimizations

| Area | Before (`v3.2.3`) | After (`4.0`) | Expected Impact |
|---|---|---|---|
| **Conversational voice model** | Sequential half-duplex (record → upload blob → STT → LLM → TTS) | Opt-in full-duplex **Gemini Live** WebSocket (`16 kHz` in / `24 kHz` out) + instant barge-in flush | Eliminates sequential STT+TTS round trips when Realtime is active (device measurement pending) |
| **STT default language** | `"en"` (forced English, mangling Hinglish) | **`"en-hi"`** (preserves explicit saved prefs) | Eliminates Hinglish mis-transcription on fresh installs |
| **Dynamic Island IPC & View rebuilds** | Every React effect fired `island_state` IPC; Kotlin unconditionally tore down & re-added `WindowManager` View | JS `lastSentRef` JSON dedupe + Kotlin equality guard in `DynamicIslandOverlay.kt` | Eliminates redundant IPC & native overlay flicker |
| **`AudioContext` cleanup** | `MicRecorder.onLevels` waited up to 100 ms tick after stop/cancel to close `AudioContext` | Immediate `stopLevels()` teardown inside `MicRecorder.cleanup()` | Prevents leaked `AudioContext` slots on rapid start/stop |
| **Audio buffer bounds** | No streaming PCM pipeline | Fixed bounded queues (`16` input chunks max w/ drop-oldest, `48` output nodes max) | Guarantees zero unbounded audio memory accumulation |
| **Error & secret hygiene** | No unified voice error classifier or rolling metrics | `ErrorClassifier` + `redactSecrets` + 40-sample bounded `PerformanceMetrics` | Zero credential leakage + constant diagnostics memory |
| **Release CI efficiency** | `site/**` and `README.md` already set to `paths-ignore` | Preserved in `.github/workflows/release.yml` | Avoids unnecessary 10–12 min Android release rebuilds |

## Device Profiling Still Required (On Real Android Hardware)

1. Measure cold/warm startup time, PSS RAM, WebView heap, and foreground CPU during a 5-minute Gemini Live session.
2. Record real-world **WS connect time**, **time to first audio (TTFA)**, **barge-in stop latency**, and **end-to-end turn latency** on Wi-Fi vs 4G/5G.
3. Verify battery drain & thermal impact on a low/mid-range Android device.
4. Measure 60 FPS frame drops while Dynamic Island animates over scrolling apps.
