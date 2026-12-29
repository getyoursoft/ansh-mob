# ANSH Native Android UI — Complete Pages & Design Guide (`ui.md`)

> **Platform:** 100% Native **Kotlin + Jetpack Compose + Material 3** (`com.ansh.ai.NativeMainActivity`)
> **Android APK Status:** Zero React / Vite / WebView frontend bundled (`JS assets: 0`, `libjarvis_studio_gui_lib.so` Rust core included).
> **Version:** `1.0.0` (build `3020050`) · Release APK: `ansh.apk` built via GitHub Actions
> **Verified:** Native Compose (all 13 screens), pure Gemini Live (`Charon` default), 1s splash, Google login-first gate, `mastgamerz37@gmail.com` support, `JS/CSS assets: 0`, Dynamic Color default `false`.

---

## 1. Quick Count (Kitne Pages & Surfaces Hain)

| Category | Count | Details |
|---|---|---|
| **Native Compose Screens (Pages)** | **13** | All wired to real Kotlin/Rust/Keystore logic |
| **Bottom Navigation Tabs** | **5** | `Home`, `Chat`, `Voice`, `Memory`, `Routines` (bar shown on `Home`, `Chat`, `Memory`, `Routines`) |
| **Modal / Secondary Screens** | **9** | `Voice`, `Settings`, `Standby`, `Artifacts`, `Automation`, `Camera`, `Diagnostics`, `Devices`, `Auth` |
| **In-App Dialogs** | **3** | Tool Risk/Biometric Confirmation, Add Memory, New Routine |
| **Launcher App Shortcuts** | **3** | `Voice`, `Chat`, `Standby` (`res/xml/shortcuts.xml`) |
| **System Overlay Surfaces** | **1** | Cross-app **Dynamic Island** (`DynamicIslandOverlay.kt`) |
| **Notification Channels** | **5** | `ansh_assistant`, `ansh_replies`, `ansh_progress`, `ansh_alerts`, `ansh_calls` |
| **React / WebView Pages in Repo & APK** | **0** | `MainActivity.kt`, `activity_main.xml`, `jarvis-studio-gui/src/`, `public/`, `dist/`, React/Vite configs & deps completely removed |

---

## 2. Navigation Map

```mermaid
flowchart TD
    Launcher["App Icon / Assistant Gesture / Share / Dynamic Island"] --> Home["Home (startDestination)"]

    subgraph BottomBar["Bottom Navigation Bar (5 Tabs)"]
        Home
        Chat["Chat"]
        Voice["Voice (Full-Screen)"]
        Memory["Memory"]
        Routines["Routines"]
    end

    Home --> Artifacts["Artifacts (Header Icon)"]
    Home --> Standby["Standby Mode (Header Icon)"]
    Home --> Settings["Settings (Header Icon)"]
    Home --> Automation["Automation / Island & Screen (Tile)"]
    Home --> Camera["Camera Vision (Tile)"]
    Home --> Devices["PC & TV Devices (Tile)"]

    Automation --> Camera
    Automation --> Devices
    Settings --> Auth["Account / Google OAuth 2.0"]
    Settings --> Diagnostics["Device & Diagnostics"]
    Settings --> Devices
    Standby --> Voice
    Chat --> Voice
    Launcher -. "ACTION_ASSIST / Wake word" .-> Voice
    Launcher -. "ACTION_SEND (text/plain)" .-> Chat
    Launcher -. "Routine Alarm Tap" .-> Routines
```

**Transitions ([AnshNavHost.kt](jarvis-studio-gui/src-tauri/gen/android/app/src/main/java/com/ansh/ai/core/navigation/AnshNavHost.kt)):**
- Enter: `fadeIn(200 ms)` + `scaleIn(0.96f, spring)` + subtle horizontal slide (`it / 14`)
- Exit: `fadeOut(150 ms)` + `scaleOut(0.98f)`
- Pop Enter / Exit: `fadeIn(190 ms)` + `scaleIn(0.97f)` / `fadeOut(150 ms)` + horizontal slide out
- Predictive back gesture enabled (`android:enableOnBackInvokedCallback="true"` in `AndroidManifest.xml`).

---

## 3. All 13 Native Screens (Page-by-Page Breakdown)

