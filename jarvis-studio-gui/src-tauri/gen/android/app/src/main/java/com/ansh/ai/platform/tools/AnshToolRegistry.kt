package com.ansh.ai.platform.tools

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.ansh.ai.data.models.DeviceSupportLevel
import com.ansh.ai.data.models.ToolRisk
import com.jarvis.phone.AnshNativeFacade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Structured, permission-aware native device tool registry.
 * - No arbitrary shell commands or dynamic code execution.
 * - Every action has an explicit risk tier & transparent Android support classification.
 * - Delegates hardware mutations to `AnshNativeFacade.executeDeviceAction()` (`DirectActions.kt`),
 *   which verifies the post-action Android state before reporting success.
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

    val catalog: List<ToolDefinition> = listOf(
        ToolDefinition("flashlight_on", "Flashlight On", "Turns rear torch on via CameraManager.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("flashlight_off", "Flashlight Off", "Turns rear torch off via CameraManager.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_play_pause", "Play / Pause Media", "Toggles active media session.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("media_next", "Next Track", "Skips to next media track.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("volume_up", "Volume Up", "Raises media volume safely.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("volume_down", "Volume Down", "Lowers media volume safely.", ToolRisk.LOW, DeviceSupportLevel.DIRECT),
        ToolDefinition("dnd_on", "Do Not Disturb On", "Requires Notification Policy access.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("dnd_off", "Do Not Disturb Off", "Restores normal interruptions.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("ringer_vibrate", "Vibrate Mode", "Switches ringer to vibrate.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
        ToolDefinition("brightness", "Set Brightness", "Requires WRITE_SETTINGS grant.", ToolRisk.MEDIUM, DeviceSupportLevel.CONFIRM),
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
    ): ToolResult = withContext(Dispatchers.IO) {
        val result = withTimeoutOrNull(8_000L) {
            when (toolId) {
                "open_wifi_settings" -> {
                    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Settings.Panel.ACTION_WIFI
                    } else {
                        Settings.ACTION_WIFI_SETTINGS
                    }
                    val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                    ToolResult(ok, if (ok) "Opened Wi-Fi settings." else "Could not open Wi-Fi settings.")
                }
                "open_bluetooth_settings" -> {
                    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                    ToolResult(ok, if (ok) "Opened Bluetooth settings." else "Could not open Bluetooth settings.")
                }
                "raw_biometrics" -> ToolResult(false, "Android does not permit apps to read raw fingerprint data.")
                "silent_bg_camera" -> ToolResult(false, "ANSH requires explicit user activation for camera access.")
                "open_app" -> {
                    val apps = AnshNativeFacade.getInstalledLaunchableApps(context)
                    val match = apps.firstOrNull { it.first.contains(query, ignoreCase = true) }
                    if (match == null) {
                        ToolResult(false, "Could not find installed app matching '$query'.")
                    } else {
                        val launched = AnshNativeFacade.launchAppByPackage(context, match.second)
                        ToolResult(launched, if (launched) "Opened ${match.first}." else "Failed to launch ${match.first}.")
                    }
                }
                else -> {
                    if (activity == null) {
                        ToolResult(false, "Open ANSH to perform this device action.")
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
}
