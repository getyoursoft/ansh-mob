package com.ansh.ai.platform.voice

import android.os.SystemClock

/**
 * Independent streaming speech-recognition transcript accumulator (Gemini Live inputTranscription).
 * Preserves incremental Hindi/English/Hinglish text and tracks speech-to-first-transcript latency.
 */
class SpeechRecognitionEngine {
    private val buf = StringBuilder()
    @Volatile private var turnSpeechStartMs: Long = 0L
    @Volatile private var firstChunkRecorded: Boolean = false
    @Volatile var lastVadToSttMs: Long = 0L
        private set

    fun onSpeechOnset(timestampMs: Long) {
        if (turnSpeechStartMs == 0L) turnSpeechStartMs = timestampMs
    }

    fun appendChunk(chunk: String): String {
        if (chunk.isEmpty()) return current()
        if (!firstChunkRecorded && turnSpeechStartMs > 0L) {
            firstChunkRecorded = true
            lastVadToSttMs = (SystemClock.elapsedRealtime() - turnSpeechStartMs).coerceAtLeast(1L)
        }
        appendTranscriptChunkSmart(buf, chunk)
        return buf.toString().trim()
    }

    fun current(): String = buf.toString().trim()

    fun consumeTurn(): String {
        val text = buf.toString().trim()
        buf.setLength(0)
        turnSpeechStartMs = 0L
        firstChunkRecorded = false
        return text
    }

    fun reset() {
        buf.setLength(0)
        turnSpeechStartMs = 0L
        firstChunkRecorded = false
    }
}
