package com.ansh.ai.data.models

enum class AnshThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

enum class SpeechLanguage(val code: String, val label: String, val ttsLocaleTag: String) {
    HINGLISH("en-hi", "Hinglish", "en-IN"),
    HINDI("hi-IN", "Hindi", "hi-IN"),
    ENGLISH_IN("en-IN", "English (India)", "en-IN"),
    ENGLISH_US("en-US", "English (US)", "en-US"),
    ;

    companion object {
        fun fromCode(code: String?): SpeechLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: HINGLISH
    }
}

enum class VoiceState(val label: String) {
    IDLE("Ready"),
    LISTENING("Listening"),
    PROCESSING("Thinking"),
    SPEAKING("Speaking"),
    MUTED("Muted"),
    ERROR("Needs attention"),
}

data class VoiceSnapshot(
    val state: VoiceState = VoiceState.IDLE,
    val partialTranscript: String = "",
    val lastSpokenReply: String = "",
    val activeEngine: String = "Google Speech Services",
    val rmsDb: Float = 0f,
    val errorMessage: String? = null,
)

enum class MessageRole { USER, ASSISTANT, SYSTEM }

data class ChatMessage(
    val id: String,
    val role: MessageRole,
    val content: String,
    val timestampMs: Long,
    val providerLabel: String = "",
    val isError: Boolean = false,
)

data class MemoryEntry(
    val id: String,
    val category: String,
    val content: String,
    val updatedAtMs: Long,
)

data class RoutineItem(
    val name: String,
    val hour: Int,
    val minute: Int,
    val days: List<Int>,
    val lastRun: String,
    val nextAtMs: Long,
    val brief: Boolean,
)

data class ReminderItem(
    val id: String,
    val text: String,
    val atMs: Long,
)

data class ArtifactItem(
    val id: String,
    val title: String,
    val language: String,
    val content: String,
    val createdAtMs: Long,
)

data class ProviderKeySpec(
    val secretName: String,
    val displayName: String,
    val hint: String,
    val configured: Boolean = false,
)

data class PermissionSnapshot(
    val microphone: Boolean = false,
    val notifications: Boolean = false,
    val accessibility: Boolean = false,
    val overlay: Boolean = false,
    val notificationListener: Boolean = false,
    val wakeWordRunning: Boolean = false,
)

data class AppUpdateSnapshot(
    val phase: String = "idle",
    val latestVersion: String? = null,
    val releaseId: String? = null,
    val error: String? = null,
)

data class AnshUiState(
    val themeMode: AnshThemeMode = AnshThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val userName: String = "Ansh",
    val speechLanguage: SpeechLanguage = SpeechLanguage.HINGLISH,
    val speakReplies: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val messages: List<ChatMessage> = emptyList(),
    val isSendingChat: Boolean = false,
    val memories: List<MemoryEntry> = emptyList(),
    val routines: List<RoutineItem> = emptyList(),
    val reminders: List<ReminderItem> = emptyList(),
    val artifacts: List<ArtifactItem> = emptyList(),
    val providers: List<ProviderKeySpec> = emptyList(),
    val permissions: PermissionSnapshot = PermissionSnapshot(),
    val update: AppUpdateSnapshot = AppUpdateSnapshot(),
    val rustAvailable: Boolean = false,
    val rustLastMicros: Long = -1L,
    val batteryPercent: Int = -1,
    val isCharging: Boolean = false,
    val dynamicIslandPreview: Boolean = false,
    val statusMessage: String? = null,
)
