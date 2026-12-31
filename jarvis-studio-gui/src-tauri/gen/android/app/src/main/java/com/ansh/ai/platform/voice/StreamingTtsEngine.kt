package com.ansh.ai.platform.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Independent streaming PCM16 audio output engine (`24 kHz` mono Gemini Live audio).
 * Supports Whisper Mode live gain scaling and immediate barge-in queue cancellation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StreamingTtsEngine(
    private val scope: CoroutineScope,
    private val whisperModeProvider: () -> Boolean,
) {
    @Volatile private var track: AudioTrack? = null
    private var playbackJob: Job? = null
    private var queue: Channel<ByteArray>? = null
    private val playingNow = AtomicBoolean(false)
    // Estimated wall-clock ms when hardware ring buffer finishes emitting written 24 kHz PCM16 audio.
    private val audioEndsAtMs = AtomicLong(0L)

    fun isPlaying(): Boolean = playingNow.get() || SystemClock.elapsedRealtime() < audioEndsAtMs.get()

    fun prepare(sessionGuard: () -> Boolean) {
        release()
        val minBuf = AudioTrack.getMinBufferSize(
            OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(OUTPUT_SAMPLE_RATE / 4)
        val bufferBytes = (minBuf * 3).coerceAtLeast((OUTPUT_SAMPLE_RATE * 3) / 5)

        // Full-band crystal-clear speaker / Bluetooth A2DP playback (avoids tinny call DSP / narrowband SCO).
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setSampleRate(OUTPUT_SAMPLE_RATE)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val t = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
        }.getOrNull() ?: return

        track = t
        runCatching { t.setVolume(if (whisperModeProvider()) 0.28f else 1.0f) }
        runCatching { t.play() }

        val ch = Channel<ByteArray>(capacity = 256, onBufferOverflow = BufferOverflow.DROP_OLDEST)
        queue = ch
        playbackJob = scope.launch {
            for (pcm in ch) {
                if (!sessionGuard()) break
                val activeTrack = track ?: break
                playingNow.set(true)
                var offset = 0
                while (offset < pcm.size && sessionGuard() && isActive) {
                    val written = runCatching {
                        activeTrack.write(pcm, offset, pcm.size - offset, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)
                    if (written <= 0) break
                    // 24 kHz * 2 bytes = 48 bytes per ms
                    val now = SystemClock.elapsedRealtime()
                    val chunkMs = (written * 1000L / BYTES_PER_SECOND).coerceAtLeast(1L)
                    audioEndsAtMs.updateAndGet { prev -> maxOf(prev, now) + chunkMs }
                    offset += written
                }
                if (ch.isEmpty) playingNow.set(false)
            }
            playingNow.set(false)
        }
    }

    fun enqueue(pcm: ByteArray) {
        if (pcm.isEmpty()) return
        playingNow.set(true)
        queue?.trySend(pcm)
    }

    /** Instant barge-in cancellation: drains buffered PCM chunks and flushes hardware buffer. */
    fun cancelPlayback() {
        val ch = queue
        if (ch != null) {
            while (ch.tryReceive().isSuccess) {
                // drop queued audio chunks immediately
            }
        }
        track?.let { t ->
            runCatching {
                t.pause()
                t.flush()
                t.play()
            }
        }
        audioEndsAtMs.set(0L)
        playingNow.set(false)
    }

    fun applyWhisperGain(enabled: Boolean) {
        track?.let { t ->
            runCatching { t.setVolume(if (enabled) 0.28f else 1.0f) }
        }
    }

    fun release() {
        audioEndsAtMs.set(0L)
        playingNow.set(false)
        playbackJob?.cancel()
        playbackJob = null
        queue?.close()
        queue = null
        val t = track
        track = null
        if (t != null) {
            runCatching { t.pause() }
            runCatching { t.flush() }
            runCatching { t.stop() }
            runCatching { t.release() }
        }
    }

    companion object {
        const val OUTPUT_SAMPLE_RATE = 24_000
        private const val BYTES_PER_SECOND = OUTPUT_SAMPLE_RATE * 2L
    }
}
