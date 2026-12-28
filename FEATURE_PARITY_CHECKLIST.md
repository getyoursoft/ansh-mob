# ANSH 4.0 — Feature Parity Checklist (React WebView → Kotlin Jetpack Compose)

Legend:
- **Native Ready** — Implemented in Kotlin/Compose with real backend/OS integration in `NativeMainActivity` (compile/device verification tracked separately).
- **Bridge Active** — Real Kotlin status/controls wired; deeper agent/tool UI still runs in `MainActivity` until Phase 3 TS→Kotlin port.
- **Legacy Only (Phase 3)** — Preserved in `MainActivity` + `src/brain/`; scheduled for Phase 3 Kotlin port before React/WebView deletion.

## 1. Screens & Surfaces

| Feature / Legacy File | Native Kotlin / Compose Module | Status | Notes |
|---|---|---|---|
| Home (`src/hud/PhoneHome.jsx`) | `features/home/HomeScreen.kt` | Native Ready | Dot-matrix ANSH header, greeting, real state orb, quick actions, recent chat preview, quick composer, switch-to-classic |
| Voice Conversation (`src/hud/VoiceOverlay.jsx`) | `features/voice/VoiceScreen.kt` | Native Ready | Live `SpeechRecognizer` + Google `TextToSpeech` + `AudioFocus` + Hinglish/Hindi/English + barge-in; Gemini Live full-duplex WebSocket is Phase 3 |
| Chat (`src/hud/HudApp.jsx`, `Markdown.jsx`, `CodeBlock.jsx`) | `features/chat/ChatScreen.kt` | Native Ready | Real multi-provider REST chat + failover (Gemini/Groq/OpenRouter/Mistral/NVIDIA), code block copy, save as artifact, `imePadding()`, auto-scroll |
| Memory (`src/components/AboutYou.jsx`, `memory`) | `features/memory/MemoryScreen.kt` | Native Ready | Search, category filter, add/edit/delete saved facts persisted in `AnshPreferences` and injected into LLM system prompt |
| Routines & Reminders (`MissionsWidget.jsx`, `LaterRemindersWidget.jsx`) | `features/routines/RoutinesScreen.kt` | Native Ready | Reads real `RoutineAlarms` & `ReminderAlarms` from device, quick Clock alarm/timer Android intents; mission/briefing editor is Phase 3 |
| Settings (`src/components/Settings.jsx`, `UpdateSettings.jsx`, `VoicePicker.jsx`) | `features/settings/SettingsScreen.kt` | Native Ready | Real Keystore API keys (Gemini, Groq, OpenRouter, Mistral, NVIDIA, Tavily), language, Dynamic Color + Dark/Light/System theme, notification prefs, permissions, `AppUpdates` check, classic UI switch |
| Standby Mode (`src/hud/StandbyView.jsx`) | `features/standby/StandbyScreen.kt` | Native Ready | Live clock (`LaunchedEffect`), real battery % (`BatteryManager`), upcoming alarm/routine cards, tap-to-talk orb |
| Artifacts (`src/components/Artifacts.jsx`) | `features/artifacts/ArtifactsScreen.kt` | Native Ready | Save snippets/notes from Chat, inspect, copy, Android `ACTION_SEND` share, delete |
| Automation & Dynamic Island (`DynamicIsland.jsx`, `AppControlGuide.jsx`) | `features/automation/AutomationScreen.kt` | Bridge Active | Real Accessibility/Overlay/NotificationListener/WakeWord status, Emergency STOP, live cross-app `DynamicIslandOverlay` test/clear |
| Multi-step Phone Operator (`phone_task` tool loop) | `NativeOperator.kt` + `JarvisAccessibilityService.kt` | Legacy Only (Phase 3) | Kotlin actuator exists; LLM planning loop still lives in `src/brain/` |
| PC Pairing & Remote Desktop (`DeviceLinkSettings.jsx`, `MobileRemotePC.jsx`, `QrScanner.jsx`) | `DeviceLink.kt`, `DeviceIdentityManager.kt` | Legacy Only (Phase 3) | Kotlin crypto/link backend preserved in plugin; Compose UI planned in Phase 3 |
| Android TV ADB & Casting (`CastDevicesGroup.jsx`) | `TvAdb.kt`, `CastClient.kt`, `CastDiscovery.kt` | Legacy Only (Phase 3) | Preserved in plugin; Compose UI planned in Phase 3 |
| MCP Servers (`McpSettings.jsx`) | `SecureSecretStore.kt` (`mcpToken_*`) | Legacy Only (Phase 3) | Preserved in `MainActivity` |
| Gesture Camera Controls (`GestureControls.jsx`) | `GestureCameraService.kt` | Legacy Only (Phase 3) | Preserved in plugin |
| Teach By Showing / Learn From Tasks / Self Test | `DemoRecorder.kt`, `SelfTestNight.kt` | Legacy Only (Phase 3) | Preserved in plugin |
| Onboarding (`MobileOnboarding.jsx`, `QuickStart.jsx`) | Settings + Home setup prompts | Legacy Only (Phase 3) | Dedicated Compose wizard planned in Phase 3 |

