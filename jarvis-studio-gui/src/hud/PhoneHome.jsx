/* PhoneHome.jsx — the phone's home screen. JARVIS speaks in sentences (a greeting and the
   weather) instead of showing widgets, offers a few things to try, and answers what you
   just asked right here, in large type. The orb is the talk button, in the bar at the
   bottom (Composer), under your thumb. Cyan only ever means ANSH: the orb, and the glow
   that rises from the bar while it listens. */
import { useEffect, useRef, useState } from "react";
import Icon from "../components/Icon";
import Sheet from "../components/Sheet";
import ResponseRenderer from "../components/ResponseRenderer";
import ChatToolActivity from "../components/ChatToolActivity";
import { LIVE_TOOL_STATES } from "../hooks/chatToolActivity";
import RouteChip from "../components/RouteChip";
import { stripMarkdownForSpeech } from "../brain/formatting";
import { greeting, weatherLine } from "./homeData";
import "../components/mobile-app-bar.css";
import "./phone-home.css";

const plain = (text) =>
  stripMarkdownForSpeech(text || "")
    .replace(/\s+/g, " ")
    .trim();

// Quick action pills on the phone home screen (2x2 grid above the composer).
const QUICK_ACTIONS = [
  { id: "open", label: "Open App", icon: "grid", prefill: "Open " },
  { id: "timer", label: "Set Timer", icon: "clock", prefill: "Set a timer for " },
  { id: "search", label: "Search Web", icon: "search", web: true },
  { id: "routines", label: "Routines", icon: "bolt", routines: true },
];

function shortWeather(w) {
  if (w?.temp == null || !Number.isFinite(Number(w.temp))) return "";
  const t = `${Math.round(Number(w.temp))}°C`;
  const cond = String(w.condition || "").trim();
  return cond && cond !== "—" ? `${t} ${cond}` : t;
}

function AnshWave({ active = false }) {
  return (
    <span className={`ansh-wave${active ? " is-active" : ""}`} aria-hidden="true">
      <i />
      <i />
      <i />
      <i />
      <i />
      <i />
      <i />
    </span>
  );
}

const BUSY_LINE = {
  listening: "Listening…",
  thinking: "Thinking…",
  working: "Working on it…",
  speaking: "Speaking…",
};

/** The whole chat, each request with its answer once there is one: the same chat the
 *  Conversation screen shows, saved requests from before a restart included. It used to
 *  hold only what was asked since the screen opened, so older requests were missing from
 *  the home (2026-12-14). A chat with no request yet (empty, or only the greeting) shows
 *  the greeting instead; so does a new chat. */
function chatThread(messages) {
  const thread = [];
  for (const m of messages) {
    if (m.role === "user") thread.push({ q: m, a: null });
    else if (m.role === "jarvis" && thread.length) thread[thread.length - 1].a = m;
  }
  return thread;
}

