/**
 * VoiceSessionMachine — authoritative, UI-independent state machine for ANSH 4.0 voice.
 *
 * Tracks one active voice session (`sessionId`) and active conversational turn (`turnId`),
 * enforces valid state transitions, prevents contradictory simultaneous states, and maps
 * cleanly to legacy UI statuses (`idle | listening | thinking | speaking | working`).
 */

export type VoiceSessionState =
  | "idle"
  | "connecting"
  | "ready"
  | "listening"
  | "processing"
  | "speaking"
  | "interrupted"
  | "reconnecting"
  | "fallback"
  | "error";

export type VoiceMode = "realtime" | "legacy";

export interface VoiceSessionSnapshot {
  state: VoiceSessionState;
  mode: VoiceMode;
  sessionId: number;
  turnId: number;
  reason: string;
  updatedAt: number;
}

export type LegacyHudStatus = "idle" | "listening" | "thinking" | "speaking" | "working";

/** Allowed transitions — `idle` is always reachable on cancel/stop/fatal teardown. */
const ALLOWED: Readonly<Record<VoiceSessionState, ReadonlySet<VoiceSessionState>>> = {
  idle: new Set(["connecting", "ready", "listening", "processing", "speaking", "fallback", "error"]),
  connecting: new Set(["ready", "listening", "reconnecting", "fallback", "error", "idle"]),
  ready: new Set(["listening", "processing", "speaking", "reconnecting", "fallback", "error", "idle"]),
  listening: new Set([
    "processing",
    "speaking",
    "interrupted",
    "ready",
    "reconnecting",
    "fallback",
    "error",
    "idle",
  ]),
  processing: new Set([
    "speaking",
    "listening",
    "interrupted",
    "ready",
    "reconnecting",
    "fallback",
    "error",
    "idle",
  ]),
  speaking: new Set([
    "interrupted",
    "listening",
    "processing",
    "ready",
    "reconnecting",
    "fallback",
    "error",
    "idle",
  ]),
  interrupted: new Set(["listening", "processing", "ready", "fallback", "error", "idle"]),
  reconnecting: new Set(["ready", "listening", "fallback", "error", "idle"]),
  fallback: new Set(["listening", "processing", "speaking", "connecting", "ready", "error", "idle"]),
  error: new Set(["idle", "connecting", "listening", "fallback"]),
};

/** Map authoritative ANSH 4.0 state to the legacy 5-value HUD status. */
export function uiStatusOf(state: VoiceSessionState): LegacyHudStatus {
  switch (state) {
    case "listening":
    case "interrupted":
      return "listening";
    case "connecting":
    case "reconnecting":
    case "processing":
      return "thinking";
    case "speaking":
      return "speaking";
    case "ready":
    case "fallback":
    case "error":
    case "idle":
    default:
      return "idle";
  }
}

export class VoiceSessionMachine {
  private snap: VoiceSessionSnapshot = {
    state: "idle",
    mode: "legacy",
    sessionId: 0,
    turnId: 0,
    reason: "",
    updatedAt: Date.now(),
  };

  private readonly listeners = new Set<(snap: VoiceSessionSnapshot) => void>();

  snapshot(): VoiceSessionSnapshot {
    return this.snap;
  }

  subscribe(fn: (snap: VoiceSessionSnapshot) => void): () => void {
    this.listeners.add(fn);
    return () => {
      this.listeners.delete(fn);
    };
  }

  /** Begin a fresh session, invalidating every previous async turn/callback. */
  startSession(mode: VoiceMode, initialState: VoiceSessionState = "connecting"): VoiceSessionSnapshot {
    const next: VoiceSessionSnapshot = {
      state: initialState,
      mode,
      sessionId: this.snap.sessionId + 1,
      turnId: 0,
      reason: "",
      updatedAt: Date.now(),
    };
    this.commit(next);
    return this.snap;
  }

  /** Advance to a new turn inside the active session. */
  nextTurn(): number {
    const turnId = this.snap.turnId + 1;
    this.commit({ ...this.snap, turnId, updatedAt: Date.now() });
    return turnId;
  }

  /** Check whether an async callback still belongs to the active session (and optional turn). */
  isCurrent(sessionId: number, turnId?: number): boolean {
    if (this.snap.sessionId !== sessionId) return false;
    if (turnId !== undefined && this.snap.turnId !== turnId) return false;
    return true;
  }

  /** Transition safely; rejects invalid transitions without throwing or corrupting state. */
  transition(
    nextState: VoiceSessionState,
    opts?: { mode?: VoiceMode; reason?: string; sessionId?: number; turnId?: number },
  ): boolean {
    if (opts?.sessionId !== undefined && !this.isCurrent(opts.sessionId, opts.turnId)) {
      return false;
    }
    const mode = opts?.mode ?? this.snap.mode;
    const reason = opts?.reason ?? "";
    if (nextState === this.snap.state && mode === this.snap.mode && reason === this.snap.reason) {
      return true;
    }
    if (nextState !== "idle" && !ALLOWED[this.snap.state].has(nextState)) {
      return false;
    }
    this.commit({
      ...this.snap,
      state: nextState,
      mode,
      reason,
      updatedAt: Date.now(),
    });
    return true;
  }

  /** Always safely terminate the session and return to `idle`. */
  reset(reason = ""): VoiceSessionSnapshot {
    this.commit({
      state: "idle",
      mode: this.snap.mode,
      sessionId: this.snap.sessionId + 1,
      turnId: 0,
      reason,
      updatedAt: Date.now(),
    });
    return this.snap;
  }

  private commit(next: VoiceSessionSnapshot): void {
    this.snap = next;
    for (const fn of this.listeners) {
      try {
        fn(next);
      } catch {
        // Subscriber errors must never wedge the session state machine.
      }
    }
  }
}
