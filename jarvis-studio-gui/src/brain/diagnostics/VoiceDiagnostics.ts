/**
 * VoiceDiagnostics — builds a user-readable diagnostic snapshot describing whether ANSH
 * is connected to Realtime AI, using Google TTS fallback, offline, missing permissions, etc.
 */

import type { VoiceErrorKind } from "./ErrorClassifier";
import type { MetricsSnapshot } from "./PerformanceMetrics";
import type { VoiceMode, VoiceSessionState } from "../voice/VoiceSessionMachine";

export interface VoiceDiagnosticSnapshot {
  mode: VoiceMode;
  state: VoiceSessionState;
  activeModel: string;
  lastErrorKind: VoiceErrorKind | null;
  lastErrorMessage: string;
  statusLabel: string;
  metrics: MetricsSnapshot;
  updatedAt: number;
}

export function describeVoiceStatus(
  mode: VoiceMode,
  state: VoiceSessionState,
  lastErrorKind: VoiceErrorKind | null,
): string {
  if (state === "error") {
    if (lastErrorKind === "auth") return "API key rejected — check Gemini key";
    if (lastErrorKind === "permission") return "Microphone permission denied";
    if (lastErrorKind === "network") return "Offline or unreachable";
    return "Voice error — tap to retry";
  }
  if (state === "reconnecting") return "Reconnecting realtime voice…";
  if (state === "connecting") return "Connecting Gemini Live…";
  if (state === "fallback" || mode === "legacy") {
    if (lastErrorKind === "quota") return "Fallback: Google TTS (Gemini quota hit)";
    if (lastErrorKind === "network") return "Fallback: offline/local voice";
    return "Standard voice (STT + Google TTS)";
  }
  if (state === "speaking") return "Realtime · Speaking (Gemini Live)";
  if (state === "listening") return "Realtime · Listening (Gemini Live)";
  if (state === "processing") return "Realtime · Thinking…";
  if (state === "interrupted") return "Realtime · Interrupted — listening";
  if (state === "ready") return "Realtime ready (Gemini Live)";
  return "Realtime standby (Gemini Live)";
}
