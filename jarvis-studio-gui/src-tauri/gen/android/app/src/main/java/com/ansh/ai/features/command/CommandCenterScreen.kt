package com.ansh.ai.features.command

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.ansh.ai.data.models.DefaultWorkflows
import com.ansh.ai.data.models.OperatingState
import com.ansh.ai.data.models.PersonalityMode
import com.ansh.ai.data.models.WorkflowTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CommandTab(val label: String) {
    MISSION("Mission"),
    DEV("Dev Lab"),
    TRANSLATE("Language"),
    AUTOMATE("Automate"),
    PRIVACY("Privacy"),
}

/**
 * ANSH Personal AI Operating Assistant — Command Center.
 * Consolidates Personality Modes, Autonomous Agent Teams, Task Decomposition,
 * Developer Intelligence (GitHub Repo Analyzer, Bug Detective, Code Review, API Tester),
 * Live Translation, Decision Assistant, Workflow Templates & Simulator, Voice Shortcuts,
 * Visual Search History, Permission Dashboard, and Action Audit Log.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandCenterScreen(
    uiState: AnshUiState,
    operatingState: OperatingState,
    onBack: () -> Unit,
    onSetPersonalityMode: (PersonalityMode) -> Unit,
    onRunAgentTeam: (String) -> Unit,
    onDecomposeTask: (String, Boolean) -> Unit,
    onAnalyzeRepo: (String) -> Unit,
    onRunBugDetective: (String) -> Unit,
    onRunCodeReview: (String) -> Unit,
    onRunApiTest: (String, String, String) -> Unit,
    onTranslate: (String, String) -> Unit,
    onAnalyzeDecision: (String, String) -> Unit,
    onSimulateWorkflow: (WorkflowTemplate) -> Unit,
    onRunWorkflow: (WorkflowTemplate) -> Unit,
    onAddVoiceShortcut: (String, String, String, String) -> Unit,
    onDeleteVoiceShortcut: (String) -> Unit,
    onClearAuditLog: () -> Unit,
    onSpeakText: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onSaveArtifact: (String, String, String) -> Unit,
    onExportPdf: (String, String) -> Unit,
    onRequestMic: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestNotifs: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenNotifListener: () -> Unit,
    onOpenDefaultAssistant: () -> Unit,
) {
    var tab by remember { mutableStateOf(CommandTab.MISSION) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        AnshTopBar(
            title = "Command Center",
            subtitle = "${operatingState.personalityMode.label} mode · Operating hub",
            breadcrumb = "ANSH OS",
            onBack = onBack,
        )

        // Personality Modes strip (live across Voice & Chat!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PersonalityMode.entries.forEach { mode ->
                FilterChip(
                    selected = operatingState.personalityMode == mode,
                    onClick = { onSetPersonalityMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        // Section tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CommandTab.entries.forEach { t ->
                val selected = tab == t
                Surface(
                    onClick = { tab = t },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(
                        1.dp,
                        if (selected) AnshAmber.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Text(
                        text = t.label,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) AnshAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (tab) {
                CommandTab.MISSION -> {
                    item(key = "agent-team") {
                        AgentTeamCard(
                            state = operatingState,
                            onRun = onRunAgentTeam,
                            onCopy = onCopy,
                            onSaveArtifact = onSaveArtifact,
                            onExportPdf = onExportPdf,
                        )
                    }
                    item(key = "task-decompose") {
                        TaskDecomposerCard(
                            state = operatingState,
                            onDecompose = onDecomposeTask,
                        )
                    }
                    item(key = "visual-history") {
                        VisualHistoryCard(operatingState = operatingState, onCopy = onCopy)
                    }
                }

                CommandTab.DEV -> {
                    item(key = "dev-intel") {
                        DevSuiteCard(
                            state = operatingState,
                            onAnalyzeRepo = onAnalyzeRepo,
                            onBugDetective = onRunBugDetective,
                            onCodeReview = onRunCodeReview,
                            onCopy = onCopy,
                            onSaveArtifact = onSaveArtifact,
                        )
                    }
                    item(key = "api-tester") {
                        ApiTesterCard(
                            state = operatingState,
                            onRun = onRunApiTest,
                            onCopy = onCopy,
                        )
                    }
                }

                CommandTab.TRANSLATE -> {
                    item(key = "translator") {
                        LiveTranslateCard(
                            state = operatingState,
                            onTranslate = onTranslate,
                            onSpeak = onSpeakText,
                            onCopy = onCopy,
                        )
                    }
                    item(key = "decision") {
                        DecisionAssistantCard(
                            state = operatingState,
                            onAnalyze = onAnalyzeDecision,
                            onCopy = onCopy,
                        )
                    }
                }

                CommandTab.AUTOMATE -> {
                    item(key = "workflows") {
                        WorkflowTemplatesCard(
                            state = operatingState,
                            onSimulate = onSimulateWorkflow,
                            onRun = onRunWorkflow,
                        )
                    }
                    item(key = "shortcuts") {
                        VoiceShortcutsCard(
                            state = operatingState,
                            onAdd = onAddVoiceShortcut,
                            onDelete = onDeleteVoiceShortcut,
                        )
                    }
                    item(key = "audit") {
                        AuditLogCard(state = operatingState, onClear = onClearAuditLog)
                    }
                }

                CommandTab.PRIVACY -> {
                    item(key = "permissions") {
                        PermissionDashboardCard(
                            uiState = uiState,
                            onRequestMic = onRequestMic,
                            onRequestCamera = onRequestCamera,
                            onRequestNotifs = onRequestNotifs,
                            onOpenAccessibility = onOpenAccessibility,
                            onOpenOverlay = onOpenOverlay,
                            onOpenNotifListener = onOpenNotifListener,
                            onOpenDefaultAssistant = onOpenDefaultAssistant,
                        )
                    }
                    item(key = "honest-notes") {
                        AnshSurfaceCard {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AnshIconBadge(Icons.Rounded.Lock, tint = AnshLavender, containerColor = AnshLavenderDim)
                                Column {
                                    Text("Private Vault & Local AI Notes", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    Text("Transparent architecture status", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "• Private Vault notes stay excluded from AI prompts and require fingerprint/PIN unlock in Memory.\n" +
                                    "• Memory Expiration auto-deletes temporary notes on load.\n" +
                                    "• Offline tools: Device controls, BM25 PDF search, Calculator/CSV stats, Tasks & Notes.\n" +
                                    "• Cloud-backed: Gemini Live voice, LLM reasoning, public GitHub/URL analysis.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            item(key = "bottom-pad") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun AgentTeamCard(
    state: OperatingState,
    onRun: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onSaveArtifact: (String, String, String) -> Unit,
    onExportPdf: (String, String) -> Unit,
) {
    var goal by remember { mutableStateOf("") }
    val m = state.mission

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.AutoAwesome, tint = AnshAmber, containerColor = AnshAmberDim)
            Column(modifier = Modifier.weight(1f)) {
                Text("Mission Control · Agent Team", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Planner → Researcher (web) → Specialist → Reviewer", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = goal,
            onValueChange = { goal = it },
            placeholder = { Text("e.g. Plan a 7-day Kotlin Compose learning roadmap with resources") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { if (goal.isNotBlank()) onRun(goal) },
            enabled = goal.isNotBlank() && !m.isRunning,
            colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
        ) {
            if (m.isRunning) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF101114))
                Spacer(Modifier.width(8.dp))
            }
            Text(if (m.isRunning) "Running team..." else "Launch Mission")
        }
        if (m.steps.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.steps.forEach { step ->
                    val statusColor = when (step.status) {
                        "done" -> AnshSuccess
                        "running" -> AnshAmber
                        "error" -> AnshError
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(step.role, style = MaterialTheme.typography.labelLarge)
                        Text(
                            step.status.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = statusColor,
                        )
                    }
                }
            }
        }
        m.error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
        }
        if (m.finalOutput.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF121418),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(m.finalOutput, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCopy("Mission Output", m.finalOutput) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = { onSaveArtifact("Mission: ${m.goal.take(24)}", "md", m.finalOutput) }) {
                    Text("Save", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(onClick = { onExportPdf(m.goal.ifBlank { "ANSH Mission" }, m.finalOutput) }) {
                    Text("PDF", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun TaskDecomposerCard(
    state: OperatingState,
    onDecompose: (String, Boolean) -> Unit,
) {
    var bigTask by remember { mutableStateOf("") }
    AnshSurfaceCard {
        Text("Smart Task Decomposition", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        Text("Split a big goal into steps & add straight to Task Manager", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = bigTask,
            onValueChange = { bigTask = it },
            placeholder = { Text("e.g. Launch my portfolio website this week") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onDecompose(bigTask, false) }, enabled = bigTask.isNotBlank() && !state.isDecomposing) {
                Text(if (state.isDecomposing) "Splitting..." else "Preview Steps")
            }
            OutlinedButton(onClick = { onDecompose(bigTask, true) }, enabled = bigTask.isNotBlank() && !state.isDecomposing) {
                Text("Split & Add Tasks")
            }
        }
        if (state.decomposedSteps.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            state.decomposedSteps.forEachIndexed { idx, s ->
                Text("${idx + 1}. $s", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun VisualHistoryCard(operatingState: OperatingState, onCopy: (String, String) -> Unit) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(operatingState.visualHistory, query) {
        if (query.isBlank()) operatingState.visualHistory
        else operatingState.visualHistory.filter {
            it.question.contains(query, true) || it.ocrSnippet.contains(query, true) || it.answerSnippet.contains(query, true)
        }
    }
    AnshSurfaceCard {
        Text("Visual Search History", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        Text("Searchable OCR & answer log (no raw images saved to disk)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (operatingState.visualHistory.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search past scans...") },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.take(6).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF121418),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.question.ifBlank { "Camera scan" }, style = MaterialTheme.typography.labelMedium, color = AnshAmber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.answerSnippet, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onCopy("Visual Scan", item.answerSnippet) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(4.dp))
            Text("No camera scans yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DevSuiteCard(
    state: OperatingState,
    onAnalyzeRepo: (String) -> Unit,
    onBugDetective: (String) -> Unit,
    onCodeReview: (String) -> Unit,
    onCopy: (String, String) -> Unit,
    onSaveArtifact: (String, String, String) -> Unit,
) {
    var mode by remember { mutableStateOf("repo") }
    var input by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Code, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column {
                Text("Developer Intelligence", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Public GitHub analyzer, Bug Detective & Code Review", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("repo" to "Repo", "bug" to "Bug Log", "review" to "Review").forEach { (id, lbl) ->
                FilterChip(selected = mode == id, onClick = { mode = id }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = input,
            onValueChange = { input = it },
            placeholder = {
                Text(
                    when (mode) {
                        "repo" -> "owner/repo or https://github.com/owner/repo"
                        "bug" -> "Paste stack trace / logcat / error message..."
                        else -> "Paste code snippet for security & bug review..."
                    },
                )
            },
            minLines = if (mode == "repo") 1 else 4,
            maxLines = 8,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                when (mode) {
                    "repo" -> onAnalyzeRepo(input)
                    "bug" -> onBugDetective(input)
                    else -> onCodeReview(input)
                }
            },
            enabled = input.isNotBlank() && !state.isRunningDev,
            colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
        ) {
            Icon(
                if (mode == "bug") Icons.Rounded.BugReport else Icons.Rounded.Code,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (state.isRunningDev) "Analyzing..." else "Analyze")
        }
        if (state.devOutput.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF121418),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(state.devLabel.ifBlank { "RESULT" }, style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = AnshAmber)
                    Spacer(Modifier.height(4.dp))
                    Text(state.devOutput, style = MaterialTheme.typography.bodySmall)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { onCopy(state.devLabel, state.devOutput) }) { Text("Copy", style = MaterialTheme.typography.labelSmall) }
                OutlinedButton(onClick = { onSaveArtifact(state.devLabel.ifBlank { "Dev Report" }, "md", state.devOutput) }) { Text("Save", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun ApiTesterCard(
    state: OperatingState,
    onRun: (String, String, String) -> Unit,
    onCopy: (String, String) -> Unit,
) {
    var method by remember { mutableStateOf("GET") }
    var url by remember { mutableStateOf("https://api.github.com/zen") }
    var body by remember { mutableStateOf("") }
    val res = state.apiTest

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Http, tint = AnshAmber, containerColor = AnshAmberDim)
            Column {
                Text("API Testing Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Public HTTPS-only requests with latency & AI explanation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("GET", "POST").forEach { m ->
                FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m, style = MaterialTheme.typography.labelSmall) })
            }
        }
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("HTTPS URL") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        if (method == "POST") {
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("JSON body") }, minLines = 2, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onRun(method, url, body) }, enabled = url.isNotBlank() && !res.isRunning) {
            Text(if (res.isRunning) "Sending..." else "Send Request")
        }
        res.error?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = AnshError)
        }
        if (res.statusCode > 0) {
            Spacer(Modifier.height(8.dp))
            Text("HTTP ${res.statusCode} · ${res.latencyMs} ms", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = if (res.statusCode in 200..299) AnshSuccess else AnshError)
            if (res.aiExplanation.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(res.aiExplanation, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(6.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121418), modifier = Modifier.fillMaxWidth()) {
                Text(res.responseBody.take(1200), style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.padding(10.dp), maxLines = 10, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(onClick = { onCopy("API Response", res.responseBody) }, modifier = Modifier.padding(top = 6.dp)) { Text("Copy Body") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveTranslateCard(
    state: OperatingState,
    onTranslate: (String, String) -> Unit,
    onSpeak: (String) -> Unit,
    onCopy: (String, String) -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("Hindi") }
    val langs = listOf("Hindi", "English", "Hinglish", "Spanish", "French", "German", "Japanese")

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Translate, tint = AnshAmber, containerColor = AnshAmberDim)
            Column {
                Text("Live Translator", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Natural tone-preserving translation with Gemini Live voice", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Type or paste text to translate...") }, minLines = 2, maxLines = 5, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            langs.forEach { l ->
                FilterChip(selected = target == l, onClick = { target = l }, label = { Text(l, style = MaterialTheme.typography.labelSmall) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { onTranslate(input, target) },
            enabled = input.isNotBlank() && !state.isTranslating,
            colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
        ) {
            Text(if (state.isTranslating) "Translating..." else "Translate to $target")
        }
        if (state.translateOutput.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFF121418), modifier = Modifier.fillMaxWidth()) {
                Text(state.translateOutput, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                OutlinedButton(onClick = { onSpeak(state.translateOutput) }) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Speak")
                }
                OutlinedButton(onClick = { onCopy("Translation", state.translateOutput) }) { Text("Copy") }
            }
        }
    }
}

@Composable
private fun DecisionAssistantCard(
    state: OperatingState,
    onAnalyze: (String, String) -> Unit,
    onCopy: (String, String) -> Unit,
) {
    var question by remember { mutableStateOf("") }
    var options by remember { mutableStateOf("") }

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AnshIconBadge(Icons.Rounded.Psychology, tint = AnshLavender, containerColor = AnshLavenderDim)
            Column {
                Text("Decision Assistant", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("Compare pros, cons, risks & practical recommendations", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(value = question, onValueChange = { question = it }, label = { Text("What are you deciding?") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(value = options, onValueChange = { options = it }, label = { Text("Options (e.g. Pixel 9 vs Galaxy S25)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        Button(onClick = { onAnalyze(question, options) }, enabled = question.isNotBlank() && !state.isAnalyzingDecision) {
            Text(if (state.isAnalyzingDecision) "Comparing..." else "Compare Options")
        }
        if (state.decisionOutput.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(state.decisionOutput, style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { onCopy("Decision", state.decisionOutput) }, modifier = Modifier.padding(top = 6.dp)) { Text("Copy") }
        }
    }
}

@Composable
private fun WorkflowTemplatesCard(
    state: OperatingState,
    onSimulate: (WorkflowTemplate) -> Unit,
    onRun: (WorkflowTemplate) -> Unit,
) {
    AnshSurfaceCard {
        AnshSectionLabel("Workflow Templates", trailing = "SIMULATOR + RUN")
        Spacer(Modifier.height(8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            DefaultWorkflows.templates.forEach { wf ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF121418),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(wf.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        Text(wf.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onSimulate(wf) }) { Text("Simulate", style = MaterialTheme.typography.labelSmall) }
                            Button(
                                onClick = { onRun(wf) },
                                colors = ButtonDefaults.buttonColors(containerColor = AnshAmber, contentColor = Color(0xFF101114)),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Run", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        if (state.simulatedWorkflowId == wf.id && state.simulatedPreview.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(state.simulatedPreview, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), color = AnshLavender)
                        }
                    }
                }
            }
        }
        if (state.workflowStatus.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(state.workflowStatus, style = MaterialTheme.typography.bodySmall, color = AnshSuccess)
        }
    }
}

@Composable
private fun VoiceShortcutsCard(
    state: OperatingState,
    onAdd: (String, String, String, String) -> Unit,
    onDelete: (String) -> Unit,
) {
    var phrase by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("flashlight_on") }
    var kind by remember { mutableStateOf("tool") }

    AnshSurfaceCard {
        Text("Custom Voice Shortcuts", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
        Text("Say the trigger phrase in Chat or Voice shortcut router", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        state.voiceShortcuts.forEach { sc ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("“${sc.phrase}”", style = MaterialTheme.typography.labelLarge, color = AnshAmber)
                    Text("${sc.actionType}: ${sc.target}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { onDelete(sc.id) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete shortcut", modifier = Modifier.size(16.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("tool" to "Tool", "mode" to "Mode", "workflow" to "Workflow", "route" to "Screen").forEach { (id, lbl) ->
                FilterChip(selected = kind == id, onClick = { kind = id }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = phrase, onValueChange = { phrase = it }, placeholder = { Text("Phrase") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(value = target, onValueChange = { target = it }, placeholder = { Text("Target") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
            onClick = {
                onAdd(phrase, kind, target, "$kind: $target")
                phrase = ""
            },
            enabled = phrase.isNotBlank() && target.isNotBlank(),
        ) { Text("Add Shortcut") }
    }
}

@Composable
private fun AuditLogCard(state: OperatingState, onClear: () -> Unit) {
    val fmt = remember { SimpleDateFormat("dd MMM HH:mm", Locale.US) }
    AnshSurfaceCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = AnshLavender, modifier = Modifier.size(18.dp))
                Text("Action Audit Log (${state.auditLog.size})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
            }
            if (state.auditLog.isNotEmpty()) {
                OutlinedButton(onClick = onClear) { Text("Clear", style = MaterialTheme.typography.labelSmall) }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (state.auditLog.isEmpty()) {
            Text("Executed tools, workflows & dev checks will be logged here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            state.auditLog.take(15).forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        if (entry.ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (entry.ok) AnshSuccess else AnshError,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.action, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(entry.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(fmt.format(Date(entry.timestampMs)), style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PermissionDashboardCard(
    uiState: AnshUiState,
    onRequestMic: () -> Unit,
    onRequestCamera: () -> Unit,
    onRequestNotifs: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenNotifListener: () -> Unit,
    onOpenDefaultAssistant: () -> Unit,
) {
    val p = uiState.permissions
    val rows = listOf(
        Triple("Microphone", p.microphone, onRequestMic),
        Triple("Camera", p.camera, onRequestCamera),
        Triple("Notifications", p.notifications, onRequestNotifs),
        Triple("Accessibility", p.accessibility, onOpenAccessibility),
        Triple("Overlay (Dynamic Island)", p.overlay, onOpenOverlay),
        Triple("Notification Listener", p.notificationListener, onOpenNotifListener),
        Triple("Default Assistant (Home)", p.defaultAssistantHeld, onOpenDefaultAssistant),
    )

    AnshSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnshIconBadge(Icons.Rounded.Security, tint = AnshAmber, containerColor = AnshAmberDim)
            Column {
                Text("Permission Dashboard", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                Text("${rows.count { it.second }}/${rows.size} granted", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { (label, granted, action) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                if (granted) {
                    AnshStatusChip(label = "Allowed", active = true)
                } else {
                    OutlinedButton(onClick = action, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("Enable", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
