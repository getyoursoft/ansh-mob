package com.ansh.ai.features.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshBrandPill
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshVoiceOrb
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.MessageRole
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState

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
) {
    val active = voiceState.state == VoiceState.LISTENING ||
        voiceState.state == VoiceState.TRANSCRIBING ||
        voiceState.state == VoiceState.THINKING ||
        voiceState.state == VoiceState.GENERATING_AUDIO ||
        voiceState.state == VoiceState.SPEAKING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .displayCutoutPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AnshBrandPill(active = active, label = "ANSH · ${voiceState.state.label}")
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(44.dp),
            ) {
                IconButton(onClick = {
                    onInterrupt()
                    onClose()
                }) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close voice screen")
                }
            }
        }

        // Language chips (Hinglish default)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            listOf(SpeechLanguage.HINGLISH, SpeechLanguage.HINDI, SpeechLanguage.ENGLISH_IN).forEach { lang ->
                FilterChip(
                    selected = uiState.speechLanguage == lang,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(lang.label, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        AnshVoiceOrb(
            state = voiceState.state,
            rmsDb = voiceState.rmsDb,
            size = 188.dp,
            onClick = onToggleListen,
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = voiceState.state.label,
            style = MaterialTheme.typography.titleMedium,
            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = buildString {
                append(voiceState.metrics.lastSttEngine.ifBlank { uiState.sttProvider.label })
                append(" · ")
                append(voiceState.activeEngine)
                if (voiceState.metrics.totalTurnMs > 0L) append(" · ${voiceState.metrics.totalTurnMs}ms")
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!voiceState.errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = voiceState.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(Modifier.height(14.dp))

        // Live transcript + recent voice turns
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (voiceState.partialTranscript.isNotBlank()) {
                item(key = "live-partial") {
                    AnshSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text("You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(voiceState.partialTranscript, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            items(
                items = uiState.messages.takeLast(6).reversed(),
                key = { it.id },
            ) { msg ->
                AnshSurfaceCard(
                    containerColor = if (msg.role == MessageRole.USER) {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                ) {
                    Text(
                        text = if (msg.role == MessageRole.USER) "You" else msg.providerLabel.ifBlank { "ANSH" },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (msg.role == MessageRole.USER) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (msg.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Controls row (barge-in Stop, Mic, Mute, Test Voice)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(52.dp),
            ) {
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (voiceState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (voiceState.isMuted) "Unmute" else "Mute",
                    )
                }
            }

            if (active) {
                Button(
                    onClick = onInterrupt,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Stop")
                }
            } else {
                Button(
                    onClick = onToggleListen,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.height(52.dp),
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Speak")
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(52.dp),
            ) {
                IconButton(onClick = onTestVoice) {
                    Icon(
                        imageVector = Icons.Rounded.VolumeUp,
                        contentDescription = "Test Google TTS voice",
                    )
                }
            }
        }
    }
}