## 2. System Integration & Edge-to-Edge

| Requirement | Implementation | Status |
|---|---|---|
| Edge-to-edge rendering behind system bars | `enableEdgeToEdge()` + `core/systemui/EdgeToEdge.kt` | Native Ready |
| Transparent gesture navigation bar | `SystemBarStyle.dark/light(Color.TRANSPARENT)` + `navigationBarsPadding()` | Native Ready |
| Display cutout / notch / camera hole handling | `WindowInsets.safeDrawing` + `displayCutoutPadding()` | Native Ready |
| Keyboard / IME resize handling | `windowSoftInputMode="adjustResize"` + `imePadding()` | Native Ready |
| Material You Dynamic Color (Android 12+) + custom ANSH fallback | `core/theme/Theme.kt` + Settings toggle | Native Ready |
| Dark / Light / System theme support | `AnshThemeMode` in `AnshPreferences` + `Theme.kt` | Native Ready |
| Reduced motion respect | `AnshVoiceOrb` checks animator duration scale | Native Ready |
| Accessibility semantics & 48dp touch targets | `contentDescription`, `Modifier.sizeIn(minHeight = 48.dp)` | Native Ready |

## 3. Native Android Notification System

| Requirement | Implementation | Status |
|---|---|---|
| Notification channels + importance + Android 13+ permission check | `notifications/NotificationChannels.kt`, `AnshNotificationManager.kt` | Native Ready |
| Monochrome small notification icon (`#FFFFFF` on transparent) | `res/drawable/ic_stat_ansh.xml` | Native Ready |
| Notification accent color (`#F5A623`) | `NotificationTemplates.kt` | Native Ready |
| Collapsed & Expanded (`BigTextStyle`) layouts | `NotificationTemplates.assistantReply()` | Native Ready |
| `BigPictureStyle` (real Bitmap only, safe fallback) | `NotificationTemplates.pictureUpdate()` | Native Ready |
| `CallStyle` (API 31+, legitimate call states only) | `NotificationTemplates.callNotification()` | Native Ready (API hook; no fake calls) |
| Determinate & indeterminate progress + Cancel action | `NotificationTemplates.taskProgress()` | Native Ready |
| Real Actions (`Open`, `Dismiss`, `Mark as done`, `Cancel`) | `notifications/NotificationActions.kt` | Native Ready |
| Inline reply (`RemoteInput`) wired to real `ChatRepository` | `NotificationActions.ACTION_REPLY` (`goAsync()` + coroutine + reply update) | Native Ready |
| Duplicate action guard & grouping | `NOTIFICATION_GROUP_KEY`, processed reply dedupe set | Native Ready |

## 4. Security, Core & Preserved Infrastructure

| Component | Status | Notes |
|---|---|---|
| `applicationId = "com.ansh.ai"` & signing keystore | Preserved | Zero changes to `signingConfigs` or `allowBackup="false"` |
| Android Keystore encrypted API keys (`SecureSecretStore`) | Preserved + Bridged | Exposed via `AnshNativeFacade` without logging plaintext |
| Rust core JNI (`core_jni.rs` → `RustCore.kt`) | Preserved + Bridged | Wrapped by `com.ansh.ai.integration.RustBridge` |
| `WakeWordService` (`hey_jarvis.onnx` caveat documented) | Preserved + Bridged | Stop/status wired in `AutomationScreen` |
| `DynamicIslandOverlay` cross-app window | Preserved + Bridged | Updated `AppFront.kt` to include `NativeMainActivity` |
| `AppUpdates` GitHub Releases auto-updater | Preserved + Bridged | Updated `AppUpdates.kt` to include `NativeMainActivity` |
| React / Vite / WebView removal | Pending Phase 4 | Blocked safely until Phase 3 TS→Kotlin brain port & device tests finish |
