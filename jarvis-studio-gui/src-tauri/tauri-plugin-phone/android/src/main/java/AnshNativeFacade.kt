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

    /** Reads persisted waiting reminders JSON via ReminderAlarms. */
    fun getReminderAlarmsJson(context: Context): String =
        ReminderAlarms.toJson(ReminderAlarms.list(context))

    private fun openSettingsIntent(context: Context, intent: Intent) {
        runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}
