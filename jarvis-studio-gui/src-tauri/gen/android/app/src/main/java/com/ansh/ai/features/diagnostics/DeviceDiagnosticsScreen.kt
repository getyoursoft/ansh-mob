package com.ansh.ai.features.diagnostics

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.ansh.ai.data.models.DeviceSupportLevel
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.platform.tools.AnshToolRegistry

@Composable
fun DeviceDiagnosticsScreen(
    uiState: AnshUiState,
    voiceState: VoiceSnapshot,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTestVoice: () -> Unit,
    onTestBiometric: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "Device & Diagnostics",
            subtitle = "Public Android APIs · Zero private logs",
            onBack = onBack,
            trailing = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh diagnostics")
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "quick-diag-actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onTestVoice, modifier = Modifier.weight(1f)) {
                        Text("Test TTS")
                    }
                    OutlinedButton(onClick = onTestBiometric, modifier = Modifier.weight(1f)) {
                        Text("Test Biometric")
                    }
                }
            }

            item(key = "voice-metrics") { AnshSectionLabel("Voice latency & engines") }
            item(key = "voice-metrics-card") {
                AnshSurfaceCard {
                    MetricRow("State", voiceState.state.label)
                    MetricRow("STT engine", voiceState.metrics.lastSttEngine.ifBlank { uiState.sttProvider.label })
                    MetricRow("TTS engine", voiceState.metrics.lastTtsEngine.ifBlank { voiceState.activeEngine })
                    MetricRow("STT latency", if (voiceState.metrics.sttMs > 0) "${voiceState.metrics.sttMs} ms" else "Not measured yet")
                    MetricRow("LLM latency", if (voiceState.metrics.llmMs > 0) "${voiceState.metrics.llmMs} ms" else "Not measured yet")
                    MetricRow("TTS first audio", if (voiceState.metrics.ttsStartMs > 0) "${voiceState.metrics.ttsStartMs} ms" else "Not measured yet")
                    MetricRow("Total turn", if (voiceState.metrics.totalTurnMs > 0) "${voiceState.metrics.totalTurnMs} ms" else "Not measured yet")
                }
            }

            items(items = uiState.deviceSections, key = { it.title }) { section ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnshSectionLabel(section.title)
                    AnshSurfaceCard {
                        section.items.forEach { item ->
                            MetricRow(item.label, item.value)
                        }
                    }
                }
            }

            item(key = "tool-matrix-header") { AnshSectionLabel("Android capability transparency") }
            items(items = AnshToolRegistry.catalog, key = { it.id }) { tool ->
                AnshSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tool.title, style = MaterialTheme.typography.titleMedium)
                            Text(tool.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(8.dp))
                        AnshStatusChip(
                            label = tool.support.label,
                            active = tool.support == DeviceSupportLevel.DIRECT,
                        )
                    }
                }
            }

            if (uiState.toolHistory.isNotEmpty()) {
                item(key = "tool-history-header") { AnshSectionLabel("Recent tool actions") }
                items(items = uiState.toolHistory.take(15), key = { it.id }) { record ->
                    AnshSurfaceCard {
                        Text("${record.toolId} · ${record.risk.label}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(2.dp))
                        Text(record.summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.45f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.55f),
        )
    }
}
