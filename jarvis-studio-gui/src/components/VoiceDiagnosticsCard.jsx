import { useEffect, useState } from "react";
import { diagnostics } from "../brain/diagnostics/DiagnosticsManager";

/** Compact local diagnostics readout for ANSH 4.0 voice & realtime performance. */
export default function VoiceDiagnosticsCard() {
  const [snap, setSnap] = useState(() => diagnostics.snapshot());

  useEffect(() => diagnostics.subscribe(setSnap), []);

  const m = snap.metrics;
  const fmtMs = (v) => (v == null ? "—" : `${v} ms`);

  return (
    <div className="sp-field" style={{ marginTop: 8 }}>
      <div className="sp-status">
        <span className={`sp-lamp ${snap.state === "error" ? "" : "sp-lamp--on"}`}>
          {snap.statusLabel}
        </span>
        <button
          type="button"
          className="sp-btn sp-btn--quiet"
          onClick={() => diagnostics.reset()}
        >
          Reset stats
        </button>
      </div>
      <div className="sp-desc" style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 4 }}>
        <span>WS connect: {fmtMs(m.realtimeConnectMsLast)}</span>
        <span>First audio: {fmtMs(m.ttfaMsLast)}</span>
        <span>Reconnects: {m.reconnectCount}</span>
        <span>Cancelled turns: {m.cancelledTurns}</span>
        <span>STT fallbacks: {m.sttFallbacks}</span>
        <span>TTS fallbacks: {m.ttsFallbacks}</span>
        <span>Underruns: {m.audioUnderruns}</span>
        <span>Errors: {m.providerErrors}</span>
      </div>
      {snap.activeModel && (
        <div className="sp-desc" style={{ marginTop: 4 }}>
          Active Live model: <code>{snap.activeModel}</code>
        </div>
      )}
      {snap.lastErrorMessage && (
        <div className="sp-desc" style={{ marginTop: 4, color: "#ff9494" }}>
          {snap.lastErrorMessage}
        </div>
      )}
    </div>
  );
}
