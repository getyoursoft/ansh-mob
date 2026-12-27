/**
 * RealtimeAudio — bounded 16 kHz Int16 mono PCM mic input & 24 kHz Int16 mono PCM
 * streaming playback with instant barge-in flush.
 *
 * Uses small fixed-size buffers with drop-oldest backpressure so audio memory stays
 * strictly bounded even on weak networks or low-end Android devices.
 */

import { REALTIME_AUDIO } from "./RealtimeConfig";
import { bytesToBase64, base64ToBytes } from "../tools/base64";
import type { RealtimeAudioStats } from "./RealtimeTypes";

/** Linearly downsample Float32 mono PCM from `fromRate` to `toRate`. */
export function downsampleToPcm16(
  input: Float32Array,
  fromRate: number,
  toRate: number = REALTIME_AUDIO.inputSampleRate,
): Int16Array {
  if (!input.length) return new Int16Array(0);
  if (fromRate === toRate) {
    const out = new Int16Array(input.length);
    for (let i = 0; i < input.length; i++) {
      const s = Math.max(-1, Math.min(1, input[i]!));
      out[i] = s < 0 ? Math.round(s * 0x8000) : Math.round(s * 0x7fff);
    }
    return out;
  }
  const ratio = fromRate / toRate;
  const length = Math.max(1, Math.floor(input.length / ratio));
  const out = new Int16Array(length);
  for (let i = 0; i < length; i++) {
    const start = Math.floor(i * ratio);
    const end = Math.min(input.length, Math.floor((i + 1) * ratio));
    let sum = 0;
    let count = 0;
    for (let j = start; j < end; j++) {
      sum += input[j]!;
      count += 1;
    }
    const avg = count > 0 ? sum / count : input[start]!;
    const clamped = Math.max(-1, Math.min(1, avg));
    out[i] = clamped < 0 ? Math.round(clamped * 0x8000) : Math.round(clamped * 0x7fff);
  }
  return out;
}

/** Convert Int16Array samples to little-endian base64 PCM string. */
export function int16ToBase64(pcm: Int16Array): string {
  return bytesToBase64(new Uint8Array(pcm.buffer, pcm.byteOffset, pcm.byteLength));
}

/** Convert little-endian base64 PCM16 string to normalized Float32Array. */
export function pcm16Base64ToFloat32(base64: string): Float32Array {
  const bytes = base64ToBytes(base64);
  const sampleCount = Math.floor(bytes.byteLength / 2);
  const view = new DataView(bytes.buffer, bytes.byteOffset, sampleCount * 2);
  const out = new Float32Array(sampleCount);
  for (let i = 0; i < sampleCount; i++) {
    out[i] = view.getInt16(i * 2, true) / 0x8000;
  }
  return out;
}

/** Compute RMS level of a Float32 audio block. */
export function rmsOf(samples: Float32Array): number {
  if (!samples.length) return 0;
  let sum = 0;
  for (let i = 0; i < samples.length; i++) {
    const v = samples[i]!;
    sum += v * v;
  }
  return Math.sqrt(sum / samples.length);
}

export class RealtimeAudioInput {
  private ctx: AudioContext | null = null;
  private stream: MediaStream | null = null;
  private source: MediaStreamAudioSourceNode | null = null;
  private processor: ScriptProcessorNode | null = null;
  private pending: Int16Array[] = [];
  private active = false;
  private muted = false;
  private sentCount = 0;
  private droppedCount = 0;
  private onChunk: ((base64: string, rms: number) => void) | null = null;

  get running(): boolean {
    return this.active;
  }

  get stats(): Pick<RealtimeAudioStats, "inputChunksSent" | "inputChunksDropped"> {
    return { inputChunksSent: this.sentCount, inputChunksDropped: this.droppedCount };
  }

  setMuted(muted: boolean): void {
    this.muted = muted;
  }

