/**
 * ErrorClassifier — classifies voice/realtime/API failures into actionable categories
 * without leaking credentials, tokens, or raw URLs.
 */

export type VoiceErrorKind =
  | "auth"
  | "quota"
  | "network"
  | "model_unsupported"
  | "permission"
  | "audio"
  | "timeout"
  | "protocol"
  | "unknown";

export interface ClassifiedError {
  kind: VoiceErrorKind;
  retryable: boolean;
  userMessage: string;
  detail: string;
}

/** Strip query strings containing keys/tokens before any error text leaves this module. */
export function redactSecrets(input: string): string {
  return String(input || "")
    .replace(/([?&](?:key|access_token|token|api_key)=)[^&\s]+/gi, "$1[REDACTED]")
    .replace(/(AIza[0-9A-Za-z_-]{10,}|gsk_[0-9A-Za-z_-]{10,}|github_pat_[0-9A-Za-z_]+)/g, "[REDACTED]")
    .slice(0, 240);
}

export function classifyVoiceError(err: unknown, closeCode?: number): ClassifiedError {
  const raw = redactSecrets(err instanceof Error ? err.message : String(err ?? ""));
  const lower = raw.toLowerCase();

  if (
    closeCode === 1008 ||
    /\b(401|403)\b|api key|invalid key|unauthorized|permission_denied|unauthenticated|expired/.test(
      lower,
    )
  ) {
    return {
      kind: "auth",
      retryable: false,
      userMessage: "API key rejected or expired — check your Gemini key in Settings.",
      detail: raw,
    };
  }
  if (/\b429\b|quota|rate limit|resource_exhausted/.test(lower)) {
    return {
      kind: "quota",
      retryable: false,
      userMessage: "Realtime voice quota reached — switched to Google TTS fallback.",
      detail: raw,
    };
  }
  if (
    /\b404\b|not found|unsupported model|is not supported|retired|model.*unavailable/.test(lower)
  ) {
    return {
      kind: "model_unsupported",
      retryable: true,
      userMessage: "Selected Live model unavailable — trying next supported model.",
      detail: raw,
    };
  }
  if (/notallowed|permission denied|microphone.*blocked|mic.*denied/.test(lower)) {
    return {
      kind: "permission",
      retryable: false,
      userMessage: "Microphone permission is blocked — allow it in ANSH's Android permissions.",
      detail: raw,
    };
  }
  if (/audiocontext|audio.*error|decode|mediarecorder|device.*not.*found/.test(lower)) {
    return {
      kind: "audio",
      retryable: false,
      userMessage: "Audio device unavailable — switched to fallback voice mode.",
      detail: raw,
    };
  }
  if (/timed? ?out|timeout|abort/.test(lower)) {
    return {
      kind: "timeout",
      retryable: true,
      userMessage: "Voice connection timed out — retrying or switching to fallback.",
      detail: raw,
    };
  }
  if (
    closeCode === 1006 ||
    closeCode === 1011 ||
    /offline|network|failed to fetch|socket|econn|enotfound|unreachable/.test(lower)
  ) {
    return {
      kind: "network",
      retryable: true,
      userMessage: "Connection lost — reconnecting or switching to local fallback.",
      detail: raw,
    };
  }
  if (/setup|protocol|malformed|unexpected frame|invalid json/.test(lower)) {
    return {
      kind: "protocol",
      retryable: false,
      userMessage: "Realtime session protocol error — using fallback voice mode.",
      detail: raw,
    };
  }
  return {
    kind: "unknown",
    retryable: true,
    userMessage: "Voice connection issue — using fallback mode.",
    detail: raw,
  };
}
