/* VoiceOverlay.jsx — full-screen ANSH Voice Conversation view (amber active waveform,
 * live session timer, message cards with tool receipts, red Stop pill, amber mic composer). */
import { useEffect, useRef, useState } from "react";
import Icon from "../components/Icon";
import { stripMarkdownForSpeech } from "../brain/formatting";
import { useAndroidBack } from "../hooks/useAndroidBack";
import "./voice-overlay.css";

const plain = (text) =>
  stripMarkdownForSpeech(text || "")
    .replace(/\s+/g, " ")
    .trim();

function formatElapsed(sec) {
  const m = String(Math.floor(sec / 60)).padStart(2, "0");
  const s = String(sec % 60).padStart(2, "0");
  return `${m}:${s}`;
}

const STATE_LABEL = {
  idle: "Ready",
  listening: "Listening",
  thinking: "Thinking",
  working: "Working",
  speaking: "Speaking",
};

export default function VoiceOverlay({
  open,
  onClose,
  status = "idle",
  messages = [],
  onSend,
  onListen,
  onStop,
  onMore,
}) {
  const [elapsed, setElapsed] = useState(0);
  const [draft, setDraft] = useState("");
  const [wasOpen, setWasOpen] = useState(open);
  const endRef = useRef(null);

  if (open !== wasOpen) {
    setWasOpen(open);
    if (open) setElapsed(0);
  }

  useAndroidBack(open, onClose);

  useEffect(() => {
    if (!open) return;
    const id = setInterval(() => setElapsed((s) => s + 1), 1000);
    return () => clearInterval(id);
  }, [open]);

  useEffect(() => {
    if (open) endRef.current?.scrollIntoView?.({ behavior: "smooth", block: "end" });
  }, [open, messages.length, status]);

  if (!open) return null;

  const busy = status !== "idle";
  const recent = messages.filter((m) => m.role === "user" || m.role === "jarvis").slice(-6);
  const typed = Boolean(draft.trim());

  const submit = (e) => {
    e.preventDefault();
    if (!typed) return;
    const t = draft.trim();
    setDraft("");
    onSend?.(t);
  };

  return (
    <div className="vo-root" role="dialog" aria-modal="true" aria-label="ANSH Voice Conversation">
      <header className="vo-top">
        <div className="vo-brand-wrap">
          <span className="vo-dot" aria-hidden="true" />
          <span className="vo-brand">ANSH</span>
          <span className="vo-timer">{formatElapsed(elapsed)}</span>
        </div>
        <button
          type="button"
          className="vo-close"
          onClick={onClose}
          aria-label="Close voice conversation"
        >
          <Icon name="close" size={18} strokeWidth={1.8} />
        </button>
      </header>

      <div className="vo-orb-stage">
        <button
          type="button"
          className={`vo-orb-btn vo-orb-btn--${status}`}
          onClick={busy ? onStop : onListen}
          aria-label={busy ? "Stop" : "Tap to speak"}
        >
          <span className="vo-ring vo-ring--1" aria-hidden="true" />
          <span className="vo-ring vo-ring--2" aria-hidden="true" />
          <span className="vo-orb-core" aria-hidden="true">
            <span className={`vo-wave${busy ? " is-active" : ""}`}>
              <i />
              <i />
              <i />
              <i />
              <i />
              <i />
              <i />
            </span>
          </span>
        </button>
        <p className="vo-state" role="status">
          {STATE_LABEL[status] || "Ready"}
        </p>
      </div>

      <div className="vo-thread">
        {recent.map((m, i) => {
          if (m.role === "user") {
            return (
              <div key={m.id ?? i} className="vo-user">
                {plain(m.text)}
              </div>
            );
          }
          const body = plain(m.text);
          const rows = (m.toolActivity || []).slice(0, 4);
          return (
            <div key={m.id ?? i} className="vo-reply">
              {body && <p className="vo-reply-text">{body}</p>}
              {rows.length > 0 && (
                <div className="vo-receipts">
                  {rows.map((r) => (
                    <div key={r.id} className="vo-receipt">
                      <Icon
                        name={r.state === "failed" ? "alert" : r.tool?.includes("timer") ? "clock" : "check"}
                        size={14}
                      />
                      <span className="vo-receipt-title">{r.title || r.tool}</span>
                      <span className="vo-receipt-meta">
                        {r.state === "completed"
                          ? r.elapsedMs != null
                            ? `${Math.max(0.1, r.elapsedMs / 1000).toFixed(1)}s`
                            : "Done"
                          : r.state === "failed"
                            ? "Failed"
                            : r.state === "running"
                              ? "Running"
                              : r.state}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          );
        })}
        <span ref={endRef} aria-hidden="true" />
      </div>

      <footer className="vo-foot">
        {busy && (
          <button type="button" className="vo-stop" onClick={onStop}>
            <Icon name="stop" size={11} strokeWidth={2.4} />
            Stop
          </button>
        )}
        <form className="vo-bar" onSubmit={submit}>
          <button
            type="button"
            className="vo-plus"
            onClick={onMore}
            aria-label="More options"
          >
            <Icon name="plus" size={20} strokeWidth={1.8} />
          </button>
          <input
            value={draft}
            onChange={(e) => setDraft(e.target.value)}
            placeholder="Ask Ansh anything..."
            aria-label="Ask Ansh anything"
            enterKeyHint="send"
          />
          {typed ? (
            <button type="submit" className="vo-mic" aria-label="Send">
              <Icon name="arrowUp" size={20} strokeWidth={2.2} />
            </button>
          ) : (
            <button
              type="button"
              className="vo-mic"
              onClick={busy ? onStop : onListen}
              aria-label={busy ? "Stop" : "Speak"}
            >
              <Icon name={busy ? "stop" : "mic"} size={19} strokeWidth={2} />
            </button>
          )}
        </form>
      </footer>
    </div>
  );
}
