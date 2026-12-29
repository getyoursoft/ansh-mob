package com.ansh.ai.platform.voice

import android.os.SystemClock
import java.util.concurrent.atomic.AtomicInteger

/**
 * Monitors microphone VAD frames while the assistant is speaking.
 * Requires sustained high-energy speech (~160 ms) to reject echo clicks before triggering
 * instant playback cancellation and turn interruption.
 */
class BargeInController(
    private val minSpeechFrames: Int = 4,
    private val bargeInRmsMargin: Double = 900.0,
    private val cooldownMs: Long = 700L,
) {
    private val consecutive = AtomicInteger(0)
    @Volatile private var lastTriggerMs: Long = 0L

    fun reset() {
        consecutive.set(0)
    }

    /**
     * Returns `true` strictly once when sustained user barge-in is detected while assistant plays.
     */
    fun onCaptureFrame(frame: AudioCaptureEngine.PcmFrame, assistantSpeaking: Boolean): Boolean {
        if (!assistantSpeaking) {
            consecutive.set(0)
            return false
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < cooldownMs) return false
        if (frame.isSpeech && frame.rms >= bargeInRmsMargin) {
            val hits = consecutive.incrementAndGet()
            if (hits >= minSpeechFrames) {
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
