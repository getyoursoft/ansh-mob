/**
 * GeminiLiveProvider — official Google Gemini Live API WebSocket provider
 * (`BidiGenerateContent`: 16 kHz PCM16 input, 24 kHz PCM16 output, barge-in interruption,
 * live input/output transcription, and tool calling).
 *
 * Security: API keys / ephemeral tokens are used ONLY to open the WSS socket and are
 * NEVER written to logs, errors, or persisted storage by this module.
 */

import { classifyVoiceError } from "../diagnostics/ErrorClassifier";
import {
  buildGeminiLiveUrl,
  DEFAULT_LIVE_VOICE,
  REALTIME_AUDIO,
  REALTIME_LIMITS,
  resolveLiveModels,
} from "./RealtimeConfig";
import { TypedEmitter } from "./RealtimeEvents";
import type { RealtimeProvider } from "./RealtimeProvider";
import type {
  RealtimeProviderEvents,
  RealtimeSessionConfig,
  RealtimeToolCall,
} from "./RealtimeTypes";

interface ServerFrame {
  setupComplete?: Record<string, unknown>;
  serverContent?: {
    modelTurn?: {
      parts?: Array<{
        text?: string;
        inlineData?: { mimeType?: string; data?: string };
      }>;
    };
    inputTranscription?: { text?: string };
    outputTranscription?: { text?: string };
    interrupted?: boolean;
    turnComplete?: boolean;
  };
  toolCall?: {
    functionCalls?: Array<{
      id?: string;
      name?: string;
      args?: Record<string, unknown>;
    }>;
  };
  error?: { code?: number; message?: string; status?: string };
}

function parseSampleRate(mime?: string): number {
  const m = /rate=(\d+)/i.exec(mime || "");
  const r = m ? Number(m[1]) : REALTIME_AUDIO.outputSampleRate;
  return Number.isFinite(r) && r >= 8000 && r <= 48000 ? r : REALTIME_AUDIO.outputSampleRate;
}

export class GeminiLiveProvider implements RealtimeProvider {
  readonly id = "gemini-live";
  readonly events = new TypedEmitter<RealtimeProviderEvents>();
  private ws: WebSocket | null = null;
  private isReady = false;
  private model = "";
  private closingByClient = false;
  private connectTimer: ReturnType<typeof setTimeout> | null = null;
  private modelIndex = 0;

  get connected(): boolean {
    return this.ws !== null && this.ws.readyState === WebSocket.OPEN && this.isReady;
  }

  get activeModel(): string {
    return this.model;
  }

  async connect(config: RealtimeSessionConfig): Promise<void> {
    this.disconnect("reconnect");
    const candidates = resolveLiveModels(config.models);
    let lastErr: unknown = null;

    for (let attempt = 0; attempt < candidates.length; attempt++) {
      const idx = (this.modelIndex + attempt) % candidates.length;
      const model = candidates[idx]!;
      try {
        await this.openSingle(config, model);
        this.modelIndex = idx;
        return;
      } catch (err) {
        lastErr = err;
        const classified = classifyVoiceError(err);
        // Only rotate models when the failure indicates an unsupported/retired model id.
        if (classified.kind !== "model_unsupported") {
          throw err;
        }
      }
    }
    throw lastErr ?? new Error("No supported Gemini Live model available.");
  }

