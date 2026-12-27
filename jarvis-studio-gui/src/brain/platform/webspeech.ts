/* Web Speech TTS — ANDROID FORK (Milestone 1B).
 *
 * Speaks JARVIS's replies using the WebView's SpeechSynthesis API, which on Android
 * is backed by the device's native TextToSpeech engine. This gives real on-device
 * spoken output with no custom Kotlin plugin. (A dedicated TextToSpeech plugin can
 * replace this later for finer voice control; the interface is the same.)
 *
 * Implements platform/index.ts `TextToSpeech`. `speak()` resolves when the utterance
 * finishes, errors, or a length-based safety timeout fires (so the caller's
 * "speaking" status can never get stuck — e.g. in a headless browser with no voices).
 */

import { invoke } from "@tauri-apps/api/core";
import type { TextToSpeech } from "./index";
import { inTauri, platformFetch } from "../tools/httpClient";
import { speechText } from "../formatting";

function synth(): SpeechSynthesis | null {
  return typeof window !== "undefined" && "speechSynthesis" in window
    ? window.speechSynthesis
    : null;
}

/** Realistic Google Gemini Neural TTS voices (used when a Gemini API key is saved). */
export const GEMINI_TTS_VOICES = [
  { id: "gemini:Charon", name: "Charon", desc: "Calm, warm male (default)" },
  { id: "gemini:Puck", name: "Puck", desc: "Friendly, natural conversational" },
  { id: "gemini:Orus", name: "Orus", desc: "Clear, confident male" },
  { id: "gemini:Fenrir", name: "Fenrir", desc: "Deep, smooth male" },
  { id: "gemini:Kore", name: "Kore", desc: "Clear, natural female" },
  { id: "gemini:Aoede", name: "Aoede", desc: "Warm, expressive female" },
] as const;

