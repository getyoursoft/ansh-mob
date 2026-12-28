package com.ansh.ai.platform

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider
import com.ansh.ai.data.models.VoiceMetrics
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * ANSH 4.0 Native Voice Engine:
 * - Authoritative 8-state machine: IDLE, LISTENING, TRANSCRIBING, THINKING,
 *   GENERATING_AUDIO, SPEAKING, INTERRUPTED, ERROR.
 * - Configurable STT: Groq Whisper Large v3 (PCM16 16 kHz WAV with energy VAD +
 *   adaptive noise floor) and Google `SpeechRecognizer` with automatic fallback.
 * - Chunked Google Speech Services TTS (`com.google.android.tts`) with number &
 *   abbreviation normalization, Hindi/Hinglish/Indian English locale routing,
 *   AudioFocus ducking, and instant non-overlapping barge-in cancellation.
 * - Privacy-safe latency telemetry (never logs transcripts or API keys).
 */
class VoiceEngine(
    context: Context,
    private val groqKeyProvider: () -> String?,
    private val onFinalTranscript: (String) -> Unit,
) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(VoiceSnapshot())
    val snapshot: StateFlow<VoiceSnapshot> = _snapshot.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: Pair<String, SpeechLanguage>? = null
    private var recognizer: SpeechRecognizer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentLanguage: SpeechLanguage = SpeechLanguage.HINGLISH
    private var recordJob: Job? = null
    private val stopRecordFlag = AtomicBoolean(false)

    // Tracking active turn & TTS chunk queue for zero overlap and latency measurement
    private var activeSpeakToken: String = ""
    private var finalChunkId: String = ""
    private var turnStartMs: Long = 0L
    private var sttStartMs: Long = 0L
    private var llmStartMs: Long = 0L
    private var ttsRequestMs: Long = 0L
    private var lastTranscriptSeen: String = ""

    init {
        mainHandler.post { initTts(preferGoogle = true) }
    }

    private fun initTts(preferGoogle: Boolean) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val rawEngine = tts?.defaultEngine ?: "Android TTS"
                val label = if (rawEngine.contains("google", ignoreCase = true)) {
                    "Google Speech Services"
                } else {
                    rawEngine
                }
                _snapshot.update {
                    it.copy(
                        activeEngine = label,
                        metrics = it.metrics.copy(lastTtsEngine = label),
                    )
                }
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        if (utteranceId == null || !utteranceId.startsWith(activeSpeakToken)) return
                        val ttsLatency = if (ttsRequestMs > 0L) SystemClock.elapsedRealtime() - ttsRequestMs else 0L
                        val total = if (turnStartMs > 0L) SystemClock.elapsedRealtime() - turnStartMs else 0L
                        _snapshot.update {
                            it.copy(
                                state = VoiceState.SPEAKING,
                                errorMessage = null,
                                metrics = it.metrics.copy(
                                    ttsStartMs = if (it.state != VoiceState.SPEAKING) ttsLatency else it.metrics.ttsStartMs,
                                    totalTurnMs = if (it.state != VoiceState.SPEAKING) total else it.metrics.totalTurnMs,
                                ),
                            )
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        if (utteranceId == null || !utteranceId.startsWith(activeSpeakToken)) return
                        if (utteranceId == finalChunkId) {
                            abandonFocus()
                            _snapshot.update {
                                if (it.state == VoiceState.SPEAKING) {
                                    it.copy(state = VoiceState.IDLE, rmsDb = 0f)
                                } else {
                                    it
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        if (utteranceId == null || !utteranceId.startsWith(activeSpeakToken)) return
                        abandonFocus()
                        _snapshot.update {
                            it.copy(state = VoiceState.ERROR, errorMessage = "TTS playback failed.", rmsDb = 0f)
                        }
                    }
                })
                pendingSpeak?.let { (text, lang) ->
                    pendingSpeak = null
                    speakInternal(text, lang)
                }
            } else if (preferGoogle) {
                tts?.shutdown()
                tts = null
                initTts(preferGoogle = false)
            } else {
                ttsReady = false
                _snapshot.update { it.copy(errorMessage = "Text-to-Speech unavailable on this device.") }
            }
        }
        tts = if (preferGoogle) {
            TextToSpeech(appCtx, listener, GOOGLE_TTS_PACKAGE)
        } else {
            TextToSpeech(appCtx, listener)
        }
    }

    fun startListening(
        language: SpeechLanguage,
        provider: SttProvider = SttProvider.AUTO_HYBRID,
    ) {
        currentLanguage = language
        turnStartMs = SystemClock.elapsedRealtime()
        lastTranscriptSeen = ""
        val groqKey = groqKeyProvider()?.takeIf { it.isNotBlank() }
        val useWhisper = when (provider) {
            SttProvider.GROQ_WHISPER -> true
            SttProvider.AUTO_HYBRID -> groqKey != null
            SttProvider.ANDROID_SPEECH -> false
        }
        if (useWhisper && groqKey != null) {
            startWhisperCapture(language, groqKey, fallbackAllowed = provider == SttProvider.AUTO_HYBRID)
        } else if (provider == SttProvider.GROQ_WHISPER && groqKey == null) {
            _snapshot.update {
                it.copy(
                    state = VoiceState.ERROR,
                    errorMessage = "Groq API key needed for Whisper STT. Falling back to Google Speech...",
                )
            }
            startAndroidRecognizer(language)
        } else {
            startAndroidRecognizer(language)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startWhisperCapture(
        language: SpeechLanguage,
        groqKey: String,
        fallbackAllowed: Boolean,
    ) {
        stopAllActiveInput()
        stopRecordFlag.set(false)
        _snapshot.update {
            it.copy(
                state = VoiceState.LISTENING,
                partialTranscript = "",
                errorMessage = null,
                metrics = it.metrics.copy(lastSttEngine = "Groq Whisper Large v3"),
            )
        }
        recordJob = ioScope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(SAMPLE_RATE / 5 * 2)
            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                if (fallbackAllowed) {
                    mainHandler.post { startAndroidRecognizer(language) }
                } else {
                    _snapshot.update {
                        it.copy(state = VoiceState.ERROR, errorMessage = "Microphone unavailable.")
                    }
                }
                return@launch
            }

            val pcmOut = ByteArrayOutputStream(SAMPLE_RATE * 2 * 6)
            val frame = ShortArray(FRAME_SAMPLES)
            var noiseFloor = 220.0
            var speechStarted = false
            var speechStartAt = 0L
            var silenceStartAt = 0L
            val startedAt = SystemClock.elapsedRealtime()
            val maxSamples = SAMPLE_RATE * MAX_RECORD_SECONDS
            var totalSamples = 0

            try {
                recorder.startRecording()
                while (!stopRecordFlag.get() && totalSamples < maxSamples) {
                    val read = recorder.read(frame, 0, frame.size)
                    if (read <= 0) continue

                    // Write PCM16 LE bounded in memory
                    val byteBuf = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = frame[i]
                        byteBuf.putShort(s)
                        sumSq += s.toDouble() * s.toDouble()
                    }
                    pcmOut.write(byteBuf.array())
                    totalSamples += read

                    val rms = sqrt(sumSq / read.coerceAtLeast(1))
                    val uiLevel = ((rms / 3200.0) * 10.0).toFloat().coerceIn(0f, 12f)
                    _snapshot.update { it.copy(rmsDb = uiLevel) }

                    val now = SystemClock.elapsedRealtime()
                    val threshold = (noiseFloor * 2.4).coerceIn(380.0, 2600.0)
                    if (!speechStarted) {
                        if (rms > threshold) {
                            speechStarted = true
                            speechStartAt = now
                            silenceStartAt = 0L
                        } else {
                            // Slow adaptive noise floor during quiet wait
                            noiseFloor = noiseFloor * 0.92 + rms * 0.08
                            if (now - startedAt > NO_SPEECH_TIMEOUT_MS) break
                        }
                    } else {
                        if (rms < threshold * 0.72) {
                            if (silenceStartAt == 0L) silenceStartAt = now
                            val pauseLimit = if (now - speechStartAt < 2_000L) RESUME_PAUSE_MS else SILENCE_END_MS
                            if (now - silenceStartAt >= pauseLimit) break
                        } else {
                            silenceStartAt = 0L
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }

            if (stopRecordFlag.get()) {
                _snapshot.update { it.copy(state = VoiceState.INTERRUPTED, rmsDb = 0f) }
                return@launch
            }
            if (!speechStarted) {
                _snapshot.update { it.copy(state = VoiceState.IDLE, rmsDb = 0f, errorMessage = "Kuch sunai nahi diya — dubara bolo.") }
                return@launch
            }

            // Transcribe via Groq Whisper Large v3
            sttStartMs = SystemClock.elapsedRealtime()
            _snapshot.update { it.copy(state = VoiceState.TRANSCRIBING, rmsDb = 0f) }
            val wavBytes = wrapWav(pcmOut.toByteArray(), SAMPLE_RATE)
            val result = runCatching { uploadToGroqWhisper(wavBytes, groqKey, language) }
            val sttElapsed = SystemClock.elapsedRealtime() - sttStartMs
            val transcript = result.getOrNull()?.trim().orEmpty()

            if (transcript.isNotEmpty() && !transcript.equals(lastTranscriptSeen, ignoreCase = true)) {
                lastTranscriptSeen = transcript
                _snapshot.update {
                    it.copy(
                        state = VoiceState.THINKING,
                        partialTranscript = transcript,
                        metrics = it.metrics.copy(sttMs = sttElapsed, lastSttEngine = "Groq Whisper Large v3"),
                    )
                }
                llmStartMs = SystemClock.elapsedRealtime()
                mainHandler.post { onFinalTranscript(transcript) }
            } else if (result.isFailure && fallbackAllowed) {
                mainHandler.post { startAndroidRecognizer(language) }
            } else {
                _snapshot.update {
                    it.copy(
                        state = VoiceState.ERROR,
                        errorMessage = result.exceptionOrNull()?.message ?: "Transcription empty.",
                    )
                }
            }
        }
    }

    private fun startAndroidRecognizer(language: SpeechLanguage) {
        mainHandler.post {
            stopAllActiveInput()
            if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                _snapshot.update {
                    it.copy(
                        state = VoiceState.ERROR,
                        errorMessage = "Speech recognition unavailable. Install Google Speech Services.",
                    )
                }
                return@post
            }
            val sr = SpeechRecognizer.createSpeechRecognizer(appCtx)
            recognizer = sr
            _snapshot.update {
                it.copy(metrics = it.metrics.copy(lastSttEngine = "Google Speech"))
            }
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    sttStartMs = SystemClock.elapsedRealtime()
                    _snapshot.update {
                        it.copy(state = VoiceState.LISTENING, partialTranscript = "", errorMessage = null)
                    }
                }

                override fun onBeginningOfSpeech() = Unit

                override fun onRmsChanged(rmsdB: Float) {
                    _snapshot.update { it.copy(rmsDb = rmsdB.coerceIn(0f, 12f)) }
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _snapshot.update {
                        if (it.state == VoiceState.LISTENING) it.copy(state = VoiceState.TRANSCRIBING, rmsDb = 0f) else it
                    }
                }

                override fun onError(error: Int) {
                    val msg = mapRecognizerError(error)
                    destroyRecognizer()
                    _snapshot.update {
                        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            it.copy(state = VoiceState.IDLE, rmsDb = 0f, errorMessage = msg)
                        } else {
                            it.copy(state = VoiceState.ERROR, rmsDb = 0f, errorMessage = msg)
                        }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    destroyRecognizer()
                    val sttElapsed = if (sttStartMs > 0L) SystemClock.elapsedRealtime() - sttStartMs else 0L
                    if (text.isNotEmpty() && !text.equals(lastTranscriptSeen, ignoreCase = true)) {
                        lastTranscriptSeen = text
                        _snapshot.update {
                            it.copy(
                                state = VoiceState.THINKING,
                                partialTranscript = text,
                                rmsDb = 0f,
                                metrics = it.metrics.copy(sttMs = sttElapsed, lastSttEngine = "Google Speech"),
                            )
                        }
                        llmStartMs = SystemClock.elapsedRealtime()
                        onFinalTranscript(text)
                    } else {
                        _snapshot.update { it.copy(state = VoiceState.IDLE, rmsDb = 0f) }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        _snapshot.update { it.copy(partialTranscript = partial) }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val langTag = when (language) {
                SpeechLanguage.HINGLISH -> "en-IN"
                SpeechLanguage.HINDI -> "hi-IN"
                SpeechLanguage.ENGLISH_IN -> "en-IN"
                SpeechLanguage.ENGLISH_US -> "en-US"
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { sr.startListening(intent) }.onFailure { err ->
                destroyRecognizer()
                _snapshot.update {
                    it.copy(state = VoiceState.ERROR, errorMessage = err.message ?: "Could not start microphone.")
                }
            }
        }
    }

    fun speak(text: String, language: SpeechLanguage = currentLanguage) {
        val cleaned = normalizeForSpeech(text)
        if (cleaned.isEmpty()) return
        val llmElapsed = if (llmStartMs > 0L) SystemClock.elapsedRealtime() - llmStartMs else 0L
        llmStartMs = 0L
        _snapshot.update {
            it.copy(
                state = VoiceState.GENERATING_AUDIO,
                metrics = if (llmElapsed > 0L) it.metrics.copy(llmMs = llmElapsed) else it.metrics,
            )
        }
        mainHandler.post {
            if (!ttsReady || tts == null) {
                pendingSpeak = cleaned to language
                return@post
            }
            speakInternal(cleaned, language)
        }
    }

    private fun speakInternal(cleaned: String, language: SpeechLanguage) {
        val engine = tts ?: return
        val chunks = splitSentences(cleaned)
        if (chunks.isEmpty()) {
            _snapshot.update { it.copy(state = VoiceState.IDLE) }
            return
        }
        val hasDevanagari = cleaned.any { it in '\u0900'..'\u097F' }
        val localeTag = when {
            hasDevanagari -> "hi-IN"
            language == SpeechLanguage.HINDI -> "hi-IN"
            language == SpeechLanguage.HINGLISH -> "en-IN"
            else -> language.ttsLocaleTag
        }
        runCatching { engine.language = Locale.forLanguageTag(localeTag) }

        activeSpeakToken = "ansh-${UUID.randomUUID()}-"
        finalChunkId = "$activeSpeakToken${chunks.lastIndex}"
        ttsRequestMs = SystemClock.elapsedRealtime()
        requestFocus()

        _snapshot.update {
            it.copy(
                state = VoiceState.GENERATING_AUDIO,
                lastSpokenReply = cleaned,
                errorMessage = null,
            )
        }

        chunks.forEachIndexed { idx, chunk ->
            val mode = if (idx == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(chunk, mode, null, "$activeSpeakToken$idx")
        }
    }

    /** Instant barge-in stop: cancels recording, halts TTS, releases AudioFocus cleanly. */
    fun interrupt(restartListening: Boolean = false, provider: SttProvider = SttProvider.AUTO_HYBRID) {
        stopAllActiveInput()
        mainHandler.post {
            stopSpeakingInternal()
            activeSpeakToken = ""
            finalChunkId = ""
            _snapshot.update {
                it.copy(
                    state = if (restartListening) VoiceState.LISTENING else VoiceState.INTERRUPTED,
                    rmsDb = 0f,
                    errorMessage = null,
                )
            }
            if (restartListening) {
                startListening(currentLanguage, provider)
            } else {
                mainHandler.postDelayed({
                    _snapshot.update {
                        if (it.state == VoiceState.INTERRUPTED) it.copy(state = VoiceState.IDLE) else it
                    }
                }, 400L)
            }
        }
    }

    fun setThinking() {
        llmStartMs = SystemClock.elapsedRealtime()
        _snapshot.update { it.copy(state = VoiceState.THINKING, errorMessage = null) }
    }

    fun setIdle() {
        _snapshot.update { it.copy(state = VoiceState.IDLE, rmsDb = 0f) }
    }

    fun setError(message: String) {
        _snapshot.update { it.copy(state = VoiceState.ERROR, errorMessage = message, rmsDb = 0f) }
    }

    fun setMuted(muted: Boolean) {
        if (muted) interrupt(restartListening = false)
        _snapshot.update { it.copy(isMuted = muted) }
    }

    fun release() {
        stopAllActiveInput()
        ioScope.cancel()
        mainHandler.post {
            stopSpeakingInternal()
            tts?.shutdown()
            tts = null
            ttsReady = false
        }
    }

    private fun stopAllActiveInput() {
        stopRecordFlag.set(true)
        recordJob?.cancel()
        recordJob = null
        mainHandler.post { destroyRecognizer() }
    }

    private fun stopSpeakingInternal() {
        runCatching { tts?.stop() }
        abandonFocus()
    }

    private fun destroyRecognizer() {
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    @Suppress("DEPRECATION")
    private fun requestFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                )
                .build()
            focusRequest = req
            audioManager.requestAudioFocus(req)
        } else {
            audioManager.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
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

    private fun uploadToGroqWhisper(wavBytes: ByteArray, apiKey: String, language: SpeechLanguage): String {
        val boundary = "----AnshBoundary${UUID.randomUUID().toString().replace("-", "")}"
        val conn = (URL(GROQ_STT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 25_000
            doOutput = true
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        return try {
            DataOutputStream(conn.outputStream).use { out ->
                fun field(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.write(value.toByteArray(StandardCharsets.UTF_8))
                    out.writeBytes("\r\n")
                }
                field("model", GROQ_WHISPER_MODEL)
                field("response_format", "json")
                // Omit language for Hinglish so Whisper writes naturally in Roman script.
                when (language) {
                    SpeechLanguage.HINDI -> field("language", "hi")
                    SpeechLanguage.ENGLISH_IN, SpeechLanguage.ENGLISH_US -> field("language", "en")
                    SpeechLanguage.HINGLISH -> field("prompt", "Hey ANSH, Hinglish command written in Roman letters.")
                }
                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"speech.wav\"\r\n")
                out.writeBytes("Content-Type: audio/wav\r\n\r\n")
                out.write(wavBytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            if (code !in 200..299) error("Groq STT HTTP $code")
            JSONObject(body).optString("text", "").trim()
        } finally {
            conn.disconnect()
        }
    }

    private fun wrapWav(pcmData: ByteArray, sampleRate: Int): ByteArray {
        val totalDataLen = pcmData.size + 36
        val byteRate = sampleRate * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(StandardCharsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(StandardCharsets.US_ASCII))
            put("fmt ".toByteArray(StandardCharsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(StandardCharsets.US_ASCII))
            putInt(pcmData.size)
        }
        return ByteArray(44 + pcmData.size).also { out ->
            System.arraycopy(header.array(), 0, out, 0, 44)
            System.arraycopy(pcmData, 0, out, 44, pcmData.size)
        }
    }

    private fun normalizeForSpeech(raw: String): String =
        raw.replace(Regex("```[\\s\\S]*?```"), " Code block ready on screen. ")
            .replace(Regex("[*_`#~>]+"), " ")
            .replace(Regex("\\bRs\\.?\\s*(\\d+)", RegexOption.IGNORE_CASE), "rupees $1")
            .replace("°C", " degrees Celsius")
            .replace("%", " percent")
            .replace("&", " and ")
            .replace(Regex("\\bkm/h\\b", RegexOption.IGNORE_CASE), "kilometers per hour")
            .replace(Regex("\\be\\.g\\.\\b", RegexOption.IGNORE_CASE), "for example")
            .replace(Regex("\\bi\\.e\\.\\b", RegexOption.IGNORE_CASE), "that is")
            .replace(Regex("\\bDr\\.\\b"), "Doctor")
            .replace(Regex("[\\p{So}\\p{Cn}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1_600)

    private fun splitSentences(text: String): List<String> {
        val parts = text.split(Regex("(?<=[.!?।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val merged = mutableListOf<String>()
        var buf = StringBuilder()
        for (p in parts) {
            if (buf.isNotEmpty() && buf.length + p.length + 1 > 220) {
                merged.add(buf.toString())
                buf = StringBuilder()
            }
            if (buf.isNotEmpty()) buf.append(' ')
            buf.append(p)
        }
        if (buf.isNotEmpty()) merged.add(buf.toString())
        return merged.ifEmpty { listOf(text) }
    }

    private fun mapRecognizerError(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission needed."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network error while listening."
        SpeechRecognizer.ERROR_NO_MATCH -> "Kuch sunai nahi diya — dubara bolo."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Speech timeout — tap orb to speak again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy — wait a moment."
        else -> "Voice input error ($error)."
    }

    companion object {
        private const val GOOGLE_TTS_PACKAGE = "com.google.android.tts"
        private const val GROQ_STT_URL = "https://api.groq.com/openai/v1/audio/transcriptions"
        private const val GROQ_WHISPER_MODEL = "whisper-large-v3"
        private const val SAMPLE_RATE = 16_000
        private const val FRAME_SAMPLES = 640 // 40 ms
        private const val SILENCE_END_MS = 800L
        private const val RESUME_PAUSE_MS = 1_300L
        private const val NO_SPEECH_TIMEOUT_MS = 6_500L
        private const val MAX_RECORD_SECONDS = 12
    }
}
