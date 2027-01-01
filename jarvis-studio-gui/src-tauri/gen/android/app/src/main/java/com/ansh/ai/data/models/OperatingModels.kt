package com.ansh.ai.data.models

/**
 * ANSH Personal AI Operating Assistant models:
 * Personality Modes, Autonomous Agent Teams, Workflow Templates/Simulator,
 * Custom Voice Shortcuts, Action Audit Log, Visual Search History, Dev Suite,
 * Live Translation, Decision Assistant & Permission Dashboard.
 */

enum class PersonalityMode(val label: String, val tagline: String, val instruction: String) {
    NORMAL("Normal", "Everyday warm assistant", "Speak naturally, warmly, and clearly like a smart friend."),
    PRO("Pro", "Crisp technical & executive", "Give structured, crisp, high-signal professional answers with zero fluff."),
    DEVELOPER("Developer", "Code, debugging & GitHub", "Think like a senior Android/systems engineer. Show clean code, root causes, and edge cases."),
    STUDY("Study", "Tutor, quizzes & revision", "Explain step by step like a patient tutor with examples, analogies, and quick recall checks."),
    RESEARCH("Research", "Deep cited analysis", "Separate verified facts from assumptions, highlight trade-offs, and cite source links clearly."),
    FOCUS("Focus", "Minimal words, action first", "Keep every reply ultra-brief (1-2 lines max) and prioritize immediate execution."),
    CREATIVE("Creative", "Brainstorming & writing", "Be imaginative, expressive, and offer distinct creative options."),
}

data class VoiceShortcut(
    val id: String,
    val phrase: String,
    val actionType: String, // "mode", "tool", "workflow", "route", "prompt"
    val target: String,
    val description: String,
)

data class AuditLogEntry(
    val id: String,
    val action: String,
    val detail: String,
    val ok: Boolean,
    val timestampMs: Long,
)

data class VisualHistoryEntry(
    val id: String,
    val question: String,
    val ocrSnippet: String,
    val answerSnippet: String,
    val timestampMs: Long,
)

data class AgentStep(
    val role: String,
    val status: String, // "pending", "running", "done", "error"
    val output: String = "",
)

data class AgentMissionState(
    val isRunning: Boolean = false,
    val goal: String = "",
    val steps: List<AgentStep> = emptyList(),
    val finalOutput: String = "",
    val error: String? = null,
)

data class WorkflowStepSpec(
    val label: String,
    val kind: String, // "tool", "mode", "route", "briefing"
    val target: String,
    val value: Int = 0,
    val risk: String = "LOW",
)

data class WorkflowTemplate(
    val id: String,
    val name: String,
    val triggerHint: String,
    val description: String,
    val steps: List<WorkflowStepSpec>,
)

data class ApiTestResult(
    val isRunning: Boolean = false,
    val statusCode: Int = 0,
    val latencyMs: Long = 0L,
    val responseBody: String = "",
    val aiExplanation: String = "",
    val error: String? = null,
)

data class OperatingState(
    val personalityMode: PersonalityMode = PersonalityMode.NORMAL,
    val privateVaultUnlocked: Boolean = false,
    val mission: AgentMissionState = AgentMissionState(),
    val decomposedSteps: List<String> = emptyList(),
    val isDecomposing: Boolean = false,
    val devOutput: String = "",
    val devLabel: String = "",
    val isRunningDev: Boolean = false,
    val apiTest: ApiTestResult = ApiTestResult(),
    val translateOutput: String = "",
    val isTranslating: Boolean = false,
    val decisionOutput: String = "",
    val isAnalyzingDecision: Boolean = false,
    val voiceShortcuts: List<VoiceShortcut> = emptyList(),
    val auditLog: List<AuditLogEntry> = emptyList(),
    val visualHistory: List<VisualHistoryEntry> = emptyList(),
    val simulatedWorkflowId: String? = null,
    val simulatedPreview: String = "",
    val workflowStatus: String = "",
)

object DefaultWorkflows {
    val templates: List<WorkflowTemplate> = listOf(
        WorkflowTemplate(
            id = "wf_morning",
            name = "Morning Launch",
            triggerHint = "“Morning routine”",
            description = "Normal mode + Daily Briefing + Check battery & storage",
            steps = listOf(
                WorkflowStepSpec("Switch to Normal mode", "mode", PersonalityMode.NORMAL.name),
                WorkflowStepSpec("Read battery, RAM & storage", "tool", "device_status"),
                WorkflowStepSpec("Build Daily Briefing", "briefing", "daily"),
            ),
        ),
        WorkflowTemplate(
            id = "wf_study",
            name = "Study Sprint",
            triggerHint = "“Study mode”",
            description = "Study mode + Do Not Disturb ON + open Workspace",
            steps = listOf(
                WorkflowStepSpec("Switch to Study mode", "mode", PersonalityMode.STUDY.name),
                WorkflowStepSpec("Enable Do Not Disturb", "tool", "dnd_on", risk = "MEDIUM"),
                WorkflowStepSpec("Start 25m focus timer", "tool", "set_timer", value = 25),
                WorkflowStepSpec("Open Workspace Docs", "route", "workspace"),
            ),
        ),
        WorkflowTemplate(
            id = "wf_dev",
            name = "Developer Mode",
            triggerHint = "“Developer mode activate karo”",
            description = "Developer mode + silent ringer + Command Center Dev hub",
            steps = listOf(
                WorkflowStepSpec("Switch to Developer mode", "mode", PersonalityMode.DEVELOPER.name),
                WorkflowStepSpec("Switch ringer to Vibrate", "tool", "ringer_vibrate", risk = "MEDIUM"),
                WorkflowStepSpec("Open Command Center", "route", "command"),
            ),
        ),
        WorkflowTemplate(
            id = "wf_night",
            name = "Night Wind-Down",
            triggerHint = "“Good night”",
            description = "Do Not Disturb ON + dim brightness to 15% + flashlight off",
            steps = listOf(
                WorkflowStepSpec("Turn flashlight OFF", "tool", "flashlight_off"),
                WorkflowStepSpec("Enable Do Not Disturb", "tool", "dnd_on", risk = "MEDIUM"),
                WorkflowStepSpec("Set brightness to 15%", "tool", "brightness", value = 15, risk = "MEDIUM"),
                WorkflowStepSpec("Switch to Calm Focus mode", "mode", PersonalityMode.FOCUS.name),
            ),
        ),
    )

    val defaultShortcuts: List<VoiceShortcut> = listOf(
        VoiceShortcut("vs_dev", "developer mode", "workflow", "wf_dev", "Developer Mode workflow"),
        VoiceShortcut("vs_study", "study mode", "workflow", "wf_study", "Study Sprint workflow"),
        VoiceShortcut("vs_morning", "morning launch", "workflow", "wf_morning", "Morning Launch briefing"),
        VoiceShortcut("vs_night", "night mode", "workflow", "wf_night", "Night Wind-Down workflow"),
        VoiceShortcut("vs_focus", "focus mode", "mode", PersonalityMode.FOCUS.name, "Ultra-brief Focus mode"),
    )
}