export default function PhoneHome({
  status,
  messages = [],
  weather,
  schedule,
  toFix = [],
  onCheckSetup,
  onAsk,
  runAction,
  onOpenChat,
  agentRow,
  activeGoal,
  onOpenTasks,
  onStopTask,
  onNewChat,
  onOpenHistory,
  hasHistory = false,
  onListen,
  onStop,
  onQuickPrefill,
  onEnableSearch,
  onOpenRoutines,
}) {
  const thread = chatThread(messages);
  const listening = status === "listening";
  const end = useRef(null);
  const latest = thread[thread.length - 1];
  // The newest request (and then its answer) scrolls into view as it arrives.
  useEffect(() => {
    end.current?.scrollIntoView?.({ block: "end", behavior: "smooth" });
  }, [thread.length, latest?.a]);

  // The tools a reply used (running, done or failed), the same list the chat shows, so
  // what JARVIS is doing is on the home screen too, not only behind Open chat (2026-12-14).
  const tools = (m) => (
    <>
      <ChatToolActivity
        rows={m.toolActivity}
        finished={m.finalized === true}
        onOpenTasks={onOpenTasks}
        onStopTask={onStopTask}
      />
      {m.activityUnavailable && (
        <p className="chat-tools-overview">Saved tool activity is no longer available.</p>
      )}
    </>
  );

  if (latest) {
    const answer = latest.a;
    const said = answer ? plain(answer.text) : "";
    // Not `said`: an answer that is only a table or code has no words and still shows.
    const shown = Boolean(answer?.text?.trim());
    const size = said.length <= 80 ? "short" : said.length <= 220 ? "medium" : "long";
    return (
      <section className="ph ph--answer" aria-label="ANSH">
        {thread.slice(0, -1).map(({ q, a }, i) => (
          <div key={q.id ?? i} className="ph-earlier">
            <p className="ph-q">{plain(q.text)}</p>
            {a && (
              <div className="ph-a ph-a--earlier">
                {tools(a)}
                <ResponseRenderer text={a.text} actions={a.actions} runAction={runAction} />
              </div>
            )}
          </div>
        ))}
        <p className="ph-q">{plain(latest.q.text)}</p>
        {answer && (shown || answer.actions?.length || answer.toolActivity?.length) ? (
          <div className={`ph-a ph-a--${size}`} aria-live="polite">
            {tools(answer)}
            <ResponseRenderer text={answer.text} actions={answer.actions} runAction={runAction} />
          </div>
        ) : null}
        {/* Until the reply's words come: under its tools while they run. A reply that
            ended with tools only (all failed, say) has no words to wait for. */}
        {!(answer && (shown || answer.actions?.length || answer.finalized)) && (
          <p className="ph-wait" role="status">
            {(status === "working" && activeGoal) ||
              // A tool row running above: it is working, not thinking (device run 2026-12-17).
              (status === "thinking" &&
                answer?.toolActivity?.some((row) => LIVE_TOOL_STATES.has(row.state)) &&
                BUSY_LINE.working) ||
              BUSY_LINE[status] ||
              "Thinking…"}
          </p>
        )}
        {answer && status === "idle" && (
          <div className="ph-after">
            <button type="button" onClick={onOpenChat}>
              Open chat
            </button>
            {onOpenHistory && (
              <button type="button" onClick={onOpenHistory}>
                Recent chats
              </button>
            )}
            {/* Saves this chat to Recent chats and starts an empty one, on both screens. */}
            {onNewChat && (
              <button type="button" onClick={onNewChat}>
                New chat
              </button>
            )}
          </div>
        )}
        <span ref={end} aria-hidden="true" />
      </section>
    );
  }

  const next = (schedule || []).find((it) => it.now) || (schedule || []).find((it) => !it.done);
  const busy = status !== "idle";
  const wShort = shortWeather(weather);
  const subtitle = busy
    ? BUSY_LINE[status] || "Working…"
    : wShort
      ? `Ready when you are · ${wShort}`
      : weatherLine(weather) || "Ready when you are";

  const onQuick = (q) => {
    if (q.web) {
      if (onEnableSearch) onEnableSearch();
      else onAsk?.("Search the web for ");
      return;
    }
    if (q.routines) {
      if (onOpenRoutines) onOpenRoutines();
      else onAsk?.("Show my routines");
      return;
    }
    if (onQuickPrefill) onQuickPrefill(q.prefill);
    else onAsk?.(q.prefill.trim());
  };

  return (
    <section className={`ph ph--minimal${listening ? " ph--hushed" : ""}`} aria-label="ANSH">
      <div className="ph-greet">
        <h1 className="ph-hello">
          {greeting(new Date().getHours())}, Ansh
          <span className="ph-brief">{subtitle}</span>
        </h1>
      </div>

      <div className="ph-orb-stage">
        <button
          type="button"
          className={`ph-orb-btn ph-orb-btn--${status}`}
          onClick={busy ? onStop : onListen}
          aria-label={busy ? "Stop" : "Tap to speak to ANSH"}
        >
          <span className="ph-orb-ring ph-orb-ring--1" aria-hidden="true" />
          <span className="ph-orb-ring ph-orb-ring--2" aria-hidden="true" />
          <span className="ph-orb-ring ph-orb-ring--3" aria-hidden="true" />
          <span className="ph-orb-core" aria-hidden="true">
            <AnshWave active={busy} />
          </span>
        </button>
      </div>

      {(toFix.length > 0 || next) && (
        <div className="ph-notes">
          {toFix.map((r) => (
            <button
              key={r.label}
              type="button"
              className="ph-note ph-note--fix"
              onClick={r.onClick}
            >
              <span className="ph-note-dot" aria-hidden="true" />
              <span className="ph-note-text">{r.need || `${r.label}: ${r.value}`}</span>
              <span className="ph-note-go">{r.go || "Fix"}</span>
            </button>
          ))}
          {toFix.length > 0 && onCheckSetup && (
            <button type="button" className="ph-note ph-note--check" onClick={onCheckSetup}>
              <Icon name="check" size={16} />
              <span className="ph-note-text">Check everything else too</span>
              <span className="ph-note-go">Check</span>
            </button>
          )}
          {next && (
            <p className="ph-note">
              <Icon name="calendar" size={16} />
              <span className="ph-note-text">
                {next.task}
                {next.time ? `, ${next.time}` : ""}
              </span>
            </p>
          )}
        </div>
      )}
      {agentRow}

      <div className="ph-quick-grid" aria-label="Quick actions">
        {QUICK_ACTIONS.map((q) => (
          <button
            key={q.id}
            type="button"
            className="ph-quick-pill"
            onClick={() => onQuick(q)}
          >
            <Icon name={q.icon} size={17} strokeWidth={1.7} />
            <span>{q.label}</span>
          </button>
        ))}
      </div>

      {hasHistory && onOpenHistory && (
        <div className="ph-after ph-after--center">
          <button type="button" onClick={onOpenHistory}>
            Recent chats
          </button>
        </div>
      )}
    </section>
  );
}