| # | Screen | Route | File | Lines | Bottom Bar? | Main UI & Real Functionality |
|---|---|---|---|---:|---|---|
| 1 | **Home** | `home` | `features/home/HomeScreen.kt` | 332 | Yes | Brand pill, header icons (**Artifacts**, **Standby**, **Settings**), time-based greeting + status/battery subtitle, interactive **AnshVoiceOrb** (216 dp), 2×2 quick-action grid (**Island & Screen**, **Camera Vision**, **Set Timer**, **PC & TV Devices**), latest message card, composer pill + Mic FAB. |
| 2 | **Voice** | `voice` | `features/voice/VoiceScreen.kt` | 257 | No | Full-screen voice session with 8-state machine (`IDLE`, `LISTENING`, `TRANSCRIBING`, `THINKING`, `GENERATING_AUDIO`, `SPEAKING`, `INTERRUPTED`, `ERROR`), language chips (`Hinglish`, `Hindi`, `English (India)`), **AnshVoiceOrb** (188 dp), active STT/TTS engine + turn latency line, live partial transcript & recent 6 turns, **Mute**, **Speak / Stop (barge-in)**, and **Test TTS** controls. |
| 3 | **Chat** | `chat` | `features/chat/ChatScreen.kt` | 348 | Yes | Top bar with message count & **Clear history**, `LazyColumn` conversation bubbles, code blocks with **Copy** & **Save to Artifacts**, thinking indicator, IME-aware composer + Voice shortcut button. Backed by Keystore multi-provider failover (`Gemini`, `Groq`, `OpenRouter`, `Mistral`, `NVIDIA`). |
| 4 | **Memory** | `memory` | `features/memory/MemoryScreen.kt` | 191 | Yes | Search bar, categorized long-term context cards, **Delete** action, FAB opening **Add Memory** dialog. Persisted locally & injected into LLM system prompt. |
| 5 | **Routines** | `routines` | `features/routines/RoutinesScreen.kt` | 289 | Yes | Quick **15m Timer** & **Clock Alarms** tiles, scheduled routines list with time/next run/briefing chip & **Delete**, upcoming reminders list, FAB opening **New Routine** dialog (name, hour/min, weekday chips, daily briefing switch). Backed by real `RoutineAlarms.sync()` exact Android alarms. |
| 6 | **Settings** | `settings` | `features/settings/SettingsScreen.kt` | 437 | No | **Account** card (Google OAuth 2.0), **Voice & Language** (language chips, STT provider `Auto`/`Groq v3`/`Google`, auto-speak toggle, **Test TTS**, **Diagnostics**), **Security & Biometrics** (toggle + verify prompt), **Appearance** (Theme `Dark`/`Light`/`System` + Material You **Dynamic Color** toggle), **API Keys** (Keystore AES-256-GCM save/show/hide/delete for Gemini, Groq, OpenRouter, Mistral, NVIDIA, Tavily), **Notifications & Permissions** (allow mic/alerts, verify inline reply & progress notifications), **Updates** (signed GitHub Releases check/install, **App info**, **PC & TV** button), footer version & author. |
| 7 | **Standby** | `standby` | `features/standby/StandbyScreen.kt` | 192 | No | Minimal lock/desk clock mode: `ANSH STANDBY` pill, battery/charging badge, close button, minute-synced large digital clock + date, next routine & reminder cards, tap-to-speak **AnshVoiceOrb**. |
| 8 | **Artifacts** | `artifacts` | `features/artifacts/ArtifactsScreen.kt` | 108 | No | Saved code/text snippets from Chat with monospace scrollable preview, **Copy**, **Share**, and **Delete** buttons. |
| 9 | **Automation (Island & Screen)** | `automation` | `features/automation/AutomationScreen.kt` | 291 | No | **Emergency STOP** button (halts voice, screen share, accessibility & island), **MediaProjection screen share** (Start/Analyze/Stop + Camera button), **Verified device actions** (Torch On/Off, Play/Pause, DND confirm, Wi-Fi Panel, Lock confirm), **Dynamic Island preview** toggle, **Accessibility** status + read screen summary (password fields excluded), **Display over other apps**, **Notification access**, **Wake-word service** status/stop, **PC & TV** link. |
| 10 | **Camera Vision** | `camera` | `features/camera/CameraAssistantScreen.kt` | 289 | No | Explicit user-activated **CameraX** preview (runs only while open), front/rear switch, torch toggle (rear only), question input, **Capture & Analyze** button (ML Kit OCR + Gemini Vision explanation). Never captures in background or writes photos to disk. |
| 11 | **Diagnostics** | `diagnostics` | `features/diagnostics/DeviceDiagnosticsScreen.kt` | 160 | No | **Test TTS** & **Test Biometric** actions, live voice engine latency metrics (STT/LLM/TTS first audio/total turn), public Android device info sections (`DeviceInfoProvider`), **Android capability transparency** matrix from `AnshToolRegistry` (`Direct`, `Confirm`, `System Settings`, `OS Restricted`). |
| 12 | **PC & TV Devices** | `devices` | `features/devices/DevicesScreen.kt` | 299 | No | **Android TV Remote** over Wi-Fi ADB `:5555` (D-pad Up/Down/Left/Right/OK, Back, Home, Play/Pause, Power, Vol ±, Mute — strictly allowlisted keyevents), **Find TVs** mDNS Cast scan (`CastDiscovery`), tappable discovered Cast list, **Windows PC Wake-on-LAN** (MAC + optional LAN IP → UDP magic packet via `WakeOnLan`). |
| 13 | **Account (Auth)** | `auth` | `features/auth/AuthScreen.kt` | 306 | No | **Google OAuth 2.0 only** (Android Credential Manager → Vercel PostgreSQL backend, isolated Keystore session store). Shows **Continue with Google**, loading/error states, signed-in verified profile, **Logout**, and **Logout all devices**. No WhatsApp/SMS OTP, no Firebase, no WebView. |