  async start(onChunk: (base64: string, rms: number) => void): Promise<void> {
    if (this.active) return;
    if (typeof navigator === "undefined" || !navigator.mediaDevices?.getUserMedia) {
      throw new Error("Microphone capture is unavailable in this environment.");
    }
    this.onChunk = onChunk;
    this.pending = [];
    this.sentCount = 0;
    this.droppedCount = 0;

    const stream = await navigator.mediaDevices.getUserMedia({
      audio: {
        channelCount: 1,
        echoCancellation: true,
        noiseSuppression: true,
        autoGainControl: true,
      },
    });

    try {
      const ctx = new AudioContext();
      await ctx.resume().catch(() => {});
      const source = ctx.createMediaStreamSource(stream);
      // 4096 samples @ 48 kHz ≈ 85 ms per callback: smooth, low overhead, zero extra asset URLs.
      const processor = ctx.createScriptProcessor(4096, 1, 1);
      // Keep node graph alive without routing mic back to speaker (gain 0).
      const silent = ctx.createGain();
      silent.gain.value = 0;

      this.stream = stream;
      this.ctx = ctx;
      this.source = source;
      this.processor = processor;
      this.active = true;

      processor.onaudioprocess = (event) => {
        if (!this.active || this.muted || !this.onChunk) return;
        const input = event.inputBuffer.getChannelData(0);
        const rms = rmsOf(input);
        const pcm = downsampleToPcm16(input, ctx.sampleRate, REALTIME_AUDIO.inputSampleRate);
        if (!pcm.length) return;

        // Bounded queue with drop-oldest backpressure prevents memory growth.
        if (this.pending.length >= REALTIME_AUDIO.maxPendingInputChunks) {
          this.pending.shift();
          this.droppedCount += 1;
        }
        this.pending.push(pcm);

        const next = this.pending.shift();
        if (next) {
          this.sentCount += 1;
          this.onChunk(int16ToBase64(next), rms);
        }
      };

      source.connect(processor);
      processor.connect(silent);
      silent.connect(ctx.destination);
    } catch (err) {
      stream.getTracks().forEach((t) => t.stop());
      this.stop();
      throw err;
    }
  }

  stop(): void {
    this.active = false;
    this.onChunk = null;
    this.pending = [];
    try {
      if (this.processor) {
        this.processor.onaudioprocess = null;
        this.processor.disconnect();
      }
    } catch {
      /* safe teardown */
    }
    try {
      this.source?.disconnect();
    } catch {
      /* safe teardown */
    }
    this.stream?.getTracks().forEach((t) => t.stop());
    if (this.ctx) {
      void this.ctx.close().catch(() => {});
    }
    this.processor = null;
    this.source = null;
    this.stream = null;
    this.ctx = null;
  }
}

export class RealtimeAudioOutput {
  private ctx: AudioContext | null = null;
  private sources = new Set<AudioBufferSourceNode>();
  private nextStartTime = 0;
  private playedChunks = 0;
  private underruns = 0;
  private onDrain: (() => void) | null = null;

  get playing(): boolean {
    return this.sources.size > 0;
  }

  get stats(): Pick<RealtimeAudioStats, "outputChunksPlayed" | "outputUnderruns"> {
    return { outputChunksPlayed: this.playedChunks, outputUnderruns: this.underruns };
  }

  setOnDrain(fn: (() => void) | null): void {
    this.onDrain = fn;
  }

  private ensureContext(): AudioContext | null {
    if (typeof AudioContext === "undefined") return null;
    if (!this.ctx || this.ctx.state === "closed") {
      this.ctx = new AudioContext({ sampleRate: REALTIME_AUDIO.outputSampleRate });
    }
    if (this.ctx.state === "suspended") {
      void this.ctx.resume().catch(() => {});
    }
    return this.ctx;
  }

  enqueue(pcmBase64: string, sampleRate: number = REALTIME_AUDIO.outputSampleRate): boolean {
    const ctx = this.ensureContext();
    if (!ctx) return false;
    try {
      const floatSamples = pcm16Base64ToFloat32(pcmBase64);
      if (!floatSamples.length) return false;

      // Bound queued output nodes to protect memory during runaway streams.
      if (this.sources.size >= REALTIME_AUDIO.maxPendingOutputNodes) {
        const oldest = this.sources.values().next().value as AudioBufferSourceNode | undefined;
        if (oldest) {
          this.sources.delete(oldest);
          try {
            oldest.stop();
          } catch {
            /* ignore */
          }
        }
      }

      const buffer = ctx.createBuffer(1, floatSamples.length, sampleRate);
      buffer.copyToChannel(new Float32Array(floatSamples), 0);

      const node = ctx.createBufferSource();
      node.buffer = buffer;
      node.connect(ctx.destination);

      const now = ctx.currentTime;
      if (this.playedChunks > 0 && this.sources.size === 0 && this.nextStartTime < now - 0.15) {
        this.underruns += 1;
      }
      const startAt = Math.max(now + 0.02, this.nextStartTime);
      this.nextStartTime = startAt + buffer.duration;
      this.playedChunks += 1;
      this.sources.add(node);

      node.onended = () => {
        this.sources.delete(node);
        if (this.sources.size === 0) {
          this.nextStartTime = 0;
          this.onDrain?.();
        }
      };
      node.start(startAt);
      return true;
    } catch {
      return false;
    }
  }

  /** Instant interruption flush — stops every queued/playing audio node immediately. */
  flush(): void {
    for (const node of this.sources) {
      node.onended = null;
      try {
        node.stop();
      } catch {
        /* ignore */
      }
      try {
        node.disconnect();
      } catch {
        /* ignore */
      }
    }
    this.sources.clear();
    this.nextStartTime = 0;
  }

  close(): void {
    this.flush();
    if (this.ctx) {
      void this.ctx.close().catch(() => {});
      this.ctx = null;
    }
    this.onDrain = null;
  }
}
