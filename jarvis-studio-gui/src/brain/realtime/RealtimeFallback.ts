/**
 * RealtimeFallback — bounded retry with exponential backoff + jitter, cooldown gating,
 * and clean escalation to legacy STT + LLM + Google TTS when realtime fails.
 */

import type { ClassifiedError } from "../diagnostics/ErrorClassifier";
import { REALTIME_LIMITS } from "./RealtimeConfig";

export class RealtimeFallback {
  private attempts = 0;
  private cooldownUntil = 0;

  isInCooldown(now = Date.now()): boolean {
    return now < this.cooldownUntil;
  }

  cooldownRemainingMs(now = Date.now()): number {
    return Math.max(0, this.cooldownUntil - now);
  }

  /** Whether to retry realtime or immediately escalate to legacy fallback. */
  decide(err: ClassifiedError): { action: "retry"; delayMs: number } | { action: "fallback" } {
    if (!err.retryable || this.attempts >= REALTIME_LIMITS.maxReconnectAttempts) {
      this.enterCooldown();
      return { action: "fallback" };
    }
    const exp = REALTIME_LIMITS.baseBackoffMs * 2 ** this.attempts;
    const capped = Math.min(REALTIME_LIMITS.maxBackoffMs, exp);
    // Jitter in [0.75, 1.25] avoids synchronized reconnect storms.
    const delayMs = Math.round(capped * (0.75 + Math.random() * 0.5));
    this.attempts += 1;
    return { action: "retry", delayMs };
  }

  enterCooldown(ms = REALTIME_LIMITS.fallbackCooldownMs, now = Date.now()): void {
    this.cooldownUntil = Math.max(this.cooldownUntil, now + ms);
    this.attempts = 0;
  }

  recordSuccess(): void {
    this.attempts = 0;
    this.cooldownUntil = 0;
  }

  reset(): void {
    this.attempts = 0;
    this.cooldownUntil = 0;
  }
}
