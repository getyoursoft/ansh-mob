package com.ansh.ai.platform

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Native Android voice engine for ANSH Compose UI:
 * - Real Google Speech Services `TextToSpeech` (prefers `com.google.android.tts`, AudioFocus ducking,
 *   emoji stripping, Devanagari `hi-IN` vs Roman Hinglish `en-IN` locale selection).
 * - Real `SpeechRecognizer` with live partial transcripts and RMS level updates.
 * - Instant barge-in / cancellation preventing stuck `SPEAKING` or `LISTENING` states.
 */
class VoiceEngine(
    context: Context,
    private val onFinalTranscript: (String) -> Unit,
) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appCtx.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _snapshot = MutableStateFlow(VoiceSnapshot())
    val snapshot: StateFlow<VoiceSnapshot> = _snapshot.asStateFlow()

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeak: Pair<String, SpeechLanguage>? = null
    private var recognizer: SpeechRecognizer? = null
    private var focusRequest: AudioFocusRequest? = null
    private var currentLanguage: SpeechLanguage = SpeechLanguage.HINGLISH

    init {
        mainHandler.post { initTts(preferGoogle = true) }
    }

    private fun initTts(preferGoogle: Boolean) {
        val listener = TextToSpeech.OnInitListener { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                val engineName = tts?.defaultEngine ?: "Android TTS"
                _snapshot.update {
                    it.copy(
                        activeEngine = if (engineName.contains("google", ignoreCase = true)) {
                            "Google Speech Services"
                        } else {
                            engineName
                        },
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
                        _snapshot.update { it.copy(state = VoiceState.SPEAKING, errorMessage = null) }
                    }

                    override fun onDone(utteranceId: String?) {
                        abandonFocus()
                        _snapshot.update {
                            if (it.state == VoiceState.SPEAKING) it.copy(state = VoiceState.IDLE, rmsDb = 0f) else it
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        abandonFocus()
                        _snapshot.update {
                            it.copy(state = VoiceState.ERROR, errorMessage = "TTS playback error.", rmsDb = 0f)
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

    fun startListening(language: SpeechLanguage) {
        currentLanguage = language
        mainHandler.post {
            stopSpeakingInternal()
            if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
                _snapshot.update {
                    it.copy(
                        state = VoiceState.ERROR,
                        errorMessage = "Speech recognition service unavailable. Install Google Speech Services.",
                    )
                }
                return@post
            }
            destroyRecognizer()
            val sr = SpeechRecognizer.createSpeechRecognizer(appCtx)
            recognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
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
                        if (it.state == VoiceState.LISTENING) it.copy(state = VoiceState.PROCESSING, rmsDb = 0f) else it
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
                    if (text.isNotEmpty()) {
                        _snapshot.update { it.copy(state = VoiceState.PROCESSING, partialTranscript = text, rmsDb = 0f) }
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
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isEmpty()) return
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
        val hasDevanagari = cleaned.any { it in '\u0900'..'\u097F' }
        val localeTag = when {
            hasDevanagari -> "hi-IN"
            language == SpeechLanguage.HINDI -> "hi-IN"
            language == SpeechLanguage.HINGLISH -> "en-IN"
            else -> language.ttsLocaleTag
        }
        val locale = Locale.forLanguageTag(localeTag)
        runCatching { engine.language = locale }
        requestFocus()
        _snapshot.update { it.copy(state = VoiceState.SPEAKING, lastSpokenReply = cleaned, errorMessage = null) }
        val utteranceId = "ansh-${UUID.randomUUID()}"
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    /** Instant barge-in stop: halts active speech and cancels recognition immediately. */
    fun interrupt() {
        mainHandler.post {
            destroyRecognizer()
            stopSpeakingInternal()
            _snapshot.update { it.copy(state = VoiceState.IDLE, rmsDb = 0f, errorMessage = null) }
        }
    }

    fun setProcessing() {
        _snapshot.update { it.copy(state = VoiceState.PROCESSING, errorMessage = null) }
    }

    fun setIdle() {
        _snapshot.update { it.copy(state = VoiceState.IDLE, rmsDb = 0f) }
    }

    fun setError(message: String) {
        _snapshot.update { it.copy(state = VoiceState.ERROR, errorMessage = message, rmsDb = 0f) }
    }

    fun setMuted(muted: Boolean) {
        if (muted) interrupt()
        _snapshot.update { it.copy(state = if (muted) VoiceState.MUTED else VoiceState.IDLE) }
    }

    fun release() {
        mainHandler.post {
            destroyRecognizer()
            stopSpeakingInternal()
            tts?.shutdown()
            tts = null
            ttsReady = false
        }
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

    private fun sanitizeForSpeech(raw: String): String =
        raw.replace(Regex("```[\\s\\S]*?```"), " Code block ready on screen. ")
            .replace(Regex("[*_`#~>]+"), " ")
            .replace(Regex("[\\p{So}\\p{Cn}]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(800)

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
    }
}