  private openSingle(config: RealtimeSessionConfig, model: string): Promise<void> {
    return new Promise((resolve, reject) => {
      if (typeof WebSocket === "undefined") {
        reject(new Error("WebSocket is unavailable in this environment."));
        return;
      }
      let url = "";
      try {
        url = buildGeminiLiveUrl({ apiKey: config.apiKey, accessToken: config.accessToken });
      } catch (err) {
        reject(err);
        return;
      }

      this.closingByClient = false;
      this.isReady = false;
      this.model = model;
      let settled = false;

      const ws = new WebSocket(url);
      this.ws = ws;

      const clearConnectTimer = () => {
        if (this.connectTimer) {
          clearTimeout(this.connectTimer);
          this.connectTimer = null;
        }
      };

      const fail = (err: unknown, closeCode?: number) => {
        if (settled) return;
        settled = true;
        clearConnectTimer();
        this.isReady = false;
        this.safeClose(ws);
        if (this.ws === ws) this.ws = null;
        const classified = classifyVoiceError(err, closeCode);
        reject(new Error(`${classified.kind}: ${classified.detail || classified.userMessage}`));
      };

      this.connectTimer = setTimeout(() => {
        fail(new Error("Connection timed out while setting up Gemini Live session."));
      }, REALTIME_LIMITS.connectTimeoutMs);

      ws.onopen = () => {
        const setup: Record<string, unknown> = {
          model,
          generationConfig: {
            responseModalities: ["AUDIO"],
            speechConfig: {
              voiceConfig: {
                prebuiltVoiceConfig: {
                  voiceName: config.voiceName || DEFAULT_LIVE_VOICE,
                },
              },
            },
          },
          inputAudioTranscription: {},
          outputAudioTranscription: {},
        };
        if (config.systemInstruction?.trim()) {
          setup.systemInstruction = {
            parts: [{ text: config.systemInstruction.trim() }],
          };
        }
        if (config.toolDeclarations?.length) {
          setup.tools = [{ functionDeclarations: config.toolDeclarations }];
        }
        try {
          ws.send(JSON.stringify({ setup }));
        } catch (err) {
          fail(err);
        }
      };

      ws.onmessage = async (event: MessageEvent) => {
        try {
          const text =
            typeof event.data === "string"
              ? event.data
              : event.data instanceof Blob
                ? await event.data.text()
                : "";
          if (!text) return;
          const frame = JSON.parse(text) as ServerFrame;

          if (frame.error) {
            const msg = frame.error.message || frame.error.status || "Live API error";
            if (!settled) {
              fail(new Error(`${frame.error.code ?? ""} ${msg}`));
            } else {
              const classified = classifyVoiceError(msg);
              this.events.emit("error", { error: classified, fatal: !classified.retryable });
            }
            return;
          }

          if (frame.setupComplete && !settled) {
            settled = true;
            clearConnectTimer();
            this.isReady = true;
            this.events.emit("ready", { model });
            resolve();
            return;
          }

          const sc = frame.serverContent;
          if (sc?.interrupted) {
            this.events.emit("interrupted", {});
          }
          if (sc?.inputTranscription?.text) {
            this.events.emit("userTranscript", {
              text: sc.inputTranscription.text,
              final: false,
            });
          }
          if (sc?.outputTranscription?.text) {
            this.events.emit("assistantTranscript", {
              text: sc.outputTranscription.text,
              final: false,
            });
          }
          if (sc?.modelTurn?.parts?.length) {
            for (const part of sc.modelTurn.parts) {
              if (part.inlineData?.data && /audio\/pcm/i.test(part.inlineData.mimeType || "audio/pcm")) {
                this.events.emit("audioChunk", {
                  pcmBase64: part.inlineData.data,
                  sampleRate: parseSampleRate(part.inlineData.mimeType),
                });
              } else if (part.text) {
                this.events.emit("assistantTranscript", { text: part.text, final: false });
              }
            }
          }
          if (sc?.turnComplete) {
            this.events.emit("turnComplete", {});
          }

          if (frame.toolCall?.functionCalls?.length) {
            const calls: RealtimeToolCall[] = frame.toolCall.functionCalls
              .filter((c): c is { id: string; name: string; args?: Record<string, unknown> } =>
                Boolean(c.id && c.name),
              )
              .map((c) => ({ id: c.id, name: c.name, args: c.args ?? {} }));
            if (calls.length) this.events.emit("toolCall", { calls });
          }
        } catch (err) {
          if (!settled) fail(err);
        }
      };

      ws.onerror = () => {
        if (!settled) {
          fail(new Error("WebSocket network error while connecting to Gemini Live."));
        } else if (!this.closingByClient) {
          this.events.emit("error", {
            error: classifyVoiceError("WebSocket connection error"),
            fatal: false,
          });
        }
      };

      ws.onclose = (event: CloseEvent) => {
        clearConnectTimer();
        const wasReady = this.isReady;
        this.isReady = false;
        if (this.ws === ws) this.ws = null;
        if (!settled) {
          fail(new Error(event.reason || `WebSocket closed (${event.code})`), event.code);
          return;
        }
        if (!this.closingByClient && wasReady) {
          this.events.emit("closed", {
            code: event.code,
            reason: event.reason || `closed (${event.code})`,
            clean: event.wasClean,
          });
        }
      };
    });
  }

  sendAudioChunk(pcmBase64: string, sampleRate: number = REALTIME_AUDIO.inputSampleRate): void {
    if (!this.connected || !this.ws || !pcmBase64) return;
    try {
      this.ws.send(
        JSON.stringify({
          realtimeInput: {
            audio: {
              data: pcmBase64,
              mimeType: `audio/pcm;rate=${sampleRate}`,
            },
          },
        }),
      );
    } catch {
      /* onclose/onerror handles teardown */
    }
  }

  sendText(text: string): void {
    if (!this.connected || !this.ws || !text.trim()) return;
    try {
      this.ws.send(
        JSON.stringify({
          clientContent: {
            turns: [{ role: "user", parts: [{ text: text.trim() }] }],
            turnComplete: true,
          },
        }),
      );
    } catch {
      /* onclose/onerror handles teardown */
    }
  }

  sendToolResult(id: string, name: string, response: Record<string, unknown>): void {
    if (!this.connected || !this.ws) return;
    try {
      this.ws.send(
        JSON.stringify({
          toolResponse: {
            functionResponses: [{ id, name, response }],
          },
        }),
      );
    } catch {
      /* onclose/onerror handles teardown */
    }
  }

  interrupt(): void {
    // Gemini Live natively detects barge-in on incoming audio; sending an explicit
    // audioStreamEnd signals turn reset if the caller wants immediate interruption.
    if (!this.connected || !this.ws) return;
    try {
      this.ws.send(JSON.stringify({ realtimeInput: { audioStreamEnd: true } }));
    } catch {
      /* safe no-op */
    }
  }

  disconnect(reason = "client_stop"): void {
    this.closingByClient = true;
    this.isReady = false;
    if (this.connectTimer) {
      clearTimeout(this.connectTimer);
      this.connectTimer = null;
    }
    const ws = this.ws;
    this.ws = null;
    if (ws) this.safeClose(ws, reason);
  }

  private safeClose(ws: WebSocket, reason = ""): void {
    try {
      if (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING) {
        ws.close(1000, reason.slice(0, 100));
      }
    } catch {
      /* safe teardown */
    }
  }
}
