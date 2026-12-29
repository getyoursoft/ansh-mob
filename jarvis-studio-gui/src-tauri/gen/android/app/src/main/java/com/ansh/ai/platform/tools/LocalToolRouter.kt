package com.ansh.ai.platform.tools

/**
 * Ultra-fast deterministic Hinglish / Hindi / English command matcher so everyday
 * phone actions fire instantly (<5 ms) in Chat & Voice without wasting an LLM call.
 */
object LocalToolRouter {

    data class MatchedTool(
        val toolId: String,
        val value: Int = 0,
        val query: String = "",
        val hour: Int = -1,
        val minute: Int = 0,
    )

    fun match(raw: String): MatchedTool? {
        val text = raw.trim().lowercase()
        if (text.isEmpty() || text.length > 90) return null

        // Flashlight / Torch (English, Roman Hinglish & Devanagari)
        if (Regex("\\b(torch|flashlight|flash)\\b|टॉर्च|फ्लैश").containsMatchIn(text)) {
            if (Regex("\\b(off|band|close|disable|stop|bujha)\\b|बंद").containsMatchIn(text)) {
                return MatchedTool("flashlight_off")
            }
            if (Regex("\\b(on|chalu|open|start|jala|enable)\\b|चालू|ऑन|जला").containsMatchIn(text)) {
                return MatchedTool("flashlight_on")
            }
        }

        // Wi-Fi / Bluetooth panels
        if (Regex("\\b(wifi|wi-fi)\\b").containsMatchIn(text) &&
            Regex("\\b(open|khol|setting|panel|on|off|connect|check)\\b").containsMatchIn(text)
        ) {
            return MatchedTool("open_wifi_settings")
        }
        if (Regex("\\bbluetooth\\b").containsMatchIn(text) &&
            Regex("\\b(open|khol|setting|on|off|connect)\\b").containsMatchIn(text)
        ) {
            return MatchedTool("open_bluetooth_settings")
        }

        // DND / Ringer
        if (Regex("\\b(dnd|do not disturb)\\b").containsMatchIn(text)) {
            return if (Regex("\\b(off|band|disable)\\b").containsMatchIn(text)) {
                MatchedTool("dnd_off")
            } else {
                MatchedTool("dnd_on")
            }
        }
        if (Regex("\\bvibrate\\b").containsMatchIn(text)) return MatchedTool("ringer_vibrate")
        if (Regex("\\bsilent\\b").containsMatchIn(text) && text.length < 30) return MatchedTool("ringer_silent")

        // Volume & Mute (English, Roman Hinglish & Devanagari)
        if (Regex("\\bunmute\\b|अनम्यूट").containsMatchIn(text)) return MatchedTool("unmute")
        if (Regex("\\bmute\\b|म्यूट").containsMatchIn(text)) return MatchedTool("mute")
        if (Regex("\\b(volume|awaaz|sound)\\b|वॉल्यूम|आवाज़|आवाज").containsMatchIn(text)) {
            if (Regex("\\b(up|badha|increase|loud|high|zyada)\\b|बढ़ा|ज्यादा|ऊंचा").containsMatchIn(text)) {
                return MatchedTool("volume_up", value = 2)
            }
            if (Regex("\\b(down|kam|decrease|low|slow|dhire)\\b|कम|धीमा|नीचे").containsMatchIn(text)) {
                return MatchedTool("volume_down", value = 2)
            }
        }

        // Media playback
        if (Regex("\\b(next song|next track|agla gaana|skip)\\b").containsMatchIn(text)) return MatchedTool("media_next")
        if (Regex("\\b(previous song|previous track|pichla gaana)\\b").containsMatchIn(text)) return MatchedTool("media_previous")
        if (Regex("^(play|pause|resume|play pause|gaana roko|music pause)$").containsMatchIn(text)) {
            return MatchedTool("media_play_pause")
        }

        // Brightness
        Regex("\\bbrightness\\s+(?:to\\s+|ko\\s+)?(\\d{1,3})\\b").find(text)?.let { m ->
            val pct = m.groupValues[1].toIntOrNull()?.coerceIn(5, 100) ?: return@let
            return MatchedTool("brightness", value = pct)
        }

        // Lock screen
        if (Regex("\\b(lock screen|lock phone|phone lock|screen lock)\\b").containsMatchIn(text)) {
            return MatchedTool("lock_screen")
        }

        // Timer ("10 minute timer", "set timer for 5 min")
        if (Regex("\\btimer\\b").containsMatchIn(text)) {
            Regex("(\\d{1,3})\\s*(?:min|minute|minutes|m)\\b").find(text)?.let { m ->
                val mins = m.groupValues[1].toIntOrNull()?.coerceIn(1, 720) ?: return@let
                return MatchedTool("set_timer", value = mins)
            }
        }

        // Alarm ("7 baje alarm", "set alarm for 7:30")
        if (Regex("\\balarm\\b").containsMatchIn(text)) {
            Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm|baje|subah|shaam|raat)?").find(text)?.let { m ->
                var h = m.groupValues[1].toIntOrNull() ?: return@let
                val min = m.groupValues[2].toIntOrNull() ?: 0
                val meridiem = m.groupValues[3]
                if ((meridiem == "pm" || meridiem == "shaam" || meridiem == "raat") && h in 1..11) h += 12
                if (meridiem == "am" && h == 12) h = 0
                if (h in 0..23 && min in 0..59) return MatchedTool("set_alarm", hour = h, minute = min)
            }
        }

        // Open app ("open youtube", "whatsapp kholo")
        Regex("^open\\s+([a-z0-9 ._-]{2,28})$").find(text)?.let { m ->
            val app = m.groupValues[1].trim()
            if (app !in setOf("it", "this", "that", "settings panel")) {
                return MatchedTool("open_app", query = app)
            }
        }
        Regex("^([a-z0-9 ._-]{2,28})\\s+(kholo|khol do|open karo)$").find(text)?.let { m ->
            return MatchedTool("open_app", query = m.groupValues[1].trim())
        }

        return null
    }
}
