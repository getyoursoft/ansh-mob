/* StandbyView.jsx — lock-screen / ambient Standby Mode dock display for ANSH. */
import { useEffect, useState } from "react";
import Icon from "../components/Icon";
import { useAndroidBack } from "../hooks/useAndroidBack";
import "./standby.css";

function formatClock(now) {
  const h = String(now.getHours()).padStart(2, "0");
  const m = String(now.getMinutes()).padStart(2, "0");
  return `${h}:${m}`;
}

function formatDate(now) {
  return now.toLocaleDateString("en-US", {
    weekday: "short",
    month: "short",
    day: "numeric",
  });
}

function shortWeather(w) {
  if (w?.temp == null || !Number.isFinite(Number(w.temp))) return "";
  const t = `${Math.round(Number(w.temp))}°C`;
  const cond = String(w.condition || "").trim();
  return cond && cond !== "—" ? `${t} ${cond}` : t;
}

export default function StandbyView({
  open,
  onClose,
  weather,
  schedule = [],
  telemetry,
  onTalk,
}) {
  const [now, setNow] = useState(() => new Date());

  useAndroidBack(open, onClose);

  useEffect(() => {
    if (!open) return;
    const id = setInterval(() => setNow(new Date()), 10000);
    return () => clearInterval(id);
  }, [open]);

  if (!open) return null;

  const nextEvent =
    schedule.find((it) => it.now) || schedule.find((it) => !it.done && !it.alarm) || schedule[0];
  const nextAlarm = schedule.find((it) => /alarm|wake|morning/i.test(it.task || ""));
  const battery =
    telemetry?.batteryPct != null && Number.isFinite(Number(telemetry.batteryPct))
      ? Math.round(Number(telemetry.batteryPct))
      : null;
  const wText = shortWeather(weather);

  return (
    <div className="sb-root" role="dialog" aria-modal="true" aria-label="ANSH Standby Mode">
      <header className="sb-top">
        <div className="sb-brand-wrap">
          <span className="sb-dot" aria-hidden="true" />
          <span className="sb-brand">ANSH</span>
          <span className="sb-tag">STANDBY</span>
        </div>
        <div className="sb-top-right">
          {battery != null && (
            <span className="sb-batt">
              <Icon name="bolt" size={12} strokeWidth={2} />
              {battery}%
            </span>
          )}
          <button
            type="button"
            className="sb-close"
            onClick={onClose}
            aria-label="Exit Standby Mode"
          >
            <Icon name="close" size={17} strokeWidth={1.8} />
          </button>
        </div>
      </header>

      <main className="sb-main">
        <div className="sb-clock-block">
          <time className="sb-time">{formatClock(now)}</time>
          <p className="sb-date">
            {formatDate(now)}
            {wText ? ` · ${wText}` : ""}
          </p>
        </div>

        <div className="sb-cards">
          <div className="sb-card">
            <div className="sb-card-top">
              <Icon name="calendar" size={15} strokeWidth={1.7} />
              <span>{nextEvent?.time || "Today"}</span>
            </div>
            <strong className="sb-card-title">{nextEvent?.task || "No upcoming events"}</strong>
            <span className="sb-card-sub">
              {nextEvent?.note || (nextEvent ? "Scheduled" : "Schedule is clear")}
            </span>
          </div>

          <div className="sb-card">
            <div className="sb-card-top">
              <Icon name="clock" size={15} strokeWidth={1.7} />
              <span>{nextAlarm?.time || "—"}</span>
            </div>
            <strong className="sb-card-title">{nextAlarm?.task || "Morning Alarm"}</strong>
            <span className="sb-card-sub">{nextAlarm ? "Upcoming" : "No alarm set"}</span>
          </div>
        </div>
      </main>

      <footer className="sb-foot">
        <button
          type="button"
          className="sb-orb-btn"
          onClick={() => {
            onClose?.();
            onTalk?.();
          }}
          aria-label="Tap to speak to ANSH"
        >
          <span className="sb-orb-ring" aria-hidden="true" />
          <span className="sb-orb-core" aria-hidden="true">
            <span className="ansh-wave" aria-hidden="true">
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
        <p className="sb-hint">Say “Hey Ansh” or tap to speak</p>
      </footer>
    </div>
  );
}
