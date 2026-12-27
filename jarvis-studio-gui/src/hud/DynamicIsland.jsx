/* DynamicIsland.jsx — floating ANSH voice overlay (compact notch pill & expanded card).
 * NEVER pops up on app open / restored chats / greetings.
 * Shows ONLY when ANSH becomes active (user speaks, taps mic, or sends a request),
 * and automatically disappears 5 seconds after returning to idle. */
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
  const [visible, setVisible] = useState(false);
  const [expanded, setExpanded] = useState(false);
  const hideTimer = useRef(null);
  const wasActive = useRef(false);
  const active = status !== "idle";

  // Extract latest user prompt + assistant reply (for display when active/just finished).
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

  // Strictly event-driven on `status`:
  // - App launch with `status === "idle"` + restored messages => stays HIDDEN.
  // - `idle` -> active (user speaks / taps Talk / sends prompt) => SHOWS immediately.
  // - active -> `idle` (finished replying) => shows reply, AUTO-HIDES after 5 seconds.
  useEffect(() => {
    const clearTimer = () => {
      if (hideTimer.current) {
        clearTimeout(hideTimer.current);
        hideTimer.current = null;
      }
    };

    if (disabled) {
      clearTimer();
      const t = setTimeout(() => {
        setVisible(false);
        setExpanded(false);
      }, 0);
      return () => clearTimeout(t);
    }

    if (active) {
      clearTimer();
      wasActive.current = true;
      const expandNow = status === "speaking" || (status === "thinking" && Boolean(lastQ));
      const t = setTimeout(() => {
        setVisible(true);
        if (expandNow) setExpanded(true);
      }, 0);
      return () => clearTimeout(t);
    }

    if (wasActive.current) {
      wasActive.current = false;
      clearTimer();
      const tShow = setTimeout(() => {
        setVisible(true);
        if (lastA) setExpanded(true);
      }, 0);
      hideTimer.current = setTimeout(() => {
        setVisible(false);
        setExpanded(false);
        hideTimer.current = null;
      }, AUTO_HIDE_MS);
      return () => {
        clearTimeout(tShow);
        clearTimer();
      };
    }

    return clearTimer;
  }, [active, status, disabled, lastQ, lastA]);

  const scheduleHide = () => {
    if (hideTimer.current) clearTimeout(hideTimer.current);
    if (!active) {
      hideTimer.current = setTimeout(() => {
        setVisible(false);
        setExpanded(false);
        hideTimer.current = null;
      }, AUTO_HIDE_MS);
    }
  };

  if (!visible || disabled) return null;

  const dismiss = () => {
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
      hideTimer.current = null;
    }
    wasActive.current = false;
    setVisible(false);
    setExpanded(false);
    if (active) onStop?.();
  };

  const followUp = () => {
    if (hideTimer.current) {
      clearTimeout(hideTimer.current);
      hideTimer.current = null;
    }
    wasActive.current = true;
    setVisible(true);
    setExpanded(true);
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
            scheduleHide();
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
            : lastA || "Done.";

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
                if (hideTimer.current) {
                  clearTimeout(hideTimer.current);
                  hideTimer.current = null;
                }
                setVisible(false);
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
                scheduleHide();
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
