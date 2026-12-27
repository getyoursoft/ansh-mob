/**
 * RealtimeManager — authoritative ANSH 4.0 full-duplex voice coordinator.
 *
 * Coordinates VoiceSessionMachine, GeminiLiveProvider (or pluggable RealtimeProvider),
 * bounded RealtimeAudioInput/Output, RealtimeFallback backoff, and DiagnosticsManager.
 * Guarantees: zero duplicate mic sessions, instant interruption flush, stale-turn safety,
 * and clean fallback to legacy STT + LLM + Google TTS.
 */

import { classifyVoiceError, type ClassifiedError } from "../diagnostics/ErrorClassifier";
import { diagnostics } from "../diagnostics/DiagnosticsManager";
import {
  VoiceSessionMachine,
  type VoiceSessionSnapshot,
} from "../voice/VoiceSessionMachine";
import { GeminiLiveProvider } from "./GeminiLiveProvider";
import { RealtimeAudioInput, RealtimeAudioOutput } from "./RealtimeAudio";
import { RealtimeFallback } from "./RealtimeFallback";
import type { RealtimeProvider } from "./RealtimeProvider";
import { RealtimeSession } from "./RealtimeSession";
import type { RealtimeSessionConfig, RealtimeToolCall } from "./RealtimeTypes";

export interface RealtimeManagerCallbacks {
  onUserTranscript?: (text: string, final: boolean) => void;
  onAssistantTranscript?: (text: string, final: boolean) => void;
  onToolCall?: (calls: RealtimeToolCall[]) => Promise<Array<{ id: string; name: string; response: Record<string, unknown> }>>;
  onFallback?: (error: ClassifiedError) => void;
  onError?: (error: ClassifiedError) => void;
}

export class RealtimeManager {
  readonly machine = new VoiceSessionMachine();
  readonly fallback = new RealtimeFallback();
  private readonly provider: RealtimeProvider;
  private readonly audioIn = new RealtimeAudioInput();
  private readonly audioOut = new RealtimeAudioOutput();
  private session: RealtimeSession | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private lastConfig: RealtimeSessionConfig | null = null;
  private callbacks: RealtimeManagerCallbacks = {};
  private unsubscribers: Array<() => void> = [];
  private disposed = false;

  constructor(provider: RealtimeProvider = new GeminiLiveProvider()) {
    this.provider = provider;
    this.bindProviderEvents();
    this.audioOut.setOnDrain(() => {
      if (this.machine.snapshot().state === "speaking") {
        this.machine.transition("listening", { mode: "realtime" });
        this.syncDiagnostics();
      }
    });
  }

  get active(): boolean {
    const s = this.machine.snapshot().state;
    return s !== "idle" && s !== "fallback" && s !== "error";
  }

  snapshot(): VoiceSessionSnapshot {
    return this.machine.snapshot();
  }

  subscribe(fn: (snap: VoiceSessionSnapshot) => void): () => void {
    return this.machine.subscribe(fn);
  }

  setCallbacks(callbacks: RealtimeManagerCallbacks): void {
    this.callbacks = callbacks;
  }

  /** Start a full-duplex realtime session (cancels any stale session first). */
  async start(config: RealtimeSessionConfig): Promise<boolean> {
    if (this.disposed) return false;
    if (this.fallback.isInCooldown()) {
      const err = classifyVoiceError("Realtime voice quota or reconnect cooldown active.");
      this.enterFallback({ ...err, kind: "quota" });
      return false;
    }

    // Never allow duplicate mic or socket sessions.
    this.teardownResources();
    this.lastConfig = config;

    const snap = this.machine.startSession("realtime", "connecting");
    const session = new RealtimeSession(snap.sessionId);
    this.session = session;
    this.syncDiagnostics();
    diagnostics.clearError();

    const t0 = Date.now();
    try {
      await this.provider.connect(config);
      if (!this.machine.isCurrent(snap.sessionId) || session.isCancelled) {
        this.provider.disconnect("stale_start");
        return false;
      }

      diagnostics.metrics.recordConnect(Date.now() - t0);
      this.fallback.recordSuccess();
      this.machine.transition("ready", { mode: "realtime", sessionId: snap.sessionId });
      this.syncDiagnostics();

      await this.audioIn.start((pcmBase64, rms) => {
        if (!this.machine.isCurrent(snap.sessionId) || session.isCancelled) return;
        // Local onset guard: if audio is actively playing and user speaks strongly,
        // flush playback immediately so barge-in feels instantaneous.
        if (this.audioOut.playing && rms > 0.045) {
          this.interrupt();
        }
        this.provider.sendAudioChunk(pcmBase64);
      });

      if (!this.machine.isCurrent(snap.sessionId) || session.isCancelled) {
        this.teardownResources();
        return false;
      }

      session.beginNextTurn();
      this.machine.transition("listening", { mode: "realtime", sessionId: snap.sessionId });
      this.syncDiagnostics();
      return true;
    } catch (err) {
      if (!this.machine.isCurrent(snap.sessionId)) return false;
      const classified = classifyVoiceError(err);
      diagnostics.recordError(classified.kind, classified.userMessage);
      this.teardownResources();
      this.handleFailure(classified);
      return false;
    }
  }

  /** Interrupt current assistant speech immediately and keep listening for the new turn. */
  interrupt(): void {
    const snap = this.machine.snapshot();
    if (snap.state === "idle" || snap.mode !== "realtime") return;
    if (this.audioOut.playing) {
      diagnostics.metrics.incCancelledTurn();
    }
    this.audioOut.flush();
    this.provider.interrupt();
    this.session?.beginNextTurn();
    this.machine.transition("interrupted", { mode: "realtime", reason: "user_barge_in" });
    this.machine.transition("listening", { mode: "realtime" });
    this.syncDiagnostics();
  }

