import { describe, expect, it, vi, beforeEach, afterEach } from "vitest";
import { VoiceSessionMachine, uiStatusOf } from "../voice/VoiceSessionMachine";
import { classifyVoiceError, redactSecrets } from "../diagnostics/ErrorClassifier";
import { PerformanceMetrics } from "../diagnostics/PerformanceMetrics";
import { DiagnosticsManager } from "../diagnostics/DiagnosticsManager";
import { buildGeminiLiveUrl, normalizeLiveModel, resolveLiveModels } from "./RealtimeConfig";
import { RealtimeFallback } from "./RealtimeFallback";
import { downsampleToPcm16, int16ToBase64, pcm16Base64ToFloat32, rmsOf } from "./RealtimeAudio";
import { TypedEmitter } from "./RealtimeEvents";
import { RealtimeManager } from "./RealtimeManager";
import type { RealtimeProvider } from "./RealtimeProvider";
import type { RealtimeProviderEvents } from "./RealtimeTypes";

describe("VoiceSessionMachine", () => {
  it("tracks monotonic sessionId/turnId and rejects stale transitions", () => {
    const m = new VoiceSessionMachine();
    const s1 = m.startSession("realtime", "connecting");
    expect(s1.sessionId).toBe(1);
    expect(m.transition("ready", { sessionId: s1.sessionId })).toBe(true);
    const t1 = m.nextTurn();
    expect(t1).toBe(1);
    expect(m.isCurrent(s1.sessionId, t1)).toBe(true);

    // Invalid jump while idle after reset is blocked.
    m.reset("done");
    expect(m.snapshot().state).toBe("idle");
    expect(m.isCurrent(s1.sessionId)).toBe(false);
    expect(m.transition("interrupted")).toBe(false);
    expect(m.transition("ready", { sessionId: s1.sessionId })).toBe(false);
  });

  it("maps every authoritative state cleanly to legacy HUD statuses", () => {
    expect(uiStatusOf("connecting")).toBe("thinking");
    expect(uiStatusOf("reconnecting")).toBe("thinking");
    expect(uiStatusOf("processing")).toBe("thinking");
    expect(uiStatusOf("listening")).toBe("listening");
    expect(uiStatusOf("interrupted")).toBe("listening");
    expect(uiStatusOf("speaking")).toBe("speaking");
    expect(uiStatusOf("ready")).toBe("idle");
    expect(uiStatusOf("fallback")).toBe("idle");
    expect(uiStatusOf("error")).toBe("idle");
  });
});

describe("ErrorClassifier & secret redaction", () => {
  it("redacts API keys and tokens from error strings", () => {
    const leaked =
      "Failed wss://host?key=AIzaSySecret1234567890&access_token=tok_abc gsk_1234567890abcdef";
    const safe = redactSecrets(leaked);
    expect(safe).not.toContain("AIzaSySecret");
    expect(safe).not.toContain("tok_abc");
    expect(safe).not.toContain("gsk_123456");
    expect(safe).toContain("[REDACTED]");
  });

  it("classifies auth, quota, model_unsupported, permission, and network errors accurately", () => {
    expect(classifyVoiceError("HTTP 401 invalid API key")).toMatchObject({
      kind: "auth",
      retryable: false,
    });
    expect(classifyVoiceError("429 resource_exhausted quota")).toMatchObject({
      kind: "quota",
      retryable: false,
    });
    expect(classifyVoiceError("404 unsupported model")).toMatchObject({
      kind: "model_unsupported",
      retryable: true,
    });
    expect(classifyVoiceError("NotAllowedError permission denied")).toMatchObject({
      kind: "permission",
      retryable: false,
    });
    expect(classifyVoiceError("socket failed", 1006)).toMatchObject({
      kind: "network",
      retryable: true,
    });
  });
});

describe("PerformanceMetrics & DiagnosticsManager", () => {
  it("keeps rolling samples bounded and computes averages accurately", () => {
    const p = new PerformanceMetrics();
    for (let i = 1; i <= 50; i++) p.recordTtfa(i * 10);
    const snap = p.snapshot();
    expect(snap.ttfaMsLast).toBe(500);
    // Last 40 values: 110..500 -> average 305.
    expect(snap.ttfaMsAvg).toBe(305);
    p.incReconnect();
    p.incSttFallback();
    expect(p.snapshot().reconnectCount).toBe(1);
    expect(p.snapshot().sttFallbacks).toBe(1);
    p.reset();
    expect(p.snapshot().ttfaMsLast).toBeNull();
    expect(p.snapshot().reconnectCount).toBe(0);
  });

  it("emits human-readable status labels from DiagnosticsManager", () => {
    const d = new DiagnosticsManager();
    d.setVoiceState("realtime", "listening", "models/gemini-live-1");
    expect(d.snapshot().statusLabel).toContain("Gemini Live");
    d.setVoiceState("legacy", "fallback");
    expect(d.snapshot().statusLabel).toContain("Google TTS");
  });
});

