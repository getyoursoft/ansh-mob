/**
 * Official Gemini Live API configuration (verified via ai.google.dev BidiGenerateContent).
 * Model IDs are configurable and tried in order so retired IDs never brick voice.
 */

export const GEMINI_LIVE_WS_BASE =
  "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent";

export const DEFAULT_LIVE_MODELS = [
  "models/gemini-2.5-flash-native-audio-preview-09-2025",
  "models/gemini-live-1",
  "models/gemini-3.8-live",
] as const;

export const LIVE_VOICES = ["Charon", "Puck", "Orus", "Fenrir", "Kore", "Aoede"] as const;
export const DEFAULT_LIVE_VOICE = "Charon";

export const REALTIME_AUDIO = {
  inputSampleRate: 16_000,
  outputSampleRate: 24_000,
  inputChunkSamples: 1_600, // 100 ms @ 16 kHz mono PCM16
  maxPendingInputChunks: 16, // bounded 1.6 s input backpressure queue
  maxPendingOutputNodes: 48, // bounded scheduled output nodes
} as const;

export const REALTIME_LIMITS = {
  connectTimeoutMs: 10_000,
  maxReconnectAttempts: 3,
  baseBackoffMs: 800,
  maxBackoffMs: 15_000,
  fallbackCooldownMs: 90_000,
} as const;

/** Normalize a user-supplied model id into `models/...` format expected by Live API. */
export function normalizeLiveModel(id: string): string {
  const trimmed = id.trim();
  if (!trimmed) return DEFAULT_LIVE_MODELS[0];
  return trimmed.startsWith("models/") ? trimmed : `models/${trimmed}`;
}

export function resolveLiveModels(override?: string[]): string[] {
  const out: string[] = [];
  for (const raw of [...(override ?? []), ...DEFAULT_LIVE_MODELS]) {
    const id = normalizeLiveModel(raw);
    if (!out.includes(id)) out.push(id);
  }
  return out;
}

/** Build the WSS URL without ever logging or persisting the returned string. */
export function buildGeminiLiveUrl(opts: { apiKey?: string; accessToken?: string }): string {
  if (opts.accessToken?.trim()) {
    return `${GEMINI_LIVE_WS_BASE}?access_token=${encodeURIComponent(opts.accessToken.trim())}`;
  }
  if (opts.apiKey?.trim()) {
    return `${GEMINI_LIVE_WS_BASE}?key=${encodeURIComponent(opts.apiKey.trim())}`;
  }
  throw new Error("Missing Gemini API key or ephemeral access token for Live API.");
}
