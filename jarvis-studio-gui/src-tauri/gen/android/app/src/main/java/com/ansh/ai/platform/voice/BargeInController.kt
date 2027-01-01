package com.ansh.ai.platform.voice

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicInteger

/**
 * Monitors microphone VAD frames while the assistant is speaking.
 * Requires sustained high-energy speech (~160 ms) to reject echo clicks before triggering
 * instant playback cancellation and turn interruption.
 */
class BargeInController(
    private val minSpeechFrames: Int = 6,
    private val bargeInRmsMargin: Double = 2200.0,
    private val cooldownMs: Long = 850L,
) {
    private val consecutive = AtomicInteger(0)
    @Volatile private var lastTriggerMs: Long = 0L

    fun reset() {
        consecutive.set(0)
        lastTriggerMs = 0L
    }

    /**
     * Returns `true` strictly once when sustained user barge-in is detected while assistant plays.
     * Uses stricter energy margin on speakerphone to avoid ANSH interrupting itself.
     */
    fun onCaptureFrame(
        frame: AudioCaptureEngine.PcmFrame,
        assistantSpeaking: Boolean,
        usingHeadphones: Boolean = false,
    ): Boolean {
        if (!assistantSpeaking) {
            consecutive.set(0)
            return false
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < cooldownMs) return false
        val threshold = if (usingHeadphones) 950.0 else bargeInRmsMargin
        val neededFrames = if (usingHeadphones) 4 else minSpeechFrames
        if (frame.isSpeech && frame.rms >= threshold) {
            val hits = consecutive.incrementAndGet()
            if (hits >= neededFrames) {
                consecutive.set(0)
                lastTriggerMs = now
                return true
            }
        } else {
            consecutive.set(0)
        }
        return false
    }
}
