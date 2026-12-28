# ANSH 4.0 — Native Android Architecture

## 1. High-Level Architecture (Incremental Coexistence → Pure Native)

```mermaid
flowchart TD
    subgraph UI["com.ansh.ai (Jetpack Compose + Material 3)"]
        NA["NativeMainActivity (Edge-to-Edge)"]
        NAV["AnshNavHost (9 Screens)"]
        VM["AnshViewModel (StateFlow / SharedFlow)"]
        THEME["AnshTheme (Dynamic Color + ANSH Palette)"]
        NOTIF["AnshNotificationManager + Templates + RemoteInput"]
    end

    subgraph DATA["Data & Platform Layer (com.ansh.ai)"]
        REPOS["Repositories: Chat, SecretKey, DeviceStatus, Schedule"]
        PREFS["AnshPreferences (SharedPreferences)"]
        VOICE["VoiceEngine (SpeechRecognizer + Google TTS + AudioFocus)"]
        BRIDGE["RustBridge"]
    end

    subgraph PLUGIN["com.jarvis.phone (tauri-plugin-phone)"]
        FACADE["AnshNativeFacade (public API)"]
        SEC["SecureSecretStore (Android Keystore AES-GCM)"]
        UPD["AppUpdates (WorkManager + PackageInstaller)"]
        ISLAND["DynamicIslandOverlay (TYPE_ACCESSIBILITY / APPLICATION_OVERLAY)"]
        A11Y["JarvisAccessibilityService + NativeOperator"]
        WAKE["WakeWordService + RoutineAlarms + ReminderAlarms"]
        RUSTKT["RustCore (JNI)"]
    end

    subgraph CORE["Rust Core (libjarvis_studio_gui_lib.so)"]
        JNI["core_jni.rs"]
        DEC["jarvis-core (routing, schedule, policy, language, memory)"]
    end

    subgraph LEGACY["Coexisting Legacy Host (Removed in Phase 4)"]
        MA["MainActivity (TauriActivity + WebView)"]
        BRAIN["src/brain/ (301 TS/JS files: Gemini Live, MCP, Agent Loop)"]
    end

    NA --> THEME --> NAV --> VM
    VM --> REPOS
    VM --> VOICE
    VM --> NOTIF
    REPOS --> PREFS
    REPOS --> BRIDGE --> RUSTKT --> JNI --> DEC
    REPOS --> FACADE
    FACADE --> SEC
    FACADE --> UPD
    FACADE --> ISLAND
    FACADE --> A11Y
    FACADE --> WAKE
    NOTIF --> REPOS
    MA -.-> BRAIN
    BRAIN -.-> RUSTKT
```

## 2. Package Layout (`jarvis-studio-gui/src-tauri/gen/android/app/src/main/java/com/ansh/ai/`)

```text
com/ansh/ai/
├── MainActivity.kt                    # Existing Tauri WebView host (coexists until Phase 4)
├── NativeMainActivity.kt              # Jetpack Compose edge-to-edge host
├── core/
│   ├── theme/
│   │   ├── Color.kt                   # ANSH palette + semantic dark/light ColorSchemes
│   │   ├── Type.kt                    # Material 3 Expressive Roboto typography scale
│   │   └── Theme.kt                   # Dynamic Color (API 31+) toggle + ANSH fallback
│   ├── systemui/
│   │   └── EdgeToEdge.kt              # Transparent status/gesture bars + cutout helpers
│   ├── navigation/
│   │   ├── AnshDestinations.kt        # Route definitions + bottom nav metadata
│   │   └── AnshNavHost.kt             # Animated Compose navigation graph
│   └── components/
│       └── AnshComponents.kt          # AnshVoiceOrb, AnshSurfaceCard, AnshTopBar, AnshBottomBar
├── integration/
│   └── RustBridge.kt                  # Safe wrapper around com.jarvis.phone.RustCore
├── data/
│   ├── models/AnshModels.kt           # Immutable UI & domain state classes
│   ├── preferences/AnshPreferences.kt # Theme, language, chat, memory, artifacts persistence
│   └── repository/AnshRepositories.kt # Real Keystore, OS status, alarms, multi-provider LLM REST
├── platform/
│   └── VoiceEngine.kt                 # SpeechRecognizer + Google TTS + AudioFocus + barge-in
├── notifications/
│   ├── NotificationChannels.kt        # 5 semantic channels + importance config
│   ├── NotificationTemplates.kt       # Collapsed, BigText, BigPicture, CallStyle, Progress, RemoteInput
│   ├── NotificationActions.kt         # BroadcastReceiver (inline reply, dismiss, done, cancel)
│   └── AnshNotificationManager.kt     # API 33+ permission checks, grouping, posting/canceling
├── viewmodel/
│   └── AnshViewModel.kt               # Single lifecycle-aware state owner (StateFlow/SharedFlow)
└── features/
    ├── home/HomeScreen.kt
    ├── voice/VoiceScreen.kt
    ├── chat/ChatScreen.kt
    ├── memory/MemoryScreen.kt
    ├── routines/RoutinesScreen.kt
    ├── settings/SettingsScreen.kt
    ├── standby/StandbyScreen.kt
    ├── artifacts/ArtifactsScreen.kt
    └── automation/AutomationScreen.kt
```

## 3. Design Tokens (`core/theme/Color.kt`)

| Token | Hex | Role |
|---|---|---|
| Primary Background | `#101114` | Root canvas (`windowBackground`, splash, edge-to-edge fill) |
| Surface | `#1A1C21` | Cards, bottom bar, input shells |
| Elevated Surface | `#292C33` | Active pills, chips, dialogs, pressed containers |
| Primary Accent | `#F5A623` | Active voice states, primary interactive highlights, notification accent |
| Secondary Accent | `#B9A7FF` | Context, memory, subtle secondary highlights |
| Primary Text | `#F5F5F5` | Headings and body copy |
| Secondary Text | `#A7A9B0` | Captions, metadata, timestamps |

## 4. State Flow & Threading Guarantees

- **Main Thread:** Compose rendering, `enableEdgeToEdge()`, `SpeechRecognizer` / `TextToSpeech` control callbacks only.
- **`Dispatchers.IO`:** `HttpURLConnection` REST calls (Gemini, Groq, OpenRouter, Mistral, NVIDIA), `RustBridge` JNI invocations, `SecureSecretStore` Keystore crypto, `SharedPreferences` commits inside `BroadcastReceiver.goAsync()`.
- **Voice State Ownership:** `VoiceEngine` exposes an immutable `StateFlow<VoiceSnapshot>` (`Idle`, `Listening`, `Processing`, `Speaking`, `Muted`, `Error`). `AnshVoiceOrb` and `VoiceScreen` animate strictly from this state, never from decorative timers.
- **No Duplicate Overlays:** `AppFront.kt` recognizes both `MainActivity` and `NativeMainActivity`, ensuring `DynamicIslandOverlay` hides automatically while either ANSH UI is resumed and reappears over other apps when active or within the 5 s post-reply window.

## 5. Security Model

- All API keys live strictly in Android Keystore (`AES/GCM/NoPadding`, `SecureSecretStore` inside `com.jarvis.phone`).
- `AnshNativeFacade` exposes `isSecretConfigured`, `saveSecret`, `deleteSecret`, and in-memory-only `getSecret` for provider HTTPS calls. Plaintext secrets are never persisted in `SharedPreferences`, never logged, and never shown inside notification contents.
- `NotificationActions` receiver is `android:exported="false"`, validates action extras, and deduplicates reply tokens.
- `allowBackup="false"` remains intact in `AndroidManifest.xml`.
