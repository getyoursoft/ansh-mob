# ANSH 4.0 — Realtime Full-Duplex Voice Guide

## Overview

ANSH 4.0 introduces an opt-in **Gemini Live API** full-duplex voice mode (`Settings ▸ Voice ▸ Realtime full-duplex voice (Gemini Live)`) while keeping **Groq Whisper / Vertex Chirp + native Google Speech Services (`com.google.android.tts`)** as the always-available automatic fallback.

## Verified Protocol (Official `ai.google.dev` Specification)

- **Endpoint:** `wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent`
- **Model candidates (configurable, tried in order):**
  1. `models/gemini-2.5-flash-native-audio-preview-09-2025`
  2. `models/gemini-live-1`
  3. `models/gemini-3.8-live`
- **Input audio:** 16-bit signed PCM, mono, little-endian, **16,000 Hz** (`audio/pcm;rate=16000`), sent in ~100 ms chunks via `realtimeInput.audio`. Bounded queue (`16` chunks max, drop-oldest backpressure).
- **Output audio:** 16-bit signed PCM, mono, little-endian, **24,000 Hz**, streamed from `serverContent.modelTurn.parts[].inlineData` into Web Audio scheduled nodes (bounded `48` nodes max).
- **Transcripts:** Enabled via `inputAudioTranscription: {}` & `outputAudioTranscription: {}` in `setup`.
- **Interruption / Barge-in:**
  - Server sends `serverContent.interrupted: true` → local output flushes immediately, turn counter advances, state returns to `listening`.
  - Client local onset guard (`rms > 0.045` during playback) or tapping the orb while speaking also calls `interrupt()` immediately.

## Hinglish, Hindi & English Support

- Default `speechLanguages` changed from `"en"` → **`"en-hi"`** in `Settings.jsx`, `useBrain.js`, `useVoice.js`, and `stt.ts` (`DEFAULT_SPEECH_LANGUAGES`). Explicit user selections (`"en"` / `"auto"`) are preserved.
- In legacy fallback mode, native Android `PhonePlugin.kt` routes Devanagari → `hi-IN`, Roman Hinglish → `en-IN`, and strips emojis/markdown before speech.

## Fallback & Recovery Behaviour

- Retryable failures (`network`, `timeout`, `model_unsupported`) trigger exponential backoff with jitter (`800 ms` base, `15 s` max, `3` retries max).
- Non-retryable failures (`auth`, `quota`, `permission`, `audio`, `protocol`) or exhausted retries immediately enter a **90 s cooldown** and switch cleanly to **Legacy STT + LLM + Google TTS** without losing the conversation.
- Diagnostics (`Settings ▸ Voice`) clearly report whether Realtime or Fallback is active, plus WS connect latency, TTFA, reconnects, cancelled turns, underruns, and fallback counts.

## Security & Authentication Tradeoff

- **Preferred:** Short-lived ephemeral token (`accessToken` → `?access_token=`).
- **BYOK (no backend):** Keystore-stored Gemini key (`?key=`). Never written to logs, errors, `localStorage`, or telemetry (`redactSecrets` strips query secrets from all diagnostics/error strings).
- Because ANSH Mobile deliberately has **no mandatory backend server**, minting ephemeral tokens server-side is optional/external.

## Known Limitation — Wake Word Acoustic Model

- The bundled on-device ONNX model (`src-tauri/tauri-plugin-phone/android/src/main/assets/hey_jarvis.onnx`) is still trained on **"Hey Jarvis"**, whereas `wakeword.ts` verifies **"Hey Ansh"**.
- Until a custom `"Hey Ansh"` ONNX model is trained, evaluated for false wakes/battery, and bundled, wake-word triggering will remain unreliable. Tap-to-talk, Quick Settings tile, assistant gesture, and continuous Realtime mode are unaffected.
