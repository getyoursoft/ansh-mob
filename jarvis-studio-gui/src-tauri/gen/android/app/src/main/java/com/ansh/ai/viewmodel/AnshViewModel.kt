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
import android.provider.CalendarContract
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ansh.ai.BuildConfig
import com.ansh.ai.data.auth.AuthRepository
import com.ansh.ai.data.auth.AuthUiState
import com.ansh.ai.data.models.ActiveNotificationItem
import com.ansh.ai.data.models.AnshTask
import com.ansh.ai.data.models.AnshThemeMode
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.ArtifactItem
import com.ansh.ai.data.models.CameraAnalysisState
import com.ansh.ai.data.models.CastDeviceItem
import com.ansh.ai.data.models.ChatMessage
import com.ansh.ai.data.models.ClipboardClip
import com.ansh.ai.data.models.ContactCandidate
import com.ansh.ai.data.models.DeepResearchState
import com.ansh.ai.data.models.DocIntelligenceState
import com.ansh.ai.data.models.FileAssistantState
import com.ansh.ai.data.models.GeminiVoice
import com.ansh.ai.data.models.MemoryEntry
import com.ansh.ai.data.models.MessageRole
import com.ansh.ai.data.models.NotificationDigestItem
import com.ansh.ai.data.models.NowPlayingState
import com.ansh.ai.data.models.PendingToolConfirmation
import com.ansh.ai.data.models.ScreenShareState
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider
import com.ansh.ai.data.models.TaskPriority
import com.ansh.ai.data.models.ToolActionRecord
import com.ansh.ai.data.models.ToolRisk
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceSpeed
import com.ansh.ai.data.models.VoiceState
import com.ansh.ai.data.models.VoiceStyle
import com.ansh.ai.data.models.WorkspaceState
import com.ansh.ai.data.preferences.AnshPreferences
import com.ansh.ai.data.repository.ChatRepository
import com.ansh.ai.data.repository.DailyBriefingBuilder
import com.ansh.ai.data.repository.DeviceStatusRepository
import com.ansh.ai.data.repository.DirectWebSearch
import com.ansh.ai.data.repository.DocumentBuilders
import com.ansh.ai.data.repository.DocumentIntelligence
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
import com.ansh.ai.platform.voice.AnshVoiceHub
import com.ansh.ai.platform.wake.AnshWakeWordService
import com.jarvis.phone.AnshNativeFacade
import java.io.ByteArrayOutputStream
import java.io.File
import java.lang.ref.WeakReference
import java.nio.charset.StandardCharsets
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    private val docIntel = DocumentIntelligence(appCtx)
    private val authRepo = AuthRepository(appCtx)
    val authState: StateFlow<AuthUiState> = authRepo.state

    private val _uiState = MutableStateFlow(AnshUiState())
    val uiState: StateFlow<AnshUiState> = _uiState.asStateFlow()

    private val _workspaceState = MutableStateFlow(WorkspaceState())
    val workspaceState: StateFlow<WorkspaceState> = _workspaceState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val screenShareState: StateFlow<ScreenShareState> = ScreenShareService.state

    @Volatile private var activityRef: WeakReference<Activity>? = null

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
        AnshVoiceHub.attachActivity(activity)
    }

    private val voiceEngine = AnshVoiceHub.getOrCreate(appCtx)
    val voiceState: StateFlow<VoiceSnapshot> = voiceEngine.snapshot

    private var cachedDeviceSections: List<com.ansh.ai.data.models.DeviceInfoSection>? = null
    private var updatePollJob: Job? = null
    @Volatile private var autoInstallWhenReady: Boolean = false
    @Volatile private var startupUpdateCheckDone: Boolean = false

    init {
        AnshNotificationManager.initialize(appCtx)
        loadInitialState()
        viewModelScope.launch { authRepo.restoreSession() }
        // Keep Chat & tool history synced with shared AnshVoiceHub (Assist overlay + background voice).
        viewModelScope.launch {
            AnshVoiceHub.turns.collect { (uMsg, aMsg) ->
                val added = listOfNotNull(uMsg, aMsg)
                if (added.isNotEmpty()) {
                    _uiState.update { it.copy(messages = it.messages + added) }
                }
            }
        }
        viewModelScope.launch {
            AnshVoiceHub.toolEvents.collect { ev ->
                val def = AnshToolRegistry.catalog.firstOrNull { it.id == ev.toolId }
                val record = ToolActionRecord(
                    id = UUID.randomUUID().toString(),
                    toolId = ev.toolId,
                    summary = ev.summary,
                    ok = ev.ok,
                    risk = def?.risk ?: ToolRisk.LOW,
                    timestampMs = System.currentTimeMillis(),
                )
                _uiState.update { it.copy(toolHistory = (listOf(record) + it.toolHistory).take(40)) }
            }
        }
        // Keep wake-word toggle immediately synced with live service state.
        viewModelScope.launch {
            AnshWakeWordService.running.collect { isRunning ->
                _uiState.update {
                    it.copy(
                        permissions = it.permissions.copy(
                            wakeWordRunning = isRunning || AnshNativeFacade.isWakeWordRunning(),
                        ),
                    )
                }
            }
        }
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
        // Dynamic Island live-voice updates are owned solely by AnshVoiceHub (no duplicate writers).
        // Auto-check signed updates once on cold launch (respects AppUpdates cache & rate limits).
        viewModelScope.launch(Dispatchers.IO) {
            delay(2_000L)
            if (!startupUpdateCheckDone) {
                startupUpdateCheckDone = true
                val snap = statusRepo.checkForUpdates(activityRef?.get(), force = false)
                _uiState.update { it.copy(update = snap) }
                if (snap.phase == "downloading") startUpdatePolling(activityRef?.get())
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
            voiceStyle = prefs.voiceStyle,
            voiceSpeed = prefs.voiceSpeed,
            whisperMode = prefs.whisperMode,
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
            val tasks = prefs.loadTasks()
            val clips = prefs.loadClips()
            val indexedDocs = docIntel.listDocuments()
            val apps = AnshNativeFacade.getInstalledLaunchableApps(appCtx)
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
            val nowPlaying = parseNowPlaying()
            val activeNotifs = parseActiveNotifications()
            _workspaceState.update {
                it.copy(
                    tasks = tasks,
                    clips = clips,
                    apps = apps,
                    weatherCity = prefs.weatherCity,
                    includeNotificationsInBriefing = prefs.includeNotificationsInBriefing,
                    docIntel = DocIntelligenceState(
                        docs = indexedDocs,
                        activeDocId = indexedDocs.firstOrNull()?.id,
                    ),
                )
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
                    nowPlaying = nowPlaying,
                    activeNotifications = activeNotifs,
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
            val nowPlaying = parseNowPlaying()
            val activeNotifs = parseActiveNotifications()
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
                    nowPlaying = nowPlaying,
                    activeNotifications = activeNotifs,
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

    fun setVoiceStyle(style: VoiceStyle) {
        prefs.voiceStyle = style
        _uiState.update { it.copy(voiceStyle = style) }
    }

    fun setVoiceSpeed(speed: VoiceSpeed) {
        prefs.voiceSpeed = speed
        _uiState.update { it.copy(voiceSpeed = speed) }
    }

    fun setWhisperMode(enabled: Boolean) {
        prefs.whisperMode = enabled
        voiceEngine.applyWhisperVolume(enabled)
        _uiState.update { it.copy(whisperMode = enabled) }
        _events.tryEmit(if (enabled) "Whisper Mode ON (soft output)." else "Whisper Mode OFF.")
    }

    fun speakPlainText(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (secretRepo.readForRequest("geminiKey") == null) {
            _events.tryEmit("Add a Gemini API key in Settings to read aloud with Gemini Live.")
            return
        }
        voiceEngine.speakViaLive(
            "Read this aloud naturally and clearly without extra commentary: ${clean.take(900)}",
            _uiState.value.speechLanguage,
        )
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
            // Release wake-word recognizer so Gemini Live gets exclusive mic access.
            if (AnshWakeWordService.running.value) AnshWakeWordService.stop(appCtx)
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
                if (def != null && def.risk == ToolRisk.HIGH) {
                    _uiState.update {
                        it.copy(
                            pendingConfirmation = PendingToolConfirmation(
                                toolId = def.id,
                                title = def.title,
                                description = def.description,
                                risk = def.risk,
                                requiresBiometric = _uiState.value.biometricLockEnabled,
                                value = matched.value,
                                query = matched.query,
                                app = matched.app,
                            ),
                        )
                    }
                    ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = MessageRole.ASSISTANT,
                        content = "Confirm '${def.title}' before I run it.",
                        timestampMs = System.currentTimeMillis(),
                        providerLabel = "Safety Gate",
                    )
                } else {
                    val res = AnshToolRegistry.execute(
                        activity = activityRef?.get(),
                        context = appCtx,
                        toolId = matched.toolId,
                        value = matched.value,
                        query = matched.query,
                        app = matched.app,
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
                }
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

    fun analyzeCameraBitmap(bitmap: Bitmap, question: String, speakAnswer: Boolean = true) {
        _uiState.update { it.copy(cameraAnalysis = CameraAnalysisState(isAnalyzing = true)) }
        viewModelScope.launch {
            val key = secretRepo.readForRequest("geminiKey")
            val result = VisionAnalyzer.analyzeImage(
                bitmap = bitmap,
                question = "Look at this camera frame and respond warmly and naturally like Gemini (e.g. 'Haan, mujhe camera me ... dikh raha hai'). Question: $question",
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
            if (speakAnswer && result.error == null && !key.isNullOrBlank() && result.explanation.isNotBlank()) {
                voiceEngine.speakViaLive(
                    "Read this natural camera answer aloud warmly without adding extra commentary: ${result.explanation.take(700)}",
                    _uiState.value.speechLanguage,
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
            val snap = statusRepo.checkForUpdates(activity, force = true)
            _uiState.update { it.copy(update = snap) }
            if (snap.phase == "downloading") startUpdatePolling(activity)
            val msg = when {
                !snap.error.isNullOrBlank() -> snap.error
                !snap.latestVersion.isNullOrBlank() && snap.phase != "up-to-date" -> "Update ${snap.latestVersion} available."
                else -> "You are up to date."
            }
            _events.tryEmit(msg)
        }
    }

    fun startUpdateDownloadAndInstall(activity: Activity?) {
        val releaseId = _uiState.value.update.releaseId ?: return
        autoInstallWhenReady = true
        viewModelScope.launch {
            val snap = statusRepo.downloadUpdate(activity, releaseId)
            _uiState.update { it.copy(update = snap) }
            when {
                !snap.error.isNullOrBlank() -> {
                    autoInstallWhenReady = false
                    _events.tryEmit(snap.error)
                }
                snap.phase == "ready" && activity != null -> {
                    autoInstallWhenReady = false
                    installUpdate(activity)
                }
                snap.phase == "downloading" -> startUpdatePolling(activity)
            }
        }
    }

    private fun startUpdatePolling(activity: Activity?) {
        updatePollJob?.cancel()
        updatePollJob = viewModelScope.launch(Dispatchers.IO) {
            while (true) {
                val snap = statusRepo.readUpdateSnapshot(activity ?: activityRef?.get())
                _uiState.update { it.copy(update = snap) }
                if (snap.phase == "ready") {
                    val targetActivity = activityRef?.get() ?: activity
                    if (autoInstallWhenReady && targetActivity != null) {
                        autoInstallWhenReady = false
                        installUpdate(targetActivity)
                    }
                    break
                }
                if (snap.phase != "downloading") {
                    if (!snap.error.isNullOrBlank()) autoInstallWhenReady = false
                    break
                }
                delay(900L)
            }
        }
    }

    fun installUpdate(activity: Activity) {
        val releaseId = _uiState.value.update.releaseId ?: return
        viewModelScope.launch {
            val snap = statusRepo.installUpdate(activity, releaseId)
            _uiState.update { it.copy(update = snap) }
            snap.error?.let { _events.tryEmit(it) }
        }
    }

    fun toggleDynamicIslandPreview(enabled: Boolean) {
        _uiState.update { it.copy(dynamicIslandPreview = enabled) }
        AnshVoiceHub.setIslandPreviewEnabled(appCtx, enabled)
    }

    fun emergencyStop() {
        AnshVoiceHub.setIslandPreviewEnabled(appCtx, false)
        voiceEngine.stopSession(resumeWakeWord = false)
        ScreenShareService.stop(appCtx)
        AnshWakeWordService.stop(appCtx)
        AnshNativeFacade.stopWakeWord(appCtx)
        AnshNativeFacade.triggerEmergencyStop()
        _uiState.update { it.copy(dynamicIslandPreview = false, pendingConfirmation = null) }
        _events.tryEmit("Emergency STOP signaled.")
    }

    fun refreshMediaAndNotifications() {
        viewModelScope.launch(Dispatchers.IO) {
            val np = parseNowPlaying()
            val notifs = parseActiveNotifications()
            _uiState.update { it.copy(nowPlaying = np, activeNotifications = notifs) }
        }
    }

    private fun parseNowPlaying(): NowPlayingState {
        val raw = runCatching { AnshNativeFacade.getNowPlayingJson(appCtx) }.getOrNull() ?: return NowPlayingState()
        val obj = runCatching { org.json.JSONObject(raw) }.getOrNull() ?: return NowPlayingState()
        val ok = obj.optBoolean("ok", false)
        return NowPlayingState(
            ok = ok,
            pkg = obj.optString("package"),
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            playing = obj.optBoolean("playing", false),
            positionMs = obj.optLong("position", 0L),
            message = if (ok) "" else obj.optString("summary"),
        )
    }

    private fun parseActiveNotifications(): List<ActiveNotificationItem> {
        if (!AnshNativeFacade.isNotificationAccessEnabled(appCtx)) return emptyList()
        val raw = runCatching { AnshNativeFacade.getActiveNotificationsJson() }.getOrNull() ?: return emptyList()
        val arr = runCatching { org.json.JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val key = obj.optString("key")
                if (key.isBlank()) continue
                add(
                    ActiveNotificationItem(
                        key = key,
                        pkg = obj.optString("pkg"),
                        app = obj.optString("app"),
                        title = obj.optString("title"),
                        text = obj.optString("text"),
                        postTime = obj.optLong("postTime", 0L),
                        canReply = obj.optBoolean("canReply", false),
                    ),
                )
            }
        }
    }

    fun replyToNotification(key: String, text: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.replyToNotificationByKeyJson(key, text)
            val obj = runCatching { org.json.JSONObject(raw) }.getOrNull()
            _events.tryEmit(obj?.optString("summary").orEmpty().ifBlank { "Reply finished." })
            refreshMediaAndNotifications()
        }
    }

    fun actOnNotification(key: String, action: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.actOnNotificationJson(key, action)
            val obj = runCatching { org.json.JSONObject(raw) }.getOrNull()
            _events.tryEmit(obj?.optString("summary").orEmpty().ifBlank { "Done." })
            refreshMediaAndNotifications()
        }
    }

    fun clearContactCandidates() {
        _uiState.update { it.copy(contactCandidates = emptyList(), contactLookupMessage = "") }
    }

    fun resolveContact(activity: Activity?, query: String, app: String) {
        if (activity == null) {
            _events.tryEmit("Open ANSH to look up contacts.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.resolveContactJson(activity, query, app)
            val obj = runCatching { org.json.JSONObject(raw) }.getOrNull()
            if (obj == null) {
                _uiState.update { it.copy(contactCandidates = emptyList(), contactLookupMessage = "Lookup failed.") }
                return@launch
            }
            if (obj.optBoolean("ok", false)) {
                val cand = ContactCandidate(
                    name = obj.optString("name"),
                    number = obj.optString("number"),
                    route = obj.optString("route"),
                    app = obj.optString("app", app),
                )
                _uiState.update {
                    it.copy(
                        contactCandidates = listOf(cand),
                        contactLookupMessage = "Found ${cand.name}. Tap Draft or Call to preview.",
                    )
                }
            } else {
                val summary = obj.optString("summary").ifBlank { "No matching contact found." }
                _uiState.update { it.copy(contactCandidates = emptyList(), contactLookupMessage = summary) }
                _events.tryEmit(summary)
            }
        }
    }

    fun sendApprovedComm(activity: Activity?, action: String, candidate: ContactCandidate, text: String) {
        if (activity == null) {
            _events.tryEmit("Open ANSH to complete this action.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.sendApprovedCommJson(
                activity = activity,
                action = action,
                name = candidate.name,
                number = candidate.number,
                route = candidate.route,
                app = candidate.app,
                text = text,
                video = false,
            )
            val obj = runCatching { org.json.JSONObject(raw) }.getOrNull()
            val summary = obj?.optString("summary").orEmpty().ifBlank { "Action completed." }
            _events.tryEmit(summary)
        }
    }

    fun openAssistOverlay(activity: Activity?) {
        val ctx = activity ?: appCtx
        AnshNativeFacade.markInternalAssistLaunch()
        val intent = Intent(ctx, com.ansh.ai.assist.AnshAssistActivity::class.java).apply {
            if (activity == null) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }.onFailure {
            AnshNativeFacade.consumeInternalAssistLaunch()
            _events.tryEmit("Could not open assistant overlay.")
        }
    }

    fun toggleWakeWord(enable: Boolean) {
        if (enable) {
            if (!_uiState.value.permissions.microphone) {
                _events.tryEmit("Allow Mic permission first to enable wake word.")
                return
            }
            prefs.wakeWordEnabled = true
            AnshWakeWordService.start(appCtx)
            _events.tryEmit("Listening for: Ansh, Hey Ansh, Listen, Suno, AI")
        } else {
            prefs.wakeWordEnabled = false
            AnshWakeWordService.stop(appCtx)
            AnshNativeFacade.stopWakeWord(appCtx)
            _events.tryEmit("Wake-word listener stopped.")
        }
        refreshSystemState()
    }

    fun stopWakeWord() {
        toggleWakeWord(false)
    }

    fun openAccessibilitySettings() = AnshNativeFacade.openAccessibilitySettings(appCtx)
    fun openOverlaySettings() = AnshNativeFacade.openOverlaySettings(appCtx)
    fun openNotificationListenerSettings() = AnshNativeFacade.openNotificationListenerSettings(appCtx)
    fun openAppDetailsSettings() = AnshNativeFacade.openAppDetailsSettings(appCtx)

    fun openDefaultAssistantSettings() {
        val intent = Intent(Settings.ACTION_VOICE_INPUT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { appCtx.startActivity(intent); true }.getOrDefault(false)
        if (!ok) {
            runCatching {
                appCtx.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    fun openBatteryOptimizationSettings() {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${appCtx.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { appCtx.startActivity(direct); true }.getOrDefault(false)
        if (!ok) {
            runCatching {
                appCtx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    // ── Workspace & Productivity Modules ──

    fun addTask(title: String, dueLabel: String, priority: TaskPriority) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val item = AnshTask(
            id = UUID.randomUUID().toString(),
            title = clean,
            dueLabel = dueLabel.trim(),
            priority = priority,
            done = false,
            createdAtMs = System.currentTimeMillis(),
        )
        val next = listOf(item) + _workspaceState.value.tasks
        _workspaceState.update { it.copy(tasks = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveTasks(next) }
        _events.tryEmit("Task added.")
    }

    fun toggleTask(id: String) {
        val next = _workspaceState.value.tasks.map { if (it.id == id) it.copy(done = !it.done) else it }
        _workspaceState.update { it.copy(tasks = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveTasks(next) }
    }

    fun deleteTask(id: String) {
        val next = _workspaceState.value.tasks.filterNot { it.id == id }
        _workspaceState.update { it.copy(tasks = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveTasks(next) }
    }

    fun captureClipboard() {
        val cm = appCtx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(appCtx)?.toString()?.trim().orEmpty()
        if (text.isEmpty()) {
            _events.tryEmit("Clipboard is empty or unreadable right now.")
            return
        }
        val existing = _workspaceState.value.clips
        if (existing.firstOrNull()?.text == text) {
            _events.tryEmit("Already captured.")
            return
        }
        val next = (listOf(
            ClipboardClip(
                id = UUID.randomUUID().toString(),
                text = text.take(4000),
                tag = "Clip",
                savedAtMs = System.currentTimeMillis(),
            ),
        ) + existing).take(60)
        _workspaceState.update { it.copy(clips = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveClips(next) }
        _events.tryEmit("Captured from clipboard.")
    }

    fun deleteClip(id: String) {
        val next = _workspaceState.value.clips.filterNot { it.id == id }
        _workspaceState.update { it.copy(clips = next) }
        viewModelScope.launch(Dispatchers.IO) { prefs.saveClips(next) }
    }

    fun summarizeClip(text: String) {
        viewModelScope.launch {
            val res = chatRepo.generateUtilityText(
                prompt = "Summarize this copied snippet in 2 crisp bullet points:\n${text.take(2500)}",
                systemHint = "Be concise and clear.",
            )
            res.onSuccess { summary ->
                addMemory("Clipboard Summary", summary)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not summarize clip.")
            }
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = AnshNativeFacade.getInstalledLaunchableApps(appCtx)
            _workspaceState.update { it.copy(apps = apps) }
            _events.tryEmit("Indexed ${apps.size} apps.")
        }
    }

    fun launchInstalledApp(packageName: String) {
        val ok = AnshNativeFacade.launchAppByPackage(appCtx, packageName)
        if (!ok) _events.tryEmit("Could not launch app.")
    }

    fun openGoogleHome() {
        val ok = AnshNativeFacade.launchAppByPackage(appCtx, "com.google.android.apps.chromecast.app")
        if (!ok) _events.tryEmit("Google Home app is not installed — use PC & TV Control instead.")
    }

    fun openCalendarInsert(title: String, location: String) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title.trim().ifEmpty { "ANSH Event" })
            if (location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location.trim())
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { appCtx.startActivity(intent); true }.getOrDefault(false)
        if (!ok) _events.tryEmit("No Calendar app available.")
    }

    fun openCalendarView() {
        val uri = CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()
        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { appCtx.startActivity(intent); true }.getOrDefault(false)
        if (!ok) _events.tryEmit("No Calendar app available.")
    }

    fun openQuickSetting(action: String) {
        val intent = when (action) {
            "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI) else Intent(Settings.ACTION_WIFI_SETTINGS)
            "internet" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY) else Intent(Settings.ACTION_WIRELESS_SETTINGS)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "display" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            "sound" -> Intent(Settings.ACTION_SOUND_SETTINGS)
            "battery" -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            "dnd" -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            "accessibility" -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            else -> Intent(Settings.ACTION_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { appCtx.startActivity(intent); true }.getOrDefault(false)
        if (!ok) {
            runCatching { appCtx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun refreshNotificationsSummary() {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = AnshNativeFacade.getActiveNotificationsJson()
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: JSONArray()
            val highRegex = Regex("\\b(otp|code|bank|urgent|missed call|call|alert|whatsapp|message|dm|security)\\b", RegexOption.IGNORE_CASE)
            val medRegex = Regex("\\b(mail|email|calendar|meeting|reminder|delivery|order)\\b", RegexOption.IGNORE_CASE)
            val items = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val app = o.optString("app")
                val title = o.optString("title")
                val text = o.optString("text")
                val combined = "$title $text"
                val priority = when {
                    highRegex.containsMatchIn(combined) -> "HIGH"
                    medRegex.containsMatchIn(combined) -> "MEDIUM"
                    else -> "LOW"
                }
                NotificationDigestItem(app = app, title = title, text = text, priority = priority, postTime = o.optLong("postTime", 0L))
            }.sortedBy {
                when (it.priority) {
                    "HIGH" -> 0
                    "MEDIUM" -> 1
                    else -> 2
                }
            }
            val summary = if (items.isEmpty()) {
                "No active notifications right now."
            } else {
                val prompt = "Summarize these ${items.size} Android notifications in 3 concise priority bullets:\n" +
                    items.take(15).joinToString("\n") { "[${it.priority}] ${it.title}: ${it.text}" }
                chatRepo.generateUtilityText(prompt, "Keep it brief and scannable.").getOrElse {
                    "${items.count { it.priority == "HIGH" }} high · ${items.count { it.priority == "MEDIUM" }} medium · ${items.count { it.priority == "LOW" }} low priority notifications."
                }
            }
            _workspaceState.update { it.copy(notifications = items, notificationSummary = summary) }
        }
    }

    fun runDeepResearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty() || _workspaceState.value.research.isRunning) return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(research = DeepResearchState(isRunning = true, statusText = "Step 1/3 · Searching live web sources..."))
            }
            val pass1 = DirectWebSearch.search(clean, maxResults = 6)
            _workspaceState.update {
                it.copy(research = it.research.copy(statusText = "Step 2/3 · Gathering deeper context & comparisons..."))
            }
            val pass2 = DirectWebSearch.search("$clean analysis key details 2026", maxResults = 5)
            val merged = (pass1 + pass2).distinctBy { it.url.ifBlank { it.title } }.take(10)
            if (merged.isEmpty()) {
                _workspaceState.update {
                    it.copy(research = DeepResearchState(isRunning = false, error = "No live web sources returned. Check your internet connection."))
                }
                return@launch
            }
            _workspaceState.update {
                it.copy(
                    research = it.research.copy(
                        statusText = "Step 3/3 · Synthesizing report from ${merged.size} sources...",
                        sources = merged.map { r -> r.title to r.url },
                    ),
                )
            }
            val sourceBlock = DirectWebSearch.formatForPrompt(merged)
            val reportRes = chatRepo.generateUtilityText(
                prompt = "Question: $clean\n\n$sourceBlock\n\nWrite a structured research report with: 1) Executive Summary, 2) Key Findings, 3) Trade-offs / Risks, 4) Actionable Takeaway. Cite source numbers like [1].",
                systemHint = "You are a rigorous research analyst. Never invent facts beyond the provided sources.",
            )
            val report = reportRes.getOrElse { DirectWebSearch.formatForToolReply(merged) }
            _workspaceState.update {
                it.copy(
                    research = DeepResearchState(
                        isRunning = false,
                        statusText = "Complete · ${merged.size} sources analyzed",
                        report = report,
                        sources = merged.map { r -> r.title to r.url },
                    ),
                )
            }
        }
    }

    fun setWeatherCity(city: String) {
        prefs.weatherCity = city
        _workspaceState.update { it.copy(weatherCity = city.trim()) }
        _events.tryEmit(if (city.isBlank()) "Weather city cleared." else "Weather set to ${city.trim()}.")
    }

    fun setIncludeNotificationsInBriefing(enabled: Boolean) {
        prefs.includeNotificationsInBriefing = enabled
        _workspaceState.update { it.copy(includeNotificationsInBriefing = enabled) }
    }

    fun buildDailyBriefing() {
        if (_workspaceState.value.isBuildingBriefing) return
        viewModelScope.launch {
            val tStart = android.os.SystemClock.elapsedRealtime()
            _workspaceState.update { it.copy(isBuildingBriefing = true) }
            val s = _uiState.value
            val ws = _workspaceState.value
            val collected = DailyBriefingBuilder.collect(
                context = appCtx,
                userName = s.userName,
                tasks = ws.tasks,
                reminders = s.reminders,
                routines = s.routines,
                memories = s.memories,
                includeNotifications = ws.includeNotificationsInBriefing,
                hasNotificationAccess = s.permissions.notificationListener,
                weatherCity = ws.weatherCity,
            )
            val aiRes = chatRepo.generateUtilityText(
                prompt = "${collected.promptBlock}\nWrite an organized, natural daily briefing in 4-6 short spoken-friendly lines mentioning counts for tasks, reminders, calendar, routines, weather (if available), approved notifications, and last project update. Never invent missing items.",
                systemHint = "Speak warmly and concisely in ${s.speechLanguage.label}.",
            )
            val totalMs = (android.os.SystemClock.elapsedRealtime() - tStart).coerceAtLeast(1L)
            val text = aiRes.getOrElse { collected.text }
            _workspaceState.update {
                it.copy(
                    isBuildingBriefing = false,
                    dailyBriefing = text,
                    briefingSources = collected.sources.copy(totalMs = totalMs),
                )
            }
        }
    }

    // ── Local-First Document Intelligence ──

    fun importDocumentIntel(uri: Uri) {
        if (_workspaceState.value.docIntel.isProcessing) return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(docIntel = it.docIntel.copy(isProcessing = true, statusText = "Starting import...", error = null))
            }
            val result = docIntel.importDocument(uri) { step ->
                _workspaceState.update {
                    it.copy(docIntel = it.docIntel.copy(statusText = step))
                }
            }
            result.onSuccess { meta ->
                val docs = docIntel.listDocuments()
                _workspaceState.update {
                    it.copy(
                        docIntel = it.docIntel.copy(
                            docs = docs,
                            activeDocId = meta.id,
                            isProcessing = false,
                            statusText = "Indexed ${meta.pageCount} page(s), ${meta.chunkCount} chunks in ${meta.importMs} ms" +
                                if (meta.ocrPages > 0) " (${meta.ocrPages} OCR)" else "",
                            answerText = "",
                            summaryText = "",
                            keyPointsText = "",
                            chaptersText = "",
                            searchHits = emptyList(),
                            error = null,
                        ),
                    )
                }
                _events.tryEmit("Indexed ${meta.fileName}.")
            }.onFailure { err ->
                _workspaceState.update {
                    it.copy(
                        docIntel = it.docIntel.copy(
                            isProcessing = false,
                            statusText = "",
                            error = err.message ?: "Document import failed.",
                        ),
                    )
                }
            }
        }
    }

    fun selectDocIntel(docId: String) {
        _workspaceState.update {
            it.copy(
                docIntel = it.docIntel.copy(
                    activeDocId = docId,
                    answerText = "",
                    summaryText = "",
                    keyPointsText = "",
                    chaptersText = "",
                    searchHits = emptyList(),
                    error = null,
                ),
            )
        }
    }

    fun deleteDocIntel(docId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            docIntel.deleteDocument(docId)
            val remaining = docIntel.listDocuments()
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        docs = remaining,
                        activeDocId = remaining.firstOrNull()?.id,
                        answerText = "",
                        summaryText = "",
                        keyPointsText = "",
                        chaptersText = "",
                        searchHits = emptyList(),
                    ),
                )
            }
        }
    }

    fun searchDocIntel(query: String) {
        val docId = _workspaceState.value.docIntel.activeDocId ?: return
        viewModelScope.launch(Dispatchers.IO) {
            val (hits, ms) = docIntel.search(docId, query, limit = 8)
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        searchHits = hits,
                        lastQueryMs = ms,
                        statusText = "${hits.size} local match(es) in $ms ms",
                        error = null,
                    ),
                )
            }
        }
    }

    fun askDocIntel(question: String) {
        val docId = _workspaceState.value.docIntel.activeDocId ?: return
        val clean = question.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(docIntel = it.docIntel.copy(isProcessing = true, statusText = "Retrieving local page excerpts...", error = null))
            }
            val (context, queryMs) = withContext(Dispatchers.IO) { docIntel.buildContextForQuestion(docId, clean, maxChunks = 5) }
            if (context.isBlank()) {
                _workspaceState.update {
                    it.copy(
                        docIntel = it.docIntel.copy(
                            isProcessing = false,
                            lastQueryMs = queryMs,
                            answerText = "No matching passages found in the indexed document.",
                        ),
                    )
                }
                return@launch
            }
            val aiRes = chatRepo.generateUtilityText(
                prompt = "Answer strictly from these document excerpts. Always cite exact page references like [Page 3]. If not stated, say so honestly.\n\nExcerpts:\n$context\n\nQuestion: $clean",
                systemHint = "You are a precise document analyst. Cite [Page N] for every factual claim.",
            )
            val answer = aiRes.getOrElse { "Offline / no AI key — matching excerpts:\n\n$context" }
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        isProcessing = false,
                        lastQueryMs = queryMs,
                        statusText = "Answered using local retrieval ($queryMs ms)",
                        answerText = answer,
                    ),
                )
            }
        }
    }

    fun summarizeDocIntel() {
        val docId = _workspaceState.value.docIntel.activeDocId ?: return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(docIntel = it.docIntel.copy(isProcessing = true, statusText = "Summarizing document...", error = null))
            }
            val context = withContext(Dispatchers.IO) { docIntel.buildOverviewContext(docId) }
            val aiRes = chatRepo.generateUtilityText(
                prompt = "Write a clear executive summary of this document citing page numbers like [Page 2]:\n\n$context",
                systemHint = "Be structured and accurate.",
            )
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        isProcessing = false,
                        statusText = "Summary ready",
                        summaryText = aiRes.getOrElse { "Add a Gemini/Groq key for AI summary.\n\nPreview:\n${context.take(1200)}" },
                    ),
                )
            }
        }
    }

    fun extractDocKeyPoints() {
        val docId = _workspaceState.value.docIntel.activeDocId ?: return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(docIntel = it.docIntel.copy(isProcessing = true, statusText = "Extracting key points...", error = null))
            }
            val context = withContext(Dispatchers.IO) { docIntel.buildOverviewContext(docId) }
            val aiRes = chatRepo.generateUtilityText(
                prompt = "Extract 6-10 concise key points from this document, each with its page reference [Page N]:\n\n$context",
                systemHint = "Use crisp bullet points with exact page citations.",
            )
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        isProcessing = false,
                        statusText = "Key points extracted",
                        keyPointsText = aiRes.getOrElse { "Add a Gemini/Groq key for AI key-point extraction." },
                    ),
                )
            }
        }
    }

    fun summarizeDocChapters() {
        val docId = _workspaceState.value.docIntel.activeDocId ?: return
        viewModelScope.launch {
            _workspaceState.update {
                it.copy(docIntel = it.docIntel.copy(isProcessing = true, statusText = "Summarizing chapters...", error = null))
            }
            val digest = withContext(Dispatchers.IO) { docIntel.buildChapterDigestInput(docId) }
            val aiRes = chatRepo.generateUtilityText(
                prompt = "Summarize each chapter/section below in 2 concise lines with page range:\n\n$digest",
                systemHint = "Stay faithful to the provided chapter excerpts.",
            )
            _workspaceState.update {
                it.copy(
                    docIntel = it.docIntel.copy(
                        isProcessing = false,
                        statusText = "Chapter summaries ready",
                        chaptersText = aiRes.getOrElse { digest.take(2000) },
                    ),
                )
            }
        }
    }

    fun draftEmail(to: String, subject: String, context: String, tone: String) {
        if (context.isBlank() || _workspaceState.value.isDraftingEmail) return
        viewModelScope.launch {
            _workspaceState.update { it.copy(isDraftingEmail = true) }
            val prompt = "Write a $tone email body only (no meta commentary).\nTo: $to\nSubject: $subject\nContext: $context\nSign off as ${_uiState.value.userName}."
            val res = chatRepo.generateUtilityText(prompt, "Write clear, polished emails.")
            res.onSuccess { draft ->
                _workspaceState.update { it.copy(isDraftingEmail = false, emailDraft = draft) }
            }.onFailure { err ->
                _workspaceState.update { it.copy(isDraftingEmail = false) }
                _events.tryEmit(err.message ?: "Email draft failed.")
            }
        }
    }

    fun organizeVoiceNote(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty() || _workspaceState.value.isOrganizingNote) return
        viewModelScope.launch {
            _workspaceState.update { it.copy(isOrganizingNote = true) }
            val prompt = """
Organize this voice/meeting transcript cleanly into:
SUMMARY:
- concise bullets
TASKS:
- action item 1 (or None)

Transcript:
${clean.take(4000)}
            """.trimIndent()
            val res = chatRepo.generateUtilityText(prompt, "Be precise and extract only real action items.")
            res.onSuccess { output ->
                _workspaceState.update { it.copy(isOrganizingNote = false, voiceNoteResult = output) }
                addMemory("Voice Note", output.take(600))
                val tasksPart = output.substringAfter("TASKS:", "").trim()
                val extracted = tasksPart.lines()
                    .map { it.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() }
                    .filter { it.length >= 4 && !it.equals("none", ignoreCase = true) }
                    .take(6)
                if (extracted.isNotEmpty()) {
                    val now = System.currentTimeMillis()
                    val added = extracted.map { line ->
                        AnshTask(
                            id = UUID.randomUUID().toString(),
                            title = line.take(120),
                            dueLabel = "From Voice Note",
                            priority = TaskPriority.MEDIUM,
                            done = false,
                            createdAtMs = now,
                        )
                    }
                    val next = added + _workspaceState.value.tasks
                    _workspaceState.update { it.copy(tasks = next) }
                    viewModelScope.launch(Dispatchers.IO) { prefs.saveTasks(next) }
                    _events.tryEmit("Saved note & extracted ${added.size} task(s).")
                }
            }.onFailure { err ->
                _workspaceState.update { it.copy(isOrganizingNote = false) }
                _events.tryEmit(err.message ?: "Could not organize note.")
            }
        }
    }

    fun exportPdf(title: String, body: String) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { DocumentBuilders.createPdf(appCtx, title, body) }
                .onSuccess { file -> shareExportFile(file, "application/pdf", "Share PDF") }
                .onFailure { err -> _events.tryEmit("PDF export failed: ${err.message}") }
        }
    }

    fun exportPptx(title: String, outline: String, expandWithAi: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val content = if (expandWithAi) {
                _events.tryEmit("Building slides with AI...")
                chatRepo.generateUtilityText(
                    prompt = "Create a 5-slide presentation outline for '$title'. User notes: $outline.\nFormat strictly as:\n# Slide Title\n- bullet\n- bullet",
                    systemHint = "Output only clean slide markdown with short bullets.",
                ).getOrElse { outline.ifBlank { "# $title\n- Generated by ANSH" } }
            } else {
                outline
            }
            runCatching { DocumentBuilders.createPptx(appCtx, title, content) }
                .onSuccess { file ->
                    shareExportFile(
                        file,
                        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                        "Share PowerPoint Deck",
                    )
                }
                .onFailure { err -> _events.tryEmit("PPTX export failed: ${err.message}") }
        }
    }

    fun analyzeSpreadsheetUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _workspaceState.update { it.copy(isAnalyzingSheet = true) }
            runCatching { readTextFromUri(uri, 256 * 1024) }
                .onSuccess { (name, text) ->
                    val stats = DocumentBuilders.analyzeCsv(name, text)
                    val summaryPrompt = "Analyze these CSV stats in 3 crisp insights:\nFile: ${stats.fileName}\nRows: ${stats.rowCount}, Cols: ${stats.colCount}, Blanks: ${stats.blankCells}\nHeaders: ${stats.headers.joinToString(", ")}\n" +
                        stats.numericStats.joinToString("\n") { "${it.name}: sum=${it.sum}, avg=${it.avg}, min=${it.min}, max=${it.max}" }
                    val insights = chatRepo.generateUtilityText(summaryPrompt, "Provide practical spreadsheet insights.").getOrDefault("")
                    _workspaceState.update { it.copy(isAnalyzingSheet = false, spreadsheet = stats.copy(aiInsights = insights)) }
                }
                .onFailure { err ->
                    _workspaceState.update { it.copy(isAnalyzingSheet = false) }
                    _events.tryEmit(err.message ?: "Failed to read CSV.")
                }
        }
    }

    fun loadAndSummarizeFileUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            _workspaceState.update { it.copy(fileState = FileAssistantState(isSummarizing = true)) }
            runCatching { readTextFromUri(uri, 64 * 1024) }
                .onSuccess { (name, text) ->
                    val snippet = text.take(400)
                    val sum = chatRepo.generateUtilityText(
                        prompt = "Summarize this file ($name) in 3 clear bullets:\n${text.take(6000)}",
                        systemHint = "Be concise and accurate.",
                    ).getOrDefault("Preview loaded — add a Gemini/Groq key for AI summarization.")
                    _workspaceState.update {
                        it.copy(fileState = FileAssistantState(fileName = name, charCount = text.length, snippet = snippet, summary = sum, isSummarizing = false))
                    }
                }
                .onFailure { err ->
                    _workspaceState.update { it.copy(fileState = FileAssistantState(isSummarizing = false)) }
                    _events.tryEmit(err.message ?: "Could not read file.")
                }
        }
    }

    private fun readTextFromUri(uri: Uri, maxBytes: Int): Pair<String, String> {
        var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "document" }
        runCatching {
            appCtx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
        val bytes = appCtx.contentResolver.openInputStream(uri)?.use { ins ->
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(4096)
            var total = 0
            while (total < maxBytes) {
                val read = ins.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                if (read <= 0) break
                buf.write(chunk, 0, read)
                total += read
            }
            buf.toByteArray()
        } ?: ByteArray(0)
        val nulCount = bytes.take(512).count { it == 0.toByte() }
        if (nulCount > 4) error("Binary file selected — choose a UTF-8 text or CSV file.")
        return name to String(bytes, StandardCharsets.UTF_8)
    }

    private fun shareExportFile(file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(appCtx, "${appCtx.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            appCtx.startActivity(Intent.createChooser(intent, chooserTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure { err ->
            _events.tryEmit("Share failed: ${err.message}")
        }
    }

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
        // Shared AnshVoiceHub stays alive across Activity recreation & background voice.
    }
}