const GEMINI_TTS_MODEL = "gemini-2.5-flash-preview-tts";
const GEMINI_TTS_URL = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_TTS_MODEL}:generateContent`;
const DEFAULT_GEMINI_VOICE = "Charon";

/** The voice chosen in Settings, by its exact name; "" lets ANSH pick the best
 *  available voice (Google Gemini Neural TTS first when a Gemini key exists,
 *  then the highest-quality Google/Natural device or browser voice). */
let voiceName = "";
export function setSpeechVoice(name: string): void {
  voiceName = typeof name === "string" ? name : "";
}

/** Gemini API keys used for Google Neural TTS (never logged, sent only to Google). */
let geminiKeys: string[] = [];
const geminiKeyCooldown = new Map<number, number>();
export function setSpeechGeminiKeys(keys: string[]): void {
  geminiKeys = Array.isArray(keys) ? keys.filter((k) => typeof k === "string" && k.trim()) : [];
  geminiKeyCooldown.clear();
}

let activeAudio: HTMLAudioElement | null = null;
let activeAudioUrl: string | null = null;
let activeFetchAbort: AbortController | null = null;

function stopActiveAudio(): void {
  if (activeFetchAbort) {
    try {
      activeFetchAbort.abort();
    } catch {
      /* ignore */
    }
    activeFetchAbort = null;
  }
  if (activeAudio) {
    try {
      activeAudio.pause();
      activeAudio.src = "";
    } catch {
      /* ignore */
    }
    activeAudio = null;
  }
  if (activeAudioUrl) {
    try {
      URL.revokeObjectURL(activeAudioUrl);
    } catch {
      /* ignore */
    }
    activeAudioUrl = null;
  }
}

/** Convert base64 raw 16-bit signed mono PCM (Gemini's audio/L16) into a WAV Blob URL. */
function pcmBase64ToWavUrl(base64: string, sampleRate = 24000): string | null {
  try {
    const bin = atob(base64);
    const pcmLen = bin.length;
    const buf = new ArrayBuffer(44 + pcmLen);
    const view = new DataView(buf);
    const writeStr = (off: number, s: string) => {
      for (let i = 0; i < s.length; i++) view.setUint8(off + i, s.charCodeAt(i));
    };
    writeStr(0, "RIFF");
    view.setUint32(4, 36 + pcmLen, true);
    writeStr(8, "WAVE");
    writeStr(12, "fmt ");
    view.setUint32(16, 16, true); // PCM chunk size
    view.setUint16(20, 1, true); // linear PCM
    view.setUint16(22, 1, true); // mono
    view.setUint32(24, sampleRate, true);
    view.setUint32(28, sampleRate * 2, true); // byte rate
    view.setUint16(32, 2, true); // block align
    view.setUint16(34, 16, true); // bits per sample
    writeStr(36, "data");
    view.setUint32(40, pcmLen, true);
    const out = new Uint8Array(buf, 44);
    for (let i = 0; i < pcmLen; i++) out[i] = bin.charCodeAt(i);
    return URL.createObjectURL(new Blob([buf], { type: "audio/wav" }));
  } catch {
    return null;
  }
}

/** Parse sample rate from mimeType like "audio/L16;codec=pcm;rate=24000". */
function sampleRateFromMime(mime?: string): number {
  const m = /rate=(\d+)/i.exec(mime || "");
  const r = m ? Number(m[1]) : 24000;
  return Number.isFinite(r) && r >= 8000 && r <= 48000 ? r : 24000;
}

/** Speak using Google Gemini Neural TTS (with automatic key rotation on quota 429).
 *  Returns true if it played cleanly, false to fall back seamlessly to Google/local TTS. */
async function speakWithGeminiTTS(text: string, mine: number): Promise<boolean> {
  if (!geminiKeys.length || typeof Audio === "undefined") return false;
  // Cap single TTS utterance length so speech starts fast and preserves quota.
  if (text.length > 900) return false;
  const chosenGemini = voiceName.startsWith("gemini:")
    ? voiceName.slice("gemini:".length).trim()
    : DEFAULT_GEMINI_VOICE;
  // If user explicitly picked a non-Gemini local voice, respect it.
  if (voiceName && !voiceName.startsWith("gemini:")) return false;

  const now = Date.now();
  for (let i = 0; i < geminiKeys.length; i++) {
    if (mine !== generation) return false;
    const cool = geminiKeyCooldown.get(i) ?? 0;
    if (cool > now) continue;

    const ctl = new AbortController();
    activeFetchAbort = ctl;
    const timer = setTimeout(() => ctl.abort(), 4_500);
    try {
      const res = await platformFetch()(GEMINI_TTS_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": geminiKeys[i]!,
        },
        body: JSON.stringify({
          contents: [{ parts: [{ text }] }],
          generationConfig: {
            responseModalities: ["AUDIO"],
            speechConfig: {
              voiceConfig: {
                prebuiltVoiceConfig: { voiceName: chosenGemini || DEFAULT_GEMINI_VOICE },
              },
            },
          },
        }),
        signal: ctl.signal,
      });
      clearTimeout(timer);
      if (activeFetchAbort === ctl) activeFetchAbort = null;
      if (mine !== generation) return false;

      if (!res.ok) {
        // Rotate past spent/failing keys for 5m so voice never stalls or burns quota.
        geminiKeyCooldown.set(i, Date.now() + 5 * 60_000);
        continue;
      }
      const data = (await res.json()) as {
        candidates?: Array<{
          content?: { parts?: Array<{ inlineData?: { data?: string; mimeType?: string } }> };
        }>;
      };
      const inline = data?.candidates?.[0]?.content?.parts?.find((p) => p.inlineData?.data)
        ?.inlineData;
      if (!inline?.data) continue;

      const mime = inline.mimeType || "audio/L16;rate=24000";
      const url = /wav|mp3|ogg|mpeg|webm/i.test(mime)
        ? `data:${mime};base64,${inline.data}`
        : pcmBase64ToWavUrl(inline.data, sampleRateFromMime(mime));
      if (!url) continue;

      const played = await new Promise<boolean>((resolve) => {
        const audio = new Audio(url);
        activeAudio = audio;
        activeAudioUrl = url.startsWith("blob:") ? url : null;
        let done = false;
        const finish = (ok: boolean) => {
          if (done) return;
          done = true;
          clearTimeout(safety);
          stopActiveAudio();
          resolve(ok);
        };
        const safety = setTimeout(() => finish(true), estimateMs(text));
        audio.onended = () => finish(true);
        audio.onerror = () => finish(false);
        audio.play().catch(() => finish(false));
      });
      return played && mine === generation;
    } catch {
      clearTimeout(timer);
      if (activeFetchAbort === ctl) activeFetchAbort = null;
    }
  }
  return false;
}

/** Detect script/language so Hindi & Hinglish get a matching Google/Indian voice. */
const HINGLISH_HINT =
  /\b(hai|hain|karo|karna|nahi|nahin|kya|mera|meri|mere|aap|aapka|tum|aur|bhi|yeh|ye|woh|wo|acha|achha|accha|bhai|thik|theek|hoga|hogi|ho\s+gaya|chalo|batao|sunao|yaar|bilkul|abhi|kal|aaj|boss|arre|arey|scene|samjha|samjhi|bol|suno|dekho|kuch|bahut|zyada|thoda|kyu|kyun|kaise|kahan)\b/i;

function detectSpeechLang(text: string): "hi-IN" | "en-IN" | "en" {
  if (/[\u0900-\u097F]/.test(text)) return "hi-IN";
  if (HINGLISH_HINT.test(text)) return "en-IN";
  return "en";
}

export interface InstalledVoice {
  name: string;
  /** BCP-47 tag, e.g. "en-GB". */
  language: string;
  /** Android's Voice.QUALITY_* (higher is better). */
  quality: number;
  /** Needs the network to speak. */
  network: boolean;
}

/** The phone's installed voices, for the Settings picker. The first call starts
 *  the engine, so an empty list with `ready: false` means "ask again shortly". */
export async function listVoices(): Promise<{
  ready: boolean;
  engine?: string;
  voices: InstalledVoice[];
}> {
  if (!inTauri()) {
    const s = synth();
    const voices = s ? s.getVoices() : [];
    return {
      ready: true,
      engine: "browser",
      voices: voices.map((v) => ({
        name: v.name,
        language: v.lang,
        quality: 0,
        network: !v.localService,
      })),
    };
  }
  try {
    const r = (await invoke("plugin:phone|list_voices")) as {
      ready?: boolean;
      engine?: string;
      voices?: InstalledVoice[];
    };
    return {
      ready: r?.ready === true,
      engine: typeof r?.engine === "string" ? r.engine : "",
      voices: Array.isArray(r?.voices) ? r.voices : [],
    };
  } catch {
    return { ready: true, engine: "", voices: [] };
  }
}

// Native Android TextToSpeech (via tauri-plugin-phone). Android System WebView does
// NOT implement window.speechSynthesis, so on-device this is the ONLY way to actually
// produce audio. Returns false if the plugin call fails (then we fall back to synth).
async function nativeSpeak(text: string): Promise<boolean> {
  try {
    await invoke("plugin:phone|speak", { text, voice: voiceName });
    return true;
  } catch {
    return false;
  }
}

// Real completion, polled the same reliable way wake-word detections are (the Tauri
// event/Channel bridge drops callbacks on this device — see wakeword.ts). `estimateMs`
// remains only as a safety-net ceiling in case the native UtteranceProgressListener
// never fires on some OEM TTS engine; it used to be the ONLY signal, which let the
// "speaking" status (and anything gated on it, like the phone-control STOP banner)
// disappear early on longer replies whose real duration ran past the guess.
let stopCurrent: (() => void) | null = null;
/** Bumped by every stop() (and every speak()). A STOP that lands while the native speak
 *  call is still in flight finds no `stopCurrent` to cut short, and the wait that started
 *  after it would never see speech begin: it sat out the whole length ceiling (minutes)
 *  with the turn still busy, so the next request was ignored. */
let generation = 0;
/**
 * Ceiling for how long an utterance could possibly take.
 *
 * This is ONLY a backstop for an OEM engine whose UtteranceProgressListener never
 * fires — `pollNativeSpeaking` is the real completion signal. It was capped at 30s,
 * which is shorter than the actual speech for anything past ~530 characters: the
 * timer fired mid-sentence, resolved speak(), and tore down the poller, so
 * "speaking" went false while Android was still talking — the exact early-drop the
 * polling was added to fix. A 1500-char reply takes ~100s and got cut at 30.
 *
 * 55ms/char is also optimistic (that's ~18 chars/sec; Android's default English
 * voice runs nearer 14), so the rate is relaxed too.
 *
 * The cap was 3 minutes, which 80ms/char reaches at ~2,200 characters. Nothing over the
 * engine's 4000-character limit was spoken then; now a long reply is spoken in pieces
 * (PhonePlugin `speakNow`), and the 3-minute cap let go mid-reply with STOP gone. It
 * only bounds an engine that started and never said it finished, where the estimate is
 * about the reply's real length anyway: 20 minutes is ~15,000 characters.
 */
function estimateMs(text: string): number {
  return Math.min(20 * 60_000, 1500 + text.length * 80);
}
async function pollNativeSpeaking(): Promise<boolean> {
  try {
    const st = (await invoke("plugin:phone|poll_speaking")) as { speaking?: boolean };
    return Boolean(st?.speaking);
  } catch {
    return false;
  }
}
const SPEAK_POLL_MS = 150;
/**
 * How long speech may take to start before the wait gives up on it. Android drops some
 * utterances without ever starting them: text over the engine's input limit (4000
 * chars on most), a voice that can't speak right now, an engine that failed to start.
 * The wait used to sit out the whole length ceiling then (49 s for a 600-char answer,
 * 3 minutes for a long one) with the turn still busy: the reply was on screen, JARVIS
 * still showed Stop, and a typed request was dropped. Generous, for a cold engine and
 * a network voice.
 */
export const SPEECH_START_GRACE_MS = 10_000;
export const NO_START_WARNING =
  "The phone's text-to-speech didn't start talking. Check the phone's text-to-speech settings; replies still show as text.";
let onTrouble: ((message: string) => void) | null = null;
let warnedNoStart = false;
/** Where a speech problem is reported (the HUD's warnings), once per session. */
export function onSpeechTrouble(fn: ((message: string) => void) | null): void {
  onTrouble = fn;
}
/** The wait ended with the engine never having started: say so, once a session. */
function reportNoStart(): void {
  if (warnedNoStart || !onTrouble) return;
  warnedNoStart = true;
  onTrouble(NO_START_WARNING);
}

/** True when the WebView actually has a usable TTS voice. */
export function ttsAvailable(): boolean {
  const s = synth();
  if (!s) return false;
  try {
    return s.getVoices().length > 0;
  } catch {
    return false;
  }
}

/** The voice chosen in Settings; otherwise score all voices so natural Google /
 *  Neural voices (matching Hindi, Hinglish/en-IN, or English) beat robotic OS defaults. */
function pickVoice(s: SpeechSynthesis, text = ""): SpeechSynthesisVoice | null {
  const voices = s.getVoices();
  if (!voices.length) return null;
  if (voiceName && !voiceName.startsWith("gemini:")) {
    const chosen = voices.find((v) => v.name === voiceName);
    if (chosen) return chosen;
  }
  const desired = detectSpeechLang(text);
  const pageLang = (navigator.language || "en").toLowerCase().split("-")[0];
  const score = (v: SpeechSynthesisVoice): number => {
    const name = v.name.toLowerCase();
    const lang = v.lang.toLowerCase().replace("_", "-");
    let pts = 0;
    if (desired === "hi-IN") {
      if (lang.startsWith("hi")) pts += 80;
      else if (lang === "en-in") pts += 25;
    } else if (desired === "en-IN") {
      if (lang === "en-in") pts += 70;
      else if (lang.startsWith("en-gb")) pts += 35;
      else if (lang.startsWith("en-us")) pts += 25;
      else if (lang.startsWith("hi")) pts += 15;
    } else {
      if (lang === "en-in") pts += 45;
      else if (lang.startsWith("en-gb")) pts += 42;
      else if (lang.startsWith("en-us")) pts += 40;
      else if (lang.startsWith(pageLang)) pts += 35;
    }
    // Strongly prefer Google / Neural / Natural voices over legacy robotic voices.
    if (/natural|neural|wavenet|chirp|studio|hd/.test(name)) pts += 60;
    if (/google/.test(name)) pts += 50;
    if (/neerja|prabhat|swara|madhur|rishi|heera|kalpana|aria|guy|jenny|sonia|ryan/.test(name))
      pts += 25;
    if (/espeak|robot|desktop/.test(name)) pts -= 30;
    if (v.default) pts += 5;
    return pts;
  };
  return [...voices].sort((a, b) => score(b) - score(a))[0] ?? null;
}

export const webSpeechTTS: TextToSpeech = {
  async speak(text: string): Promise<boolean> {
    // The transcript can contain **bold** and other readable Markdown. Passing
    // it through unchanged makes Android literally say "asterisk asterisk".
    const clean = speechText(text);
    if (!clean) return false;

    const mine = ++generation;

    // Tier 1: Google Gemini Neural TTS.
    // On Android (inTauri), default "" uses the phone's instant native Google TTS engine
    // (zero quota burn, zero autoplay issues, ~100ms start). Gemini Neural TTS runs on
    // Android only when explicitly picked (`gemini:*`) — and fails over fast (4.5s max).
    const wantGemini = inTauri()
      ? voiceName.startsWith("gemini:")
      : !voiceName || voiceName.startsWith("gemini:");
    if (geminiKeys.length > 0 && wantGemini) {
      const ok = await speakWithGeminiTTS(clean, mine);
      if (mine !== generation) return false;
      if (ok) return true;
    }

    // Tier 2 (on-device): speak through native Android TextToSpeech (the WebView has no
    // speechSynthesis). Hold "speaking" for an estimated duration, interruptible.
    if (inTauri()) {
      const ok = await nativeSpeak(clean);
      if (mine !== generation) {
        // Stopped (or replaced) while the call was in flight: make sure it stays quiet.
        invoke("plugin:phone|stop_speaking").catch(() => {});
        return false;
      }
      if (ok) {
        const played = await new Promise<boolean>((resolve) => {
          let settled = false;
          let sawSpeaking = false;
          const finish = (toEnd: boolean) => {
            if (settled) return;
            settled = true;
            clearTimeout(safetyTimer);
            clearTimeout(startTimer);
            clearInterval(poller);
            stopCurrent = null;
            resolve(toEnd);
          };
          // Ceiling only — real completion (below) resolves first in the normal
          // case. Guards against an OEM engine that never fires onDone/onError.
          // A short reply's ceiling comes before the start grace: it ending with nothing
          // ever spoken is the same never-started case (the 12-16 emulator run).
          const safetyTimer = setTimeout(() => {
            if (!sawSpeaking) reportNoStart();
            finish(sawSpeaking);
          }, estimateMs(clean));
          // Never started: the engine dropped it, or can't talk at all (SPEECH_START_GRACE_MS).
          const startTimer = setTimeout(() => {
            if (sawSpeaking) return;
            reportNoStart();
            finish(false);
          }, SPEECH_START_GRACE_MS);
          // onStart can lag a beat behind the speak() call returning, so only treat
          // "not speaking" as completion once we've actually observed it start —
          // otherwise the very first poll (before onStart fires) would look like
          // an instantly-finished utterance and cut the wait short immediately.
          const poller = setInterval(() => {
            void pollNativeSpeaking().then((isSpeaking) => {
              if (isSpeaking) sawSpeaking = true;
              else if (sawSpeaking) finish(true);
            });
          }, SPEAK_POLL_MS);
          stopCurrent = () => finish(false);
        });
        return played && mine === generation;
      }
      // Native call failed — fall through to the synth path (unlikely on Android).
    }

    // Tier 3 (browser preview): Web Speech synthesis with best Google / Natural voice.
    const s = synth();
    if (!s) return false;
    const played = await new Promise<boolean>((resolve) => {
      try {
        s.cancel(); // never overlap with a previous utterance
        const u = new SpeechSynthesisUtterance(clean);
        const v = pickVoice(s, clean);
        if (v) {
          u.voice = v;
          u.lang = v.lang;
        } else {
          const lang = detectSpeechLang(clean);
          u.lang = lang === "en" ? navigator.language || "en-IN" : lang;
        }
        u.rate = 1.0;
        u.pitch = 1.0;
        let done = false;
        const finish = (toEnd: boolean) => {
          if (done) return;
          done = true;
          clearTimeout(timer);
          resolve(toEnd);
        };
        u.onend = () => finish(true);
        u.onerror = () => finish(false);
        // Safety net: if onend never fires (some WebViews/headless), resolve anyway.
        const timer = setTimeout(() => finish(true), Math.min(45000, 2500 + clean.length * 70));
        s.speak(u);
      } catch {
        resolve(false);
      }
    });
    return played && mine === generation;
  },

  stop(): Promise<void> {
    generation++;
    stopActiveAudio();
    if (inTauri()) invoke("plugin:phone|stop_speaking").catch(() => {});
    if (stopCurrent) stopCurrent(); // cut the native "speaking" wait short
    try {
      synth()?.cancel();
    } catch {
      /* ignore */
    }
    return Promise.resolve();
  },
};
