/**
 * Shared types for ANSH 4.0 full-duplex realtime voice providers.
 */

import type { ClassifiedError } from "../diagnostics/ErrorClassifier";

export interface RealtimeToolCall {
  id: string;
  name: string;
  args: Record<string, unknown>;
}

export interface RealtimeProviderEvents {
  ready: { model: string };
  audioChunk: { pcmBase64: string; sampleRate: number };
  userTranscript: { text: string; final: boolean };
  assistantTranscript: { text: string; final: boolean };
  interrupted: Record<string, never>;
  turnComplete: Record<string, never>;
  toolCall: { calls: RealtimeToolCall[] };
  error: { error: ClassifiedError; fatal: boolean };
  closed: { code?: number; reason: string; clean: boolean };
}

export interface RealtimeSessionConfig {
  /** Keystore-stored Gemini API key (used directly when no ephemeral token is set). */
  apiKey?: string;
  /** Preferred short-lived ephemeral token when available. */
  accessToken?: string;
  /** Ordered Live model candidates; provider tries next on model_unsupported. */
  models?: string[];
  /** Prebuilt Gemini voice name (e.g. Charon, Puck, Orus, Fenrir, Kore, Aoede). */
  voiceName?: string;
  /** System instruction grounded in ANSH Hinglish/Hindi/English persona. */
  systemInstruction?: string;
  /** Optional function declarations for realtime tool calling. */
  toolDeclarations?: Array<Record<string, unknown>>;
}

export interface RealtimeAudioStats {
  inputChunksSent: number;
  inputChunksDropped: number;
  outputChunksPlayed: number;
  outputUnderruns: number;
}
