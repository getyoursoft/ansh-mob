import { useEffect, useState } from "react";
import { androidPlatform } from "../brain/platform";
import { GEMINI_TTS_VOICES, listVoices, setSpeechVoice, webSpeechTTS } from "../brain/platform/webspeech";
import { Field } from "./Sheet";

/** Which voice speaks ANSH's replies. "" auto-picks Google Speech Services on Android
 *  (smooth, instant, zero API quota), or pick a Google Gemini Neural voice above. */
export default function VoicePicker({ value, onChange }) {
  const [voices, setVoices] = useState(null);
  const [engine, setEngine] = useState("");
  const [testing, setTesting] = useState(false);

  useEffect(() => {
    let alive = true;
    let timer;
    // The first call starts the speech engine; it reports `ready` once it can list.
    const load = async (tries) => {
      const { ready, engine: active, voices: found } = await listVoices();
      if (!alive) return;
      if (active) setEngine(active);
      if (!ready && tries > 0) timer = setTimeout(() => void load(tries - 1), 700);
      else setVoices(found);
    };
    void load(4);
    return () => {
      alive = false;
      clearTimeout(timer);
    };
  }, []);

  const testVoice = async () => {
    if (testing) {
      await webSpeechTTS.stop();
      setTesting(false);
      return;
    }
    setTesting(true);
    try {
      setSpeechVoice(value || "");
      await webSpeechTTS.speak("Hey Ansh! Ab meri Google voice bilkul smooth aa rahi hai na?");
    } finally {
      setTesting(false);
    }
  };

  const isGeminiVoice = Boolean(value) && value.startsWith("gemini:");
  const missing =
    Boolean(value) && !isGeminiVoice && voices !== null && !voices.some((v) => v.name === value);
  return (
    <Field label="Voice">
      <select
        aria-label="Voice"
        value={value}
        onChange={(event) => onChange(event.target.value)}
      >
        <option value="">Automatic — Google TTS (instant &amp; natural)</option>
        <optgroup label="Google Gemini Neural (uses Gemini key quota)">
          {GEMINI_TTS_VOICES.map((v) => (
            <option key={v.id} value={v.id}>
              {v.name} — {v.desc}
            </option>
          ))}
        </optgroup>
        {missing && <option value={value}>{value} (not installed)</option>}
        {(voices ?? []).length > 0 && (
          <optgroup label="Device / Browser voices (offline fallback)">
            {(voices ?? []).map((v) => (
              <option key={v.name} value={v.name}>
                {v.language} · {v.name}
                {v.network ? " · online" : ""}
              </option>
            ))}
          </optgroup>
        )}
      </select>
      <p className="sp-desc">
        {isGeminiVoice
          ? "Uses Google Gemini Neural TTS (Hindi, Hinglish & English) with automatic fallback to your phone's Google TTS if quota is hit or slow."
          : !value
            ? engine === "com.google.android.tts"
              ? "Connected to Google Speech Services (smooth Hindi/Hinglish/English, instant & zero API quota). Pick a Gemini voice above for cloud neural speech."
              : engine && engine !== "browser"
                ? `Using ${engine}. Install or select "Speech Services by Google" in Open speech settings for the smoothest voice.`
                : "Uses your phone's built-in Google Speech Services (instant, natural Hindi/Hinglish/English, zero API quota). Pick a Gemini voice above for cloud neural speech."
            : voices === null
            ? "Loading the phone's voices…"
            : voices.length
              ? "Applies when you save changes. More voices come from the phone's speech settings."
              : "No voices are installed yet. Add one in the phone's speech settings."}
      </p>
      <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
        <button type="button" className="sp-btn sp-btn--primary" onClick={() => void testVoice()}>
          {testing ? "Stop test" : "Test voice"}
        </button>
        <button
          type="button"
          className="sp-btn"
          onClick={() => void androidPlatform.system.control("speech")}
        >
          Open speech settings
        </button>
      </div>
    </Field>
  );
}
