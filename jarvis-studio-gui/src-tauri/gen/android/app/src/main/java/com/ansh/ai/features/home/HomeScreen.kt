package com.ansh.ai.features.home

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshActionTile
import com.ansh.ai.core.components.AnshBrandPill
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshVoiceOrb
import com.ansh.ai.core.navigation.AnshDestination
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import java.util.Calendar

@Composable
fun HomeScreen(
    uiState: AnshUiState,
    voiceState: VoiceSnapshot,
    onNavigate: (AnshDestination) -> Unit,
    onOrbTap: () -> Unit,
    onQuickTimer: () -> Unit,
    onSendPrompt: (String) -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    val greeting = remember(uiState.userName) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val part = when (hour) {
            in 4..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
        "$part, ${uiState.userName}"
    }
    val configuredCount = uiState.providers.count { it.configured }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .displayCutoutPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            AnshBrandPill(active = voiceState.state != VoiceState.IDLE)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp),
                ) {
                    IconButton(onClick = { onNavigate(AnshDestination.Artifacts) }) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = "Artifacts",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp),
                ) {
                    IconButton(onClick = { onNavigate(AnshDestination.Standby) }) {
                        Icon(
                            imageVector = Icons.Rounded.Nightlight,
                            contentDescription = "Standby mode",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.size(44.dp),
                ) {
                    IconButton(onClick = { onNavigate(AnshDestination.Settings) }) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append(voiceState.state.label)
                        append(" · ")
                        append(if (configuredCount > 0) "$configuredCount AI key${if (configuredCount > 1) "s" else ""} ready" else "Add API key in Settings")
                        if (uiState.batteryPercent >= 0) append(" · ${uiState.batteryPercent}%")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(28.dp))

            AnshVoiceOrb(
                state = voiceState.state,
                rmsDb = voiceState.rmsDb,
                size = 216.dp,
                onClick = {
                    onOrbTap()
                    onNavigate(AnshDestination.Voice)
                },
            )

            Spacer(Modifier.height(10.dp))
            Text(
                text = if (voiceState.state == VoiceState.IDLE) {
                    "Tap the orb to talk in Hinglish, Hindi, or English"
                } else {
                    voiceState.partialTranscript.ifBlank { voiceState.state.label }
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (voiceState.state == VoiceState.IDLE) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.primary
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(28.dp))

            // Quick actions grid (matching ANSH visual direction + Vision & Diagnostics)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnshActionTile(
                    icon = Icons.Rounded.AutoAwesome,
                    label = "Island & Screen",
                    onClick = { onNavigate(AnshDestination.Automation) },
                    modifier = Modifier.weight(1f),
                )
                AnshActionTile(
                    icon = Icons.Rounded.CameraAlt,
                    label = "Camera Vision",
                    onClick = { onNavigate(AnshDestination.Camera) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AnshActionTile(
                    icon = Icons.Rounded.Timer,
                    label = "Set Timer",
                    onClick = onQuickTimer,
                    modifier = Modifier.weight(1f),
                )
                AnshActionTile(
                    icon = Icons.Rounded.Devices,
                    label = "PC & TV Devices",
                    onClick = { onNavigate(AnshDestination.Devices) },
                    modifier = Modifier.weight(1f),
                )
            }

            uiState.messages.lastOrNull()?.let { last ->
                Spacer(Modifier.height(16.dp))
                AnshSurfaceCard(onClick = { onNavigate(AnshDestination.Chat) }) {
                    Text(
                        text = if (last.providerLabel.isNotBlank()) "Latest · ${last.providerLabel}" else "Recent conversation",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = last.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Composer pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = {
                    Text(
                        "Ask Ansh anything...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.outline,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (prompt.isNotBlank()) {
                        onSendPrompt(prompt)
                        prompt = ""
                        onNavigate(AnshDestination.Chat)
                    }
                }),
                trailingIcon = {
                    if (prompt.isNotBlank()) {
                        IconButton(onClick = {
                            onSendPrompt(prompt)
                            prompt = ""
                            onNavigate(AnshDestination.Chat)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Send,
                                contentDescription = "Send prompt",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = {
                    onOrbTap()
                    onNavigate(AnshDestination.Voice)
                },
                shape = CircleShape,
                color = if (voiceState.state == VoiceState.LISTENING) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Start voice conversation",
                    tint = MaterialTheme.colorScheme.background,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}