  /** Send a typed message into the active realtime session. */
  sendText(text: string): boolean {
    if (!this.provider.connected || !text.trim()) return false;
    this.audioOut.flush();
    this.session?.beginNextTurn();
    this.session?.markUserSpeechEnded();
    this.machine.transition("processing", { mode: "realtime" });
    this.syncDiagnostics();
    this.provider.sendText(text);
    return true;
  }

  /** Cleanly stop the realtime session and release mic/speaker/socket. */
  stop(reason = "user_stop"): void {
    if (this.session) {
      diagnostics.metrics.recordSessionDuration(this.session.durationMs());
      this.session.cancel();
      this.session = null;
    }
    this.clearReconnect();
    this.teardownResources();
    this.machine.reset(reason);
    this.syncDiagnostics();
  }

  dispose(): void {
    this.disposed = true;
    this.stop("dispose");
    this.audioOut.close();
    for (const off of this.unsubscribers) off();
    this.unsubscribers = [];
  }

  private bindProviderEvents(): void {
    this.unsubscribers.push(
      this.provider.events.on("audioChunk", ({ pcmBase64, sampleRate }) => {
        const session = this.session;
        if (!session || session.isCancelled) return;
        const ttfa = session.markFirstAudio();
        if (ttfa !== null) diagnostics.metrics.recordTtfa(ttfa);
        if (this.machine.snapshot().state !== "speaking") {
          this.machine.transition("speaking", { mode: "realtime" });
          this.syncDiagnostics();
        }
        this.audioOut.enqueue(pcmBase64, sampleRate);
      }),
      this.provider.events.on("userTranscript", ({ text, final }) => {
        const session = this.session;
        if (!session || session.isCancelled) return;
        const merged = session.appendUserTranscript(text);
        session.markUserSpeechEnded();
        if (this.machine.snapshot().state === "listening") {
          this.machine.transition("processing", { mode: "realtime" });
          this.syncDiagnostics();
        }
        this.callbacks.onUserTranscript?.(merged, final);
      }),
      this.provider.events.on("assistantTranscript", ({ text, final }) => {
        const session = this.session;
        if (!session || session.isCancelled) return;
        const merged = session.appendAssistantTranscript(text);
        this.callbacks.onAssistantTranscript?.(merged, final);
      }),
      this.provider.events.on("interrupted", () => {
        this.audioOut.flush();
        diagnostics.metrics.incCancelledTurn();
        this.session?.beginNextTurn();
        this.machine.transition("interrupted", { mode: "realtime", reason: "server_interrupted" });
        this.machine.transition("listening", { mode: "realtime" });
        this.syncDiagnostics();
      }),
      this.provider.events.on("turnComplete", () => {
        const session = this.session;
        if (!session || session.isCancelled) return;
        if (session.userTranscript) {
          this.callbacks.onUserTranscript?.(session.userTranscript, true);
        }
        if (session.assistantTranscript) {
          this.callbacks.onAssistantTranscript?.(session.assistantTranscript, true);
        }
        session.beginNextTurn();
        if (!this.audioOut.playing) {
          this.machine.transition("listening", { mode: "realtime" });
          this.syncDiagnostics();
        }
      }),
      this.provider.events.on("toolCall", ({ calls }) => {
        if (!this.callbacks.onToolCall || !calls.length) return;
        void this.callbacks.onToolCall(calls).then((results) => {
          for (const res of results) {
            this.provider.sendToolResult(res.id, res.name, res.response);
          }
        });
      }),
      this.provider.events.on("error", ({ error, fatal }) => {
        diagnostics.recordError(error.kind, error.userMessage);
        if (fatal) {
          this.teardownResources();
          this.enterFallback(error);
        } else {
          this.callbacks.onError?.(error);
        }
      }),
      this.provider.events.on("closed", ({ code, reason }) => {
        if (!this.active) return;
        const classified = classifyVoiceError(reason || "Realtime socket closed", code);
        diagnostics.recordError(classified.kind, classified.userMessage);
        this.teardownResources();
        this.handleFailure(classified);
      }),
    );
  }

  private handleFailure(err: ClassifiedError): void {
    const decision = this.fallback.decide(err);
    if (decision.action === "fallback") {
      this.enterFallback(err);
      return;
    }
    diagnostics.metrics.incReconnect();
    this.machine.transition("reconnecting", { mode: "realtime", reason: err.kind });
    this.syncDiagnostics();
    this.clearReconnect();
    this.reconnectTimer = setTimeout(() => {
      if (this.lastConfig && !this.disposed) {
        void this.start(this.lastConfig);
      }
    }, decision.delayMs);
  }

  private enterFallback(err: ClassifiedError): void {
    this.clearReconnect();
    diagnostics.metrics.incSttFallback();
    diagnostics.metrics.incTtsFallback();
    this.machine.transition("fallback", { mode: "legacy", reason: err.kind });
    this.syncDiagnostics();
    this.callbacks.onFallback?.(err);
  }

  private teardownResources(): void {
    this.audioIn.stop();
    this.audioOut.flush();
    this.provider.disconnect("teardown");
  }

  private clearReconnect(): void {
    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private syncDiagnostics(): void {
    const snap = this.machine.snapshot();
    diagnostics.setVoiceState(snap.mode, snap.state, this.provider.activeModel);
  }
}

export const realtimeVoice = new RealtimeManager();
