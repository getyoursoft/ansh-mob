/**
 * Abstract contract implemented by full-duplex realtime voice providers.
 */

import type { TypedEmitter } from "./RealtimeEvents";
import type { RealtimeProviderEvents, RealtimeSessionConfig } from "./RealtimeTypes";

export interface RealtimeProvider {
  readonly id: string;
  readonly events: TypedEmitter<RealtimeProviderEvents>;
  readonly connected: boolean;
  readonly activeModel: string;

  connect(config: RealtimeSessionConfig): Promise<void>;
  sendAudioChunk(pcmBase64: string, sampleRate?: number): void;
  sendText(text: string): void;
  sendToolResult(id: string, name: string, response: Record<string, unknown>): void;
  interrupt(): void;
  disconnect(reason?: string): void;
}
