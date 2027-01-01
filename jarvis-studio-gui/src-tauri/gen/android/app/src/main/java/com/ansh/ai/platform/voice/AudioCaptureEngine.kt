package com.ansh.ai.platform.voice

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Independent background AudioRecord capture engine with lightweight real-time VAD.
 * Runs strictly off the UI thread on the provided IO [CoroutineScope].
 */
class AudioCaptureEngine(
    private val scope: CoroutineScope,
) {
    data class PcmFrame(
        val bytes: ByteArray,
        val rms: Double,
        val levelNorm: Float,
        val isSpeech: Boolean,
        val timestampMs: Long,
    )

    private val running = AtomicBoolean(false)
    private val muted = AtomicBoolean(false)
    private var captureJob: Job? = null
    @Volatile private var lastMeterEmitMs: Long = 0L

    fun setMuted(value: Boolean) {
        muted.set(value)
    }

    fun isMuted(): Boolean = muted.get()
    fun isRunning(): Boolean = running.get()

    @SuppressLint("MissingPermission")
    fun start(
        sessionGuard: () -> Boolean,
        onFrame: (PcmFrame) -> Boolean,
        onMeter: (Float) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (running.getAndSet(true)) return
        captureJob?.cancel()
        captureJob = scope.launch {
            val minBuf = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(FRAME_BYTES * 4)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2,
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                running.set(false)
                onError("Microphone unavailable — grant Mic permission and retry.")
                return@launch
            }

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

            val buf = ByteArray(FRAME_BYTES)
            var hangoverFrames = 0
            var readErrors = 0
            try {
                recorder.startRecording()
                while (isActive && sessionGuard()) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read < 0) {
                        readErrors += 1
                        if (readErrors >= 6) {
                            onError("Microphone interrupted (code $read). Tap Speak to retry.")
                            break
                        }
                        kotlinx.coroutines.delay(25L)
                        continue
                    }
                    if (read == 0) {
                        kotlinx.coroutines.delay(15L)
                        continue
                    }
                    readErrors = 0
                    if (muted.get()) {
                        hangoverFrames = 0
                        continue
                    }

                    val shorts = ByteBuffer.wrap(buf, 0, read).order(ByteOrder.LITTLE_ENDIAN)
                    val count = read / 2
                    var sumSq = 0.0
                    var zeroCrossings = 0
                    var prev = 0
                    for (i in 0 until count) {
                        val s = shorts.short.toInt()
                        val d = s.toDouble()
                        sumSq += d * d
                        if (i > 0 && ((s >= 0 && prev < 0) || (s < 0 && prev >= 0))) {
                            zeroCrossings += 1
                        }
                        prev = s
                    }
                    val rms = sqrt(sumSq / count.coerceAtLeast(1))
                    val zcr = zeroCrossings.toDouble() / count.coerceAtLeast(1)
                    // Speech energy + non-dc zero-crossing heuristic with hangover debounce.
                    val rawSpeech = rms >= VAD_RMS_THRESHOLD && zcr in 0.01..0.48
                    if (rawSpeech) {
                        hangoverFrames = HANGOVER_FRAMES
                    } else if (hangoverFrames > 0) {
                        hangoverFrames -= 1
                    }
                    val isSpeech = rawSpeech || hangoverFrames > 0
                    val level = ((rms / 3000.0) * 10.0).toFloat().coerceIn(0f, 12f)
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastMeterEmitMs >= 75L) {
                        lastMeterEmitMs = now
                        onMeter(level)
                    }
                    val chunk = if (read == buf.size) buf.copyOf() else buf.copyOf(read)
                    if (!onFrame(PcmFrame(chunk, rms, level, isSpeech, now))) break
                }
            } finally {
                running.set(false)
                runCatching { aec?.release() }
                runCatching { ns?.release() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }

    fun stop() {
        running.set(false)
        captureJob?.cancel()
        captureJob = null
    }

    companion object {
        const val SAMPLE_RATE = 16_000
        const val FRAME_BYTES = 1_280 // 40 ms @ 16 kHz mono PCM16
        private const val VAD_RMS_THRESHOLD = 460.0
        private const val HANGOVER_FRAMES = 6 // ~240 ms tail hold
    }
}
