package com.ansh.ai.platform.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.ansh.ai.data.models.DeviceSupportLevel
import com.ansh.ai.data.models.ToolRisk
import com.ansh.ai.data.repository.DirectWebSearch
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
        val result = withTimeoutOrNull(8_000L) {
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
