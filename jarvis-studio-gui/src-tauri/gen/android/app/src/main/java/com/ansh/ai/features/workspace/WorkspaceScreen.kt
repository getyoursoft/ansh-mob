package com.ansh.ai.features.workspace

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshIconBadge
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshError
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshLavenderDim
import com.ansh.ai.core.theme.AnshSuccess
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.MessageRole
import com.ansh.ai.data.models.TaskPriority
import com.ansh.ai.data.models.WorkspaceState
import java.util.Locale
import kotlinx.coroutines.delay

private enum class WorkspaceTab(val label: String) {
    OVERVIEW("Overview"),
    RESEARCH("Research"),
    TASKS("Tasks"),
    DOCS("Docs"),
    PHONE("Phone"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceScreen(
    uiState: AnshUiState,
    workspaceState: WorkspaceState,
    onBack: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenVoice: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onSpeakText: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onSaveArtifact: (String, String, String) -> Unit,
    onSaveMemory: (String, String) -> Unit,
    onBuildDailyBriefing: () -> Unit,
    onSetWeatherCity: (String) -> Unit,
    onSetIncludeNotificationsInBriefing: (Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    onImportDocIntel: (Uri) -> Unit,
    onSelectDocIntel: (String) -> Unit,
    onDeleteDocIntel: (String) -> Unit,
    onSearchDocIntel: (String) -> Unit,
    onAskDocIntel: (String) -> Unit,
    onSummarizeDocIntel: () -> Unit,
    onExtractDocKeyPoints: () -> Unit,
    onSummarizeDocChapters: () -> Unit,
    onGenerateDocQuiz: () -> Unit = {},
    onGenerateDocFlashcards: () -> Unit = {},
    onOpenQuickSetting: (String) -> Unit,
    onToggleTorch: (Boolean) -> Unit,
    onRunDeepResearch: (String) -> Unit,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onOpenCalendarInsert: (String, String) -> Unit,
    onOpenCalendarView: () -> Unit,
    onOrganizeVoiceNote: (String) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onExportPptx: (String, String, Boolean) -> Unit,
    onAnalyzeSpreadsheetUri: (Uri) -> Unit,
    onLoadAndSummarizeFileUri: (Uri) -> Unit,
    onDraftEmail: (String, String, String, String) -> Unit,
    onRefreshApps: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onCaptureClipboard: () -> Unit,
    onSummarizeClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onRefreshNotifications: () -> Unit,
    onOpenGoogleHome: () -> Unit,
) {
    var activeTab by remember { mutableStateOf(WorkspaceTab.OVERVIEW) }

    val sheetPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onAnalyzeSpreadsheetUri(uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onLoadAndSummarizeFileUri(uri)
    }
    val docIntelPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportDocIntel(uri)
    }
    val calendarPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
        onRefreshPermissions()
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        AnshTopBar(
            title = "Workspace",
            subtitle = "Research, tasks, documents & phone hub",
            breadcrumb = "PRODUCTIVITY",
            onBack = onBack,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WorkspaceTab.entries.forEach { tab ->
                val selected = activeTab == tab
                Surface(
                    onClick = { activeTab = tab },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) AnshAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) AnshAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (activeTab) {
                WorkspaceTab.OVERVIEW -> {
                    item(key = "briefing") {
                        DailyBriefingCard(
                            uiState = uiState,
                            workspaceState = workspaceState,
                            onBuild = onBuildDailyBriefing,
                            onConnectCalendar = { calendarPermLauncher.launch(Manifest.permission.READ_CALENDAR) },
                            onOpenNotificationAccess = onOpenNotificationListener,
                            onToggleNotifications = onSetIncludeNotificationsInBriefing,
                            onSaveWeatherCity = onSetWeatherCity,
                            onReadAloud = {
                                if (workspaceState.dailyBriefing.isNotBlank()) {
                                    onSpeakText(workspaceState.dailyBriefing)
                                }
                            },
                            onCopy = { onCopy("Daily Briefing", workspaceState.dailyBriefing) },
                        )
                    }
                    item(key = "focus") {
                        FocusTimerCard(onOpenDnd = { onOpenQuickSetting("dnd") })
                    }
                    item(key = "quick-settings") {
                        QuickSettingsCard(
                            onOpenQuickSetting = onOpenQuickSetting,
                            onToggleTorch = onToggleTorch,
                        )
                    }
                }

                WorkspaceTab.RESEARCH -> {
                    item(key = "deep-research") {
                        DeepResearchCard(
                            workspaceState = workspaceState,
                            onRun = onRunDeepResearch,
                            onSaveArtifact = onSaveArtifact,
                            onExportPdf = onExportPdf,
                        )
                    }
                }

                WorkspaceTab.TASKS -> {
                    item(key = "task-manager") {
                        TaskManagerCard(
                            workspaceState = workspaceState,
                            onAddTask = onAddTask,
                            onToggleTask = onToggleTask,
                            onDeleteTask = onDeleteTask,
                        )
                    }
                    item(key = "calendar") {
                        SmartCalendarCard(
                            onInsert = onOpenCalendarInsert,
                            onView = onOpenCalendarView,
                        )
                    }
                    item(key = "voice-notes") {
                        val recentVoice = remember(uiState.messages) {
                            uiState.messages
                                .filter { it.providerLabel.startsWith("Gemini Live") }
                                .takeLast(10)
                                .joinToString("\n") { m ->
                                    val speaker = if (m.role == MessageRole.USER) "User" else "ANSH"
                                    "$speaker: ${m.content}"
                                }
                        }
                        VoiceNotesCard(
                            workspaceState = workspaceState,
                            recentVoiceTranscript = recentVoice,
                            onOpenVoice = onOpenVoice,
                            onOrganize = onOrganizeVoiceNote,
                            onCopy = { onCopy("Voice Notes", workspaceState.voiceNoteResult) },
                        )
                    }
                }

                WorkspaceTab.DOCS -> {
                    item(key = "doc-intel") {
                        DocumentIntelligenceCard(
                            workspaceState = workspaceState,
                            onImport = {
                                docIntelPicker.launch(
                                    arrayOf("application/pdf", "text/*", "image/*", "application/json"),
                                )
                            },
                            onSelectDoc = onSelectDocIntel,
                            onDeleteDoc = onDeleteDocIntel,
                            onSearch = onSearchDocIntel,
                            onAsk = onAskDocIntel,
                            onSummarize = onSummarizeDocIntel,
                            onKeyPoints = onExtractDocKeyPoints,
                            onChapters = onSummarizeDocChapters,
                            onQuiz = onGenerateDocQuiz,
                            onFlashcards = onGenerateDocFlashcards,
                            onExportPdf = onExportPdf,
                            onSaveNote = { title, text -> onSaveMemory("Document Note", "$title\n$text") },
                        )
                    }
                    item(key = "pdf") {
                        DocumentCreatorCard(onExportPdf = onExportPdf)
                    }
                    item(key = "pptx") {
                        PptGeneratorCard(onExportPptx = onExportPptx)
                    }
                    item(key = "excel") {
                        ExcelAssistantCard(
                            workspaceState = workspaceState,
                            onPickFile = {
                                sheetPicker.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "text/tab-separated-values",
                                        "text/plain",
                                    ),
                                )
                            },
                            onCopy = { text -> onCopy("Sheet Insights", text) },
                        )
                    }
                    item(key = "email") {
                        EmailAssistantCard(
                            workspaceState = workspaceState,
                            onDraft = onDraftEmail,
                            onCopy = { onCopy("Email Draft", workspaceState.emailDraft) },
                        )
                    }
                }

                WorkspaceTab.PHONE -> {
                    item(key = "apps") {
                        AppIntelligenceCard(
                            workspaceState = workspaceState,
                            onRefresh = onRefreshApps,
                            onLaunch = onLaunchApp,
                        )
                    }
                    item(key = "files") {
                        FileAssistantCard(
                            workspaceState = workspaceState,
                            onPickFile = { filePicker.launch(arrayOf("text/*", "application/json", "application/xml")) },
                            onSaveNote = { name, summary -> onSaveMemory("File Summary", "$name: $summary") },
                        )
                    }
                    item(key = "clipboard") {
                        SmartClipboardCard(
                            workspaceState = workspaceState,
                            onCapture = onCaptureClipboard,
                            onSummarize = onSummarizeClip,
                            onSaveNote = { text -> onSaveMemory("Clipboard", text) },
                            onCopy = { text -> onCopy("Clip", text) },
                            onDelete = onDeleteClip,
                        )
                    }
                    item(key = "notifications") {
                        SmartNotificationsCard(
                            hasAccess = uiState.permissions.notificationListener,
                            workspaceState = workspaceState,
                            onRefresh = onRefreshNotifications,
                            onOpenAccess = onOpenNotificationListener,
                        )
                    }
                    item(key = "smart-home") {
                        SmartHomeCard(
                            onOpenDevices = onOpenDevices,
                            onOpenGoogleHome = onOpenGoogleHome,
                        )
                    }
                }
            }
            item(key = "bottom-space") { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyBriefingCard(
    uiState: AnshUiState,
    workspaceState: WorkspaceState,
    onBuild: () -> Unit,
    onConnectCalendar: () -> Unit,
    onOpenNotificationAccess: () -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSaveWeatherCity: (String) -> Unit,
    onReadAloud: () -> Unit,
    onCopy: () -> Unit,
) {
    var cityInput by remember(workspaceState.weatherCity) { mutableStateOf(workspaceState.weatherCity) }
    val src = workspaceState.briefingSources

    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(Icons.Rounded.WbSunny, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Daily Briefing · Module 08", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Calendar, reminders, tasks, notifications, weather & project updates",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AnshStatusChip(
                label = if (uiState.permissions.calendar) "Calendar OK" else "Calendar Off",
                active = uiState.permissions.calendar,
            )
            AnshStatusChip(
                label = "Tasks ${workspaceState.tasks.count { !it.done }}",
                active = true,
            )
            AnshStatusChip(
                label = "Reminders ${uiState.reminders.size}",
                active = uiState.reminders.isNotEmpty(),
            )
            AnshStatusChip(
                label = "Routines ${uiState.routines.size}",
                active = uiState.routines.isNotEmpty(),
            )
            AnshStatusChip(
                label = if (workspaceState.includeNotificationsInBriefing && uiState.permissions.notificationListener) "Notifs ON" else "Notifs OFF",
                active = workspaceState.includeNotificationsInBriefing && uiState.permissions.notificationListener,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = cityInput,
                onValueChange = { cityInput = it },
                label = { Text("Weather city (optional)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = { onSaveWeatherCity(cityInput) }) { Text("Save") }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("Include approved notifications", style = MaterialTheme.typography.bodySmall)
            Checkbox(
                checked = workspaceState.includeNotificationsInBriefing,
                onCheckedChange = { checked ->
                    onToggleNotifications(checked)
                    if (checked && !uiState.permissions.notificationListener) {
                        onOpenNotificationAccess()
                    }
                },
            )
        }
        if (!uiState.permissions.calendar) {
            OutlinedButton(onClick = onConnectCalendar) { Text("Connect Calendar Permission") }
            Spacer(Modifier.height(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onBuild,
                enabled = !workspaceState.isBuildingBriefing,
                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
            ) {
                if (workspaceState.isBuildingBriefing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF101114))
                    Spacer(Modifier.width(8.dp))
                }
                Text(if (workspaceState.isBuildingBriefing) "Building..." else "Build Briefing")
            }
            if (workspaceState.dailyBriefing.isNotBlank()) {
                OutlinedButton(onClick = onReadAloud) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Speak")
                }
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy briefing", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (src.totalMs > 0L) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Sources ${src.sourceLoadMs}ms · Total ${src.totalMs}ms" +
                    if (src.weatherSummary.isNotBlank()) " · ${src.weatherSummary}" else "",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AnshLavender,
            )
        }
        if (workspaceState.dailyBriefing.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = workspaceState.dailyBriefing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DocumentIntelligenceCard(
    workspaceState: WorkspaceState,
    onImport: () -> Unit,
    onSelectDoc: (String) -> Unit,
    onDeleteDoc: (String) -> Unit,
    onSearch: (String) -> Unit,
    onAsk: (String) -> Unit,
    onSummarize: () -> Unit,
    onKeyPoints: () -> Unit,
    onChapters: () -> Unit,
    onQuiz: () -> Unit,
    onFlashcards: () -> Unit,
    onExportPdf: (String, String) -> Unit,
    onSaveNote: (String, String) -> Unit,
) {
    val state = workspaceState.docIntel
    val activeDoc = state.docs.firstOrNull { it.id == state.activeDocId }
    var searchQuery by remember { mutableStateOf("") }
    var question by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(Icons.Rounded.Description, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Document Intelligence", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Local-first PDF/OCR/Text → Chunk → BM25 Search → Cited AI Q&A",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onImport,
                enabled = !state.isProcessing,
                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
            ) {
                Text(if (state.isProcessing) "Processing..." else "Import PDF / Scan")
            }
            if (activeDoc != null) {
                IconButton(onClick = { onDeleteDoc(activeDoc.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove document", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (state.statusText.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(state.statusText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = AnshLavender)
        }
        state.error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
        }
        if (state.docs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.docs.forEach { doc ->
                    FilterChip(
                        selected = doc.id == state.activeDocId,
                        onClick = { onSelectDoc(doc.id) },
                        label = { Text(doc.fileName.take(22), maxLines = 1, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }
        if (activeDoc != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${activeDoc.pageCount} pages · ${activeDoc.ocrPages} OCR · ${activeDoc.chunkCount} chunks · ${activeDoc.wordCount} words · ${activeDoc.importMs}ms",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AnshAmber,
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search inside document (offline)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(onClick = { onSearch(searchQuery) }) { Text("Find") }
            }
            if (state.searchHits.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.searchHits.take(4).forEach { hit ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF121418),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                Text(
                                    "Page ${hit.page}${if (hit.chapter.isNotBlank()) " · ${hit.chapter}" else ""}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = AnshAmber,
                                )
                                Text(hit.snippet, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    placeholder = { Text("Ask a question (gets [Page N] refs)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { onAsk(question) }, enabled = question.isNotBlank() && !state.isProcessing) { Text("Ask") }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onSummarize, enabled = !state.isProcessing) { Text("Summary", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onKeyPoints, enabled = !state.isProcessing) { Text("Key Points", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onChapters, enabled = !state.isProcessing) { Text("Chapters", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onQuiz, enabled = !state.isProcessing) { Text("Quiz", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = onFlashcards, enabled = !state.isProcessing) { Text("Flashcards", style = MaterialTheme.typography.labelSmall) }
                val exportBody = listOf(state.summaryText, state.keyPointsText, state.chaptersText, state.quizText, state.flashcardsText, state.answerText)
                    .filter { it.isNotBlank() }.joinToString("\n\n")
                if (exportBody.isNotBlank()) {
                    OutlinedButton(onClick = { onExportPdf("${activeDoc.fileName} Notes", exportBody) }) {
                        Text("Export PDF", style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = { onSaveNote(activeDoc.fileName, exportBody.take(700)) }) {
                        Text("Save Note", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            listOf(
                "ANSWER" to state.answerText,
                "SUMMARY" to state.summaryText,
                "KEY POINTS" to state.keyPointsText,
                "CHAPTERS" to state.chaptersText,
                "QUIZ" to state.quizText,
                "FLASHCARDS" to state.flashcardsText,
            ).forEach { (label, content) ->
                if (content.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF121418),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = AnshAmber)
                            Spacer(Modifier.height(4.dp))
                            Text(content, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusTimerCard(onOpenDnd: () -> Unit) {
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(running) {
        while (running && remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds -= 1
        }
        if (remainingSeconds <= 0) running = false
    }

    val totalSeconds = (selectedMinutes * 60).coerceAtLeast(1)
    val progress = 1f - (remainingSeconds.toFloat() / totalSeconds.toFloat())
    val mm = remainingSeconds / 60
    val ss = remainingSeconds % 60

    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(Icons.Rounded.Timer, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Focus Mode", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    if (running) "Deep focus active" else "Distraction-free sprint timer",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = String.format(Locale.US, "%02d:%02d", mm, ss),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (running) AnshAmber else MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
            color = AnshAmber,
            trackColor = Color(0xFF292C33),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(25, 45, 60).forEach { mins ->
                FilterChip(
                    selected = selectedMinutes == mins,
                    onClick = {
                        selectedMinutes = mins
                        running = false
                        remainingSeconds = mins * 60
                    },
                    label = { Text("${mins}m") },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (remainingSeconds == 0) remainingSeconds = selectedMinutes * 60
                    running = !running
                },
            ) { Text(if (running) "Pause" else "Start") }
            OutlinedButton(
                onClick = {
                    running = false
                    remainingSeconds = selectedMinutes * 60
                },
            ) { Text("Reset") }
            OutlinedButton(onClick = onOpenDnd) { Text("DND") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickSettingsCard(
    onOpenQuickSetting: (String) -> Unit,
    onToggleTorch: (Boolean) -> Unit,
) {
    var torchOn by remember { mutableStateOf(false) }
    val items = remember {
        listOf(
            Triple("wifi", "Wi-Fi", Icons.Rounded.Wifi),
            Triple("bluetooth", "Bluetooth", Icons.Rounded.Bluetooth),
            Triple("internet", "Internet Panel", Icons.Rounded.Public),
            Triple("display", "Display", Icons.Rounded.Brightness6),
            Triple("sound", "Sound", Icons.AutoMirrored.Rounded.VolumeUp),
            Triple("battery", "Battery", Icons.Rounded.BatteryChargingFull),
            Triple("dnd", "DND Access", Icons.Rounded.DoNotDisturbOn),
            Triple("accessibility", "Accessibility", Icons.Rounded.AccessibilityNew),
        )
    }

    AnshSurfaceCard {
        AnshSectionLabel("Quick Settings Control", trailing = "SUPPORTED OS PANELS")
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items.forEach { (id, label, icon) ->
                Surface(
                    onClick = { onOpenQuickSetting(id) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = AnshLavender, modifier = Modifier.size(16.dp))
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Surface(
                onClick = {
                    torchOn = !torchOn
                    onToggleTorch(torchOn)
                },
                shape = RoundedCornerShape(14.dp),
                color = if (torchOn) AnshAmberDim else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, if (torchOn) AnshAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = if (torchOn) AnshAmber else AnshLavender, modifier = Modifier.size(16.dp))
                    Text(if (torchOn) "Torch ON" else "Torch OFF", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun DeepResearchCard(
    workspaceState: WorkspaceState,
    onRun: (String) -> Unit,
    onSaveArtifact: (String, String, String) -> Unit,
    onExportPdf: (String, String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val ctx = LocalContext.current
    val r = workspaceState.research

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Search, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Deep Research Mode", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Multi-step live web research → cited report (no API key for search)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("e.g. Best Android budget phones in India Dec 2026") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AnshAmber,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { if (query.isNotBlank()) onRun(query) },
            enabled = query.isNotBlank() && !r.isRunning,
            colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
        ) {
            if (r.isRunning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF101114))
                Spacer(Modifier.width(8.dp))
            }
            Text(if (r.isRunning) "Researching..." else "Start Deep Research")
        }
        if (r.statusText.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = r.statusText,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AnshLavender,
            )
        }
        r.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
        }
        if (r.report.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF121418),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = r.report,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onSaveArtifact("Research: ${query.take(28).ifBlank { "Report" }}", "md", r.report) }) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Artifact")
                }
                OutlinedButton(onClick = { onExportPdf(query.ifBlank { "ANSH Research" }, r.report) }) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export PDF")
                }
            }
        }
        if (r.sources.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            AnshSectionLabel("Sources", trailing = "${r.sources.size}")
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                r.sources.forEach { (title, url) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (url.startsWith("http")) {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = AnshLavender, modifier = Modifier.size(15.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = AnshLavender,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskManagerCard(
    workspaceState: WorkspaceState,
    onAddTask: (String, String, TaskPriority) -> Unit,
    onToggleTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
    var filter by remember { mutableStateOf("All") }

    val shown = remember(workspaceState.tasks, filter) {
        when (filter) {
            "Open" -> workspaceState.tasks.filter { !it.done }
            "Done" -> workspaceState.tasks.filter { it.done }
            else -> workspaceState.tasks
        }
    }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.CheckCircle, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Task Manager", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "${workspaceState.tasks.count { !it.done }} open · ${workspaceState.tasks.count { it.done }} done",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("New task") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = due,
                onValueChange = { due = it },
                label = { Text("Due (e.g. Today 6 PM)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onAddTask(title, due, priority)
                        title = ""
                        due = ""
                    }
                },
                enabled = title.isNotBlank(),
            ) { Text("Add") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskPriority.entries.forEach { p ->
                FilterChip(
                    selected = priority == p,
                    onClick = { priority = p },
                    label = { Text(p.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Open", "Done").forEach { tab ->
                FilterChip(
                    selected = filter == tab,
                    onClick = { filter = tab },
                    label = { Text(tab, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (shown.isEmpty()) {
            Text(
                "No tasks here yet. Add one above or extract them from Voice Notes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { task ->
                    val dotColor = when (task.priority) {
                        TaskPriority.HIGH -> AnshError
                        TaskPriority.MEDIUM -> AnshAmber
                        TaskPriority.LOW -> AnshSuccess
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF121418),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = task.done,
                                onCheckedChange = { onToggleTask(task.id) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                    color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(task.priority.label.uppercase(), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = dotColor)
                                    if (task.dueLabel.isNotBlank()) {
                                        Text(task.dueLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete task", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartCalendarCard(
    onInsert: (String, String) -> Unit,
    onView: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.CalendarMonth, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Smart Calendar", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Schedule events directly in your Android Calendar app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Event title") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = location,
            onValueChange = { location = it },
            label = { Text("Location / Link (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onInsert(title.ifBlank { "ANSH Event" }, location) }) {
                Text("Create Event")
            }
            OutlinedButton(onClick = onView) { Text("Open Calendar") }
        }
    }
}

@Composable
private fun VoiceNotesCard(
    workspaceState: WorkspaceState,
    recentVoiceTranscript: String,
    onOpenVoice: () -> Unit,
    onOrganize: (String) -> Unit,
    onCopy: () -> Unit,
) {
    var transcript by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Mic, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Voice Notes & Meeting Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Turns transcripts into organized notes + action-item tasks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onOpenVoice) { Text("Record in Live") }
            if (recentVoiceTranscript.isNotBlank()) {
                OutlinedButton(onClick = { transcript = recentVoiceTranscript }) { Text("Load Live Transcript") }
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            placeholder = { Text("Paste meeting notes or load your latest Gemini Live transcript...") },
            minLines = 3,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { if (transcript.isNotBlank()) onOrganize(transcript) },
                enabled = transcript.isNotBlank() && !workspaceState.isOrganizingNote,
                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
            ) {
                if (workspaceState.isOrganizingNote) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF101114))
                    Spacer(Modifier.width(8.dp))
                }
                Text("Organize & Extract Tasks")
            }
            if (workspaceState.voiceNoteResult.isNotBlank()) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy notes", modifier = Modifier.size(18.dp))
                }
            }
        }
        if (workspaceState.voiceNoteResult.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(workspaceState.voiceNoteResult, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun DocumentCreatorCard(onExportPdf: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.PictureAsPdf, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Document Creator (PDF)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Generates a real multi-page A4 PDF on device",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Document title") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Content") }, minLines = 3, maxLines = 7, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onExportPdf(title.ifBlank { "ANSH Report" }, body) },
            enabled = body.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
        ) { Text("Generate & Share PDF") }
    }
}

@Composable
private fun PptGeneratorCard(onExportPptx: (String, String, Boolean) -> Unit) {
    var title by remember { mutableStateOf("") }
    var outline by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Slideshow, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("PPT Generator (.pptx)", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Creates real PowerPoint / Google Slides OOXML decks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Presentation topic") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = outline, onValueChange = { outline = it }, label = { Text("Slide outline (use # Heading + bullets, or leave short for AI)") }, minLines = 3, maxLines = 6, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onExportPptx(title.ifBlank { "ANSH Deck" }, outline, true) },
                enabled = title.isNotBlank() || outline.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
            ) { Text("AI Build PPTX") }
            OutlinedButton(
                onClick = { onExportPptx(title.ifBlank { "ANSH Deck" }, outline, false) },
                enabled = outline.isNotBlank(),
            ) { Text("Direct Export") }
        }
    }
}

@Composable
private fun ExcelAssistantCard(
    workspaceState: WorkspaceState,
    onPickFile: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val sheet = workspaceState.spreadsheet
    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.TableChart, tint = AnshSuccess, containerColor = Color(0xFF142B22))
            Column(modifier = Modifier.weight(1f)) {
                Text("Excel / CSV Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Pick any CSV/TSV file for stats (Sum, Avg, Min, Max) & AI insights",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onPickFile, enabled = !workspaceState.isAnalyzingSheet) {
            Text(if (workspaceState.isAnalyzingSheet) "Analyzing..." else "Open CSV / TSV File")
        }
        if (sheet != null) {
            Spacer(Modifier.height(12.dp))
            Text(
                "${sheet.fileName}  ·  ${sheet.rowCount} rows × ${sheet.colCount} cols  ·  ${sheet.blankCells} blanks",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AnshAmber,
            )
            if (sheet.numericStats.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    sheet.numericStats.take(6).forEach { st ->
                        Text(
                            text = "${st.name}: sum=${String.format(Locale.US, "%.2f", st.sum)}  avg=${String.format(Locale.US, "%.2f", st.avg)}  min=${st.min}  max=${st.max}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (sheet.aiInsights.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(sheet.aiInsights, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { onCopy(sheet.aiInsights) }, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Copy Insights")
                }
            }
        }
    }
}

@Composable
private fun EmailAssistantCard(
    workspaceState: WorkspaceState,
    onDraft: (String, String, String, String) -> Unit,
    onCopy: () -> Unit,
) {
    val ctx = LocalContext.current
    var to by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var context by remember { mutableStateOf("") }
    var tone by remember { mutableStateOf("Professional") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Email, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Email Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Draft crisp emails with AI & open directly in your mail app",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = to, onValueChange = { to = it }, label = { Text("Recipient email (optional)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = context, onValueChange = { context = it }, label = { Text("What do you want to say?") }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Professional", "Friendly", "Short").forEach { t ->
                FilterChip(selected = tone == t, onClick = { tone = t }, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onDraft(to, subject, context, tone) },
                enabled = context.isNotBlank() && !workspaceState.isDraftingEmail,
                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
            ) {
                Text(if (workspaceState.isDraftingEmail) "Drafting..." else "Draft Email")
            }
            if (workspaceState.emailDraft.isNotBlank()) {
                OutlinedButton(onClick = onCopy) { Text("Copy") }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:${to.trim()}")
                            putExtra(Intent.EXTRA_SUBJECT, subject)
                            putExtra(Intent.EXTRA_TEXT, workspaceState.emailDraft)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { ctx.startActivity(intent) }
                    },
                ) {
                    Icon(Icons.Rounded.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Send")
                }
            }
        }
        if (workspaceState.emailDraft.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF121418),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(workspaceState.emailDraft, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun AppIntelligenceCard(
    workspaceState: WorkspaceState,
    onRefresh: () -> Unit,
    onLaunch: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(workspaceState.apps, query) {
        if (query.isBlank()) workspaceState.apps.take(12)
        else workspaceState.apps.filter {
            it.first.contains(query, ignoreCase = true) || it.second.contains(query, ignoreCase = true)
        }.take(20)
    }

    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(Icons.Rounded.Apps, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("App Intelligence", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "${workspaceState.apps.size} launchable apps indexed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh apps")
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search installed apps...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            filtered.forEach { (label, pkg) ->
                Surface(
                    onClick = { onLaunch(pkg) },
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF121418),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(pkg, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Launch $label", tint = AnshAmber, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun FileAssistantCard(
    workspaceState: WorkspaceState,
    onPickFile: () -> Unit,
    onSaveNote: (String, String) -> Unit,
) {
    val f = workspaceState.fileState
    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.FolderOpen, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("File Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Pick a text/JSON/MD file safely via Android SAF to read & summarize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onPickFile, enabled = !f.isSummarizing) {
            Text(if (f.isSummarizing) "Summarizing..." else "Pick & Summarize File")
        }
        if (f.fileName.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text("${f.fileName}  ·  ${f.charCount} chars", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = AnshAmber)
            if (f.summary.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(f.summary, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = { onSaveNote(f.fileName, f.summary) }, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Save to Memory")
                }
            } else if (f.snippet.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(f.snippet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SmartClipboardCard(
    workspaceState: WorkspaceState,
    onCapture: () -> Unit,
    onSummarize: (String) -> Unit,
    onSaveNote: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val filtered = remember(workspaceState.clips, search) {
        if (search.isBlank()) workspaceState.clips
        else workspaceState.clips.filter { it.text.contains(search, ignoreCase = true) }
    }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.ContentPaste, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Smart Clipboard", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Captures copied text on tap (respects Android clipboard privacy)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Button(onClick = onCapture) { Text("Capture Current Clipboard") }
        if (workspaceState.clips.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search saved clips...") },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.take(10).forEach { clip ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF121418),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(clip.text, style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onSummarize(clip.text) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Summarize", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { onSaveNote(clip.text) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    Text("Note", style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(onClick = { onCopy(clip.text) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { onDelete(clip.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartNotificationsCard(
    hasAccess: Boolean,
    workspaceState: WorkspaceState,
    onRefresh: () -> Unit,
    onOpenAccess: () -> Unit,
) {
    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(Icons.Rounded.NotificationsActive, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Smart Notifications", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    if (hasAccess) "Live priority digest from active notifications" else "Enable Notification Access to summarize alerts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnshStatusChip(label = if (hasAccess) "On" else "Off", active = hasAccess)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hasAccess) {
                Button(onClick = onRefresh) { Text("Refresh Digest") }
            } else {
                Button(onClick = onOpenAccess) { Text("Grant Notification Access") }
            }
        }
        if (workspaceState.notificationSummary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(workspaceState.notificationSummary, style = MaterialTheme.typography.bodySmall, color = AnshAmber)
        }
        if (workspaceState.notifications.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                workspaceState.notifications.take(10).forEach { n ->
                    val badgeColor = when (n.priority) {
                        "HIGH" -> AnshError
                        "MEDIUM" -> AnshAmber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF121418),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(n.title.ifBlank { n.app }, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text(n.priority, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = badgeColor)
                            }
                            if (n.text.isNotBlank()) {
                                Text(n.text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartHomeCard(
    onOpenDevices: () -> Unit,
    onOpenGoogleHome: () -> Unit,
) {
    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Home, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Smart Home Hub", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text(
                    "Real LAN control for Android TV, PC Wake-on-LAN & Google Home",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onOpenDevices) {
                Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("PC & TV Control")
            }
            OutlinedButton(onClick = onOpenGoogleHome) { Text("Google Home") }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            "Only verified devices connected to your network or Google Home are shown — no simulated toggles.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
