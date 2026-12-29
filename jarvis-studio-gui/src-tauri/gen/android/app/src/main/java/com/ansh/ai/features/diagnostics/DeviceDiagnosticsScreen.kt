package com.ansh.ai.features.diagnostics

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.BuildConfig
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshSuccess
import com.ansh.ai.core.theme.AnshSuccessDim
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.DeviceSupportLevel
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.platform.tools.AnshToolRegistry

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceDiagnosticsScreen(
    uiState: AnshUiState,
    voiceState: VoiceSnapshot,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onTestVoice: () -> Unit,
    onTestBiometric: () -> Unit,
) {
    var showMatrix by remember { mutableStateOf(false) }

    val sttMs = voiceState.metrics.sttMs
    val aiMs = voiceState.metrics.llmMs
    val ttsMs = voiceState.metrics.ttsStartMs
    val totalMs = voiceState.metrics.totalTurnMs
    val measured = totalMs > 0 || sttMs > 0 || aiMs > 0 || ttsMs > 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "Diagnostics",
            subtitle = "A live snapshot of assistant performance.",
            breadcrumb = "SYSTEM HEALTH",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Hero VOICE ROUND TRIP card with amber sparkline matching Figma 11
            item(key = "hero-latency") {
                AnshSurfaceCard(contentPadding = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "VOICE ROUND TRIP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.2.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (measured) "LIVE" else "READY",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.2.sp,
                            ),
                            color = AnshAmber,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = if (totalMs > 0) totalMs.toString() else "--",
                            fontSize = 46.sp,
                            lineHeight = 48.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-1.5).sp,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ms",
                            style = MaterialTheme.typography.titleMedium,
                            color = AnshAmber,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    Spacer(Modifier.height(14.dp))

                    LatencySparkline(
                        sttMs = sttMs,
                        aiMs = aiMs,
                        ttsMs = ttsMs,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    )

                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = buildString {
                            append("STT  ${if (sttMs > 0) "$sttMs ms" else "--"}")
                            append("   /   ")
                            append("AI  ${if (aiMs > 0) "$aiMs ms" else "--"}")
                            append("   /   ")
                            append("TTS  ${if (ttsMs > 0) "$ttsMs ms" else "--"}")
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // DEVICE INFO summary card
            item(key = "device-info-card") {
                AnshSurfaceCard(contentPadding = 18.dp) {
                    Text(
                        text = "DEVICE INFO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    InfoRow("Device", Build.MODEL.ifBlank { "Android" })
                    InfoRow("OS", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    InfoRow("App", "ANSH ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    InfoRow(
                        "Rust core",
                        if (uiState.rustAvailable) "Active (${uiState.rustLastMicros} µs)" else "Standby",
                    )
                }
            }

            // CAPABILITIES green check pills
            item(key = "cap-header") { AnshSectionLabel("Capabilities") }
            item(key = "cap-pills") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CapabilityPill("Gemini Live", active = uiState.providers.any { it.secretName == "geminiKey" && it.configured })
                    CapabilityPill("Microphone", active = uiState.permissions.microphone)
                    CapabilityPill("CameraX", active = uiState.permissions.camera)
                    CapabilityPill("OCR", active = true)
                    CapabilityPill("Keystore", active = true)
                    CapabilityPill("Biometrics", active = uiState.permissions.biometricAvailable)
                }
            }

            // Quick verification actions
            item(key = "quick-actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(onClick = onTestVoice, modifier = Modifier.weight(1f)) {
                        Text("Test Live")
                    }
                    OutlinedButton(onClick = onTestBiometric, modifier = Modifier.weight(1f)) {
                        Text("Biometric")
                    }
                    OutlinedButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh diagnostics", modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Toggleable full device sections & tool matrix (keeps 100% existing info)
            item(key = "matrix-toggle") {
                OutlinedButton(
                    onClick = { showMatrix = !showMatrix },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (showMatrix) "Hide detailed hardware & capability matrix" else "Show detailed hardware & capability matrix")
                }
            }

            if (showMatrix) {
                items(items = uiState.deviceSections, key = { it.title }) { section ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AnshSectionLabel(section.title)
                        AnshSurfaceCard {
                            section.items.forEach { item ->
                                InfoRow(item.label, item.value)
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
                            AnshStatusChip(label = tool.support.label, active = tool.support == DeviceSupportLevel.DIRECT)
                        }
                    }
                }
            }

            if (uiState.toolHistory.isNotEmpty()) {
                item(key = "tool-history-header") { AnshSectionLabel("Recent tool actions") }
                items(items = uiState.toolHistory.take(10), key = { it.id }) { record ->
                    AnshSurfaceCard {
                        Text(
                            "${record.toolId}  ·  ${record.risk.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                            color = AnshAmber,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(record.summary, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun LatencySparkline(
    sttMs: Long,
    aiMs: Long,
    ttsMs: Long,
    modifier: Modifier = Modifier,
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val hasData = sttMs > 0 || aiMs > 0 || ttsMs > 0
    val samples = remember(sttMs, aiMs, ttsMs) {
        if (!hasData) {
            listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
        } else {
            val max = maxOf(sttMs, aiMs, ttsMs, 100L).toFloat()
            listOf(
                0.28f,
                (sttMs.toFloat() / max).coerceIn(0.15f, 0.92f),
                0.45f,
                (aiMs.toFloat() / max).coerceIn(0.15f, 0.92f),
                (ttsMs.toFloat() / max).coerceIn(0.15f, 0.92f),
                ((sttMs + aiMs + ttsMs).toFloat() / (max * 2.4f)).coerceIn(0.2f, 0.85f),
            )
        }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        // Top & bottom subtle guide rules
        drawLine(gridColor, Offset(0f, h * 0.14f), Offset(w, h * 0.14f), strokeWidth = 1.dp.toPx())
        drawLine(gridColor, Offset(0f, h * 0.86f), Offset(w, h * 0.86f), strokeWidth = 1.dp.toPx())

        val step = w / (samples.size - 1).coerceAtLeast(1)
        val path = Path()
        var lastPt = Offset.Zero
        samples.forEachIndexed { idx, v ->
            val x = idx * step
            val y = h * (0.82f - v * 0.62f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            lastPt = Offset(x, y)
        }
        drawPath(
            path = path,
            color = if (hasData) AnshAmber else AnshAmber.copy(alpha = 0.4f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = if (hasData) AnshAmber else AnshAmber.copy(alpha = 0.55f),
            radius = 3.5.dp.toPx(),
            center = lastPt,
        )
    }
}

@Composable
private fun CapabilityPill(label: String, active: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) AnshSuccessDim else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (active) AnshSuccess.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (active) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f),
        )
    }
}