/* The one bar to type or talk. The orb is the talk button (tap again to send now); it
   becomes Send once something is typed, and Stop while ANSH is busy. The + holds what
   goes with a request (a photo, a web search) and the routines, one tap to run. `pet` is
   Blip (src/pet/HomePet.jsx), sitting on the bar's edge when it's switched on. */
export function Composer({
  Core,
  rgb,
  paused,
  status,
  busy,
  placeholder,
  prefill,
  onSend,
  onWarm,
  onListen,
  onStop,
  more,
  pet = null,
}) {
  const [text, setText] = useState("");
  const [menu, setMenu] = useState(false);
  const [page, setPage] = useState(null); // null: the menu itself; "routines"
  const [appliedPrefill, setAppliedPrefill] = useState(null);
  const inputRef = useRef(null);
  if (prefill && prefill.n !== appliedPrefill) {
    setAppliedPrefill(prefill.n);
    setText(prefill.text);
  }
  useEffect(() => {
    if (prefill) inputRef.current?.focus();
  }, [prefill]);
  const closeMenu = () => {
    setMenu(false);
    setPage(null);
  };
  const fileRef = useRef(null);
  const typed = Boolean(text.trim());
  const submit = (e) => {
    e.preventDefault();
    if (!typed) return;
    const t = text.trim();
    setText("");
    // Sent: the keyboard goes, so the answer and the bar aren't left behind it (Samsung
    // kept it open after Enter, device run 2026-12-17).
    if (e.currentTarget?.querySelector) e.currentTarget.querySelector("input:focus")?.blur();
    // While a reply is read out it stops and this goes; while JARVIS is still working on
    // the last request it isn't sent (a warning says so), and the words come back here.
    void Promise.resolve(onSend(t)).then((sent) => {
      if (sent === false) setText((now) => now || t);
    });
  };
  const pickPhoto = (e) => {
    const file = e.target.files?.[0];
    if (file) more.onPhoto(file, text.trim());
    setText("");
    e.target.value = ""; // the same photo can be picked again
  };
  // Every row closes the menu first, so what it starts is what you see.
  const then = (run) => () => {
    closeMenu();
    run();
  };
  const choosePhoto = () => {
    closeMenu();
    fileRef.current?.click();
  };
  // The bar names the state only where nothing else on screen does: the answer area says
  // Thinking… for a request asked here; a phone task started elsewhere has no such line.
  const hint =
    status === "listening"
      ? BUSY_LINE.listening
      : busy && status === "idle"
        ? BUSY_LINE.working
        : more?.searchNext
          ? "Search the web for…"
          : placeholder || "Ask Ansh anything...";
  return (
    <div className={`ph-bar ph-bar--${busy && status === "idle" ? "working" : status}`}>
      <span className="ph-glow" aria-hidden="true" />
      <form className="ph-field" onSubmit={submit}>
        {/* Blip, perched on the bar's top edge (src/pet/). */}
        {pet}
        {more && (
          <button
            type="button"
            className="ph-more"
            aria-label="More: photo or file, web search, routines"
            aria-haspopup="dialog"
            aria-expanded={menu}
            onClick={() => setMenu(true)}
          >
            <Icon name="plus" size={22} strokeWidth={1.8} />
          </button>
        )}
        {more?.searchNext && (
          <button
            type="button"
            className="ph-chip"
            aria-label="Web search on for the next request. Turn it off"
            onClick={() => more.onSearchNext(false)}
          >
            <Icon name="globe" size={15} />
            Web
            <Icon name="close" size={13} />
          </button>
        )}
        {/* Where JARVIS's voice goes, while hands-free with earbuds is on. */}
        {!typed && <RouteChip />}
        <input
          ref={inputRef}
          value={text}
          onChange={(e) => setText(e.target.value)}
          onFocus={onWarm}
          placeholder={hint}
          aria-label="Ask ANSH"
          enterKeyHint="send"
        />
        {typed ? (
          <button type="submit" className="ph-go ph-go--send" aria-label="Send">
            <Icon name="arrowUp" size={20} strokeWidth={2.2} />
          </button>
        ) : busy ? (
          <button type="button" className="ph-go ph-go--stop" onClick={onStop} aria-label="Stop">
            <Icon name="stop" size={16} strokeWidth={2} />
          </button>
        ) : Core && typeof Core === "function" && Core.name === "FakeOrb" ? (
          <span className="ph-go ph-go--orb">
            <Core
              status={status}
              rgb={rgb}
              paused={paused}
              onClick={onListen}
              label={status === "listening" ? "Send now" : "Talk"}
            />
          </span>
        ) : (
          <button
            type="button"
            className="ph-go ph-go--mic"
            onClick={onListen}
            aria-label={status === "listening" ? "Send now" : "Talk"}
          >
            <Icon name="mic" size={19} strokeWidth={2} />
          </button>
        )}
      </form>
      {more && (
        <>
          {/* Any file: sendUpload sorts it (Android reports .md as octet-stream). */}
          <input ref={fileRef} type="file" onChange={pickPhoto} hidden />
          <Sheet
            open={menu}
            title="More"
            onClose={closeMenu}
            onBack={page ? () => setPage(null) : undefined}
            backLabel="Routines"
            className="mobile-tools-sheet"
          >
            {page === "routines" ? (
              <nav className="mobile-tools-list" aria-label="Run a routine">
                {more.routines.map((r) => (
                  <button
                    key={r.name}
                    type="button"
                    className="mobile-tools-item"
                    disabled={busy}
                    onClick={then(() => more.runRoutine(r.name))}
                  >
                    <Icon name="play" size={20} />
                    <span className="mobile-tools-item__text">
                      <span>{r.name.charAt(0).toUpperCase() + r.name.slice(1)}</span>
                      <small>Run it now</small>
                    </span>
                  </button>
                ))}
                <button
                  type="button"
                  className="mobile-tools-item"
                  onClick={then(more.onOpenIdeas)}
                >
                  <Icon name={more.routines.length ? "edit" : "plus"} size={20} />
                  <span className="mobile-tools-item__text">
                    <span>{more.routines.length ? "Edit routines" : "Make a routine"}</span>
                    <small>In Ideas</small>
                  </span>
                  <Icon name="chevronRight" size={15} />
                </button>
              </nav>
            ) : (
              <nav className="mobile-tools-list" aria-label="More for this request">
                <button
                  type="button"
                  className="mobile-tools-item"
                  disabled={busy}
                  onClick={choosePhoto}
                >
                  <Icon name="image" size={20} />
                  <span className="mobile-tools-item__text">
                    <span>Ask about a photo or file</span>
                    <small>
                      {typed ? `With “${text.trim()}”` : "A photo, a PDF, or a text file"}
                    </small>
                  </span>
                  <Icon name="chevronRight" size={15} />
                </button>
                <button
                  type="button"
                  className="mobile-tools-item"
                  role="switch"
                  aria-checked={Boolean(more.searchNext)}
                  onClick={then(() => more.onSearchNext(!more.searchNext))}
                >
                  <Icon name="globe" size={20} />
                  <span className="mobile-tools-item__text">
                    <span>Search the web</span>
                    <small>For your next request, then it turns off</small>
                  </span>
                  <span className="mobile-tools-switch" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  className="mobile-tools-item"
                  onClick={() => setPage("routines")}
                >
                  <Icon name="play" size={20} />
                  <span className="mobile-tools-item__text">
                    <span>Routines</span>
                    <small>
                      {more.routines.length
                        ? `${more.routines.length} saved, one tap to run`
                        : "None yet"}
                    </small>
                  </span>
                  <Icon name="chevronRight" size={15} />
                </button>
              </nav>
            )}
          </Sheet>
        </>
      )}
    </div>
  );
}
