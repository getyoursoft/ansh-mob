/**
 * RealtimeSession — tracks active session timing, turn identifiers, live transcripts,
 * and cancellation state so stale audio/text never corrupts a newer turn.
 */

export class RealtimeSession {
  readonly sessionId: number;
  readonly startedAt: number;
  private activeTurnId = 0;
  private turnEndedAt: number | null = null;
  private firstAudioRecorded = false;
  private userBuffer = "";
  private assistantBuffer = "";
  private cancelled = false;

  constructor(sessionId: number, now = Date.now()) {
    this.sessionId = sessionId;
    this.startedAt = now;
  }

  get turnId(): number {
    return this.activeTurnId;
  }

  get isCancelled(): boolean {
    return this.cancelled;
  }

  get userTranscript(): string {
    return this.userBuffer.trim();
  }

  get assistantTranscript(): string {
    return this.assistantBuffer.trim();
  }

  beginNextTurn(): number {
    this.activeTurnId += 1;
    this.turnEndedAt = null;
    this.firstAudioRecorded = false;
    this.userBuffer = "";
    this.assistantBuffer = "";
    return this.activeTurnId;
  }

  markUserSpeechEnded(now = Date.now()): void {
    if (this.turnEndedAt === null) this.turnEndedAt = now;
  }

  /** Returns TTFA ms once per turn (first assistant audio chunk after user input). */
  markFirstAudio(now = Date.now()): number | null {
    if (this.firstAudioRecorded) return null;
    this.firstAudioRecorded = true;
    const base = this.turnEndedAt ?? this.startedAt;
    return Math.max(0, now - base);
  }

  appendUserTranscript(fragment: string): string {
    this.userBuffer = this.userBuffer ? `${this.userBuffer} ${fragment.trim()}` : fragment.trim();
    return this.userBuffer;
  }

  appendAssistantTranscript(fragment: string): string {
    this.assistantBuffer += fragment;
    return this.assistantBuffer.trim();
  }

  durationMs(now = Date.now()): number {
    return Math.max(0, now - this.startedAt);
  }

  cancel(): void {
    this.cancelled = true;
  }
}
