# ANSH 4.0 — Test Report

> **Date:** December 2026  
> **Environment:** Windows PowerShell 5.1, Node `v26.15.1`, Vitest `4.1.9`, Vite `6.4.2`, TypeScript `5.6.0`, ESLint `10.6.0`.  
> **Not available locally:** Java / Android SDK / `adb`, physical Android hardware, live Gemini/Groq API credentials.

## Local Automated Checks (Executed — All Exit Code 0)

- `npm run typecheck` (`tsc --noEmit`): **0 errors**
- `npm run lint` (`eslint .`): **0 errors, 0 warnings**
- `npx vitest run` (entire suite, `48.16 s`):
  - **Test Files:** `174 passed | 1 skipped (175)`
  - **Tests:** `1991 passed | 16 skipped (2007)`
  - New `src/brain/realtime/realtime.test.ts`: **12/12 passed (`57 ms`)**
- `npm run build` (`vite build`): **✓ built in `14.27 s`** (includes `jarvis_core.wasm`, `index-CPQEUV2c.js`)

## Unit Test Coverage Added (`src/brain/realtime/realtime.test.ts`)

1. `VoiceSessionMachine`: monotonic `sessionId`/`turnId`, invalid transition rejection, stale-callback guard, `reset()`, legacy `uiStatusOf()` mapping.
2. `ErrorClassifier`: secret redaction (`key=`, `access_token=`, `gsk_`, `github_pat_`), accurate classification of `auth`, `quota`, `model_unsupported`, `permission`, `network`.
3. `PerformanceMetrics` & `DiagnosticsManager`: 40-sample bounded rolling average, counters, reset, readable status labels.
4. `RealtimeConfig` & `RealtimeAudio`: model normalization, `access_token` preference over `apiKey`, `48 kHz -> 16 kHz` PCM16 downsampling + base64 round-trip + RMS.
5. `RealtimeFallback`: retry backoff (`800/1600/3200 ms` w/ jitter) → cooldown fallback, immediate fallback on non-retryable quota/auth.
6. `RealtimeManager`: auth failure → clean fallback without hang, server `interrupted` event → state resets to `listening`, `interrupt()` & `stop()` cleanup.

## Pending Tests (Require CI / Physical Android Device / Live API Keys)

- **GitHub Actions CI/Release:** Kotlin compilation (`DynamicIslandOverlay.kt`, `PhonePlugin.kt`, `WakePreRollTest.kt`), Rust `aarch64-linux-android` compile, R8 minify, signed APK verification (`apksigner` cert pin).
- **Physical Android Device Matrix (18 scenarios from master prompt):**
  - Live English, Hindi, and Roman Hinglish Gemini Live sessions
  - Rapid follow-ups & real barge-in over speaker vs Bluetooth earbuds
  - Weak network / offline / 401 / 429 / socket drop → fallback transition
  - Backgrounding, screen lock, incoming call, mic permission denied
  - Cross-app Dynamic Island visual transitions over WhatsApp/YouTube/Home
  - In-place upgrade from `v3.2.3` → `4.0` via in-app auto-updater
