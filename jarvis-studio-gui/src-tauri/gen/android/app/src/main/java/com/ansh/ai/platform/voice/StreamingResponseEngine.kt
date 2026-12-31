package com.ansh.ai.platform.voice

import android.os.SystemClock

/**
 * Independent streaming AI response accumulator handling incremental outputTranscription,
 * optional text parts, and first-token latency telemetry without blocking audio playback.
 */
class StreamingResponseEngine {
    private val buf = StringBuilder()
    @Volatile private var requestStartMs: Long = 0L
    @Volatile private var firstTokenRecorded: Boolean = false
    @Volatile private var firstAudioRecorded: Boolean = false
    @Volatile var lastLlmFirstTokenMs: Long = 0L
        private set
    @Volatile var lastFirstAudioMs: Long = 0L
        private set

    fun markTurnStart(nowMs: Long = SystemClock.elapsedRealtime()) {
        requestStartMs = nowMs
        firstTokenRecorded = false
        firstAudioRecorded = false
    }

    fun appendOutputChunk(chunk: String): String {
        if (chunk.isEmpty()) return current()
        if (!firstTokenRecorded && requestStartMs > 0L) {
            firstTokenRecorded = true
            lastLlmFirstTokenMs = (SystemClock.elapsedRealtime() - requestStartMs).coerceAtLeast(1L)
        }
        appendTranscriptChunkSmart(buf, chunk)
        return buf.toString().trim()
    }

    fun recordFirstAudioIfNeeded(): Long? {
        if (firstAudioRecorded || requestStartMs <= 0L) return null
        firstAudioRecorded = true
        val elapsed = (SystemClock.elapsedRealtime() - requestStartMs).coerceAtLeast(1L)
        lastFirstAudioMs = elapsed
        return elapsed
    }

    fun current(): String = buf.toString().trim()
    fun isEmpty(): Boolean = buf.isEmpty()

    fun consumeTurn(): String {
        val text = buf.toString().trim()
        buf.setLength(0)
        firstTokenRecorded = false
        firstAudioRecorded = false
        return text
    }

    fun reset() {
        buf.setLength(0)
        requestStartMs = 0L
        firstTokenRecorded = false
        firstAudioRecorded = false
    }
}
