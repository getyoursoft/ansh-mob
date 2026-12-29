package com.jarvis.phone

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import org.json.JSONObject

/**
 * Public facade allowing the native Jetpack Compose UI (`com.ansh.ai`) inside `:app`
 * to reuse existing `internal` services and Android Keystore storage inside
 * `:tauri-plugin-phone` without duplicating implementations or weakening security.
 */
object AnshNativeFacade {

    /** Registers lifecycle observers for overlay dedupe and in-app updates. */
    fun initializeActivity(activity: Activity) {
        AppFront.initialize(activity)
        AppUpdates.initialize(activity)
    }

    /** Returns true when a secret is stored in Android Keystore without exposing it. */
    fun isSecretConfigured(context: Context, name: String): Boolean =
        runCatching { !SecureSecretStore(context).get(name).isNullOrBlank() }.getOrDefault(false)

    /** Persists a secret encrypted by Android Keystore AES-256-GCM. Never logs value. */
    fun saveSecret(context: Context, name: String, value: String): Boolean =
        runCatching {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return false
            SecureSecretStore(context).set(name, trimmed)
            true
        }.getOrDefault(false)

    /** Removes a stored secret from Android Keystore. */
    fun deleteSecret(context: Context, name: String): Boolean =
        runCatching {
            SecureSecretStore(context).delete(name)
            true
        }.getOrDefault(false)

    /** Reads a secret strictly in-memory for outgoing HTTPS AI calls. Never log/persist. */
    fun readSecretForRequest(context: Context, name: String): String? =
        runCatching { SecureSecretStore(context).get(name) }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Returns all supported provider credential names allowed by SecureSecretStore. */
    fun supportedSecretNames(): Set<String> = SecureSecretStore.ALLOWED_NAMES

