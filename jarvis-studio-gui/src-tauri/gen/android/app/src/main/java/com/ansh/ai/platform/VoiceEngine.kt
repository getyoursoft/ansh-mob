package com.ansh.ai.platform

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.Build
import android.os.SystemClock
import android.util.Base64
import com.ansh.ai.data.models.GeminiVoice
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure Gemini Live API full-duplex bidirectional native audio engine.
 * - Zero Android TextToSpeech, zero SpeechRecognizer, zero Groq Whisper fallback.
 * - Streams 16 kHz PCM16 mono mic audio (`VOICE_COMMUNICATION` + AEC + NoiseSuppressor)
 *   straight to Gemini Live WebSocket (`BidiGenerateContent`).
 * - Plays 24 kHz PCM16 mono native Gemini voice (`Charon` default, user-configurable)
 *   via dedicated streaming `AudioTrack` coroutine with generous anti-underrun buffering.
 * - Uses atomic session generations so closing sockets can never glitch a new session.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VoiceEngine(
    context: Context,
    private val geminiKeyProvider: () -> String?,
    private val geminiVoiceProvider: () -> GeminiVoice,
    private val systemPromptProvider: () -> String,
    private val onTurnTranscript: (userText: String, assistantText: String) -> Unit,
    private val onToolCall: (suspend (toolId: String, value: Int, query: String, hour: Int, minute: Int) -> Pair<Boolean, String>)? = null,
) {
    private val appCtx = context.applicationContext
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val _snapshot = MutableStateFlow(VoiceSnapshot())
    val snapshot: StateFlow<VoiceSnapshot> = _snapshot.asStateFlow()

    private val sessionSeq = AtomicLong(0L)
    private val muted = AtomicBoolean(false)
    private val setupComplete = AtomicBoolean(false)
    private val micRunning = AtomicBoolean(false)
    private val playingNow = AtomicBoolean(false)

    @Volatile private var activeWs: WebSocket? = null
    @Volatile private var audioTrack: AudioTrack? = null
    @Volatile private var activeModelIndex: Int = 0
    @Volatile private var pendingPromptText: String? = null
    @Volatile private var streamMicWhenReady: Boolean = true
    @Volatile private var activeLanguage: SpeechLanguage = SpeechLanguage.HINGLISH
    @Volatile private var focusRequest: AudioFocusRequest? = null
    @Volatile private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    @Volatile private var audioModeChanged: Boolean = false
    @Volatile private var lastRmsEmitMs: Long = 0L
    @Volatile private var sessionOpenMs: Long = 0L
    @Volatile private var turnRequestMs: Long = 0L
    @Volatile private var firstAudioRecorded: Boolean = false

    private var micJob: Job? = null
    private var playbackJob: Job? = null
    private var audioQueue: Channel<ByteArray>? = null

    private val userTranscriptBuf = StringBuilder()
    private val assistantTranscriptBuf = StringBuilder()

    fun startLiveSession(
        language: SpeechLanguage,
        streamMic: Boolean = true,
        initialPrompt: String? = null,
    ) {
        val key = geminiKeyProvider()?.trim().orEmpty()
        if (key.isEmpty()) {
            _snapshot.update {
                it.copy(
                    state = VoiceState.ERROR,
                    isLiveConnected = false,
                    errorMessage = "Gemini API key add karo (Settings → Keystore API keys) tab Gemini Live voice chalegi.",
                )
            }
            return
        }

        val voice = geminiVoiceProvider()
        activeLanguage = language
        streamMicWhenReady = streamMic
        pendingPromptText = initialPrompt?.trim()?.takeIf { it.isNotEmpty() }

        // Reuse already-open Gemini Live session for zero-latency prompts / Test Live
        val existing = activeWs
        if (existing != null && setupComplete.get()) {
            if (pendingPromptText != null) {
                sendClientText(existing, pendingPromptText!!)
                pendingPromptText = null
            } else if (streamMic && !micRunning.get()) {
                startMicStreaming(sessionSeq.get(), existing)
            }
            return
        }

        activeModelIndex = 0
        openSessionAttempt(key = key, voice = voice, language = language)
    }

    /** Sends a text turn to Gemini Live so even "Test Live" or spoken chat replies use Gemini Live voice. */
    fun speakViaLive(text: String, language: SpeechLanguage) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val existing = activeWs
        if (existing != null && setupComplete.get()) {
            turnRequestMs = SystemClock.elapsedRealtime()
            firstAudioRecorded = false
            _snapshot.update {
                it.copy(state = VoiceState.GENERATING_AUDIO, errorMessage = null)
            }
            sendClientText(existing, clean)
        } else {
            startLiveSession(language = language, streamMic = false, initialPrompt = clean)
        }
    }

    /** Mutes or unmutes outgoing microphone PCM frames WITHOUT tearing down the live voice session. */
    fun setMuted(isMuted: Boolean) {
        muted.set(isMuted)
        _snapshot.update {
            it.copy(
                isMuted = isMuted,
                rmsDb = if (isMuted) 0f else it.rmsDb,
            )
        }
    }

    /** Instant barge-in stop: closes WS, flushes audio output immediately, releases mic & focus cleanly. */
    fun stopSession() {
        val deadGen = sessionSeq.incrementAndGet()
        setupComplete.set(false)
        micRunning.set(false)
        playingNow.set(false)
        pendingPromptText = null
        activeWs?.let { ws ->
            activeWs = null
            runCatching { ws.close(1000, "user_stop") }
        }
        micJob?.cancel()
        micJob = null
        flushAudioQueue()
        playbackJob?.cancel()
        playbackJob = null
        audioQueue?.close()
        audioQueue = null
        releaseAudioTrack()
        restoreAudioMode()
        abandonFocus()
        userTranscriptBuf.setLength(0)
        assistantTranscriptBuf.setLength(0)
        _snapshot.update {
            if (sessionSeq.get() == deadGen) {
                it.copy(
                    state = VoiceState.IDLE,
                    isLiveConnected = false,
                    rmsDb = 0f,
                    errorMessage = null,
                )
            } else {
                it
            }
        }
    }

    fun release() {
        stopSession()
        scope.cancel()
        client.dispatcher.executorService.shutdown()
    }

    private fun openSessionAttempt(
        key: String,
        voice: GeminiVoice,
        language: SpeechLanguage,
    ) {
        stopSession()
        val gen = sessionSeq.incrementAndGet()
        val modelName = LIVE_MODELS.getOrElse(activeModelIndex) { LIVE_MODELS.first() }
        sessionOpenMs = SystemClock.elapsedRealtime()
        turnRequestMs = sessionOpenMs
        firstAudioRecorded = false

        _snapshot.update {
            it.copy(
                state = VoiceState.THINKING,
                isLiveConnected = false,
                activeEngine = "Gemini Live",
                activeVoice = voice.voiceName,
                partialTranscript = "",
                errorMessage = null,
                metrics = it.metrics.copy(
                    lastSttEngine = "Gemini Live",
                    lastTtsEngine = "Gemini Live (${voice.voiceName})",
                ),
            )
        }

        configureCommunicationAudio()
        setupAudioOutput(gen)

        val request = Request.Builder()
            .url("$LIVE_WS_BASE?key=$key")
            .build()

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (sessionSeq.get() != gen) {
                    webSocket.close(1000, "stale")
                    return
                }
                val setupPayload = buildSetupJson(modelName, voice, language).toString()
                webSocket.send(setupPayload)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (sessionSeq.get() != gen) return
                handleServerMessage(gen, webSocket, text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (sessionSeq.get() != gen) return
                // Fallback across live model IDs only if setup hadn't succeeded yet.
                if (!setupComplete.get() && activeModelIndex + 1 < LIVE_MODELS.size) {
                    activeModelIndex += 1
                    scope.launch { openSessionAttempt(key, voice, language) }
                    return
                }
                val detail = response?.message?.takeIf { it.isNotBlank() } ?: t.message ?: "Connection failed."
                failSession(gen, "Gemini Live error: $detail")
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (sessionSeq.get() != gen) return
                if (!setupComplete.get() && activeModelIndex + 1 < LIVE_MODELS.size && code != 1000) {
                    activeModelIndex += 1
                    scope.launch { openSessionAttempt(key, voice, language) }
                    return
                }
                if (code == 1000 || code == 1001) {
                    stopSession()
                } else {
                    val friendly = reason.takeIf { it.isNotBlank() } ?: "Session closed ($code)"
                    failSession(gen, "Gemini Live: $friendly")
                }
            }
        })
        activeWs = ws
    }

    private fun handleServerMessage(gen: Long, webSocket: WebSocket, raw: String) {
        val msg = runCatching { JSONObject(raw) }.getOrNull() ?: return

        // Server error frame
        msg.optJSONObject("error")?.let { errObj ->
            val errMsg = errObj.optString("message", "Gemini Live server error")
            if (!setupComplete.get() && activeModelIndex + 1 < LIVE_MODELS.size) {
                activeModelIndex += 1
                val key = geminiKeyProvider()?.trim().orEmpty()
                if (key.isNotEmpty()) {
                    scope.launch { openSessionAttempt(key, geminiVoiceProvider(), activeLanguage) }
                    return
                }
            }
            failSession(gen, errMsg)
            return
        }

        // 1. Setup acknowledged -> safe to stream mic PCM or pending prompt!
        if (msg.has("setupComplete") || msg.has("bidiGenerateContentSetupComplete")) {
            setupComplete.set(true)
            val connectMs = (SystemClock.elapsedRealtime() - sessionOpenMs).coerceAtLeast(1L)
            _snapshot.update {
                it.copy(
                    state = if (streamMicWhenReady) VoiceState.LISTENING else VoiceState.GENERATING_AUDIO,
                    isLiveConnected = true,
                    errorMessage = null,
                    metrics = it.metrics.copy(sttMs = connectMs),
                )
            }
            val prompt = pendingPromptText
            if (prompt != null) {
                pendingPromptText = null
                turnRequestMs = SystemClock.elapsedRealtime()
                firstAudioRecorded = false
                sendClientText(webSocket, prompt)
            }
            if (streamMicWhenReady) {
                startMicStreaming(gen, webSocket)
            }
            return
        }

        // Handle Gemini Live function calls (`toolCall.functionCalls[]`) -> execute native Android tools!
        msg.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { calls ->
            val handler = onToolCall
            if (handler != null) {
                scope.launch {
                    val responses = JSONArray()
                    for (i in 0 until calls.length()) {
                        val fc = calls.optJSONObject(i) ?: continue
                        val callId = fc.optString("id")
                        val name = fc.optString("name")
                        val args = fc.optJSONObject("args") ?: JSONObject()
                        val (ok, summary) = runCatching {
                            handler(
                                name,
                                args.optInt("value", args.optInt("minutes", 0)),
                                args.optString("query", args.optString("app", "")),
                                args.optInt("hour", -1),
                                args.optInt("minute", 0),
                            )
                        }.getOrElse { false to (it.message ?: "Tool failed") }
                        responses.put(
                            JSONObject()
                                .put("id", callId)
                                .put("name", name)
                                .put(
                                    "response",
                                    JSONObject()
                                        .put("ok", ok)
                                        .put("summary", summary),
                                ),
                        )
                    }
                    if (sessionSeq.get() == gen && responses.length() > 0) {
                        val payload = JSONObject().put(
                            "toolResponse",
                            JSONObject().put("functionResponses", responses),
                        ).toString()
                        webSocket.send(payload)
                    }
                }
            }
            return
        }

        val serverContent = msg.optJSONObject("serverContent") ?: return

        // 2. Barge-in interruption from server VAD -> flush speaker buffer instantly!
        if (serverContent.optBoolean("interrupted", false)) {
            flushAudioQueue()
            playingNow.set(false)
            assistantTranscriptBuf.setLength(0)
            _snapshot.update {
                if (sessionSeq.get() == gen) {
                    it.copy(
                        state = if (streamMicWhenReady) VoiceState.LISTENING else VoiceState.INTERRUPTED,
                        errorMessage = null,
                    )
                } else {
                    it
                }
            }
            return
        }

        // 3. Input transcription (what the user said)
        serverContent.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { chunk ->
            userTranscriptBuf.append(chunk)
            val liveUser = userTranscriptBuf.toString().trim()
            _snapshot.update { it.copy(partialTranscript = liveUser) }
        }

        // 4. Output transcription (what Gemini is speaking)
        serverContent.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { chunk ->
            assistantTranscriptBuf.append(chunk)
            val liveReply = assistantTranscriptBuf.toString().trim()
            _snapshot.update { it.copy(lastSpokenReply = liveReply) }
        }

        // 5. Audio chunks (`modelTurn.parts[].inlineData`)
        val parts = serverContent.optJSONObject("modelTurn")?.optJSONArray("parts")
        if (parts != null) {
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                val inline = part.optJSONObject("inlineData") ?: part.optJSONObject("inline_data")
                if (inline != null) {
                    val mime = inline.optString("mimeType", inline.optString("mime_type", ""))
                    val b64 = inline.optString("data", "")
                    if (mime.startsWith("audio/pcm", ignoreCase = true) && b64.isNotEmpty()) {
                        val pcm = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                        if (pcm != null && pcm.isNotEmpty()) {
                            if (!firstAudioRecorded) {
                                firstAudioRecorded = true
                                val ttfa = (SystemClock.elapsedRealtime() - turnRequestMs).coerceAtLeast(1L)
                                _snapshot.update {
                                    it.copy(
                                        state = VoiceState.SPEAKING,
                                        metrics = it.metrics.copy(
                                            ttsStartMs = ttfa,
                                            totalTurnMs = ttfa,
                                        ),
                                    )
                                }
                            } else if (!playingNow.get()) {
                                _snapshot.update { it.copy(state = VoiceState.SPEAKING) }
                            }
                            playingNow.set(true)
                            audioQueue?.trySend(pcm)
                        }
                    }
                }
                // Optional text part if model emits transcript text directly
                part.optString("text").takeIf { it.isNotBlank() && assistantTranscriptBuf.isEmpty() }?.let { txt ->
                    assistantTranscriptBuf.append(txt)
                    _snapshot.update { it.copy(lastSpokenReply = assistantTranscriptBuf.toString().trim()) }
                }
            }
        }

        // 6. Turn complete -> persist clean transcript into Chat and return smoothly to listening
        if (serverContent.optBoolean("turnComplete", false)) {
            val userText = userTranscriptBuf.toString().trim()
            val assistantText = assistantTranscriptBuf.toString().trim()
            userTranscriptBuf.setLength(0)
            assistantTranscriptBuf.setLength(0)
            if (userText.isNotEmpty() || assistantText.isNotEmpty()) {
                onTurnTranscript(userText, assistantText)
            }
            firstAudioRecorded = false
            turnRequestMs = SystemClock.elapsedRealtime()
            if (!streamMicWhenReady && playingNow.get()) {
                // One-shot Test Live / spoken chat reply: close gently after buffer drains.
                scope.launch {
                    while (playingNow.get() && sessionSeq.get() == gen && isActive) {
                        kotlinx.coroutines.delay(150L)
                    }
                    if (sessionSeq.get() == gen && !streamMicWhenReady) {
                        stopSession()
                    }
                }
            } else {
                _snapshot.update {
                    if (sessionSeq.get() == gen) {
                        it.copy(
                            state = if (streamMicWhenReady) VoiceState.LISTENING else VoiceState.IDLE,
                            rmsDb = 0f,
                        )
                    } else {
                        it
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startMicStreaming(gen: Long, webSocket: WebSocket) {
        if (micRunning.getAndSet(true)) return
        micJob?.cancel()
        micJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(INPUT_FRAME_BYTES * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                micRunning.set(false)
                failSession(gen, "Microphone unavailable — grant Mic permission and retry.")
                return@launch
            }

            // Enable hardware acoustic echo cancellation & noise suppression when available
            val aec = runCatching {
                if (AcousticEchoCanceler.isAvailable()) {
                    AcousticEchoCanceler.create(recorder.audioSessionId)?.also { it.enabled = true }
                } else null
            }.getOrNull()
            val ns = runCatching {
                if (NoiseSuppressor.isAvailable()) {
                    NoiseSuppressor.create(recorder.audioSessionId)?.also { it.enabled = true }
                } else null
            }.getOrNull()

            val buf = ByteArray(INPUT_FRAME_BYTES)
            try {
                recorder.startRecording()
                while (isActive && sessionSeq.get() == gen && setupComplete.get()) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read <= 0) continue
                    if (muted.get()) continue

                    // Throttled RMS metering for silky 120Hz orb animation without state spam
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastRmsEmitMs >= 75L) {
                        lastRmsEmitMs = now
                        val shorts = ByteBuffer.wrap(buf, 0, read).order(ByteOrder.LITTLE_ENDIAN)
                        val count = read / 2
                        var sumSq = 0.0
                        for (i in 0 until count) {
                            val s = shorts.short.toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / count.coerceAtLeast(1))
                        val level = ((rms / 3000.0) * 10.0).toFloat().coerceIn(0f, 12f)
                        _snapshot.update { it.copy(rmsDb = level) }
                    }

                    val chunk = if (read == buf.size) buf else buf.copyOf(read)
                    val b64 = Base64.encodeToString(chunk, Base64.NO_WRAP)
                    val packet = JSONObject()
                        .put(
                            "realtimeInput",
                            JSONObject().put(
                                "mediaChunks",
                                JSONArray().put(
                                    JSONObject()
                                        .put("mimeType", "audio/pcm;rate=$INPUT_SAMPLE_RATE")
                                        .put("data", b64),
                                ),
                            ),
                        )
                        .toString()
                    if (!webSocket.send(packet)) break
                }
            } finally {
                micRunning.set(false)
                runCatching { aec?.release() }
                runCatching { ns?.release() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }

    private fun setupAudioOutput(gen: Long) {
        releaseAudioTrack()
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 4)
        val bufferBytes = (minBuf * 3).coerceAtLeast((OUTPUT_SAMPLE_RATE * 3) / 5) // ~0.3s snappy anti-underrun buffer

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(OUTPUT_SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull() ?: return

        audioTrack = track
        runCatching { track.play() }

        val ch = Channel<ByteArray>(capacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        audioQueue = ch
        playbackJob?.cancel()
        playbackJob = scope.launch {
            for (pcm in ch) {
                if (sessionSeq.get() != gen) break
                val t = audioTrack ?: break
                var offset = 0
                while (offset < pcm.size && sessionSeq.get() == gen && isActive) {
                    val written = runCatching {
                        t.write(pcm, offset, pcm.size - offset, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)
                    if (written <= 0) break
                    offset += written
                }
                if (ch.isEmpty) {
                    playingNow.set(false)
                }
            }
            playingNow.set(false)
        }
    }

    private fun flushAudioQueue() {
        val ch = audioQueue
        if (ch != null) {
            while (ch.tryReceive().isSuccess) {
                // drain stale chunks
            }
        }
        audioTrack?.let { t ->
            runCatching {
                t.pause()
                t.flush()
                t.play()
            }
        }
    }

    private fun releaseAudioTrack() {
        val t = audioTrack
        audioTrack = null
        if (t != null) {
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.stop() }
            runCatching { t.release() }
        }
    }

    private fun configureCommunicationAudio() {
        requestFocus()
        runCatching {
            if (!audioModeChanged) {
                previousAudioMode = audioManager.mode
                audioModeChanged = true
            }
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            val hasExternalHeadset = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET
            }
            if (!hasExternalHeadset) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val speaker = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speaker != null) audioManager.setCommunicationDevice(speaker)
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = true
                }
            }
        }
    }

    private fun restoreAudioMode() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = false
            }
            if (audioModeChanged) {
                audioManager.mode = previousAudioMode
                audioModeChanged = false
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_VOICE_CALL,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            audioManager.abandonAudioFocus(null)
        }
    }

    private fun buildSetupJson(
        modelName: String,
        voice: GeminiVoice,
        language: SpeechLanguage,
    ): JSONObject {
        val langHint = when (language) {
            SpeechLanguage.HINGLISH -> "Speak naturally in crisp Hinglish (Hindi + English mix) with warm, crystal-clear pronunciation."
            SpeechLanguage.HINDI -> "Speak clearly and naturally in Hindi matching the user's tone."
            SpeechLanguage.ENGLISH_IN -> "Speak clearly in natural Indian English."
            SpeechLanguage.ENGLISH_US -> "Speak clearly in natural English."
        }
        val sysPrompt = systemPromptProvider().trim() + "\n" + langHint
        return JSONObject().put(
            "setup",
            JSONObject()
                .put("model", modelName)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put(
                            "speechConfig",
                            JSONObject().put(
                                "voiceConfig",
                                JSONObject().put(
                                    "prebuiltVoiceConfig",
                                    JSONObject().put("voiceName", voice.voiceName),
                                ),
                            ),
                        ),
                )
                .put(
                    "systemInstruction",
                    JSONObject().put("parts", JSONArray().put(JSONObject().put("text", sysPrompt))),
                )
                .put("tools", JSONArray().put(JSONObject().put("functionDeclarations", buildToolDeclarations())))
                .put("inputAudioTranscription", JSONObject())
                .put("outputAudioTranscription", JSONObject()),
        )
    }

    private fun buildToolDeclarations(): JSONArray = JSONArray().apply {
        fun decl(name: String, desc: String, params: JSONObject? = null) {
            val obj = JSONObject()
                .put("name", name)
                .put("description", desc)
            if (params != null) obj.put("parameters", params)
            put(obj)
        }
        decl("flashlight_on", "Turn the phone flashlight/torch ON.")
        decl("flashlight_off", "Turn the phone flashlight/torch OFF.")
        decl("volume_up", "Raise phone media volume.")
        decl("volume_down", "Lower phone media volume.")
        decl("mute", "Mute phone media volume.")
        decl("unmute", "Unmute phone media volume.")
        decl("media_play_pause", "Play or pause current music/media.")
        decl("media_next", "Skip to the next song/track.")
        decl("media_previous", "Go to the previous song/track.")
        decl("dnd_on", "Turn Do Not Disturb ON.")
        decl("dnd_off", "Turn Do Not Disturb OFF.")
        decl("ringer_normal", "Set ringer to normal.")
        decl("ringer_vibrate", "Set ringer to vibrate.")
        decl("ringer_silent", "Set ringer to silent.")
        decl("open_wifi_settings", "Open the Android Wi-Fi settings panel.")
        decl("open_bluetooth_settings", "Open Android Bluetooth settings.")
        decl(
            "brightness",
            "Set screen brightness percentage (5-100).",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", JSONObject().put("value", JSONObject().put("type", "INTEGER")))
                .put("required", JSONArray().put("value")),
        )
        decl(
            "open_app",
            "Open an installed app by name (e.g. YouTube, WhatsApp, Chrome, Camera).",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", JSONObject().put("query", JSONObject().put("type", "STRING")))
                .put("required", JSONArray().put("query")),
        )
        decl(
            "set_timer",
            "Start a countdown timer for N minutes.",
            JSONObject()
                .put("type", "OBJECT")
                .put("properties", JSONObject().put("value", JSONObject().put("type", "INTEGER")))
                .put("required", JSONArray().put("value")),
        )
        decl(
            "set_alarm",
            "Set an alarm for a 24-hour hour (0-23) and minute (0-59).",
            JSONObject()
                .put("type", "OBJECT")
                .put(
                    "properties",
                    JSONObject()
                        .put("hour", JSONObject().put("type", "INTEGER"))
                        .put("minute", JSONObject().put("type", "INTEGER")),
                )
                .put("required", JSONArray().put("hour")),
        )
    }

    private fun sendClientText(webSocket: WebSocket, text: String) {
        val payload = JSONObject().put(
            "clientContent",
            JSONObject()
                .put(
                    "turns",
                    JSONArray().put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", text))),
                    ),
                )
                .put("turnComplete", true),
        ).toString()
        webSocket.send(payload)
    }

    private fun failSession(gen: Long, message: String) {
        if (sessionSeq.get() != gen) return
        stopSession()
        _snapshot.update {
            it.copy(
                state = VoiceState.ERROR,
                isLiveConnected = false,
                rmsDb = 0f,
                errorMessage = message,
            )
        }
    }

    companion object {
        private const val LIVE_WS_BASE =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"
        private val LIVE_MODELS = listOf(
            "models/gemini-live-1",
            "models/gemini-2.5-flash-native-audio-preview-12-2025",
            "models/gemini-3.8-live",
        )
        private const val INPUT_SAMPLE_RATE = 16_000
        private const val INPUT_FRAME_BYTES = 1_280 // 40 ms @ 16 kHz mono PCM16
        private const val OUTPUT_SAMPLE_RATE = 24_000
    }
}
