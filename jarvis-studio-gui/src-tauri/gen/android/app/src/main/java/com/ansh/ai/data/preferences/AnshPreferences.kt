package com.ansh.ai.data.preferences

import android.content.Context
import com.ansh.ai.data.models.AnshThemeMode
import com.ansh.ai.data.models.ArtifactItem
import com.ansh.ai.data.models.ChatMessage
import com.ansh.ai.data.models.GeminiVoice
import com.ansh.ai.data.models.MemoryEntry
import com.ansh.ai.data.models.MessageRole
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local SharedPreferences persistence for non-secret ANSH native UI state.
 * API keys are NEVER stored here — they live strictly in Android Keystore via
 * `com.jarvis.phone.AnshNativeFacade`.
 */
class AnshPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var themeMode: AnshThemeMode
        get() = runCatching {
            AnshThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, AnshThemeMode.DARK.name) ?: AnshThemeMode.DARK.name)
        }.getOrDefault(AnshThemeMode.DARK)
        set(value) { prefs.edit().putString(KEY_THEME_MODE, value.name).apply() }

    var dynamicColor: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
        set(value) { prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply() }

    var tvHost: String
        get() = prefs.getString("tv_host", "")?.trim().orEmpty()
        set(value) { prefs.edit().putString("tv_host", value.trim()).apply() }

    var pcHost: String
        get() = prefs.getString("pc_host", "")?.trim().orEmpty()
        set(value) { prefs.edit().putString("pc_host", value.trim()).apply() }

    var pcMac: String
        get() = prefs.getString("pc_mac", "")?.trim().orEmpty()
        set(value) { prefs.edit().putString("pc_mac", value.trim()).apply() }

    var userName: String
        get() = prefs.getString(KEY_USER_NAME, "Ansh")?.trim()?.takeIf { it.isNotEmpty() } ?: "Ansh"
        set(value) { prefs.edit().putString(KEY_USER_NAME, value.trim().ifEmpty { "Ansh" }).apply() }

    var speechLanguage: SpeechLanguage
        get() = SpeechLanguage.fromCode(prefs.getString(KEY_SPEECH_LANG, SpeechLanguage.HINGLISH.code))
        set(value) { prefs.edit().putString(KEY_SPEECH_LANG, value.code).apply() }

    var geminiVoice: GeminiVoice
        get() = GeminiVoice.fromName(prefs.getString(KEY_GEMINI_VOICE, GeminiVoice.CHARON.voiceName))
        set(value) { prefs.edit().putString(KEY_GEMINI_VOICE, value.voiceName).apply() }

    var speakReplies: Boolean
        get() = prefs.getBoolean(KEY_SPEAK_REPLIES, true)
        set(value) { prefs.edit().putBoolean(KEY_SPEAK_REPLIES, value).apply() }

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS, true)
        set(value) { prefs.edit().putBoolean(KEY_NOTIFICATIONS, value).apply() }

    var sttProvider: SttProvider
        get() = runCatching {
            SttProvider.valueOf(prefs.getString(KEY_STT_PROVIDER, SttProvider.AUTO_HYBRID.name) ?: SttProvider.AUTO_HYBRID.name)
        }.getOrDefault(SttProvider.AUTO_HYBRID)
        set(value) { prefs.edit().putString(KEY_STT_PROVIDER, value.name).apply() }

    var biometricLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false)
        set(value) { prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, value).apply() }

    fun loadMessages(): List<ChatMessage> {
        val raw = prefs.getString(KEY_MESSAGES, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val role = runCatching { MessageRole.valueOf(o.optString("role", "USER")) }
                .getOrDefault(MessageRole.USER)
            val content = o.optString("content").trim()
            if (content.isEmpty()) null else ChatMessage(
                id = o.optString("id", "m-$i"),
                role = role,
                content = content,
                timestampMs = o.optLong("ts", 0L),
                providerLabel = o.optString("provider", ""),
                isError = o.optBoolean("error", false),
            )
        }
    }

    fun saveMessages(messages: List<ChatMessage>) {
        val capped = messages.takeLast(MAX_STORED_MESSAGES)
        val arr = JSONArray()
        capped.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("role", m.role.name)
                    .put("content", m.content)
                    .put("ts", m.timestampMs)
                    .put("provider", m.providerLabel)
                    .put("error", m.isError),
            )
        }
        prefs.edit().putString(KEY_MESSAGES, arr.toString()).apply()
    }

    fun loadMemories(): List<MemoryEntry> {
        val raw = prefs.getString(KEY_MEMORIES, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val content = o.optString("content").trim()
            if (content.isEmpty()) null else MemoryEntry(
                id = o.optString("id", "mem-$i"),
                category = o.optString("category", "General").ifBlank { "General" },
                content = content,
                updatedAtMs = o.optLong("ts", 0L),
            )
        }
    }

    fun saveMemories(memories: List<MemoryEntry>) {
        val arr = JSONArray()
        memories.takeLast(MAX_STORED_MEMORIES).forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("category", m.category)
                    .put("content", m.content)
                    .put("ts", m.updatedAtMs),
            )
        }
        prefs.edit().putString(KEY_MEMORIES, arr.toString()).apply()
    }

    fun loadArtifacts(): List<ArtifactItem> {
        val raw = prefs.getString(KEY_ARTIFACTS, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val content = o.optString("content")
            if (content.isBlank()) null else ArtifactItem(
                id = o.optString("id", "art-$i"),
                title = o.optString("title", "Snippet").ifBlank { "Snippet" },
                language = o.optString("language", "text"),
                content = content,
                createdAtMs = o.optLong("ts", 0L),
            )
        }
    }

    fun saveArtifacts(artifacts: List<ArtifactItem>) {
        val arr = JSONArray()
        artifacts.takeLast(MAX_STORED_ARTIFACTS).forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("title", a.title)
                    .put("language", a.language)
                    .put("content", a.content)
                    .put("ts", a.createdAtMs),
            )
        }
        prefs.edit().putString(KEY_ARTIFACTS, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "ansh_native_ui_prefs_v1"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DYNAMIC_COLOR = "dynamic_color"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_SPEECH_LANG = "speech_language"
        private const val KEY_GEMINI_VOICE = "gemini_voice"
        private const val KEY_SPEAK_REPLIES = "speak_replies"
        private const val KEY_NOTIFICATIONS = "notifications_enabled"
        private const val KEY_STT_PROVIDER = "stt_provider"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val KEY_MESSAGES = "chat_messages"
        private const val KEY_MEMORIES = "memories"
        private const val KEY_ARTIFACTS = "artifacts"
        private const val MAX_STORED_MESSAGES = 120
        private const val MAX_STORED_MEMORIES = 200
        private const val MAX_STORED_ARTIFACTS = 100
    }
}
