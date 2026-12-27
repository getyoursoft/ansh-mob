<div align="center">

# ⚡ ANSH Mobile — Your Own AI Friend
### Autonomous Android Voice Assistant • Dynamic Island HUD • Real-Time Google TTS • Auto-Updater
**Created & Developed by [Anshu Dubey](https://getyoursoft.vercel.app)**

[![Platform](https://img.shields.io/badge/Platform-Android%207.0%2B%20(arm64)-brightgreen.svg)](https://github.com/mastgamerz37-ux/ansh-mob/releases/latest)
[![Auto-Updater](https://img.shields.io/badge/Auto--Updater-Enabled-brightgreen.svg)](https://github.com/mastgamerz37-ux/ansh-mob/releases)
[![PC Companion](https://img.shields.io/badge/PC%20Companion-ansh--ai-blue.svg)](https://github.com/mastgamerz37-ux/ansh-ai)
[![Website](https://img.shields.io/badge/Website-getyoursoft.vercel.app-black.svg)](https://getyoursoft.vercel.app)

> 🌐 **Website & PC App:** [https://getyoursoft.vercel.app](https://getyoursoft.vercel.app)
> 💻 **Windows / Desktop Companion:** [mastgamerz37-ux/ansh-ai](https://github.com/mastgamerz37-ux/ansh-ai)

</div>

---

## 🌟 What is ANSH Mobile?

**ANSH Mobile** (`com.ansh.ai`) is the Android companion to **[ANSH PC](https://github.com/mastgamerz37-ux/ansh-ai)** — a fast, matte-black, bezel-less personal AI assistant that **hears, speaks naturally in Hinglish/Hindi/English, remembers you, controls your phone & Smart TV, and updates itself automatically from GitHub**.

---

## 🚀 Key Features

| Feature | Description |
|---|---|
| 🎙️ **Fast Voice & Wake Word** | Say *"Hey Ansh"* or tap the obsidian voice orb. Tuned 0.8 s end-of-speech detection for instant, snappy turns. |
| 🔊 **Smooth Google TTS + Gemini Neural** | Connects directly to **Google Speech Services** (`com.google.android.tts`) for instant, natural Hindi/Hinglish/English with audio ducking and optional **Google Gemini Neural TTS** voices. Includes a built-in **Test voice** button in Settings. |
| 🏝️ **Dynamic Island & Standby Mode** | Event-driven floating notch pill & live answer card that appears only when active and auto-hides after 5 seconds, plus an ambient lock-screen Standby dock. |
| 😎 **Sharp Hinglish Personality** | Witty, confident, playfully savage best-friend tone in Hinglish, Hindi, or English — zero robotic corporate fluff. |
| 📱 **Native Phone Automation** | Opens apps, toggles torch/volume/brightness/DND, sets alarms/timers/reminders, calls/messages contacts, reads notifications, and runs multi-step phone tasks with a floating **STOP** button. |
| 📺 **Smart TV & Remote PC Control** | Pairs with your **[ANSH Windows PC](https://github.com/mastgamerz37-ux/ansh-ai)** (via QR/Tailscale) and Android TVs for voice & visual control, casting, and routine sync. |
| 🔄 **Automatic In-App Updates** | Every push to `main` builds a signed arm64 release APK and publishes `android-update.json`. The app checks every 15 min / on launch, auto-downloads on Wi-Fi, and pops up **"New update is here! → Install now"**. |
| ⚡ **Auto Model Failover** | Automatically rotates past spent/rate-limited models & keys across Gemini, Groq, OpenRouter, NVIDIA, and Mistral — with manual quota reset in Settings. |

---

## 📦 Download & Install

1. Download the latest signed release APK directly on your phone:
   👉 **[Download Latest ANSH APK](https://github.com/mastgamerz37-ux/ansh-mob/releases/latest)**
2. Open the downloaded `.apk` and install it.
3. **Android 13–16 Accessibility Unlock (one-time):**
   If Android shows *"For your security, this setting is currently unavailable"*:
   - Open **Settings ▸ Apps ▸ ANSH**
   - Tap **`⋮`** (top-right) ▸ **Allow restricted settings** → confirm PIN/biometric
   - Go back to **Accessibility ▸ ANSH** and turn it on.
4. **Google TTS Check:** Go to **Settings ▸ Voice** inside ANSH and tap **Test voice**. Install/enable *Speech Services by Google* from the Play Store if it isn't selected yet.

---

## 🔑 Initial Setup Inside ANSH

Open **Settings ▸ API Keys** and add your free keys:
1. **Groq API Key** — [console.groq.com/keys](https://console.groq.com/keys) (ultra-fast Whisper voice-to-text & fast chat)
2. **Gemini API Key** — [aistudio.google.com/app/apikey](https://aistudio.google.com/app/apikey) (smart reasoning, web grounding & optional Gemini Neural TTS)

---

## 🛠️ Project Structure

```text
ansh-mob/
├── jarvis-studio-gui/
│   ├── src/
│   │   ├── hud/                 # PhoneHome, DynamicIsland, VoiceOverlay, StandbyView
│   │   ├── components/          # Settings, VoicePicker, UpdateDialog, QuickControls
│   │   ├── brain/               # Persona, routing/failover, STT, TTS, tools, memory
│   │   └── ansh-theme.css       # Bezel-less matte-black + amber responsive theme
│   ├── core/                    # Rust core compiled to WASM & Android JNI
│   └── src-tauri/
│       ├── gen/android/         # Tauri Android host (com.ansh.ai, AndroidManifest.xml)
│       └── tauri-plugin-phone/  # Native Kotlin plugin (Google TTS, Wake, Updater, A11y)
├── scripts/
│   └── build-android-update.mjs # Signed APK verifier & android-update.json generator
└── .github/workflows/
    └── release.yml              # Automatic signed release APK & GitHub Release CI
```

---

## 🔄 Automatic Release Pipeline

Pushing to `main` automatically runs [`.github/workflows/release.yml`](.github/workflows/release.yml):
1. Runs `typecheck`, `eslint`, and manifest tests.
2. Auto-bumps version (`3.2.<run_number>`) and Android `versionCode`.
3. Builds & signs the arm64 release APK using the repository's persistent signing secrets (`ANDROID_KEYSTORE_BASE64`, `ANDROID_KEY_ALIAS`, `ANDROID_KEYSTORE_PASSWORD`).
4. Verifies certificate identity and generates `android-update.json`.
5. Publishes a GitHub Release — triggering the in-app **`"New update is here! → Install now"`** prompt on installed phones.

---

## 👤 Author & Ecosystem

- **Lead Developer:** **Anshu Dubey**
- **Website:** [https://getyoursoft.vercel.app](https://getyoursoft.vercel.app)
- **GitHub:** [@mastgamerz37-ux](https://github.com/mastgamerz37-ux)
- **Android App:** [mastgamerz37-ux/ansh-mob](https://github.com/mastgamerz37-ux/ansh-mob)
- **PC Companion:** [mastgamerz37-ux/ansh-ai](https://github.com/mastgamerz37-ux/ansh-ai)

---

## 📄 License

This project is licensed under the **MIT License**.