describe("RealtimeConfig & RealtimeAudio", () => {
  it("normalizes Live model ids and prioritizes ephemeral access_token over apiKey", () => {
    expect(normalizeLiveModel("gemini-live-1")).toBe("models/gemini-live-1");
    expect(resolveLiveModels(["gemini-custom"])[0]).toBe("models/gemini-custom");
    expect(buildGeminiLiveUrl({ apiKey: "k1", accessToken: "ephem1" })).toContain(
      "access_token=ephem1",
    );
    expect(buildGeminiLiveUrl({ apiKey: "k1" })).toContain("key=k1");
    expect(() => buildGeminiLiveUrl({})).toThrow();
  });

  it("downsamples 48 kHz Float32 to 16 kHz Int16 and round-trips base64 cleanly", () => {
    const src = new Float32Array(480);
    for (let i = 0; i < src.length; i++) src[i] = Math.sin((i / 480) * Math.PI * 2) * 0.5;
    const pcm = downsampleToPcm16(src, 48_000, 16_000);
    expect(pcm.length).toBe(160);
    const b64 = int16ToBase64(pcm);
    const back = pcm16Base64ToFloat32(b64);
    expect(back.length).toBe(160);
    expect(rmsOf(back)).toBeGreaterThan(0.25);
  });
});

describe("RealtimeFallback", () => {
  it("retries retryable errors with bounded exponential backoff then enters cooldown fallback", () => {
    vi.spyOn(Math, "random").mockReturnValue(0.5); // jitter = 1.0
    const fb = new RealtimeFallback();
    const netErr = classifyVoiceError("socket lost", 1006);
    expect(fb.decide(netErr)).toEqual({ action: "retry", delayMs: 800 });
    expect(fb.decide(netErr)).toEqual({ action: "retry", delayMs: 1600 });
    expect(fb.decide(netErr)).toEqual({ action: "retry", delayMs: 3200 });
    expect(fb.decide(netErr)).toEqual({ action: "fallback" });
    expect(fb.isInCooldown()).toBe(true);
    fb.recordSuccess();
    expect(fb.isInCooldown()).toBe(false);
    vi.restoreAllMocks();
  });

  it("immediately falls back on non-retryable auth/quota errors", () => {
    const fb = new RealtimeFallback();
    expect(fb.decide(classifyVoiceError("429 quota"))).toEqual({ action: "fallback" });
    expect(fb.isInCooldown()).toBe(true);
  });
});

describe("RealtimeManager", () => {
  class MockProvider implements RealtimeProvider {
    readonly id = "mock";
    readonly events = new TypedEmitter<RealtimeProviderEvents>();
    connected = false;
    activeModel = "models/mock-live";
    sentText: string[] = [];
    interruptedCount = 0;

    async connect(): Promise<void> {
      this.connected = true;
      this.events.emit("ready", { model: this.activeModel });
    }
    sendAudioChunk(): void {}
    sendText(text: string): void {
      this.sentText.push(text);
    }
    sendToolResult(): void {}
    interrupt(): void {
      this.interruptedCount += 1;
    }
    disconnect(): void {
      this.connected = false;
    }
  }

  beforeEach(() => vi.useFakeTimers());
  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
  });

  it("falls back cleanly when provider auth fails without hanging", async () => {
    const provider = new MockProvider();
    provider.connect = async () => {
      throw new Error("401 invalid API key");
    };
    const onFallback = vi.fn();
    const mgr = new RealtimeManager(provider);
    mgr.setCallbacks({ onFallback });

    const ok = await mgr.start({ apiKey: "bad" });
    expect(ok).toBe(false);
    expect(mgr.snapshot().state).toBe("fallback");
    expect(mgr.snapshot().mode).toBe("legacy");
    expect(onFallback).toHaveBeenCalledTimes(1);
    mgr.dispose();
  });

  it("handles server interruption and clean stop safely", () => {
    const provider = new MockProvider();
    const mgr = new RealtimeManager(provider);
    mgr.machine.startSession("realtime", "speaking");
    provider.events.emit("interrupted", {});
    expect(mgr.snapshot().state).toBe("listening");
    mgr.interrupt();
    expect(provider.interruptedCount).toBe(1);
    mgr.stop("done");
    expect(mgr.snapshot().state).toBe("idle");
    mgr.dispose();
  });
});
