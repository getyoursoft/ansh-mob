# ANSH 4.0 — System Architecture

> Evolution of ANSH Mobile `v3.2.3` → **`4.0`** (`com.ansh.ai`).  
> Preserves Tauri 2, React/TypeScript, Rust Core (WASM/JNI), Kotlin Android plugin, Android Keystore storage, signing key, and GitHub Releases auto-updater.

## High-Level Architecture

```mermaid
flowchart TD
    subgraph UI["HUD Layer (React 18 + TS)"]
        PH["PhoneHome / VoiceOverlay / StandbyView"]
        DI["DynamicIsland (deduped IPC)"]
        SET["Settings + VoicePicker + VoiceDiagnosticsCard"]
    end

    subgraph ORCH["Voice Orchestration (ANSH 4.0)"]
        SM["VoiceSessionMachine (authoritative state + sessionId/turnId)"]
        RM["RealtimeManager (Gemini Live WSS)"]
        FB["RealtimeFallback (exp backoff + jitter + cooldown)"]
        DIAG["DiagnosticsManager (bounded rolling metrics + redaction)"]
        LEG["Legacy Voice (Groq Whisper / Chirp + Ask Ladder + Google TTS)"]
    end

    subgraph NATIVE["Tauri 2 + Rust + Kotlin"]
        IPC["tauri-plugin-phone (island_state, speak, observe, tap_xy)"]
        CORE["jarvis-core (WASM + JNI)"]
        DIO["DynamicIslandOverlay (no-flicker dedupe + 5s auto-hide)"]
        TTS["PhonePlugin (com.google.android.tts + AudioFocus + hi-IN/en-IN)"]
        A11Y["JarvisAccessibilityService + NativeOperator"]
        UPD["AppUpdates (15-min poll, Wi-Fi DL, SHA-256 + cert pin)"]
    end

    PH --> SM
    DI -->|"deduped island_state"| IPC
    SET --> DIAG
    SM --> RM
    RM --> FB
    FB --> LEG
    RM --> DIAG
    LEG --> DIAG
    LEG --> IPC
    IPC --> CORE
    IPC --> DIO
    IPC --> TTS
    IPC --> A11Y
    IPC --> UPD
```

## New ANSH 4.0 Modules

- `src/brain/voice/VoiceSessionMachine.ts`: Single authoritative 10-state voice machine (`idle`, `connecting`, `ready`, `listening`, `processing`, `speaking`, `interrupted`, `reconnecting`, `fallback`, `error`) with monotonic `sessionId` / `turnId` cancellation guards.
- `src/brain/realtime/`:
  - `RealtimeTypes.ts`, `RealtimeConfig.ts`, `RealtimeEvents.ts`, `RealtimeProvider.ts`
  - `RealtimeSession.ts`, `RealtimeAudio.ts`, `GeminiLiveProvider.ts`, `RealtimeFallback.ts`, `RealtimeManager.ts`
- `src/brain/diagnostics/`:
  - `ErrorClassifier.ts` (with API key/token redaction)
  - `PerformanceMetrics.ts` (bounded 40-sample rolling averages)
  - `VoiceDiagnostics.ts`, `DiagnosticsManager.ts`
- `src/components/VoiceDiagnosticsCard.jsx`: Live local voice status & latency readout in **Settings ▸ Voice**.

## Preserved Existing Subsystems

- All existing providers (`gemini`, `groq`, `openrouter`, `nvidia`, `mistral`, `vertex`), `directCommands.ts`, `modelRanker.ts`, `quota.ts`.
- All Android integrations (`PhonePlugin.kt`, `DynamicIslandOverlay.kt`, `JarvisAccessibilityService.kt`, `NativeOperator.kt`, `WakeWordService.kt`, `DirectActions.kt`, `DeviceLink.kt`, `TvAdb.kt`, `CastClient.kt`, `AppUpdates.kt`).
- Android identifier `com.ansh.ai`, internal plugin package `com.jarvis.phone`, persistent keystore signing, and Keystore secret isolation.
