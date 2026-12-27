/* DynamicIsland.jsx — floating ANSH voice overlay (compact notch pill & expanded card).
 * Automatically shows when the user speaks, listens, thinks, or receives an answer,
 * and auto-hides 5 seconds after returning to idle. */
import { useEffect, useRef, useState } from "react";
import Icon from "../components/Icon";
import { stripMarkdownForSpeech } from "../brain/formatting";
import "./dynamic-island.css";

const AUTO_HIDE_MS = 5000;

const plain = (text) =>
  stripMarkdownForSpeech(text || "")
    .replace(/\s+/g, " ")
    .trim();

function MiniWave({ active, tone = "amber" }) {
  return (
    <span className={`di-wave di-wave--${tone}${active ? " is-active" : ""}`} aria-hidden="true">
      <i />
      <i />
      <i />
      <i />
      <i />
    </span>
  );
}

export default function DynamicIsland({
  status = "idle",
  messages = [],
  onListen,
  onStop,
  onExpandVoice,
  disabled = false,
}) {
  const [expanded, setExpanded] = useState(false);
  const [dismissedAt, setDismissedAt] = useState(null);
  const [autoHiddenAt, setAutoHiddenAt] = useState(null);
  const [lastTurnKey, setLastTurnKey] = useState("");
  const [bump, setBump] = useState(0);
  const hideTimer = useRef(null);

  // Extract the latest user prompt + assistant reply
  let lastQ = "";
  let lastA = "";
  for (let i = messages.length - 1; i >= 0; i--) {
    const m = messages[i];
    if (!lastA && m.role === "jarvis" && m.text) lastA = plain(m.text);
    if (!lastQ && m.role === "user" && m.text) {
      lastQ = plain(m.text);
      break;
    }
  }

  const active = status !== "idle";
  const turnKey = `${status}:${messages.length}:${lastA.slice(0, 24)}`;

  const [initialized, setInitialized] = useState(false);
  if (!initialized) {
    setInitialized(true);
    setLastTurnKey(turnKey);
    if (!active) setAutoHiddenAt(turnKey);
  } else if (turnKey !== lastTurnKey) {
    setLastTurnKey(turnKey);
    if (active || lastA) {
      setDismissedAt(null);
      setAutoHiddenAt(null);
      if (status === "speaking" || (status === "thinking" && lastQ) || (!active && lastA)) {
        setExpanded(true);
      }
    }
  }

  const hasContent = active || (Boolean(lastA) && messages.length > 0);
  const visible =
    !disabled &&
    hasContent &&
    dismissedAt !== turnKey &&
    autoHiddenAt !== turnKey;

  // Auto-hide 5 seconds after returning to idle.
  useEffect(() => {
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
      hideTimer.current = null;
    }
    if (!visible || active) return;
    hideTimer.current = setTimeout(() => {
      setAutoHiddenAt(turnKey);
      setExpanded(false);
      hideTimer.current = null;
    }, AUTO_HIDE_MS);
    return () => {
      if (hideTimer.current) {
        clearTimeout(hideTimer.current);
        hideTimer.current = null;
      }
    };
  }, [visible, active, turnKey, bump]);

  if (!visible) return null;

  const dismiss = () => {
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
      hideTimer.current = null;
    }
    setDismissedAt(turnKey);
    setExpanded(false);
    if (active) onStop?.();
  };

  const followUp = () => {
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
      hideTimer.current = null;
    }
    setDismissedAt(null);
    setAutoHiddenAt(null);
    setExpanded(true);
    setBump((b) => b + 1);
    onListen?.();
  };

  if (!expanded) {
    return (
      <div className="di-wrap" role="status" aria-live="polite">
        <button
          type="button"
          className={`di-pill${active ? " is-active" : ""}`}
          onClick={() => {
            setExpanded(true);
            setBump((b) => b + 1);
          }}
          aria-label="Open ANSH Dynamic Island"
        >
          <span className={`di-dot${active ? " di-dot--amber" : ""}`} aria-hidden="true" />
          <span className="di-brand">ANSH</span>
          <MiniWave active={active} tone={active ? "amber" : "white"} />
        </button>
      </div>
    );
  }

  const label =
    status === "listening"
      ? "Listening…"
      : status === "thinking"
        ? "Thinking…"
        : status === "working"
          ? "Working on it…"
          : status === "speaking"
            ? lastA || "Speaking…"
            : lastA || "Ready when you are.";

  return (
    <div className="di-wrap" role="dialog" aria-label="ANSH live voice response">
      <div className="di-card">
        <div className="di-hdr">
          <div className="di-hdr-left">
            <span className="di-dot di-dot--amber" aria-hidden="true" />
            <span className="di-brand">ANSH</span>
            <MiniWave active={active} tone="amber" />
          </div>
          <div className="di-hdr-right">
            <button
              type="button"
              className="di-icon-btn"
              onClick={() => {
                setDismissedAt(turnKey);
                setExpanded(false);
                onExpandVoice?.();
              }}
              aria-label="Open voice conversation"
              title="Open voice conversation"
            >
              <Icon name="expand" size={14} strokeWidth={1.8} />
            </button>
            <button
              type="button"
              className="di-icon-btn"
              onClick={() => {
                setExpanded(false);
                setBump((b) => b + 1);
              }}
              aria-label="Collapse to notch"
              title="Collapse"
            >
              <Icon name="chevronUp" size={16} strokeWidth={1.8} />
            </button>
          </div>
        </div>

        <div className="di-body">
          {lastQ && <p className="di-q">{lastQ}</p>}
          <p className="di-a">{label}</p>
        </div>

        <div className="di-actions">
          <button type="button" className="di-btn di-btn--dismiss" onClick={dismiss}>
            <span className="di-btn-dot" aria-hidden="true" />
            Dismiss
          </button>
          <button type="button" className="di-btn di-btn--follow" onClick={followUp}>
            <Icon name="mic" size={14} strokeWidth={2} />
            Follow up
          </button>
        </div>
      </div>
    </div>
  );
}