All 13 screen files live under:
`jarvis-studio-gui/src-tauri/gen/android/app/src/main/java/com/ansh/ai/features/`

---

## 4. Dialogs, Overlays & System Surfaces

### In-App Dialogs
1. **Tool Confirmation Dialog** (`AnshNavHost.kt`) — triggered for `MEDIUM`/`HIGH` risk tools (`DND`, `Vibrate`, `Brightness`, `Lock Screen`); enforces `BiometricPrompt` when biometric lock is ON for `HIGH` risk.
2. **Add Memory Dialog** (`MemoryScreen.kt`) — category + note text.
3. **New Routine Dialog** (`RoutinesScreen.kt`) — name, 24h hour/minute, Sun–Sat weekday chips, daily briefing switch.

### System Overlays & Notifications
- **Cross-App Dynamic Island** (`tauri-plugin-phone/.../DynamicIslandOverlay.kt`) — floating pill/expanded HUD over other apps (`TYPE_ACCESSIBILITY_OVERLAY` or `TYPE_APPLICATION_OVERLAY`); tapping it opens `com.ansh.ai.NativeMainActivity`.
- **MediaProjection Screen Share Notification** (`platform/screen/ScreenShareService.kt`) — persistent foreground notification with **Stop Sharing** action (Android 14+ compliant).
- **Rich Native Notifications** (`notifications/NotificationTemplates.kt` & `NotificationActions.kt`) — collapsed, `BigTextStyle`, `BigPictureStyle`, `CallStyle` (real call states only), progress bar + Cancel, `RemoteInput` inline reply (`FLAG_MUTABLE` on API 31+), monochrome dot-matrix icon (`ic_stat_ansh.xml`).
- **5 Notification Channels** (`NotificationChannels.kt`):
  - `ansh_assistant` (Default) — summaries, reminders, quick actions
  - `ansh_replies` (High) — AI responses with inline reply
  - `ansh_progress` (Low, no badge) — downloads & background tasks
  - `ansh_alerts` (Default) — rich alerts & images
  - `ansh_calls` (High) — incoming/ongoing calls only
- **Launcher Shortcuts** (`res/xml/shortcuts.xml`) — long-press ANSH icon for **Voice**, **Chat**, or **Standby** (extra `com.ansh.ai.EXTRA_ROUTE`).

---

## 5. Reusable Compose Components (`AnshComponents.kt`)

File: `jarvis-studio-gui/src-tauri/gen/android/app/src/main/java/com/ansh/ai/core/components/AnshComponents.kt`

