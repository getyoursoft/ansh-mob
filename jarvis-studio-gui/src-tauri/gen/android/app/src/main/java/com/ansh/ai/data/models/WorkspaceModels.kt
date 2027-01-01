package com.ansh.ai.data.models

enum class VoiceStyle(val label: String, val instruction: String) {
    BALANCED("Balanced", "Speak warmly, naturally, and clearly."),
    CALM("Calm", "Speak softly, calmly, and thoughtfully."),
    ENERGETIC("Energetic", "Speak enthusiastically with upbeat pacing."),
    CONCISE("Concise", "Keep every spoken answer ultra-short and direct."),
}

enum class VoiceSpeed(val label: String, val instruction: String) {
    SLOW("Slow", "Speak slightly slowly and very clearly."),
    NORMAL("Normal", "Speak at a natural conversational pace."),
    FAST("Fast", "Speak briskly and efficiently."),
}

enum class TaskPriority(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low"),
}

data class AnshTask(
    val id: String,
    val title: String,
    val dueLabel: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val done: Boolean = false,
    val createdAtMs: Long = 0L,
)

data class ClipboardClip(
    val id: String,
    val text: String,
    val tag: String = "Clip",
    val savedAtMs: Long = 0L,
)

data class NotificationDigestItem(
    val app: String,
    val title: String,
    val text: String,
    val priority: String,
    val postTime: Long,
)

data class DeepResearchState(
    val isRunning: Boolean = false,
    val statusText: String = "",
    val report: String = "",
    val sources: List<Pair<String, String>> = emptyList(),
    val error: String? = null,
)

data class ColumnStat(
    val name: String,
    val count: Int,
    val sum: Double,
    val avg: Double,
    val min: Double,
    val max: Double,
)

data class SpreadsheetSummary(
    val fileName: String,
    val rowCount: Int,
    val colCount: Int,
    val blankCells: Int,
    val headers: List<String>,
    val numericStats: List<ColumnStat>,
    val previewRows: List<List<String>>,
    val aiInsights: String = "",
)

data class FileAssistantState(
    val fileName: String = "",
    val charCount: Int = 0,
    val snippet: String = "",
    val summary: String = "",
    val isSummarizing: Boolean = false,
)

data class DocChunk(
    val id: String,
    val page: Int,
    val chapter: String,
    val text: String,
)

data class IndexedDocMeta(
    val id: String,
    val fileName: String,
    val pageCount: Int,
    val ocrPages: Int,
    val chunkCount: Int,
    val wordCount: Int,
    val chapters: List<String>,
    val importMs: Long,
    val createdAtMs: Long,
)

data class DocSearchHit(
    val page: Int,
    val chapter: String,
    val score: Double,
    val snippet: String,
)

data class DocIntelligenceState(
    val docs: List<IndexedDocMeta> = emptyList(),
    val activeDocId: String? = null,
    val isProcessing: Boolean = false,
    val statusText: String = "",
    val answerText: String = "",
    val summaryText: String = "",
    val keyPointsText: String = "",
    val chaptersText: String = "",
    val quizText: String = "",
    val flashcardsText: String = "",
    val searchHits: List<DocSearchHit> = emptyList(),
    val lastQueryMs: Long = 0L,
    val error: String? = null,
)

data class BriefingSourcesState(
    val calendarConnected: Boolean = false,
    val calendarCount: Int = 0,
    val reminderCount: Int = 0,
    val taskCount: Int = 0,
    val notificationCount: Int = 0,
    val notificationsApproved: Boolean = false,
    val weatherCity: String = "",
    val weatherSummary: String = "",
    val routineCount: Int = 0,
    val projectUpdateHint: String = "",
    val sourceLoadMs: Long = 0L,
    val totalMs: Long = 0L,
)

data class WorkspaceState(
    val tasks: List<AnshTask> = emptyList(),
    val clips: List<ClipboardClip> = emptyList(),
    val apps: List<Pair<String, String>> = emptyList(),
    val notifications: List<NotificationDigestItem> = emptyList(),
    val notificationSummary: String = "",
    val research: DeepResearchState = DeepResearchState(),
    val dailyBriefing: String = "",
    val briefingSources: BriefingSourcesState = BriefingSourcesState(),
    val includeNotificationsInBriefing: Boolean = false,
    val weatherCity: String = "",
    val isBuildingBriefing: Boolean = false,
    val emailDraft: String = "",
    val isDraftingEmail: Boolean = false,
    val spreadsheet: SpreadsheetSummary? = null,
    val isAnalyzingSheet: Boolean = false,
    val fileState: FileAssistantState = FileAssistantState(),
    val docIntel: DocIntelligenceState = DocIntelligenceState(),
    val voiceNoteResult: String = "",
    val isOrganizingNote: Boolean = false,
)
