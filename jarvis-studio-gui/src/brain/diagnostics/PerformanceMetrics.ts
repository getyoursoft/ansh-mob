/**
 * PerformanceMetrics — bounded rolling latency & reliability counters for ANSH 4.0.
 * Stores numeric timings only (never audio bytes, transcripts, or credentials).
 */

const MAX_SAMPLES = 40;

export interface MetricsSnapshot {
  realtimeConnectMsAvg: number | null;
  realtimeConnectMsLast: number | null;
  ttfaMsAvg: number | null;
  ttfaMsLast: number | null;
  apiLatencyMsAvg: number | null;
  apiLatencyMsLast: number | null;
  lastSessionDurationMs: number | null;
  reconnectCount: number;
  audioUnderruns: number;
  cancelledTurns: number;
  sttFallbacks: number;
  ttsFallbacks: number;
  providerErrors: number;
}

function pushBounded(list: number[], value: number): void {
  if (!Number.isFinite(value) || value < 0) return;
  list.push(Math.round(value));
  if (list.length > MAX_SAMPLES) list.shift();
}

function avg(list: number[]): number | null {
  if (!list.length) return null;
  return Math.round(list.reduce((sum, v) => sum + v, 0) / list.length);
}

export class PerformanceMetrics {
  private readonly connectSamples: number[] = [];
  private readonly ttfaSamples: number[] = [];
  private readonly apiSamples: number[] = [];
  private lastSessionDurationMs: number | null = null;
  private reconnectCount = 0;
  private audioUnderruns = 0;
  private cancelledTurns = 0;
  private sttFallbacks = 0;
  private ttsFallbacks = 0;
  private providerErrors = 0;

  recordConnect(ms: number): void {
    pushBounded(this.connectSamples, ms);
  }
  recordTtfa(ms: number): void {
    pushBounded(this.ttfaSamples, ms);
  }
  recordApiLatency(ms: number): void {
    pushBounded(this.apiSamples, ms);
  }
  recordSessionDuration(ms: number): void {
    if (Number.isFinite(ms) && ms >= 0) this.lastSessionDurationMs = Math.round(ms);
  }
  incReconnect(): void {
    this.reconnectCount += 1;
  }
  incUnderrun(): void {
    this.audioUnderruns += 1;
  }
  incCancelledTurn(): void {
    this.cancelledTurns += 1;
  }
  incSttFallback(): void {
    this.sttFallbacks += 1;
  }
  incTtsFallback(): void {
    this.ttsFallbacks += 1;
  }
  incProviderError(): void {
    this.providerErrors += 1;
  }

  snapshot(): MetricsSnapshot {
    return {
      realtimeConnectMsAvg: avg(this.connectSamples),
      realtimeConnectMsLast: this.connectSamples.at(-1) ?? null,
      ttfaMsAvg: avg(this.ttfaSamples),
      ttfaMsLast: this.ttfaSamples.at(-1) ?? null,
      apiLatencyMsAvg: avg(this.apiSamples),
      apiLatencyMsLast: this.apiSamples.at(-1) ?? null,
      lastSessionDurationMs: this.lastSessionDurationMs,
      reconnectCount: this.reconnectCount,
      audioUnderruns: this.audioUnderruns,
      cancelledTurns: this.cancelledTurns,
      sttFallbacks: this.sttFallbacks,
      ttsFallbacks: this.ttsFallbacks,
      providerErrors: this.providerErrors,
    };
  }

  reset(): void {
    this.connectSamples.length = 0;
    this.ttfaSamples.length = 0;
    this.apiSamples.length = 0;
    this.lastSessionDurationMs = null;
    this.reconnectCount = 0;
    this.audioUnderruns = 0;
    this.cancelledTurns = 0;
    this.sttFallbacks = 0;
    this.ttsFallbacks = 0;
    this.providerErrors = 0;
  }
}
