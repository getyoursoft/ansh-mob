package com.ansh.ai.features.voice

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshBrandPill
import com.ansh.ai.core.components.AnshKicker
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshVoiceOrb
import com.ansh.ai.core.components.SmoothLiveTranscript
import com.ansh.ai.core.theme.AnshError
import com.ansh.ai.core.theme.AnshErrorBorderDark
import com.ansh.ai.core.theme.AnshErrorContainerDark
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun VoiceScreen(
    uiState: AnshUiState,
    voiceState: VoiceSnapshot,
    onClose: () -> Unit,
    onToggleListen: () -> Unit,
    onInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    onTestVoice: () -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val active = voiceState.state == VoiceState.LISTENING ||
        voiceState.state == VoiceState.TRANSCRIBING ||
        voiceState.state == VoiceState.THINKING ||
        voiceState.state == VoiceState.GENERATING_AUDIO ||
        voiceState.state == VoiceState.SPEAKING

    var elapsedSeconds by remember { mutableIntStateOf(0) }
    LaunchedEffect(active) {
        if (!active) {
            elapsedSeconds = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(1_000L)
            elapsedSeconds += 1
        }
    }
    val timerText = String.format(Locale.US, "%02d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Header row matching `02 · Voice.png`
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(42.dp),
            ) {
                IconButton(onClick = {
                    onInterrupt()
                    onClose()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            AnshBrandPill(active = active, label = if (active) "MIC ACTIVE" else "GEMINI LIVE")
            if (active) {
                Text(
                    text = voiceState.activeVoice.uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Surface(
                    onClick = onTestVoice,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = "Test Gemini Live voice",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "TEST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth()) {
            AnshKicker("Live voice")
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Bol ke dekho.",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 36.sp,
                    letterSpacing = (-0.8).sp,
                    fontWeight = FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Speak naturally. Hinglish bhi chalega.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    SpeechLanguage.HINGLISH to "Hinglish",
                    SpeechLanguage.ENGLISH_IN to "English",
                    SpeechLanguage.HINDI to "हिन्दी",
                ).forEach { (lang, label) ->
                    val selected = uiState.speechLanguage == lang
                    Surface(
                        onClick = { onSelectLanguage(lang) },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        AnshVoiceOrb(
            state = voiceState.state,
            rmsDb = voiceState.rmsDb,
            size = 224.dp,
            onClick = onToggleListen,
        )

        Spacer(Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
            ),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = voiceState.state.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    ),
                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        Spacer(Modifier.height(8.dp))
            Text(
                text = when (voiceState.state) {
                    VoiceState.LISTENING -> if (voiceState.isMuted) "Mic muted — tap Unmute to talk." else "Go ahead, I'm listening live."
                    VoiceState.TRANSCRIBING -> "Understanding what you said..."
                    VoiceState.THINKING -> "Go ahead, I'm listening live."
                    VoiceState.GENERATING_AUDIO -> "Preparing Gemini Live voice..."
                    VoiceState.SPEAKING -> "Speak or tap Stop anytime to interrupt."
                    VoiceState.ERROR -> voiceState.errorMessage ?: "Something went wrong."
                    else -> "Tap the orb for pure Gemini Live voice."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (voiceState.state == VoiceState.ERROR) AnshError else MaterialTheme.colorScheme.onSurfaceVariant,
            )

        val hasGeminiKey = remember(uiState.providers) {
            uiState.providers.any { it.secretName == "geminiKey" && it.configured }
        }
        if (!uiState.isHydrating && !hasGeminiKey) {
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Text(
                    text = "Add Gemini Key to start live voice →",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        // Smooth live transcript card matching `02 · Voice.png`
        val isStreamingUser = voiceState.state == VoiceState.LISTENING && voiceState.partialTranscript.isNotBlank()
        val isStreamingReply = voiceState.state == VoiceState.SPEAKING && voiceState.lastSpokenReply.isNotBlank()
        val transcriptKey = when {
            isStreamingUser -> "user"
            isStreamingReply -> "reply"
            voiceState.partialTranscript.isNotBlank() -> "user_done"
            voiceState.lastSpokenReply.isNotBlank() -> "reply_done"
            else -> "idle"
        }
        val displayQuote = when {
            isStreamingUser -> voiceState.partialTranscript
            isStreamingReply -> voiceState.lastSpokenReply
            voiceState.partialTranscript.isNotBlank() -> voiceState.partialTranscript
            voiceState.lastSpokenReply.isNotBlank() -> voiceState.lastSpokenReply
            else -> uiState.messages.lastOrNull()?.content ?: "“Kal subah 7 baje alarm laga do.”"
        }
        AnshSurfaceCard(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        isStreamingUser -> "YOU · LIVE"
                        isStreamingReply -> "ANSH · LIVE"
                        else -> "LIVE TRANSCRIPT"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (active) timerText else "GEMINI LIVE · ${voiceState.activeVoice.uppercase(Locale.US)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.height(10.dp))
            SmoothLiveTranscript(
                text = displayQuote,
                sourceKey = transcriptKey,
                isStreaming = isStreamingUser || isStreamingReply,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Normal,
                    lineHeight = 24.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxHeight = 104.dp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = voiceState.statusDetail.ifBlank { "You can interrupt me anytime." },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val m = voiceState.metrics
            if (m.sttMs > 0L || m.llmMs > 0L || m.ttsStartMs > 0L || m.bargeInCount > 0 || m.reconnectCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        if (m.vadToSttMs > 0L) append("STT ${m.vadToSttMs}ms  ")
                        if (m.llmMs > 0L) append("LLM ${m.llmMs}ms  ")
                        if (m.ttsStartMs > 0L) append("TTFA ${m.ttsStartMs}ms  ")
                        if (m.bargeInCount > 0) append("Cut×${m.bargeInCount}(${m.bargeInStopMs}ms)  ")
                        if (m.reconnectCount > 0) append("Rec×${m.reconnectCount}")
                    }.trim(),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // 2 balanced full-width bottom pills matching `02 · Voice.png`: Mute / Stop (or Speak)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                onClick = onToggleMute,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (voiceState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (voiceState.isMuted) "Unmute" else "Mute", style = MaterialTheme.typography.labelLarge)
                }
            }

            Surface(
                onClick = if (active) onInterrupt else onToggleListen,
                shape = RoundedCornerShape(999.dp),
                color = if (active) AnshErrorContainerDark else MaterialTheme.colorScheme.primary,
                border = BorderStroke(1.dp, if (active) AnshErrorBorderDark else Color.Transparent),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (active) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (active) AnshError else MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (active) "Stop" else "Speak",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) AnshError else MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
    }
}
