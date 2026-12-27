/**
 * DiagnosticsManager — privacy-conscious local diagnostics store for ANSH 4.0.
 * Zero raw audio, prompts, transcripts, or API keys are ever stored or transmitted.
 */

import type { VoiceErrorKind } from "./ErrorClassifier";
import { PerformanceMetrics } from "./PerformanceMetrics";
import { describeVoiceStatus, type VoiceDiagnosticSnapshot } from "./VoiceDiagnostics";
import type { VoiceMode, VoiceSessionState } from "../voice/VoiceSessionMachine";

export class DiagnosticsManager {
  readonly metrics = new PerformanceMetrics();
  private mode: VoiceMode = "legacy";
  private state: VoiceSessionState = "idle";
  private activeModel = "";
  private lastErrorKind: VoiceErrorKind | null = null;
  private lastErrorMessage = "";
  private updatedAt = Date.now();
  private readonly listeners = new Set<(snap: VoiceDiagnosticSnapshot) => void>();

  setVoiceState(mode: VoiceMode, state: VoiceSessionState, activeModel?: string): void {
    this.mode = mode;
    this.state = state;
    if (activeModel !== undefined) this.activeModel = activeModel;
    this.updatedAt = Date.now();
    this.emit();
  }

  recordError(kind: VoiceErrorKind, message: string): void {
    this.lastErrorKind = kind;
    this.lastErrorMessage = message;
    this.metrics.incProviderError();
    this.updatedAt = Date.now();
    this.emit();
  }

  clearError(): void {
    this.lastErrorKind = null;
    this.lastErrorMessage = "";
    this.updatedAt = Date.now();
    this.emit();
  }

  snapshot(): VoiceDiagnosticSnapshot {
    return {
      mode: this.mode,
      state: this.state,
      activeModel: this.activeModel,
      lastErrorKind: this.lastErrorKind,
      lastErrorMessage: this.lastErrorMessage,
      statusLabel: describeVoiceStatus(this.mode, this.state, this.lastErrorKind),
      metrics: this.metrics.snapshot(),
      updatedAt: this.updatedAt,
    };
  }

  subscribe(fn: (snap: VoiceDiagnosticSnapshot) => void): () => void {
    this.listeners.add(fn);
    return () => {
      this.listeners.delete(fn);
    };
  }

  reset(): void {
    this.metrics.reset();
    this.clearError();
  }

  private emit(): void {
    const snap = this.snapshot();
    for (const fn of this.listeners) {
      try {
        fn(snap);
      } catch {
        // Diagnostics must never disrupt voice or UI execution.
      }
    }
  }
}

export const diagnostics = new DiagnosticsManager();