| Component | Purpose & Optimization |
|---|---|
| `AnshSurfaceCard` | Rounded `22.dp` container with subtle `1.dp` outline variant border and optional click ripple. |
| `AnshSectionLabel` | Small uppercase/medium section heading for Settings, Automation, Devices, Routines. |
| `AnshTopBar` | Edge-to-edge top bar (`statusBarsPadding` + `displayCutoutPadding`), circular back button (`44.dp`), title/subtitle, optional trailing slot. |
| `AnshBrandPill` | Dot indicator (`primary` when active) + `ANSH` label. |
| `AnshStatusChip` | Pill badge (`AnshSuccess` tint when active). |
| `AnshVoiceOrb` | State-driven voice orb with 2 outer rings + matte sphere + 7 RMS-reactive waveform bars; uses **`drawWithCache`** (zero per-frame `Brush` allocation at 120 Hz) and respects OS `ANIMATOR_DURATION_SCALE` reduced-motion. |
| `AnshBottomBar` | 5-tab pill navigation bar (`navigationBarsPadding` + `displayCutoutPadding`) with spring **`animateColorAsState`** selection highlight. |
| `AnshActionTile` | Rounded `18.dp` min-height `56.dp` quick-action tile with icon + label. |

---

## 6. Design System Tokens

### Colors (`core/theme/Color.kt` & `res/values/colors.xml`)
- **Dark Theme (default):**
  - Background (Obsidian): `#101114`
  - Surface: `#1A1C21`
  - Elevated Surface (`surfaceVariant` / `surfaceContainerHighest`): `#292C33`
  - Primary Accent (Amber): `#F5A623` (container `#3A2B11`)
  - Secondary Accent (Lavender): `#B9A7FF` (container `#2A2540`)
  - Primary Text: `#DCE3EA`
  - Secondary Text: `#A7A9B0`
  - Outline: `#353841`
  - Success: `#34C77B` · Warning: `#F5A623` · Error: `#FF6B6B` (container `#3B1A1D`)
- **Light Theme fallback:** Background `#F6F6F8`, Surface `#FFFFFF`, Elevated `#ECEDF1`, Accent `#B86E00`, Secondary `#5D46B8`, Text `#121317`.
- **Material You Dynamic Color:** **ON by default** on Android 12+ (`API 31+`) in `AnshPreferences.kt`; falls back cleanly to ANSH custom palette when toggled OFF or on Android 7–11.

### Typography (`core/theme/Type.kt`)
- Sans-serif scale: `displaySmall` `36sp`, `headlineLarge` `28sp`, `headlineSmall` `22sp`, `titleLarge` `18sp`, `titleMedium` `16sp`, `bodyLarge` `16sp`, `bodyMedium` `14sp`, `bodySmall` `12sp`, `labelLarge` `14sp`, `labelMedium` `12sp`.
- Monospace meta labels: `labelSmall` `11sp` (`0.6sp` tracking).

### Shapes (`core/theme/Theme.kt`) & System UI (`core/systemui/EdgeToEdge.kt`)
- Corner radii: `extraSmall` `8.dp`, `small` `12.dp`, `medium` `18.dp`, `large` `24.dp`, `extraLarge` `32.dp`.
- True edge-to-edge transparent status bar & gesture navigation bar, `shortEdges` display cutout mode (`API 28+`), contrast scrim disabled (`API 29+`), `adjustResize` + `imePadding()` for keyboard handling.

---

## 7. Performance & Verification Notes (Honest Status)

- **Main-thread optimizations applied (`AnshViewModel.kt`):** Only lightweight scalar prefs (`themeMode`, `dynamicColor`, `userName`, etc.) load synchronously on cold launch; Keystore lookups, JSON stores, routines/reminders, `DeviceInfoProvider`, `AppUpdates`, and `RustBridge` hydrate off the main thread on `Dispatchers.IO`.
- **APK verification (local `app-arm64-debug.apk`, `280.6 MB` unstripped):** `JS assets in APK: 0`, `lib/arm64-v8a/libjarvis_studio_gui_lib.so` present.
- **P0 cold-launch crash fix (`2a4178d`):** Fixed `AnshDestination.bottomNav` sealed-class `<clinit>` `NullPointerException` caught on real USB device (`M2103K19I` running `v3.2.10`) by switching `bottomNav` to `by lazy { ... }`.
- **Not yet verified on device:** `app-arm64-debug.apk` (`2a4178d`) has been built and verified structurally on disk, but not yet installed & launch-tested on the phone after USB disconnected.
- **Known remaining gaps:**
  - Bundled `hey_jarvis.onnx` wake-word model still matches `"Hey Jarvis"` phonemes (not `"Hey Ansh"`).
  - Full PC QR pairing & live remote-screen touch control remain in the legacy desktop/TS stack (`DevicesScreen.kt` currently covers Cast discovery, TV ADB remote, and Wake-on-LAN).
  - `jarvis-studio-gui/src/` (React) remains in the repo solely for Windows desktop Tauri builds and repo contract tests.
