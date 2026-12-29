package com.ansh.ai.features.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.ScreenShareState

@Composable
fun AutomationScreen(
    uiState: AnshUiState,
    screenShareState: ScreenShareState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleIslandPreview: (Boolean) -> Unit,
    onRequestScreenShare: () -> Unit,
    onAnalyzeScreen: () -> Unit,
    onStopScreenShare: () -> Unit,
    onOpenCamera: () -> Unit,
    onReadAccessibleSummary: () -> Unit,
    onRunTool: (String) -> Unit,
    onStopWakeWord: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenDevices: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "Island & Device Control",
            subtitle = if (uiState.rustAvailable) "Rust core active (${uiState.rustLastMicros} µs)" else "Native bridge ready",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status")
                }
            },
        )

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "stop") {
                Button(
                    onClick = onEmergencyStop,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Emergency STOP (Voice, Screen & Actions)")
                }
            }

            item(key = "screen-share-header") { AnshSectionLabel("Screen sharing & Camera vision") }
            item(key = "screen-share-card") {
                AnshSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("MediaProjection screen share", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Explicit system consent with persistent Stop notification. Captures a single frame only when you tap Analyze.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        AnshStatusChip(
                            label = if (screenShareState.isSharing) "Sharing" else "Off",
                            active = screenShareState.isSharing,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!screenShareState.isSharing) {
                            Button(onClick = onRequestScreenShare) { Text("Start Sharing") }
                        } else {
                            Button(onClick = onAnalyzeScreen) { Text("Analyze Screen") }
                            OutlinedButton(onClick = onStopScreenShare) { Text("Stop") }
                        }
                        OutlinedButton(onClick = onOpenCamera) { Text("Camera") }
                    }
                    if (screenShareState.lastSummary.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(screenShareState.lastSummary, style = MaterialTheme.typography.bodySmall)
                    }
                    screenShareState.error?.let {
                        Spacer(Modifier.height(4.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            item(key = "quick-device-header") { AnshSectionLabel("Verified device actions") }
            item(key = "quick-device-card") {
                AnshSurfaceCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRunTool("flashlight_on") }, modifier = Modifier.weight(1f)) {
                            Text("Torch On")
                        }
                        OutlinedButton(onClick = { onRunTool("flashlight_off") }, modifier = Modifier.weight(1f)) {
                            Text("Torch Off")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRunTool("media_play_pause") }, modifier = Modifier.weight(1f)) {
                            Text("Play/Pause")
                        }
                        OutlinedButton(onClick = { onRunTool("dnd_on") }, modifier = Modifier.weight(1f)) {
                            Text("DND (Confirm)")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onRunTool("open_wifi_settings") }, modifier = Modifier.weight(1f)) {
                            Text("Wi-Fi Panel")
                        }
                        OutlinedButton(onClick = { onRunTool("lock_screen") }, modifier = Modifier.weight(1f)) {
                            Text("Lock (Confirm)")
                        }
                    }
                }
            }

            item(key = "island-header") { AnshSectionLabel("Dynamic Island overlay") }
            item(key = "island-card") {
                AnshSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Preview cross-app island", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Shows the native top overlay whenever ANSH moves to the background.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Switch(
                            checked = uiState.dynamicIslandPreview,
                            onCheckedChange = onToggleIslandPreview,
                        )
                    }
                }
            }

            item(key = "services-header") { AnshSectionLabel("Accessibility & system integrations") }
            item(key = "a11y") {
                ServiceStatusRow(
                    title = "Accessibility service",
                    subtitle = "Optional user-enabled assistant navigation. Password fields & security screens are never collected.",
                    enabled = uiState.permissions.accessibility,
                    actionLabel = "Open settings",
                    onAction = onOpenAccessibility,
                    secondaryLabel = if (uiState.permissions.accessibility) "Read screen summary" else null,
                    onSecondary = if (uiState.permissions.accessibility) onReadAccessibleSummary else null,
                )
            }
            if (uiState.screenSummaryText.isNotBlank()) {
                item(key = "a11y-summary") {
                    AnshSurfaceCard {
                        Text("Accessible screen summary (password fields excluded)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.height(4.dp))
                        Text(uiState.screenSummaryText, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item(key = "overlay") {
                ServiceStatusRow(
                    title = "Display over other apps",
                    subtitle = "Fallback overlay when Accessibility is off.",
                    enabled = uiState.permissions.overlay,
                    actionLabel = "Open settings",
                    onAction = onOpenOverlay,
                )
            }
            item(key = "notif-listener") {
                ServiceStatusRow(
                    title = "Notification access",
                    subtitle = "Read notifications and reply on request.",
                    enabled = uiState.permissions.notificationListener,
                    actionLabel = "Open settings",
                    onAction = onOpenNotificationListener,
                )
            }
            item(key = "wakeword") {
                ServiceStatusRow(
                    title = "Wake-word foreground service",
                    subtitle = if (uiState.permissions.wakeWordRunning) {
                        "Running (bundled ONNX matches 'Hey Jarvis' phonemes)."
                    } else {
                        "Stopped."
                    },
                    enabled = uiState.permissions.wakeWordRunning,
                    actionLabel = if (uiState.permissions.wakeWordRunning) "Stop" else "App settings",
                    onAction = if (uiState.permissions.wakeWordRunning) onStopWakeWord else onOpenOverlay,
                )
            }
            item(key = "devices") {
                ServiceStatusRow(
                    title = "PC & Android TV",
                    subtitle = "Scan Cast TVs, run Wi-Fi ADB remote keys, or send Wake-on-LAN to your PC.",
                    enabled = uiState.tvHost.isNotBlank() || uiState.pcMac.isNotBlank(),
                    actionLabel = "Open Devices",
                    onAction = onOpenDevices,
                )
            }
        }
    }
}

@Composable
private fun ServiceStatusRow(
    title: String,
    subtitle: String,
    enabled: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            AnshStatusChip(label = if (enabled) "On" else "Off", active = enabled)
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onAction) { Text(actionLabel) }
            if (secondaryLabel != null && onSecondary != null) {
                OutlinedButton(onClick = onSecondary) { Text(secondaryLabel) }
            }
        }
    }
}
