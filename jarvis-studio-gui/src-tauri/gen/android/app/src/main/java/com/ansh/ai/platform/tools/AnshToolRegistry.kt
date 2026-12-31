package com.ansh.ai.platform.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Base64
import com.ansh.ai.data.models.DeviceSupportLevel
import com.ansh.ai.data.models.ToolRisk
import com.ansh.ai.data.repository.DirectWebSearch
import com.ansh.ai.data.repository.SecretKeyRepository
import com.ansh.ai.platform.screen.ScreenShareService
import com.ansh.ai.platform.vision.VisionAnalyzer
import com.jarvis.phone.AnshNativeFacade
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Structured, permission-aware native device tool registry.
 * Covers every verified Android action exposed by `DirectActions.kt`, AlarmClock intents,
 * settings panels, and launchable apps — zero arbitrary shell execution.
 */
object AnshToolRegistry {

    data class ToolDefinition(
        val id: String,
        val title: String,
        val description: String,
        val risk: ToolRisk,
        val support: DeviceSupportLevel,
        val requiresBiometric: Boolean = false,
    )

    data class ToolResult(
        val ok: Boolean,
        val summary: String,
    )

    private val appAliases = mapOf(
        "yt" to listOf("youtube"),
        "utube" to listOf("youtube"),
        "u tube" to listOf("youtube"),
        "you tube" to listOf("youtube"),
        "wa" to listOf("whatsapp"),
        "insta" to listOf("instagram"),
        "ig" to listOf("instagram"),
        "fb" to listOf("facebook"),
        "gm" to listOf("gmail"),
        "mail" to listOf("gmail", "email"),
        "browser" to listOf("chrome", "brave", "firefox", "edge"),
        "map" to listOf("maps"),
        "cam" to listOf("camera"),
        "setting" to listOf("settings"),
        "calc" to listOf("calculator"),
        "alarm" to listOf("clock"),
    )

