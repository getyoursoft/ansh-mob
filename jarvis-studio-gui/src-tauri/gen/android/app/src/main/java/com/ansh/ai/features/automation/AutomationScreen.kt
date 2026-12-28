package com.ansh.ai.features.automation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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

@Composable
fun AutomationScreen(
    uiState: AnshUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onEmergencyStop: () -> Unit,
    onToggleIslandPreview: (Boolean) -> Unit,
    onStopWakeWord: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    onOpenNotificationListener: () -> Unit,
    onOpenClassic: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AnshTopBar(
            title = "Island & Control",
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
                    Text("Emergency STOP (Voice & Phone Actions)")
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

            item(key = "services-header") { AnshSectionLabel("Android system integrations") }
            item(key = "a11y") {
                ServiceStatusRow(
                    title = "Accessibility service",
                    subtitle = "Screen understanding, tap, swipe, and typing.",
                    enabled = uiState.permissions.accessibility,
                    actionLabel = "Open settings",
                    onAction = onOpenAccessibility,
                )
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
                    subtitle = if (uiState.permissions.wakeWordRunning) "Running (uses bundled wake model)." else "Stopped.",
                    enabled = uiState.permissions.wakeWordRunning,
                    actionLabel = if (uiState.permissions.wakeWordRunning) "Stop" else "Classic HUD",
                    onAction = if (uiState.permissions.wakeWordRunning) onStopWakeWord else onOpenClassic,
                )
            }

            item(key = "classic-note") {
                AnshSurfaceCard {
                    Text("Full agent tools in Classic HUD", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Multi-step phone operator, PC Link (ECDSA), Android TV ADB, Cast, and MCP tools remain live in Classic HUD until Phase 3 port completes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = onOpenClassic) {
                        Text("Open Classic HUD")
                    }
                }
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
        OutlinedButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
