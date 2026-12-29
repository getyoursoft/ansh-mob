package com.ansh.ai.viewmodel

import android.app.Activity
import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ansh.ai.BuildConfig
import com.ansh.ai.data.auth.AuthRepository
import com.ansh.ai.data.auth.AuthUiState
import com.ansh.ai.data.models.AnshThemeMode
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.ArtifactItem
import com.ansh.ai.data.models.CameraAnalysisState
import com.ansh.ai.data.models.CastDeviceItem
import com.ansh.ai.data.models.ChatMessage
import com.ansh.ai.data.models.GeminiVoice
import com.ansh.ai.data.models.MemoryEntry
import com.ansh.ai.data.models.MessageRole
import com.ansh.ai.data.models.PendingToolConfirmation
import com.ansh.ai.data.models.ScreenShareState
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider
import com.ansh.ai.data.models.ToolActionRecord
import com.ansh.ai.data.models.ToolRisk
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import com.ansh.ai.data.preferences.AnshPreferences
import com.ansh.ai.data.repository.ChatRepository
import com.ansh.ai.data.repository.DeviceStatusRepository
import com.ansh.ai.data.repository.ScheduleRepository
import com.ansh.ai.data.repository.SecretKeyRepository
import com.ansh.ai.integration.RustBridge
import com.ansh.ai.notifications.AnshNotificationManager
import com.ansh.ai.platform.VoiceEngine
import com.ansh.ai.platform.device.DeviceInfoProvider
import com.ansh.ai.platform.screen.ScreenShareService
import com.ansh.ai.platform.security.BiometricHelper
import com.ansh.ai.platform.tools.AnshToolRegistry
import com.ansh.ai.platform.tools.LocalToolRouter
import com.ansh.ai.platform.vision.VisionAnalyzer
import com.jarvis.phone.AnshNativeFacade
import java.lang.ref.WeakReference
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class AnshViewModel(application: Application) : AndroidViewModel(application) {
    private val appCtx = application.applicationContext
    private val prefs = AnshPreferences(appCtx)
    private val secretRepo = SecretKeyRepository(appCtx)
    private val statusRepo = DeviceStatusRepository(appCtx)
    private val scheduleRepo = ScheduleRepository(appCtx)
    private val chatRepo = ChatRepository(appCtx, prefs)
    private val authRepo = AuthRepository(appCtx)
    val authState: StateFlow<AuthUiState> = authRepo.state

    private val _uiState = MutableStateFlow(AnshUiState())
    val uiState: StateFlow<AnshUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val screenShareState: StateFlow<ScreenShareState> = ScreenShareService.state

    @Volatile private var activityRef: WeakReference<Activity>? = null

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    private val voiceEngine = VoiceEngine(
        context = appCtx,
        geminiKeyProvider = { secretRepo.readForRequest("geminiKey") },
        geminiVoiceProvider = { _uiState.value.geminiVoice },
        systemPromptProvider = {
            val memories = _uiState.value.memories.takeLast(12)
            val memText = if (memories.isEmpty()) "" else {
                "\nUser memory:\n" + memories.joinToString("\n") { "- [${it.category}] ${it.content}" }
            }
            "You are ANSH, a smart personal AI voice assistant built for ${_uiState.value.userName} by Anshu Dubey. " +
                "You can control this Android phone via the declared functions (flashlight, apps, volume, media, timer, alarm, wifi/bluetooth settings, dnd, ringer, brightness). " +
                "Whenever the user asks for a phone action, call the matching tool immediately and then briefly confirm the result in voice. " +
                "Keep replies warm, natural, crisp, and conversational.$memText"
        },
        onTurnTranscript = { userText, assistantText ->
            val now = System.currentTimeMillis()
            val added = buildList {
                if (userText.isNotBlank()) {
                    add(
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = MessageRole.USER,
                            content = userText,
                            timestampMs = now,
                            providerLabel = "Gemini Live",
                        ),
                    )
                }
                if (assistantText.isNotBlank()) {
                    add(
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            role = MessageRole.ASSISTANT,
                            content = assistantText,
                            timestampMs = now + 1L,
                            providerLabel = "Gemini Live · ${_uiState.value.geminiVoice.voiceName}",
                        ),
                    )
                }
            }
            if (added.isNotEmpty()) {
                val merged = _uiState.value.messages + added
                _uiState.update { it.copy(messages = merged) }
                viewModelScope.launch(Dispatchers.IO) { prefs.saveMessages(merged) }
            }
        },
        onToolCall = { toolId, value, query, hour, minute ->
            val def = AnshToolRegistry.catalog.firstOrNull { it.id == toolId }
            val res = AnshToolRegistry.execute(
                activity = activityRef?.get(),
                context = appCtx,
                toolId = toolId,
                value = value,
                query = query,
                hour = hour,
                minute = minute,
            )
            val record = ToolActionRecord(
                id = UUID.randomUUID().toString(),
                toolId = toolId,
                summary = res.summary,
                ok = res.ok,
                risk = def?.risk ?: ToolRisk.LOW,
                timestampMs = System.currentTimeMillis(),
            )
            _uiState.update { it.copy(toolHistory = (listOf(record) + it.toolHistory).take(40)) }
            res.ok to res.summary
        },
    )
    val voiceState: StateFlow<VoiceSnapshot> = voiceEngine.snapshot

    private var cachedDeviceSections: List<com.ansh.ai.data.models.DeviceInfoSection>? = null

    init {
        AnshNotificationManager.initialize(appCtx)
        loadInitialState()
        viewModelScope.launch { authRepo.restoreSession() }
        // Auto-personalize greeting for any user signing in with Google.
        viewModelScope.launch {
            authRepo.state
                .map { it.user?.displayName?.trim().orEmpty() }
                .distinctUntilChanged()
                .collect { fullName ->
                    val first = fullName.substringBefore(' ').trim()
                    if (first.isNotEmpty() && prefs.userName == "Ansh") {
                        prefs.userName = first
                        _uiState.update { it.copy(userName = first) }
                    }
                }
        }
        // Only push Dynamic Island updates when meaningful fields change (avoids 13 Hz rmsDb spam).
        viewModelScope.launch {
            var wasActive = false
            voiceEngine.snapshot
                .map { snap ->
                    arrayOf(
                        snap.state.name,
                        snap.partialTranscript,
                        snap.lastSpokenReply,
                        _uiState.value.dynamicIslandPreview.toString(),
                    ).joinToString("\u0000") to snap
                }
                .distinctUntilChanged { a, b -> a.first == b.first }
                .collect { (_, snap) ->
                    val active = snap.state == VoiceState.LISTENING ||
                        snap.state == VoiceState.TRANSCRIBING ||
                        snap.state == VoiceState.THINKING ||
                        snap.state == VoiceState.GENERATING_AUDIO ||
                        snap.state == VoiceState.SPEAKING
                    val preview = _uiState.value.dynamicIslandPreview
                    if (active || preview) {
                        AnshNativeFacade.updateDynamicIsland(
                            context = appCtx,
                            visible = true,
                            active = active,
                            expanded = snap.state == VoiceState.SPEAKING || snap.partialTranscript.isNotBlank() || preview,
                            status = snap.state.name.lowercase(),
                            title = "ANSH · ${snap.state.label}",
                            body = when (snap.state) {
                                VoiceState.LISTENING -> snap.partialTranscript.ifBlank { "Listening..." }
                                VoiceState.TRANSCRIBING -> "Transcribing..."
                                VoiceState.THINKING -> "Connecting..."
                                VoiceState.GENERATING_AUDIO -> "Preparing voice..."
                                VoiceState.SPEAKING -> snap.lastSpokenReply
                                else -> "Dynamic Island active"
                            },
                        )
                    } else if (wasActive) {
                        val hasReply = snap.lastSpokenReply.isNotBlank()
                        AnshNativeFacade.updateDynamicIsland(
                            context = appCtx,
                            visible = hasReply,
                            active = false,
                            expanded = hasReply,
                            status = "idle",
                            title = "ANSH",
                            body = snap.lastSpokenReply,
                        )
                    }
                    wasActive = active
                }
        }
    }

    private fun loadInitialState() {
        // Fast synchronous scalar reads only (prevents cold-launch theme flash or main-thread jank).
        _uiState.value = AnshUiState(
            themeMode = prefs.themeMode,
            dynamicColor = prefs.dynamicColor,
            userName = prefs.userName,
            speechLanguage = prefs.speechLanguage,
            geminiVoice = prefs.geminiVoice,
            sttProvider = SttProvider.GEMINI_LIVE,
            speakReplies = prefs.speakReplies,
            notificationsEnabled = prefs.notificationsEnabled,
            biometricLockEnabled = prefs.biometricLockEnabled,
            tvHost = prefs.tvHost,
            pcHost = prefs.pcHost,
            pcMac = prefs.pcMac,
            isHydrating = true,
        )
        // Hydrate Keystore checks, JSON stores, device info, routines & Rust bridge off main thread.
        viewModelScope.launch(Dispatchers.IO) {
            val messages = prefs.loadMessages()
            val memories = prefs.loadMemories()
            val artifacts = prefs.loadArtifacts()
            val routines = scheduleRepo.loadRoutines()
            val reminders = scheduleRepo.loadReminders()
            val providers = secretRepo.loadStatuses()
            val permissions = statusRepo.readPermissions()
            val update = statusRepo.readUpdateSnapshot()
            val rustOk = RustBridge.isAvailable()
            val rustMicros = RustBridge.lastCallMicros()
            val (battery, charging) = statusRepo.readBattery()
            val deviceSections = cachedDeviceSections ?: DeviceInfoProvider.collectAll(appCtx).also {
                cachedDeviceSections = it
            }
            _uiState.update {
                it.copy(
                    isHydrating = false,
                    messages = messages,
                    memories = memories,
                    routines = routines,
                    reminders = reminders,
                    artifacts = artifacts,
                    providers = providers,
                    permissions = permissions,
                    update = update,
                    rustAvailable = rustOk,
                    rustLastMicros = rustMicros,
                    batteryPercent = battery,
                    isCharging = charging,
                    deviceSections = deviceSections,
                )
            }
        }
    }

    fun refreshSystemState(activity: Activity? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            val (battery, charging) = statusRepo.readBattery()
            val permissions = statusRepo.readPermissions()
            val providers = secretRepo.loadStatuses()
            val routines = scheduleRepo.loadRoutines()
            val reminders = scheduleRepo.loadReminders()
            val update = statusRepo.readUpdateSnapshot(activity)
            val rustOk = RustBridge.isAvailable()
            val rustMicros = RustBridge.lastCallMicros()
            val deviceSections = DeviceInfoProvider.collectAll(appCtx)
            _uiState.update {
                it.copy(
                    permissions = permissions,
                    providers = providers,
                    routines = routines,
                    reminders = reminders,
                    update = update,
                    rustAvailable = rustOk,
                    rustLastMicros = rustMicros,
                    batteryPercent = battery,
                    isCharging = charging,
                    deviceSections = deviceSections,
                )
            }
        }
    }

    fun setThemeMode(mode: AnshThemeMode) {
        prefs.themeMode = mode
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        prefs.dynamicColor = enabled
        _uiState.update { it.copy(dynamicColor = enabled) }
    }

    fun setSpeechLanguage(language: SpeechLanguage) {
        prefs.speechLanguage = language
        _uiState.update { it.copy(speechLanguage = language) }
    }

    fun setGeminiVoice(voice: GeminiVoice) {
        prefs.geminiVoice = voice
        _uiState.update { it.copy(geminiVoice = voice) }
    }

    fun setSttProvider(provider: SttProvider) {
        prefs.sttProvider = SttProvider.GEMINI_LIVE
        _uiState.update { it.copy(sttProvider = SttProvider.GEMINI_LIVE) }
    }

    fun setSpeakReplies(enabled: Boolean) {
        prefs.speakReplies = enabled
        _uiState.update { it.copy(speakReplies = enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.notificationsEnabled = enabled
        _uiState.update { it.copy(notificationsEnabled = enabled) }
    }

    fun setBiometricLockEnabled(enabled: Boolean) {
        prefs.biometricLockEnabled = enabled
        _uiState.update { it.copy(biometricLockEnabled = enabled) }
    }

    fun toggleVoiceListening() {
        val snap = voiceState.value
        val active = snap.isLiveConnected ||
            snap.state == VoiceState.LISTENING ||
            snap.state == VoiceState.THINKING ||
            snap.state == VoiceState.GENERATING_AUDIO ||
            snap.state == VoiceState.SPEAKING
        if (active) {
            voiceEngine.stopSession()
        } else {
            voiceEngine.setMuted(false)
            voiceEngine.startLiveSession(_uiState.value.speechLanguage, streamMic = true)
        }
    }

    fun interruptVoice() {
        voiceEngine.stopSession()
    }

    fun toggleMute() {
        voiceEngine.setMuted(!voiceState.value.isMuted)
    }

    fun testVoice() {
        val lang = _uiState.value.speechLanguage
        val sample = when (lang) {
            SpeechLanguage.HINDI -> "Namaste ${_uiState.value.userName}! Main ANSH hoon. Sirf ek short natural Hindi greeting bolo."
            SpeechLanguage.HINGLISH -> "Say a short, crisp Hinglish greeting as ANSH to ${_uiState.value.userName} confirming Gemini Live voice is crystal clear."
            SpeechLanguage.ENGLISH_IN, SpeechLanguage.ENGLISH_US -> "Say a short, warm greeting as ANSH to ${_uiState.value.userName} confirming Gemini Live voice is ready."
        }
        voiceEngine.speakViaLive(sample, lang)
    }

    fun sendMessage(text: String, fromVoice: Boolean = false) {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || _uiState.value.isSendingChat) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = MessageRole.USER,
            content = cleaned,
            timestampMs = System.currentTimeMillis(),
        )
        val historySnapshot = _uiState.value.messages
        val memoriesSnapshot = _uiState.value.memories
        val updatedMessages = historySnapshot + userMsg
        _uiState.update { it.copy(messages = updatedMessages, isSendingChat = true) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveMessages(updatedMessages) }

        viewModelScope.launch {
            // Fast local tool execution for direct phone commands (works offline too!).
            val matched = LocalToolRouter.match(cleaned)
            val reply = if (matched != null) {
                val def = AnshToolRegistry.catalog.firstOrNull { it.id == matched.toolId }
                val res = AnshToolRegistry.execute(
                    activity = activityRef?.get(),
                    context = appCtx,
                    toolId = matched.toolId,
                    value = matched.value,
                    query = matched.query,
                    hour = matched.hour,
                    minute = matched.minute,
                )
                val record = ToolActionRecord(
                    id = UUID.randomUUID().toString(),
                    toolId = matched.toolId,
                    summary = res.summary,
                    ok = res.ok,
                    risk = def?.risk ?: ToolRisk.LOW,
                    timestampMs = System.currentTimeMillis(),
                )
                _uiState.update { it.copy(toolHistory = (listOf(record) + it.toolHistory).take(40)) }
                ChatMessage(
                    id = UUID.randomUUID().toString(),
                    role = MessageRole.ASSISTANT,
                    content = res.summary,
                    timestampMs = System.currentTimeMillis(),
                    providerLabel = "Phone Tool",
                    isError = !res.ok,
                )
            } else {
                chatRepo.sendMessage(
                    userText = cleaned,
                    historyOverride = historySnapshot,
                    memoriesOverride = memoriesSnapshot,
                )
            }
            val allMessages = _uiState.value.messages + reply
            _uiState.update { it.copy(messages = allMessages, isSendingChat = false) }
            viewModelScope.launch(Dispatchers.IO) { prefs.saveMessages(allMessages) }
            if (_uiState.value.speakReplies && !reply.isError && secretRepo.readForRequest("geminiKey") != null) {
                voiceEngine.speakViaLive(
                    "Read this reply naturally and briefly in your voice without adding extra commentary: ${reply.content.take(700)}",
                    _uiState.value.speechLanguage,
                )
            }
            if (_uiState.value.notificationsEnabled && !fromVoice && !reply.isError && matched == null) {
                AnshNotificationManager.postAssistantReply(
                    context = appCtx,
                    title = if (reply.providerLabel.isNotBlank()) "ANSH · ${reply.providerLabel}" else "ANSH",
                    message = reply.content,
                )
            }
        }
    }

    fun clearChatHistory() {
        prefs.saveMessages(emptyList())
        _uiState.update { it.copy(messages = emptyList()) }
        _events.tryEmit("Conversation history cleared.")
    }

    fun saveApiKey(secretName: String, value: String) {
        val ok = secretRepo.save(secretName, value)
        _uiState.update { it.copy(providers = secretRepo.loadStatuses()) }
        _events.tryEmit(if (ok) "Key saved securely in Android Keystore." else "Key could not be saved.")
    }

    fun deleteApiKey(secretName: String) {
        val ok = secretRepo.delete(secretName)
        _uiState.update { it.copy(providers = secretRepo.loadStatuses()) }
        _events.tryEmit(if (ok) "Key removed from Keystore." else "Key removal failed.")
    }

    fun requestToolExecution(activity: Activity?, toolId: String, value: Int = 0, query: String = "", app: String = "") {
        val def = AnshToolRegistry.catalog.firstOrNull { it.id == toolId }
        if (def != null && (def.risk == ToolRisk.MEDIUM || def.risk == ToolRisk.HIGH)) {
            _uiState.update {
                it.copy(
                    pendingConfirmation = PendingToolConfirmation(
                        toolId = def.id,
                        title = def.title,
                        description = def.description,
                        risk = def.risk,
                        requiresBiometric = _uiState.value.biometricLockEnabled && def.risk == ToolRisk.HIGH,
                        value = value,
                        query = query,
                        app = app,
                    ),
                )
            }
            return
        }
        runToolNow(activity, toolId, def?.risk ?: ToolRisk.LOW, value, query, app)
    }

    fun dismissToolConfirmation() {
        _uiState.update { it.copy(pendingConfirmation = null) }
    }

    fun confirmPendingTool(activity: FragmentActivity?) {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        if (pending.requiresBiometric && activity != null) {
            BiometricHelper.authenticate(
                activity = activity,
                title = "Confirm ${pending.title}",
                subtitle = pending.description,
                onSuccess = {
                    runToolNow(activity, pending.toolId, pending.risk, pending.value, pending.query, pending.app)
                },
                onFailure = { reason -> _events.tryEmit("Cancelled: $reason") },
            )
        } else {
            runToolNow(activity, pending.toolId, pending.risk, pending.value, pending.query, pending.app)
        }
    }

    private fun runToolNow(activity: Activity?, toolId: String, risk: ToolRisk, value: Int, query: String, app: String) {
        viewModelScope.launch {
            val res = AnshToolRegistry.execute(activity, appCtx, toolId, value, query, app)
            val record = ToolActionRecord(
                id = UUID.randomUUID().toString(),
                toolId = toolId,
                summary = res.summary,
                ok = res.ok,
                risk = risk,
                timestampMs = System.currentTimeMillis(),
            )
            _uiState.update { it.copy(toolHistory = (listOf(record) + it.toolHistory).take(40)) }
            _events.tryEmit(res.summary)
        }
    }

    fun testBiometric(activity: FragmentActivity?) {
        if (activity == null) return
        BiometricHelper.authenticate(
            activity = activity,
            title = "ANSH Security Check",
            subtitle = "Verify using fingerprint or device PIN",
            onSuccess = { _events.tryEmit("Biometric authentication succeeded.") },
            onFailure = { reason -> _events.tryEmit("Biometric check: $reason") },
        )
    }

    fun signInWithGoogle(activity: Activity?) {
        if (activity == null) return
        viewModelScope.launch { authRepo.signInWithGoogle(activity) }
    }

    fun restoreAuthSession() {
        viewModelScope.launch { authRepo.restoreSession() }
    }

    fun logout(activity: Activity?) {
        viewModelScope.launch {
            authRepo.logout(activity)
            _events.tryEmit("Signed out.")
        }
    }

    fun logoutAll(activity: Activity?) {
        viewModelScope.launch {
            val msg = authRepo.logoutAll(activity)
            _events.tryEmit(msg)
        }
    }

    fun analyzeCameraBitmap(bitmap: Bitmap, question: String) {
        _uiState.update { it.copy(cameraAnalysis = CameraAnalysisState(isAnalyzing = true)) }
        viewModelScope.launch {
            val key = secretRepo.readForRequest("geminiKey")
            val result = VisionAnalyzer.analyzeImage(
                bitmap = bitmap,
                question = question,
                geminiApiKey = key,
                languageHint = _uiState.value.speechLanguage.label,
            )
            bitmap.recycle()
            _uiState.update {
                it.copy(
                    cameraAnalysis = CameraAnalysisState(
                        isAnalyzing = false,
                        lastOcrText = result.ocrText,
                        lastAnswer = result.explanation,
                        error = result.error,
                    ),
                )
            }
        }
    }

    fun analyzeSharedScreen() {
        val svc = ScreenShareService.instance
        if (svc == null) {
            _events.tryEmit("Start screen sharing first.")
            return
        }
        val frame = svc.captureSingleFrame()
        if (frame == null) {
            _events.tryEmit("No frame available yet — switch to a screen and retry.")
            return
        }
        _events.tryEmit("Analyzing shared screen...")
        viewModelScope.launch {
            val key = secretRepo.readForRequest("geminiKey")
            val result = VisionAnalyzer.analyzeImage(
                bitmap = frame,
                question = "Summarize what is on this Android screen, highlight buttons/errors, and explain clearly.",
                geminiApiKey = key,
                languageHint = _uiState.value.speechLanguage.label,
            )
            frame.recycle()
            ScreenShareService.updateAnalysis(result.ocrText, result.explanation, result.error)
            _events.tryEmit(result.error ?: "Screen analyzed.")
        }
    }

    fun stopScreenSharing() {
        ScreenShareService.stop(appCtx)
        refreshSystemState()
    }

    fun readAccessibleScreenSummary() {
        val raw = AnshNativeFacade.readAccessibleScreenSummary(maxNodes = 30)
        val obj = runCatching { JSONObject(raw) }.getOrNull()
        if (obj == null || !obj.optBoolean("ok", false)) {
            val msg = obj?.optString("summary")?.takeIf { it.isNotBlank() } ?: "Enable Accessibility service first."
            _uiState.update { it.copy(screenSummaryText = msg) }
            return
        }
        val app = obj.optString("app", "Unknown app")
        val items = obj.optJSONArray("items")
        val lines = buildString {
            append("App: $app\n")
            if (items != null) {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    append("• ${item.optString("label")}")
                    if (item.optBoolean("clickable")) append(" [button]")
                    append("\n")
                }
            }
        }.trim()
        _uiState.update { it.copy(screenSummaryText = lines) }
    }

    fun addMemory(category: String, content: String) {
        val clean = content.trim()
        if (clean.isEmpty()) return
        val entry = MemoryEntry(
            id = UUID.randomUUID().toString(),
            category = category.trim().ifEmpty { "General" },
            content = clean,
            updatedAtMs = System.currentTimeMillis(),
        )
        val next = listOf(entry) + _uiState.value.memories
        prefs.saveMemories(next)
        _uiState.update { it.copy(memories = next) }
        _events.tryEmit("Saved to memory.")
    }

    fun deleteMemory(id: String) {
        val next = _uiState.value.memories.filterNot { it.id == id }
        prefs.saveMemories(next)
        _uiState.update { it.copy(memories = next) }
    }

    fun saveArtifact(title: String, language: String, content: String) {
        if (content.isBlank()) return
        val item = ArtifactItem(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "Saved snippet" },
            language = language.trim().ifEmpty { "text" },
            content = content,
            createdAtMs = System.currentTimeMillis(),
        )
        val next = listOf(item) + _uiState.value.artifacts
        prefs.saveArtifacts(next)
        _uiState.update { it.copy(artifacts = next) }
        _events.tryEmit("Saved to Artifacts.")
    }

    fun deleteArtifact(id: String) {
        val next = _uiState.value.artifacts.filterNot { it.id == id }
        prefs.saveArtifacts(next)
        _uiState.update { it.copy(artifacts = next) }
    }

    fun copyText(label: String, text: String) {
        val cm = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        _events.tryEmit("Copied to clipboard.")
    }

    fun shareText(title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            appCtx.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun openQuickTimer(minutes: Int = 15) {
        if (!scheduleRepo.openSetTimer(minutes)) _events.tryEmit("No Clock app available for timers.")
    }

    fun openClockAlarms() {
        if (!scheduleRepo.openAlarms()) _events.tryEmit("No Clock app available.")
    }

    fun addRoutine(name: String, hour: Int, minute: Int, days: List<Int>, brief: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = runCatching { JSONArray(AnshNativeFacade.getRoutineAlarmsJson(appCtx)) }.getOrElse { JSONArray() }
            val next = JSONArray()
            for (i in 0 until current.length()) {
                val o = current.optJSONObject(i) ?: continue
                if (!o.optString("name").equals(name, ignoreCase = true)) next.put(o)
            }
            next.put(
                JSONObject()
                    .put("name", name)
                    .put("hour", hour)
                    .put("minute", minute)
                    .put("days", JSONArray(days))
                    .put("brief", brief)
                    .put("lastRun", ""),
            )
            AnshNativeFacade.syncRoutineAlarmsJson(appCtx, next.toString())
            val updated = scheduleRepo.loadRoutines()
            _uiState.update { it.copy(routines = updated) }
            _events.tryEmit("Scheduled routine '$name'.")
        }
    }

    fun deleteRoutine(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val current = runCatching { JSONArray(AnshNativeFacade.getRoutineAlarmsJson(appCtx)) }.getOrElse { JSONArray() }
            val next = JSONArray()
            for (i in 0 until current.length()) {
                val o = current.optJSONObject(i) ?: continue
                if (!o.optString("name").equals(name, ignoreCase = true)) next.put(o)
            }
            AnshNativeFacade.syncRoutineAlarmsJson(appCtx, next.toString())
            val updated = scheduleRepo.loadRoutines()
            _uiState.update { it.copy(routines = updated) }
            _events.tryEmit("Deleted routine '$name'.")
        }
    }

    fun saveDeviceConfig(tvHost: String, pcHost: String, pcMac: String) {
        prefs.tvHost = tvHost
        prefs.pcHost = pcHost
        prefs.pcMac = pcMac
        _uiState.update { it.copy(tvHost = tvHost.trim(), pcHost = pcHost.trim(), pcMac = pcMac.trim()) }
        _events.tryEmit("Saved device addresses.")
    }

    fun scanCastDevices() {
        if (_uiState.value.isScanningDevices) return
        _uiState.update { it.copy(isScanningDevices = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.scanCastDevicesJson(appCtx, 4_000L)
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            val arr = obj?.optJSONArray("devices") ?: JSONArray()
            val found = (0 until arr.length()).mapNotNull { i ->
                val d = arr.optJSONObject(i) ?: return@mapNotNull null
                val host = d.optString("host").trim()
                val name = d.optString("name").trim()
                if (host.isEmpty() || name.isEmpty()) null else CastDeviceItem(
                    id = d.optString("id", host),
                    name = name,
                    model = d.optString("model", ""),
                    host = host,
                    port = d.optInt("port", 8009),
                )
            }
            val err = obj?.optString("error").orEmpty()
            _uiState.update { it.copy(castDevices = found, isScanningDevices = false) }
            _events.tryEmit(
                when {
                    err.isNotBlank() -> err
                    found.isEmpty() -> "No Cast/Android TV devices found on Wi-Fi."
                    else -> "Found ${found.size} TV/Cast device${if (found.size > 1) "s" else ""}."
                },
            )
        }
    }

    fun runTvAction(host: String, action: String) {
        val clean = host.trim()
        if (clean.isEmpty()) {
            _events.tryEmit("Enter or select a TV IP address first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.executeTvRemoteAction(appCtx, clean, action)
            val summary = runCatching { JSONObject(raw).optString("summary") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "TV action finished."
            _events.tryEmit(summary)
        }
    }

    fun wakePc(mac: String, nearIp: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.sendWakeOnLan(mac.trim(), nearIp.trim())
            val summary = runCatching { JSONObject(raw).optString("summary") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Wake-on-LAN packet sent."
            _events.tryEmit(summary)
        }
    }

    fun checkUpdates(activity: Activity?) {
        viewModelScope.launch {
            _events.tryEmit("Checking for signed updates...")
            val snap = statusRepo.checkForUpdates(activity)
            _uiState.update { it.copy(update = snap) }
            val msg = when {
                !snap.error.isNullOrBlank() -> snap.error
                !snap.latestVersion.isNullOrBlank() && snap.phase != "up-to-date" -> "Update ${snap.latestVersion} found (${snap.phase})."
                else -> "You are up to date."
            }
            _events.tryEmit(msg)
        }
    }

    fun installUpdate(activity: Activity) {
        val releaseId = _uiState.value.update.releaseId ?: return
        val snap = statusRepo.installUpdate(activity, releaseId)
        _uiState.update { it.copy(update = snap) }
        snap.error?.let { _events.tryEmit(it) }
    }

    fun toggleDynamicIslandPreview(enabled: Boolean) {
        _uiState.update { it.copy(dynamicIslandPreview = enabled) }
        AnshNativeFacade.updateDynamicIsland(
            context = appCtx,
            visible = enabled,
            active = enabled,
            expanded = enabled,
            status = if (enabled) "listening" else "idle",
            title = "ANSH",
            body = if (enabled) "Cross-app Dynamic Island active" else "",
        )
    }

    fun emergencyStop() {
        voiceEngine.stopSession()
        ScreenShareService.stop(appCtx)
        AnshNativeFacade.triggerEmergencyStop()
        AnshNativeFacade.updateDynamicIsland(appCtx, false, false, false, "idle", "", "")
        _uiState.update { it.copy(dynamicIslandPreview = false, pendingConfirmation = null) }
        _events.tryEmit("Emergency STOP signaled.")
    }

    fun stopWakeWord() {
        AnshNativeFacade.stopWakeWord(appCtx)
        refreshSystemState()
        _events.tryEmit("Wake-word service stopped.")
    }

    fun openAccessibilitySettings() = AnshNativeFacade.openAccessibilitySettings(appCtx)
    fun openOverlaySettings() = AnshNativeFacade.openOverlaySettings(appCtx)
    fun openNotificationListenerSettings() = AnshNativeFacade.openNotificationListenerSettings(appCtx)
    fun openAppDetailsSettings() = AnshNativeFacade.openAppDetailsSettings(appCtx)

    private fun buildSupportDiagnostics(): String = buildString {
        appendLine("ANSH Bug / Support Report")
        appendLine("App Version: ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("Voice Engine: Gemini Live (${_uiState.value.geminiVoice.voiceName})")
        appendLine("Rust Core: ${if (_uiState.value.rustAvailable) "Active" else "Standby"}")
        appendLine()
        appendLine("Describe the issue here:")
    }

    fun copySupportDiagnostics() {
        copyText("ANSH Diagnostics", buildSupportDiagnostics())
    }

    fun openBugSupport(activity: Activity?) {
        val ctx = activity ?: appCtx
        val email = BuildConfig.ANSH_SUPPORT_EMAIL.trim()
        val body = buildSupportDiagnostics()
        if (email.isNotEmpty()) {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$email")
                putExtra(Intent.EXTRA_SUBJECT, "ANSH Bug Report / Support (v${BuildConfig.VERSION_NAME})")
                putExtra(Intent.EXTRA_TEXT, body)
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { ctx.startActivity(intent); true }.getOrDefault(false)
            if (!opened) {
                copyText("ANSH Bug Report", body)
                _events.tryEmit("No email app found — diagnostics copied.")
            }
        } else {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ansh-ai.page.gd/")).apply {
                if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { ctx.startActivity(webIntent); true }.getOrDefault(false)
            if (!opened) _events.tryEmit("Could not open support page.")
        }
    }

    fun postSampleReplyNotification() {
        val ok = AnshNotificationManager.postAssistantReply(
            context = appCtx,
            title = "ANSH",
            message = "Native inline reply ready. Tap Reply to message ANSH directly from the shade.",
            allowInlineReply = true,
        )
        _events.tryEmit(if (ok) "Posted reply notification." else "Grant notification permission first.")
    }

    fun postSampleProgressNotification() {
        val ok = AnshNotificationManager.postTaskProgress(
            context = appCtx,
            title = "ANSH background sync",
            detail = "Syncing local diagnostics (65%)",
            progress = 65,
            max = 100,
            indeterminate = false,
        )
        _events.tryEmit(if (ok) "Posted progress notification." else "Grant notification permission first.")
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }
}
