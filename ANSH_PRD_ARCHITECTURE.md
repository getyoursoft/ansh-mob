# ANSH Mobile — Product Requirements Document (PRD) & System Architecture

> **Product:** ANSH for Android (`com.ansh.ai`)  
> **Creator / Lead Developer:** Anshu Dubey · [getyoursoft.vercel.app](https://getyoursoft.vercel.app)  
> **Repository:** `mastgamerz37-ux/ansh-mob` (Android) · Companion: `mastgamerz37-ux/ansh-ai` (Windows PC)  
> **Latest Verified Release:** `v3.2.3` (`54.11 MB` signed `arm64-v8a` APK, auto-update enabled)  
> **Date:** December 2026  

---

## 1. Executive Summary & Product Vision

**ANSH Mobile** is a bezel-less, matte-black, voice-first autonomous AI assistant for Android that can **listen, speak naturally in Hinglish/Hindi/English, see the phone screen, tap and operate any app, remember user context, control paired Windows PCs and Android TVs, and update itself automatically from GitHub Releases**.

Unlike generic chatbot wrappers that rely on a hosted backend server, **ANSH runs entirely on the user's phone** (Tauri 2 + React/TypeScript + Rust WASM/JNI + native Kotlin). API keys stay encrypted in Android Keystore and travel only to their respective provider.

### 1.1 Core Goals
1. **Zero-friction voice UX:** Instant wake/tap capture, fast 0.8 s end-of-speech detection, natural Hinglish/Hindi/English speech via Google Speech Services (`com.google.android.tts`) or optional Gemini Neural TTS.
2. **Real-world device agency:** Native Android Accessibility control (`see my screen`, `tap`, `swipe`, `scroll`, `type`, open/close apps) with a persistent hard **STOP** safety button.
3. **Signature matte-black minimalism:** Monochrome obsidian UI (`#08080a` / `#111214` / `#f5f5f7`) with warm amber (`#f5a623`) strictly reserved for active voice, cross-app **Dynamic Island**, **Voice Conversation**, and **Standby Mode**.
4. **Resilient AI routing:** Automatic key & model failover across Gemini, Groq, OpenRouter, NVIDIA, Mistral, and Vertex AI so quota exhaustion never breaks replies.
5. **Hands-off continuous delivery:** Every push to `main` (outside `site/**` and `README.md`) builds, signs with a persistent release key, verifies certificate identity, publishes `android-update.json`, and prompts installed phones with **"New update is here! → Install now"**.

### 1.2 Non-Goals (Out of Scope for Current Version)
- Hosted multi-tenant backend/auth server.
- iOS build (Android `arm64-v8a`, `minSdk 24`, `targetSdk 36` focus).
- Capturing DRM-protected screens (e.g., Netflix video frames block screenshots at the OS level).
- Bypassing Android 13–16 Restricted Settings (users unlock once via App Info ▸ Allow restricted settings).

---

## 2. Target User & Persona

| Persona | Needs | Primary Interaction |
|---|---|---|
| **Power Android User (Ansh / everyday Indian bilingual user)** | Speaks Hinglish, Hindi, and English casually; wants instant phone/TV/PC control, quick answers, witty best-friend tone, minimal setup, and automatic updates without manually downloading APKs. | *"Hey Ansh"*, obsidian Voice Orb tap, cross-app Dynamic Island, *"See my screen"*, Smart TV casting, PC pairing. |

### 2.1 Personality Contract (`systemPrompt.ts`)
- Identifies as **ANSH**, built for Ansh (created by Anshu Dubey).
- Speaks naturally in **Hinglish, Hindi, or English**, matching the user's vibe.
- Tone: **sharp, confident, playfully savage best-friend banter** — zero corporate filler, never hateful or abusive, action-first (always calls real tools instead of narrating).

---

## 3. Functional Requirements

| ID | Feature Area | Requirement Summary | Primary Implementation |
|---|---|---|---|
| **FR-01** | **Bezel-less Matte-Black UI** | Edge-to-edge `100dvh` responsive layout with `safe-area-inset-*`, `interactive-widget=resizes-content`, no horizontal overflow, smooth GPU transitions, no heavy `backdrop-filter` blur on WebView. Includes Home, Voice Overlay, Standby Mode, Settings, Chat, Docs/Artifacts, Tasks, Gestures, Onboarding. | `ansh-theme.css`, `PhoneHome.jsx`, `VoiceOverlay.jsx`, `StandbyView.jsx`, `settings-ansh.css`, `index.html` |
| **FR-02** | **Cross-App Dynamic Island** | Event-driven notch pill & expanded live card. **Never** opens on app launch or restored chat history. Appears on active voice/request (`listening`, `thinking`, `working`, `speaking`), auto-hides **5 s** after returning to `idle`. Mirrors seamlessly to a **native Android overlay** (`TYPE_ACCESSIBILITY_OVERLAY`, fallback `TYPE_APPLICATION_OVERLAY`) whenever the user leaves ANSH. | `DynamicIsland.jsx`, `dynamic-island.css`, `DynamicIslandOverlay.kt`, `AppFront.kt`, `island_state` Rust IPC |
| **FR-03** | **Fast Voice Input (STT + VAD)** | Push/tap-to-talk via WebView `MediaRecorder` + energy VAD (`0.8 s` silence end, `1.3 s` after resume, `5 s` no-speech). Native wake pre-roll (`WakePreRoll.kt`: `800 ms` silence, `1300 ms` resume, `3000 ms` no-speech). Transcribes via **Groq Whisper Large v3** (or Vertex Chirp) with key rotation & noise screening. Supports `en`, `en-hi` (Roman Hinglish), and `auto`. | `stt.ts`, `useVoice.js`, `wakeword.ts`, `WakeWordService.kt`, `WakePreRoll.kt` |
| **FR-04** | **Smooth Voice Output (TTS)** | Tiered speech output: optional **Google Gemini Neural TTS** (`gemini-2.5-flash-preview-tts`, 6 voices, 4.5 s timeout, 5 min cooldown on 429) + default native **Google Speech Services** (`com.google.android.tts`) with Android 11+ `<queries>` visibility, Devanagari → `hi-IN` & Hinglish → `en-IN` auto-selection, `AudioFocus` ducking, voice caching, fallback engine init, emoji/markdown stripping, and in-Settings **Test voice** button. | `webspeech.ts`, `formatting.ts`, `VoicePicker.jsx`, `PhonePlugin.kt`, `AndroidManifest.xml` |
| **FR-05** | **Multi-Model Brain & Auto-Failover** | Direct-command fast path skips LLM for instant phone actions (torch, volume, DND, alarms, timers, apps). LLM routing ranks reachable models across Gemini, Groq, OpenRouter, NVIDIA, Mistral, Vertex AI; hedges slow calls after `3 s`; benches rate-limited routes; supports manual quota reset in Settings. | `ask.ts`, `directCommands.ts`, `modelRanker.ts`, `quota.ts`, `resolveConfig.ts` |
| **FR-06** | **Screen Vision & Touch Control** | Saying *"see my screen"*, *"meri screen dekho"*, *"what's on my screen"*, or asking to tap/touch/swipe/type anywhere triggers `phone_task`. Native operator captures live screenshots (painting out own overlays) + accessibility node tree and executes receipt-verified `tap`, `tap_xy`, `double_tap`, `long_press`, `swipe`, `scroll`, `set_text`, `type_text`, `back`, `home`. | `systemPrompt.ts`, `definitions/phone.ts`, `JarvisAccessibilityService.kt`, `NativeOperator.kt` |
| **FR-07** | **One-Step Phone Actions** | Flashlight, volume, brightness, ringer, DND, media playback, lock, alarms, timers, calendar, SMS/calls with fuzzy contact matching and on-screen confirmation before external actions. | `DirectActions.kt`, `DirectMatch.kt`, `TimerControl.kt`, `ReminderAlarms.kt`, `PhonePlugin.kt` |
| **FR-08** | **PC Companion & Smart TV** | QR pairing with Windows PC over Wi-Fi / Tailscale (ECDSA device handshake, Wake-on-LAN, live screen/touch, synced memory & routines). Android TV ADB-over-network control, playback confirmation, screen look, and Google Cast / Share-sheet casting. | `DeviceLink.kt`, `DeviceIdentityManager.kt`, `WakeOnLan.kt`, `TvAdb.kt`, `CastClient.kt`, `ShareInbox.kt` |
| **FR-09** | **Routines, Missions & Memory** | Timed & Wi-Fi arrival routines (fire notifications when closed; tap to run), standing reminders, nightly memory digest, user profile (`About you` + custom personality), and long-term fact recall injected in the prompt tail to preserve prefix caching. | `RoutineAlarms.kt`, `ArrivalWatcher.kt`, `Missions.kt`, `OvernightDigest.kt`, `memory/` |
| **FR-10** | **Artifacts, Math, Charts & Media** | Sandboxed previewable HTML/SVG artifacts, Markdown docs (PDF export), tables, KaTeX math (spoken as plain English/words), inline charts/flowcharts/schedules, photo/PDF/text attachments, image generation. | `formatting.ts`, `artifacts/`, `ArtifactViewer.kt`, `FileText.kt`, `MediaPick.kt` |
| **FR-11** | **Messaging Channels & Gestures** | Optional WhatsApp (NotificationListener) and Telegram bot command bridges with allowlists. Preview on-device hand gesture controls (music, slides, timers, PTT). | `WhatsAppInbox.kt`, `TelegramBot.kt`, `GestureCameraService.kt`, `GestureRecognition.kt` |
| **FR-12** | **In-App Auto-Updater** | Polls `mastgamerz37-ux/ansh-mob` releases every 15 min / on launch, auto-downloads on Wi-Fi, verifies `packageId == com.ansh.ai`, `versionCode`, SHA-256 hash, and **exact signing certificate match** before surfacing `"New update is here! → Install now"`. | `AppUpdates.kt`, `UpdateManifest.kt`, `appUpdate.ts`, `update.ts`, `UpdateDialog.jsx`, `build-android-update.mjs`, `.github/workflows/release.yml` |

---

## 4. Non-Functional Requirements

| Category | Target / Constraint |
|---|---|
| **Platform** | Android 7.0+ (`minSdk 24`), `targetSdk 36`, `compileSdk 36`, `arm64-v8a` signed release APK (~54 MB). |
| **Responsiveness & Motion** | `100dvh` bezel-less shell, `env(safe-area-inset-*)`, `interactive-widget=resizes-content`, `prefers-reduced-motion` honored, zero heavy WebView `backdrop-filter`. |
| **Latency** | Direct commands `< 150 ms`; VAD silence wait `800 ms` (tap) / `1300 ms` (resumed chain); LLM hedge timeout `3000 ms`; Gemini TTS hard timeout `4500 ms`; native Google TTS cold/warm start `< 150–400 ms`. |
| **Security & Privacy** | Secrets stored solely in Android Keystore (`SecureSecretStore.kt`), hydrated into React memory only (never `localStorage`). `android:allowBackup="false"`. Biometric confirmation for sensitive PC/external actions. Strict Tauri HTTP allowlist (`capabilities/default.json` + `phone-research.json`). |
| **Reliability** | Never hang `speaking` state (`SPEECH_START_GRACE_MS = 10 s` + real `UtteranceProgressListener` polling). Never block UI when network/API fails — plain-language warnings + automatic route benching. Own overlays masked out of screenshots so the operator never taps itself. |
| **Safety** | Floating cross-app **STOP** cancels gestures, active tasks, and speech immediately. Passwords masked from operator input. External actions (SMS/call/cast) require explicit confirmation. |

---

## 5. High-Level System Architecture

```mermaid
flowchart TD
    subgraph UI["Frontend WebView (React 19 + TypeScript + Vite)"]
        HUD["PhoneHome / VoiceOverlay / StandbyView"]
        DI["DynamicIsland.jsx"]
        SET["Settings / VoicePicker / UpdateDialog"]
        BRAIN["TS Brain (ask, route, failover, directCommands, tools, memory)"]
        AUDIO["STT (stt.ts) & TTS (webspeech.ts, formatting.ts)"]
    end

    subgraph RUST["Tauri 2 + Rust Core"]
        IPC["Tauri IPC & Capabilities"]
        CORE["jarvis-core (WASM + JNI)"]
        PLUGIN["tauri-plugin-phone (commands, mobile, models, permissions)"]
    end

    subgraph ANDROID["Native Android Layer (Kotlin — com.jarvis.phone)"]
        ACT["MainActivity (com.ansh.ai, edge-to-edge)"]
        PP["PhonePlugin (Google TTS, AudioFocus, Voice List, IPC Bridge)"]
        A11Y["JarvisAccessibilityService (Screenshot, UI Tree, tap_xy, swipe)"]
        OP["NativeOperator (Autonomous Phone Loop)"]
        DIO["DynamicIslandOverlay (Cross-App Notch Pill / Card)"]
        WAKE["WakeWordService + WakePreRoll"]
        SEC["SecureSecretStore (Android Keystore)"]
        UPD["AppUpdates + UpdateManifest (SHA-256 + Cert Pin)"]
        INT["DirectActions / Cast / TvAdb / DeviceLink / Routines"]
    end

    subgraph EXT["External Services (Direct from Device)"]
        LLM["Gemini / Groq / OpenRouter / NVIDIA / Mistral / Vertex"]
        STTAPI["Groq Whisper Large v3 / Vertex Chirp"]
        TTSAPI["Google Gemini Neural TTS & Android Google TTS"]
        GH["GitHub Releases (mastgamerz37-ux/ansh-mob)"]
    end

    HUD --> BRAIN
    DI -->|"island_state"| IPC
    SET --> BRAIN
    BRAIN --> AUDIO
    BRAIN --> IPC
    AUDIO --> IPC
    IPC --> CORE
    IPC --> PLUGIN
    PLUGIN --> PP
    PP --> DIO
    PP --> A11Y
    PP --> SEC
    PP --> UPD
    PP --> INT
    A11Y --> OP
    WAKE --> ACT
    BRAIN -->|"Direct HTTPS"| LLM
    AUDIO -->|"Direct HTTPS"| STTAPI
    AUDIO -->|"Optional HTTPS"| TTSAPI
    PP -->|"Native TTS Engine"| TTSAPI
    UPD -->|"15-min poll / Wi-Fi DL"| GH
```

### 5.1 Layer Responsibilities
1. **React/TypeScript HUD & Brain (`jarvis-studio-gui/src/`):** Owns conversation state, UI screens, prompt construction, multi-model failover/hedging, direct-command matching, tool dispatch, markdown/math/chart formatting, and local WebView preferences.
2. **Rust Core (`jarvis-studio-gui/core/`):** Compiled to `wasm32-unknown-unknown` (for WebView) and `aarch64-linux-android` (for native JNI) — holds deterministic logic for schedules, missions, workflows, operator verification, and safety rules.
3. **Tauri Plugin Bridge (`src-tauri/tauri-plugin-phone/`):** Strongly-typed command surface (`build.rs` + `permissions/default.toml` + `src/{commands,desktop,lib,mobile,models}.rs`) bridging JS `invoke("plugin:phone|...")` to Kotlin `@Command` methods.
4. **Native Android Services (`android/src/main/java/`):** Executes privileged & background work that WebViews cannot reliably do (foreground wake-word mic, native Google TTS + audio focus, Accessibility screenshots & gesture dispatch, cross-app Dynamic Island & STOP overlays, Keystore encryption, Wi-Fi APK auto-updates, TV ADB/Cast, PC WebSocket linking).

---

## 6. Voice Pipeline Architecture (Deep-Dive)

```mermaid
sequenceDiagram
    actor User
    participant Mic as WakeWordService / MicRecorder
    participant STT as stt.ts (Groq Whisper / Chirp)
    participant Brain as TS Brain (Direct / LLM Failover)
    participant Fmt as formatting.ts (speechText)
    participant TTS as webspeech.ts / PhonePlugin.kt
    participant Eng as com.google.android.tts / Gemini TTS

    User->>Mic: "Hey Ansh" or Tap Orb
    Mic->>Mic: Capture audio + Energy VAD (0.8s silence / 1.3s resume)
    Mic->>STT: Audio Blob (language: en / en-hi / auto)
    STT-->>Brain: Cleaned transcript (noise/prompt-echo screened)
    Brain->>Brain: Direct command fast-path OR hedged multi-model LLM (3s hedge)
    Brain->>Fmt: Reply text (markdown + emojis + code + math)
    Fmt-->>TTS: Pure spoken words (no **, emojis, JSON, code fences)
    alt voiceName starts with "gemini:"
        TTS->>Eng: Gemini Neural TTS (4.5s timeout, key rotation)
        Eng-->>User: WAV audio playback (fallback on error/429)
    else Default ("") or device voice
        TTS->>Eng: Native PhonePlugin.speak() -> com.google.android.tts
        Eng->>Eng: Devanagari -> hi-IN | Hinglish -> en-IN | AudioFocus duck
        Eng-->>User: Spoken reply + poll_speaking completion
    end
    opt Conversation Mode / Hands-Free Earbuds
        TTS-->>Mic: Re-open mic for 5s follow-up / Barge-in
    end
```

### 6.1 Known Voice Failure Modes & Root-Cause Checklist
Because **"ab bhi voice ka problem h"** can come from **four distinct stages**, this matrix maps exact symptoms to root causes and fixes:

| Symptom | Most Likely Root Cause | Where in Code | Fix / Diagnostic |
|---|---|---|---|
| **No sound at all / silent** | Phone has **Speech Services by Google** (`com.google.android.tts`) disabled or missing voice pack; or `muted === true`; or a `gemini:*` voice is selected with exhausted Gemini quota / WebView autoplay blocking `new Audio().play()`. | `PhonePlugin.kt` (`ensureTts`, `installedVoices`), `webspeech.ts` (`speakWithGeminiTTS`), `useSpeech` (`muted`) | Open **Settings ▸ Voice** → verify engine line (`Connected to Google Speech Services`) → tap **Test voice** → verify voice pack downloaded in Android TTS settings. |
| **Robotic / wrong accent on Hinglish** | Phone's default `en-US` / `en-GB` voice reads Roman Hinglish, OR `com.google.android.tts` offline voice is low quality (`QUALITY_NORMAL`) while a `QUALITY_HIGH` / `QUALITY_VERY_HIGH` voice isn't installed. | `PhonePlugin.kt` (`configureTtsVoice`, `hinglishHint`) | Download **English (India)** & **Hindi (India)** voices in Android **Speech Services by Google** settings; keep Voice set to **Automatic — Google TTS**. |
| **Speech stops mid-reply / feels slow** | `poll_speaking` never sees `onStart` within `SPEECH_START_GRACE_MS` (10 s) on slow OEM engines; or `speakWithGeminiTTS` hangs up to 4.5 s before fallback. | `webspeech.ts`, `PhonePlugin.kt` (`speakNow`, `UtteranceProgressListener`) | Prefer native Google TTS default; avoid `gemini:*` when on slow mobile data or free-tier quota limits. |
| **Mic hears wrong words (Hinglish → gibberish English)** | **`Settings ▸ Voice ▸ Languages I speak` defaults to `"en"`**! Whisper forces `language: "en"`, mangling Hindi/Hinglish into broken English words. | `Settings.jsx` (`speechLanguages = "en"`), `stt.ts` (`speechOptions`), `useStoredConfig.js` | **Root fix candidate:** change default `speechLanguages` to `"en-hi"` (auto-detect, Roman Hinglish prompt) so Hindi/Hinglish works out of the box without manual Settings change! |
| **“Hey Ansh” wake word ignores user** | Bundled on-device `openWakeWord` ONNX acoustic model is still trained on **"Hey Jarvis"** phonemes, while the transcript verifier checks **"Hey Ansh"**. | `WakeWordService.kt`, `wakeword.ts` | Train/bundle a custom `"Hey Ansh"` ONNX model (or relax acoustic matcher / rely on tap/assistant gesture until retrained). |

> **Important Note on `v3.2.2` vs `v3.2.3`:** If the phone hadn't completed installing `v3.2.3` yet, it would still be missing `<package android:name="com.google.android.tts" />` in `AndroidManifest.xml`, `en-IN` Hinglish selection, `AudioFocus` ducking, emoji stripping, and the **Test voice** button.

---

## 7. Cross-App Dynamic Island State Machine

```mermaid
stateDiagram-v2
    [*] --> Hidden
    Hidden --> ActiveInApp: status != idle (in ANSH)
    ActiveInApp --> ActiveNative: User leaves ANSH (AppFront.inFront = false)
    ActiveNative --> ActiveInApp: User returns to ANSH (AppFront.inFront = true)
    ActiveInApp --> ReplyCooldown: status returns to idle
    ActiveNative --> ReplyCooldownNative: status returns to idle
    ReplyCooldown --> ReplyCooldownNative: User leaves ANSH
    ReplyCooldownNative --> ReplyCooldown: User returns to ANSH
    ReplyCooldown --> Hidden: 5s timer expires or Dismiss tapped
    ReplyCooldownNative --> Hidden: 5s native timer expires or Dismiss/Stop tapped
    ActiveInApp --> Hidden: Dismiss/Stop tapped
    ActiveNative --> Hidden: Stop tapped (cancels speech & task)
```

- **Window priority:** `TYPE_ACCESSIBILITY_OVERLAY` (if `JarvisAccessibilityService.instance != null`) → else `TYPE_APPLICATION_OVERLAY` (if `Settings.canDrawOverlays(ctx)`).
- **Cutout safety:** `LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES` (API 28+) + `status_bar_height` top offset.
- **Anti-loop protection:** `DynamicIslandOverlay.rect()` is appended to `JarvisAccessibilityService.ownOverlayRects()` so screenshots paint it out.

---

## 8. Screen Vision & Autonomous Phone Control

```mermaid
flowchart LR
    Q["User: 'See my screen' / 'Tap X'"] --> LLM["TS Brain (phone_task tool)"]
    LLM --> OP["NativeOperator.kt"]
    OP --> OBS["JarvisAccessibilityService: Screenshot + UI Node Tree"]
    OBS --> MASK["Mask own overlays (STOP, Blip, DynamicIsland)"]
    MASK --> VIS["Vision LLM (routed w/ failover)"]
    VIS --> ACT["Receipt-verified Action (tap / tap_xy / swipe / type / scroll)"]
    ACT --> CHK["Verify state / quiet window"]
    CHK -->|"More steps"| OBS
    CHK -->|"Done or STOP"| RES["Spoken & Island Result"]
```

- **Consequence tiers:** `look` (read-only screen check), `change` (tap/toggle/scroll/swipe/type), `external` (calls/sends/shares — asks confirmation), `critical` (payments/deletes/passwords/security — strictly guarded).
- **Password safety:** Password fields are flagged and skipped; never typed into or leaked.
- **Stale-action defense:** Every snapshot increments `screenGeneration`; gestures echo generation + selector + windowId and expire cleanly on screen change or `GESTURE_CALLBACK_TIMEOUT_MS` (5 s).

---

## 9. Auto-Updater & Signed CI/CD Pipeline

```mermaid
flowchart TD
    PUSH["git push origin main (ignores site/**, README.md)"] --> GHA["GitHub Actions: .github/workflows/release.yml"]
    GHA --> VER["Auto-bump version 3.2.<run_number> & versionCode"]
    VER --> CHK["npm run typecheck + eslint + build-android-update.test.mjs"]
    CHK --> KEY["Decode persistent signing keystore from GitHub Secrets"]
    KEY --> BLD["tauri android build --apk --target aarch64 (Rust + R8)"]
    BLD --> VFY["scripts/build-android-update.mjs (apksigner cert pin + SHA-256)"]
    VFY --> PUB["Publish GitHub Release v3.2.X (APK + android-update.json)"]
    PUB --> APP["Installed ANSH App (polls every 15 min / on launch)"]
    APP --> DL["Auto-download on Wi-Fi + SHA-256 + package/cert verify"]
    DL --> POP["UpdateDialog: 'New update is here!' -> 'Install now'"]
```

### 9.1 Signing & Secrets Contract
- **Persistent Keystore (outside repo):** `C:\Users\kumar\.ansh-signing\ansh-release.keystore` (`alias=ansh`, RSA-2048, PKCS12, valid 10,000 days).
- **GitHub Repository Secrets:** `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`.
- **Android Upgrade Rule:** Future updates must always be signed by this exact keystore. Without matching signatures, Android rejects in-place upgrades.

---

## 10. Security, Permissions & Storage Model

### 10.1 Key Android Permissions & Declarations (`AndroidManifest.xml`)
| Permission / Query | Purpose |
|---|---|
| `INTERNET` | LLM APIs, Groq Whisper STT, weather/search, GitHub auto-updater. |
| `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS` | Tap-to-talk, wake word foreground service, barge-in. |
| `CAMERA` | QR code PC pairing & preview hand-gesture controls. |
| `SYSTEM_ALERT_WINDOW` | Fallback cross-app STOP & Dynamic Island overlay when Accessibility is off. |
| `<queries> com.google.android.tts` + `TTS_SERVICE` | Package visibility on Android 11–16 so `PhonePlugin` binds Google Speech Services. |
| `<queries>` `LAUNCHER`, `SET_ALARM`, `SET_TIMER`, `INSERT`, `VIEW`, `DIAL`, `SENDTO`, `MEDIA_PLAY_FROM_SEARCH` | App discovery & one-step OS intents on API 30+. |
| `android:allowBackup="false"` | Prevents cloud backup of sensitive app state/keys. |

### 10.2 Credential & Data Storage
- **Android Keystore (`SecureSecretStore.kt`):** All API keys (`geminiKey`, `groqKey`, `vertexSaJson`, `openrouterKey`, `mistralKey`, `nvidiaKey`, `tavilyKey`, `keenableKey`, `telegramToken`). Hydrated into React memory on launch; never written to `localStorage`.
- **Local WebView Storage (`jarvis.*`):** Public preferences (`ttsVoice`, `speechLanguages`, `conversationMode`, `muted`, `wakeSensitivity`, `autoSwitchModels`, `updateChannel`, chat history, routines).
- **Internal Plugin Package Note:** Kotlin plugin package remains `com.jarvis.phone` while Android app ID is `com.ansh.ai` (keeps Rust/JNI bridges stable without breaking upgrades).

---

## 11. Repository Architecture Map

```text
d:\jarvis-main/
├── .github/workflows/
│   ├── release.yml                  # Automatic signed APK release & android-update.json
│   ├── ci.yml                       # core (Rust), android-foundation (Kotlin), test (Vitest)
│   └── build-apk.yml                # Manual debug APK workflow
├── scripts/
│   ├── build-android-update.mjs     # APK verifier, cert anchor & manifest generator
│   └── build-android-update.test.mjs
├── site/                            # ANSH matte-black + WebGL product site (instant APK DL)
│   ├── index.html                   # Hero, live mockup, features, 4-step setup
│   ├── style.css                    # Obsidian + amber theme & dot-matrix atmosphere
│   ├── set.js / stage.js / screens.js / talk.js
│   └── favicon.svg                  # Dot-matrix 'A' + amber dot icon
├── README.md                        # ANSH Mobile documentation (ansh-ai companion style)
├── ANSH_PRD_ARCHITECTURE.md         # This document
└── jarvis-studio-gui/
    ├── index.html                   # Viewport fit=cover, interactive-widget=resizes-content
    ├── core/                        # Rust core (WASM + Android JNI)
    ├── src/
    │   ├── ansh-theme.css           # Global bezel-less matte-black monochrome + amber theme
    │   ├── hud/                     # PhoneHome, DynamicIsland, VoiceOverlay, StandbyView
    │   ├── components/              # Settings, VoicePicker, UpdateDialog, AssistSheet
    │   ├── hooks/brain/             # useVoice, useStoredConfig, useChatTurns, useAppUpdate
    │   └── brain/
    │       ├── ask.ts / directCommands.ts / modelRanker.ts / quota.ts
    │       ├── formatting.ts        # Markdown/math/table/emoji speech sanitizer
    │       ├── requests/systemPrompt.ts
    │       ├── platform/            # stt.ts, webspeech.ts, wakeword.ts, bargeIn.ts, update.ts
    │       └── tools/definitions/phone.ts
    └── src-tauri/
        ├── tauri.conf.json          # productName: "ANSH", identifier: "com.ansh.ai"
        ├── capabilities/default.json
        ├── gen/android/             # MainActivity.kt, AndroidManifest.xml, build.gradle.kts
        └── tauri-plugin-phone/
            ├── build.rs / permissions/default.toml / src/*.rs
            └── android/src/main/java/
                ├── PhonePlugin.kt
                ├── DynamicIslandOverlay.kt
                ├── JarvisAccessibilityService.kt
                ├── NativeOperator.kt
                ├── WakeWordService.kt / WakePreRoll.kt
                ├── AppUpdates.kt / UpdateManifest.kt / AppFront.kt
                └── DirectActions.kt / DeviceLink.kt / TvAdb.kt / CastClient.kt
```

---

## 12. Recommended Next Fixes (Voice & Polish Roadmap)

1. **Fix `speechLanguages` default from `"en"` → `"en-hi"`:** Ensures Groq Whisper stops mangling Hindi/Hinglish into broken English out of the box (P0).
2. **Diagnose exact device TTS engine & voice state:** Capture what **Settings ▸ Voice** reports (`Connected to Google Speech Services` vs fallback engine, and result of **Test voice**) + whether issue is **mic/STT**, **wake word**, **robotic TTS**, or **silent output**.
3. **Train & bundle custom `"Hey Ansh"` ONNX wake-word model:** Replace legacy `"Hey Jarvis"` acoustic detector so hands-free wake triggers reliably on *"Hey Ansh"* (P1).
4. **Native background wake-to-Dynamic-Island trigger:** Pop `DynamicIslandOverlay` directly from `WakeWordService` when waking over another app, even before WebView resumes (P1).
5. **Streaming / chunked low-latency TTS:** Start speaking the first sentence while longer replies are still completing (P2).
6. **Optional Gemini Live API mode (parity with ANSH PC `ansh-ai`):** Full-duplex low-latency voice session over WebSocket on mobile when user supplies a Gemini key (P2).
7. **Sync `tauri.conf.json` metadata strings:** Update remaining Windows-only `shortDescription`/`longDescription`/`copyright` labels from JARVIS to ANSH (P3).

---

## 13. Verification & Release Summary

| Release | Commit | Key Changes | CI / Release Status |
|---|---|---|---|
| `v3.2.2` | `7090b72` | UI glitch fixes, bezel-less `100dvh`, fast STT/wake (`0.8 s`), savage Hinglish persona, persistent signing key & auto-updater pipeline. | Published (`54.08 MB` signed APK) |
| `v3.2.3` | `aa79546` | Cross-app native Dynamic Island (`DynamicIslandOverlay.kt`), Android 11+ Google TTS `<queries>`, Hinglish `en-IN`/`hi-IN` voice selection, `AudioFocus` ducking, emoji cleanup, `Test voice` button, *"See my screen"* prompt, README & all 5 CI test fixes. | **CI 3/3 Green** (`core`, `android-foundation`, `test`) · Published (`54.11 MB` signed APK) |
| Website | `d59d5dc` | Matte-black + amber redesign across `site/` (including WebGL 3D room), instant latest `.apk` download links, removed visible GitHub/Windows PC links, `paths-ignore` in `release.yml`. | Pushed to `main` |