    /** True when the accessibility service is currently bound and alive. */
    fun isAccessibilityEnabled(context: Context): Boolean {
        if (JarvisAccessibilityService.instance != null) return true
        val expected = ComponentName(context, JarvisAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    /** True when notification listener access is granted to JarvisNotificationListener. */
    fun isNotificationAccessEnabled(context: Context): Boolean {
        val expected = ComponentName(context, JarvisNotificationListener::class.java).flattenToString()
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners",
        ) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    /** True when SYSTEM_ALERT_WINDOW ("Display over other apps") is granted. */
    fun canDrawOverlays(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** True when the foreground WakeWordService instance is alive. */
    fun isWakeWordRunning(): Boolean = WakeWordService.instance != null

    /** Requests WakeWordService to stop cleanly. */
    fun stopWakeWord(context: Context) {
        val intent = Intent(context, WakeWordService::class.java).apply {
            action = WakeWordService.ACTION_STOP
        }
        runCatching { context.startService(intent) }
        runCatching { context.stopService(Intent(context, WakeWordService::class.java)) }
    }

    /** Signals emergency STOP to any running accessibility gesture/operator loop. */
    fun triggerEmergencyStop() {
        JarvisAccessibilityService.stopTapSeq.incrementAndGet()
    }

    /** Opens Android Accessibility Settings. */
    fun openAccessibilitySettings(context: Context) {
        openSettingsIntent(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    /** Opens Android "Display over other apps" settings for this package. */
    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
        openSettingsIntent(context, intent)
    }

    /** Opens Android Notification Listener Settings. */
    fun openNotificationListenerSettings(context: Context) {
        openSettingsIntent(context, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** Opens Android App Info Settings (for restricted settings / permissions). */
    fun openAppDetailsSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
        openSettingsIntent(context, intent)
    }

    /** Updates the native cross-app Dynamic Island overlay state. */
    fun updateDynamicIsland(
        context: Context,
        visible: Boolean,
        active: Boolean,
        expanded: Boolean,
        status: String,
        title: String,
        body: String,
    ) {
        DynamicIslandOverlay.update(context, visible, active, expanded, status, title, body)
    }

    /** Reads the current AppUpdates JSON snapshot. */
    fun getUpdateStatusJson(context: Context, activity: Activity? = null): String =
        AppUpdates.command(context, activity, "status", JSONObject()).toString()

    /** Checks GitHub Releases for a newer signed APK update via AppUpdates. */
    fun checkForUpdatesJson(context: Context, activity: Activity? = null, force: Boolean = true): String =
        AppUpdates.command(context, activity, "check", JSONObject().put("force", force)).toString()

    /** Opens the install flow for a downloaded, signature-verified update. */
    fun installUpdateJson(context: Context, activity: Activity, releaseId: String): String =
        AppUpdates.command(context, activity, "install", JSONObject().put("releaseId", releaseId)).toString()

    /** Reads persisted timed routines JSON from RoutineAlarms preferences. */
    fun getRoutineAlarmsJson(context: Context): String =
        context.getSharedPreferences("jarvis_routine_alarms", Context.MODE_PRIVATE)
            .getString("routines", "[]") ?: "[]"

    /** Replaces and re-arms real Android exact alarms via [RoutineAlarms]. */
    fun syncRoutineAlarmsJson(context: Context, routinesJson: String): String {
        val synced = RoutineAlarms.sync(context.applicationContext, routinesJson)
        return JSONObject()
            .put("count", synced.count)
            .put("nextAt", synced.nextAt)
            .put("exact", synced.exact)
            .put("notifications", synced.notifications)
            .toString()
    }

    /** Discovers Google Cast / Android TV devices on local Wi-Fi via mDNS (blocking: call off main thread). */
    fun scanCastDevicesJson(context: Context, timeoutMs: Long = 4_000L): String {
        val scan = CastDiscovery(context.applicationContext).scan(timeoutMs)
        val arr = org.json.JSONArray()
        scan.devices.forEach { d ->
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("name", d.name)
                    .put("model", d.model)
                    .put("host", d.host)
                    .put("port", d.port),
            )
        }
        return JSONObject()
            .put("devices", arr)
            .put("error", scan.error)
            .toString()
    }

    /**
     * Executes a strictly allowlisted Android TV remote action over network ADB (port 5555).
     * Never accepts arbitrary raw shell strings. Blocking: call off main thread.
     */
    fun executeTvRemoteAction(context: Context, host: String, action: String): String {
        val command = when (action) {
            "home" -> "input keyevent 3"
            "back" -> "input keyevent 4"
            "dp_up" -> "input keyevent 19"
            "dp_down" -> "input keyevent 20"
            "dp_left" -> "input keyevent 21"
            "dp_right" -> "input keyevent 22"
            "dp_center" -> "input keyevent 23"
            "vol_up" -> "input keyevent 24"
            "vol_down" -> "input keyevent 25"
            "power" -> "input keyevent 26"
            "play_pause" -> "input keyevent 85"
            "mute" -> "input keyevent 164"
            else -> return JSONObject()
                .put("ok", false)
                .put("summary", "Unsupported TV remote action: $action")
                .toString()
        }
        val reply = TvAdb(context.applicationContext).shell(host.trim(), command)
        val msg = if (reply.ok && reply.exitCode == 0) {
            "Sent ${action.replace('_', ' ')} to TV."
        } else {
            reply.summary.ifBlank { "TV command returned exit code ${reply.exitCode}." }
        }
        return JSONObject()
            .put("ok", reply.ok && reply.exitCode == 0)
            .put("summary", msg)
            .toString()
    }

    /** Sends a Wake-on-LAN UDP magic packet to wake a PC or TV on the same LAN. */
    fun sendWakeOnLan(mac: String, nearIp: String = ""): String {
        val (ok, summary) = WakeOnLan.send(mac, nearIp)
        return JSONObject()
            .put("ok", ok)
            .put("summary", summary)
            .toString()
    }

    /** Reads persisted waiting reminders JSON via ReminderAlarms. */
    fun getReminderAlarmsJson(context: Context): String =
        ReminderAlarms.toJson(ReminderAlarms.list(context))

    /**
     * Executes a verified device action via existing [DirectActions] (torch, DND, ringer,
     * media, volume, mic mute, brightness, auto_rotate, lock_screen, navigate, play).
     * Never executes shell commands; reply reflects post-action Android state.
     */
    fun executeDeviceAction(
        activity: Activity,
        action: String,
        value: Int = 0,
        query: String = "",
        app: String = "",
        mode: String = "",
    ): String {
        val args = DeviceActionArgs().apply {
            this.action = action
            this.value = value
            this.query = query
            this.app = app
            this.mode = mode
        }
        return DirectActions.device(activity, args).toString()
    }

    /**
     * User-requested accessible UI summary of the active window (excludes password fields
     * and never collects credentials or silently monitors background apps).
     */
    fun readAccessibleScreenSummary(maxNodes: Int = 40): String {
        val svc = JarvisAccessibilityService.instance
            ?: return JSONObject().put("ok", false).put("summary", "Accessibility service is not enabled.").toString()
        val snap = svc.snapshot()
        val items = org.json.JSONArray()
        snap.nodes
            .filter { !it.password && (it.text.isNotBlank() || it.description.isNotBlank()) }
            .take(maxNodes.coerceIn(1, 80))
            .forEach { n ->
                items.put(
                    JSONObject()
                        .put("label", n.text.ifBlank { n.description }.take(120))
                        .put("role", n.role)
                        .put("clickable", n.clickable)
                        .put("scrollable", n.scrollable),
                )
            }
        return JSONObject()
            .put("ok", true)
            .put("app", snap.app)
            .put("nodeCount", snap.nodes.size)
            .put("items", items)
            .toString()
    }

    /** Reads active notifications from JarvisNotificationListener (empty list if access off). */
    fun getActiveNotificationsJson(): String {
        val svc = JarvisNotificationListener.instance ?: return "[]"
        val arr = org.json.JSONArray()
        svc.items().take(25).forEach { item ->
            arr.put(
                JSONObject()
                    .put("app", item.app)
                    .put("title", item.title)
                    .put("text", item.text.take(240))
                    .put("postTime", item.postTime),
            )
        }
        return arr.toString()
    }

    /** Lists user-launchable installed apps (label to packageName) sorted alphabetically. */
    fun getInstalledLaunchableApps(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    val label = ri.loadLabel(pm).toString().trim()
                    if (label.isEmpty() || pkg == context.packageName) null else label to pkg
                }
                .distinctBy { it.second }
                .sortedBy { it.first.lowercase() }
        }.getOrDefault(emptyList())
    }

    /** Launches an installed app by package name using its launcher intent. */
    fun launchAppByPackage(context: Context, packageName: String): Boolean = runCatching {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    // ── Isolated Android Keystore store for ANSH Google OAuth 2.0 session tokens ──

    private fun authStore(context: Context): SecureSecretStore = SecureSecretStore(
        context = context.applicationContext,
        keyAlias = "ansh.auth.session.v1",
        preferencesName = "ansh_auth_session_ciphertexts_v1",
        allowedNames = AUTH_SECRET_NAMES,
        allowedPattern = null,
    )

    private val AUTH_SECRET_NAMES = setOf("accessToken", "refreshToken", "userProfileJson")

    fun saveAuthSession(
        context: Context,
        accessToken: String,
        refreshToken: String,
        userProfileJson: String,
    ): Boolean = runCatching {
        val store = authStore(context)
        store.set("accessToken", accessToken)
        store.set("refreshToken", refreshToken)
        store.set("userProfileJson", userProfileJson)
        true
    }.onFailure { err ->
        android.util.Log.w("AnshAuth", "Failed to save auth session: ${err.javaClass.simpleName}")
    }.getOrDefault(false)

    fun readAuthAccessToken(context: Context): String? =
        runCatching { authStore(context).get("accessToken") }.getOrNull()?.takeIf { it.isNotBlank() }

    fun readAuthRefreshToken(context: Context): String? =
        runCatching { authStore(context).get("refreshToken") }.getOrNull()?.takeIf { it.isNotBlank() }

    fun readAuthUserJson(context: Context): String? =
        runCatching { authStore(context).get("userProfileJson") }.getOrNull()?.takeIf { it.isNotBlank() }

    fun clearAuthSession(context: Context) {
        val store = authStore(context)
        AUTH_SECRET_NAMES.forEach { name -> runCatching { store.delete(name) } }
    }

    private fun openSettingsIntent(context: Context, intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