    val catalog: List<ToolDefinition> = listOf(
        ToolDefinition("flashlight_on", "Flashlight On", "Turns rear torch on via CameraManager.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("flashlight_off", "Flashlight Off", "Turns rear torch off via CameraManager.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_play_pause", "Play / Pause Media", "Toggles active media session.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_play", "Play Media", "Resumes active media session.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_pause", "Pause Media", "Pauses active media session.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_next", "Next Track", "Skips to next media track.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_previous", "Previous Track", "Returns to previous media track.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("volume_up", "Volume Up", "Raises media volume safely.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("volume_down", "Volume Down", "Lowers media volume safely.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("mute", "Mute Volume", "Mutes media volume.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("unmute", "Unmute Volume", "Restores media volume.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("dnd_on", "Do Not Disturb On", "Requires Notification Policy access.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("dnd_off", "Do Not Disturb Off", "Restores normal interruptions.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("ringer_normal", "Ringer Normal", "Restores normal ring mode.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("ringer_vibrate", "Vibrate Mode", "Switches ringer to vibrate.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("ringer_silent", "Silent Mode", "Silences ringer mode.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("brightness", "Set Brightness", "Requires WRITE_SETTINGS grant.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("auto_rotate_on", "Auto-Rotate On", "Turns screen auto-rotate on.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("auto_rotate_off", "Auto-Rotate Off", "Locks screen orientation.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("set_timer", "Set Timer", "Starts a countdown timer in Clock app.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("set_alarm", "Set Alarm", "Creates an alarm in Clock app.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("open_app", "Open App", "Launches an installed app by name.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("youtube_search", "YouTube Search", "Searches directly inside YouTube app.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("youtube_play", "YouTube Play", "Opens YouTube search and auto-plays the matching video.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("navigate_maps", "Maps Directions", "Opens Google Maps navigation to a destination.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("play_music", "Play Music", "Plays a song/artist on Spotify or YouTube Music.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_now", "Now Playing", "Reads the active media session (needs Notification Access).", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("notifications_read", "Read Notifications", "Summarizes active notifications (needs Notification Access).", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_read", "Read Screen Buttons", "Lists visible clickable/editable controls via Accessibility.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_tap", "Tap Screen Button", "Taps Like, Share, Comment, Subscribe, Search or any visible button.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_type", "Type & Search", "Enters text into the open search/text field and submits.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_scroll", "Scroll Screen", "Scrolls active screen up or down.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_back", "Go Back", "Presses system Back via Accessibility.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("screen_home", "Go Home", "Returns to Android Home via Accessibility.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("see_screen", "See Live Screen", "Captures screen & analyzes with Gemini Vision.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("web_search", "Direct Web Search", "Searches DuckDuckGo / Google News / Wikipedia without an API key.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("open_wifi_settings", "Wi-Fi Panel", "Opens Android Wi-Fi settings panel (OS blocks silent toggle).", ToolRisk.LOW, DeviceSupportLevel.SETTINGS),
        ToolDefinition("open_bluetooth_settings", "Bluetooth Settings", "Opens Android Bluetooth settings.", ToolRisk.LOW, DeviceSupportLevel.SETTINGS),
        ToolDefinition("lock_screen", "Lock Screen", "Locks screen via Accessibility (requires confirmation).", ToolRisk.HIGH, DeviceSupportLevel.CONFIRM, requiresBiometric = false),
        ToolDefinition("raw_biometrics", "Raw Fingerprint Access", "Unavailable on Android — OS isolates biometric templates.", ToolRisk.HIGH, DeviceSupportLevel.UNAVAILABLE),
        ToolDefinition("silent_bg_camera", "Silent Background Camera", "Blocked by Android & ANSH privacy policy.", ToolRisk.HIGH, DeviceSupportLevel.UNAVAILABLE),
    )

    suspend fun execute(
        activity: Activity?,
        context: Context,
        toolId: String,
        value: Int = 0,
        query: String = "",
        app: String = "",
        hour: Int = -1,
        minute: Int = 0,
    ): ToolResult = withContext(Dispatchers.IO) {
        val timeoutMs = when (toolId) {
            "see_screen" -> 18_000L
            "youtube_play" -> 13_000L
            else -> 8_500L
        }
        val result = withTimeoutOrNull(timeoutMs) {
            when (toolId) {
                "open_wifi_settings" -> {
                    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Settings.Panel.ACTION_WIFI
                    } else {
                        Settings.ACTION_WIFI_SETTINGS
                    }
                    val ok = startSafe(context, Intent(action))
                    ToolResult(ok, if (ok) "Wi-Fi settings khol diya." else "Wi-Fi settings open nahi hua.")
                }
                "open_bluetooth_settings" -> {
                    val ok = startSafe(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                    ToolResult(ok, if (ok) "Bluetooth settings khol diya." else "Bluetooth settings open nahi hua.")
                }
                "set_timer" -> {
                    val mins = value.coerceIn(1, 720)
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
                        putExtra(AlarmClock.EXTRA_MESSAGE, query.ifBlank { "ANSH Timer" })
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    }
                    val ok = startSafe(context, intent) || startSafe(
                        context,
                        Intent(AlarmClock.ACTION_SET_TIMER).apply {
                            putExtra(AlarmClock.EXTRA_LENGTH, mins * 60)
                            putExtra(AlarmClock.EXTRA_MESSAGE, query.ifBlank { "ANSH Timer" })
                        },
                    )
                    ToolResult(ok, if (ok) "$mins minute ka timer set kar diya." else "Timer set nahi hua — Clock app check karo.")
                }
                "set_alarm" -> {
                    val h = hour.coerceIn(0, 23)
                    val m = minute.coerceIn(0, 59)
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, h)
                        putExtra(AlarmClock.EXTRA_MINUTES, m)
                        putExtra(AlarmClock.EXTRA_MESSAGE, query.ifBlank { "ANSH Alarm" })
                        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                    }
                    val ok = startSafe(context, intent)
                    val label = String.format(Locale.US, "%02d:%02d", h, m)
                    ToolResult(ok, if (ok) "$label ka alarm laga diya." else "Alarm set nahi hua — Clock app check karo.")
                }
                "youtube_search" -> {
                    val q = query.ifBlank { app }.trim()
                    if (q.isEmpty()) return@withTimeoutOrNull ToolResult(false, "YouTube pe kya search karna hai?")
                    val url = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")
                    val ytIntent = Intent(Intent.ACTION_VIEW, url).setPackage("com.google.android.youtube")
                    val ok = startSafe(context, ytIntent) || startSafe(context, Intent(Intent.ACTION_VIEW, url))
                    ToolResult(ok, if (ok) "YouTube pe '$q' search kar diya." else "YouTube open nahi hua.")
                }
                "youtube_play" -> {
                    val q = query.ifBlank { app }.trim()
                    if (q.isEmpty()) {
                        val raw = AnshNativeFacade.tapFirstYouTubeVideo("", 5_000L)
                        val obj = runCatching { JSONObject(raw) }.getOrNull()
                        return@withTimeoutOrNull ToolResult(
                            obj?.optBoolean("ok", false) ?: false,
                            obj?.optString("summary").orEmpty().ifBlank { "YouTube video check done." },
                        )
                    }
                    val url = Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")
                    val ytIntent = Intent(Intent.ACTION_VIEW, url).setPackage("com.google.android.youtube")
                    val opened = startSafe(context, ytIntent) || startSafe(context, Intent(Intent.ACTION_VIEW, url))
                    if (!opened) return@withTimeoutOrNull ToolResult(false, "YouTube open nahi hua.")
                    if (!AnshNativeFacade.isAccessibilityEnabled(context)) {
                        return@withTimeoutOrNull ToolResult(
                            true,
                            "YouTube pe '$q' search khol diya. Video auto-play ke liye Settings → Accessibility → ANSH on karo.",
                        )
                    }
                    kotlinx.coroutines.delay(1_100L)
                    val tapRaw = AnshNativeFacade.tapFirstYouTubeVideo(q, 6_500L)
                    val tapObj = runCatching { JSONObject(tapRaw) }.getOrNull()
                    ToolResult(
                        tapObj?.optBoolean("ok", false) ?: true,
                        tapObj?.optString("summary").orEmpty().ifBlank { "YouTube pe '$q' search khol diya." },
                    )
                }
                "navigate_maps" -> {
                    val dest = query.ifBlank { app }.trim()
                    if (dest.isEmpty()) return@withTimeoutOrNull ToolResult(false, "Kaha jaana hai? Destination batao.")
                    if (activity != null) {
                        val raw = AnshNativeFacade.executeDeviceAction(activity, "navigate", query = dest, mode = "driving")
                        val obj = runCatching { JSONObject(raw) }.getOrNull()
                        ToolResult(
                            obj?.optBoolean("ok", false) ?: false,
                            obj?.optString("summary").orEmpty().ifBlank { "Maps open kiya." },
                        )
                    } else {
                        val uri = Uri.parse("google.navigation:q=${Uri.encode(dest)}")
                        val ok = startSafe(context, Intent(Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps")) ||
                            startSafe(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(dest)}")))
                        ToolResult(ok, if (ok) "Maps navigation shuru: $dest." else "Maps app open nahi hua.")
                    }
                }
                "play_music" -> {
                    val song = query.trim()
                    if (song.isEmpty()) return@withTimeoutOrNull ToolResult(false, "Konsa gaana bajana hai?")
                    if (activity != null) {
                        val raw = AnshNativeFacade.executeDeviceAction(activity, "play", query = song, app = app)
                        val obj = runCatching { JSONObject(raw) }.getOrNull()
                        ToolResult(
                            obj?.optBoolean("ok", false) ?: false,
                            obj?.optString("summary").orEmpty().ifBlank { "Music request sent." },
                        )
                    } else {
                        val searchUrl = Uri.parse("https://music.youtube.com/search?q=${Uri.encode(song)}")
                        val ok = startSafe(context, Intent(Intent.ACTION_VIEW, searchUrl))
                        ToolResult(ok, if (ok) "Music search khol diya: $song." else "ANSH open karke music chalao.")
                    }
                }
                "media_now" -> {
                    val raw = AnshNativeFacade.getNowPlayingJson(context)
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (obj == null || !obj.optBoolean("ok", false)) {
                        ToolResult(false, obj?.optString("summary").orEmpty().ifBlank { "Nothing is playing." })
                    } else {
                        val title = obj.optString("title").ifBlank { "Unknown track" }
                        val artist = obj.optString("artist")
                        val stateWord = if (obj.optBoolean("playing", false)) "Playing" else "Paused"
                        ToolResult(true, if (artist.isNotBlank()) "$stateWord: $title by $artist" else "$stateWord: $title")
                    }
                }
                "notifications_read" -> {
                    if (!AnshNativeFacade.isNotificationAccessEnabled(context)) {
                        return@withTimeoutOrNull ToolResult(false, "Notification access off hai. Automation → Alerts Access on karo.")
                    }
                    val raw = AnshNativeFacade.getActiveNotificationsJson()
                    val arr = runCatching { org.json.JSONArray(raw) }.getOrNull()
                    if (arr == null || arr.length() == 0) {
                        ToolResult(true, "Koi naya notification nahi hai.")
                    } else {
                        val lines = buildList {
                            val count = arr.length().coerceAtMost(8)
                            for (i in 0 until count) {
                                val it = arr.optJSONObject(i) ?: continue
                                val appName = it.optString("app")
                                val title = it.optString("title")
                                val body = it.optString("text").replace('\n', ' ').take(90)
                                add("[$appName] $title: $body".trim())
                            }
                        }
                        ToolResult(true, "${arr.length()} notifications:\n" + lines.joinToString("\n"))
                    }
                }
                "screen_read" -> {
                    val raw = AnshNativeFacade.getAccessibleControlsJson(50)
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    if (obj == null || !obj.optBoolean("ok", false)) {
                        ToolResult(false, obj?.optString("summary")?.ifBlank { null } ?: "Accessibility service enable karo.")
                    } else {
                        val arr = obj.optJSONArray("items")
                        val names = buildList {
                            if (arr != null) {
                                for (i in 0 until arr.length()) {
                                    val it = arr.optJSONObject(i) ?: continue
                                    val lbl = it.optString("label").trim()
                                    if (lbl.isNotBlank()) add(lbl)
                                }
                            }
                        }.distinct().take(28)
                        ToolResult(true, "Screen (${obj.optString("app")}): ${names.joinToString(", ")}")
                    }
                }
                "screen_tap" -> {
                    val raw = AnshNativeFacade.tapScreenElementByQuery(query.ifBlank { app })
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    ToolResult(obj?.optBoolean("ok", false) ?: false, obj?.optString("summary").orEmpty().ifBlank { "Tap finished." })
                }
                "screen_type" -> {
                    val text = query.ifBlank { app }.trim()
                    if (text.isEmpty()) return@withTimeoutOrNull ToolResult(false, "Kya type karna hai?")
                    val raw = AnshNativeFacade.typeIntoScreenField(text, submitEnter = true)
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    ToolResult(obj?.optBoolean("ok", false) ?: false, obj?.optString("summary").orEmpty().ifBlank { "Typed." })
                }
                "screen_scroll" -> {
                    val dir = if (query.contains("up", ignoreCase = true) || query.contains("upar", ignoreCase = true)) "up" else "down"
                    val raw = AnshNativeFacade.scrollScreen(dir)
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    ToolResult(obj?.optBoolean("ok", false) ?: false, obj?.optString("summary").orEmpty().ifBlank { "Scrolled $dir." })
                }
                "screen_back" -> {
                    val raw = AnshNativeFacade.navigateGlobal("back")
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    ToolResult(obj?.optBoolean("ok", false) ?: false, obj?.optString("summary").orEmpty().ifBlank { "Back." })
                }
                "screen_home" -> {
                    val raw = AnshNativeFacade.navigateGlobal("home")
                    val obj = runCatching { JSONObject(raw) }.getOrNull()
                    ToolResult(obj?.optBoolean("ok", false) ?: false, obj?.optString("summary").orEmpty().ifBlank { "Home." })
                }
                "see_screen" -> {
                    val treeHint = if (AnshNativeFacade.isAccessibilityEnabled(context)) {
                        runCatching {
                            val obj = JSONObject(AnshNativeFacade.readAccessibleScreenSummary(30))
                            val arr = obj.optJSONArray("items")
                            val labels = buildList {
                                if (arr != null) {
                                    for (i in 0 until arr.length()) {
                                        val lbl = arr.optJSONObject(i)?.optString("label").orEmpty().trim()
                                        if (lbl.isNotBlank()) add(lbl)
                                    }
                                }
                            }.distinct().take(24)
                            if (labels.isEmpty()) "" else "App: ${obj.optString("app")}\nVisible items: ${labels.joinToString(", ")}"
                        }.getOrDefault("")
                    } else ""
                    val frameBmp = ScreenShareService.instance?.captureSingleFrame()
                        ?: AnshNativeFacade.captureScreenForVisionBase64()?.let { b64 ->
                            runCatching {
                                val bytes = Base64.decode(b64, Base64.DEFAULT)
                                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            }.getOrNull()
                        }
                    if (frameBmp == null) {
                        if (treeHint.isNotBlank()) {
                            ToolResult(true, "Screenshot unavailable right now, par screen pe ye dikh raha hai:\n$treeHint")
                        } else {
                            ToolResult(false, "Screen dekhne ke liye Settings → Accessibility → ANSH on karo (ya Screen Share chalu karo).")
                        }
                    } else {
                        try {
                            val key = SecretKeyRepository(context).readForRequest("geminiKey")
                            val q = buildString {
                                append(query.ifBlank { "Describe clearly and naturally in Hinglish what is visible on this phone screen, just like Gemini." })
                                if (treeHint.isNotBlank()) append("\n\nAccessibility context:\n$treeHint")
                            }
                            val analysis = VisionAnalyzer.analyzeImage(
                                bitmap = frameBmp,
                                question = q,
                                geminiApiKey = key,
                            )
                            val reply = analysis.explanation.ifBlank {
                                analysis.ocrText.ifBlank { treeHint.ifBlank { "Screen dekh liya." } }
                            }
                            ToolResult(analysis.error == null || reply.isNotBlank(), reply)
                        } finally {
                            frameBmp.recycle()
                        }
                    }
                }
                "web_search" -> {
                    val results = DirectWebSearch.search(query.ifBlank { app }, maxResults = 5)
                    ToolResult(results.isNotEmpty(), DirectWebSearch.formatForToolReply(results))
                }
                "raw_biometrics" -> ToolResult(false, "Android does not permit apps to read raw fingerprint data.")
                "silent_bg_camera" -> ToolResult(false, "ANSH requires explicit user activation for camera access.")
                "open_app" -> {
                    val target = query.ifBlank { app }.trim().lowercase()
                    if (target.isEmpty()) return@withTimeoutOrNull ToolResult(false, "Konsa app kholna hai?")
                    val apps = AnshNativeFacade.getInstalledLaunchableApps(context)
                    val candidates = buildList {
                        add(target)
                        appAliases[target]?.let { addAll(it) }
                    }
                    val match = apps.firstOrNull { (label, _) ->
                        candidates.any { cand -> label.equals(cand, ignoreCase = true) }
                    } ?: apps.firstOrNull { (label, pkg) ->
                        candidates.any { cand ->
                            label.contains(cand, ignoreCase = true) || pkg.contains(cand, ignoreCase = true)
                        }
                    }
                    if (match == null) {
                        ToolResult(false, "'$target' app phone me nahi mila.")
                    } else {
                        val launched = AnshNativeFacade.launchAppByPackage(context, match.second)
                        ToolResult(launched, if (launched) "${match.first} khol diya." else "${match.first} open nahi hua.")
                    }
                }
                else -> {
                    if (activity == null) {
                        ToolResult(false, "Is action ke liye ANSH open hona chahiye.")
                    } else {
                        val raw = AnshNativeFacade.executeDeviceAction(activity, toolId, value, query, app)
                        val json = runCatching { JSONObject(raw) }.getOrNull()
                        val ok = json?.optBoolean("ok", false) ?: false
                        val summary = json?.optString("summary")?.takeIf { it.isNotBlank() } ?: "Action finished."
                        ToolResult(ok, summary)
                    }
                }
            }
        }
        result ?: ToolResult(false, "Tool execution timed out.")
    }

    private fun startSafe(context: Context, intent: Intent): Boolean = runCatching {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    }.getOrDefault(false)
}
