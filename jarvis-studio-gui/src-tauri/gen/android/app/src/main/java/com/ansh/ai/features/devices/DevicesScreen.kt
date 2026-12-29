package com.ansh.ai.features.devices

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshIconBadge
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberBorder
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshLavenderDim
import com.ansh.ai.data.models.AnshUiState

/**
 * Native PC Companion & Android TV Control screen matching Figma `12 · PC & TV Devices.png`.
 * Backed directly by `CastDiscovery` (mDNS), `TvAdb` (allowlisted remote keys), and `WakeOnLan` (UDP).
 */
@Composable
fun DevicesScreen(
    uiState: AnshUiState,
    onBack: () -> Unit,
    onSaveConfig: (tvHost: String, pcHost: String, pcMac: String) -> Unit,
    onScanCast: () -> Unit,
    onTvAction: (host: String, action: String) -> Unit,
    onWakePc: (mac: String, nearIp: String) -> Unit,
) {
    var tvHost by remember(uiState.tvHost) { mutableStateOf(uiState.tvHost) }
    var pcHost by remember(uiState.pcHost) { mutableStateOf(uiState.pcHost) }
    var pcMac by remember(uiState.pcMac) { mutableStateOf(uiState.pcMac) }
    var showAddresses by remember { mutableStateOf(tvHost.isBlank() && pcMac.isBlank()) }
    var showVolumeRow by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "PC & TV Devices",
            subtitle = "Remote controls for trusted devices.",
            breadcrumb = "LOCAL NETWORK",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // TV Remote hero card with cross D-Pad matching Figma 12
            item(key = "tv-card") {
                AnshSurfaceCard(contentPadding = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tv,
                                contentDescription = null,
                                tint = AnshLavender,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = tvHost.ifBlank { "Android TV" },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        AnshStatusChip(
                            label = if (tvHost.isNotBlank()) "Connected" else "Setup",
                            active = tvHost.isNotBlank(),
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Cross D-Pad
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DPadKey(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            label = "Up",
                            enabled = tvHost.isNotBlank(),
                            onClick = { onTvAction(tvHost, "dp_up") },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DPadKey(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                label = "Left",
                                enabled = tvHost.isNotBlank(),
                                onClick = { onTvAction(tvHost, "dp_left") },
                            )
                            Surface(
                                onClick = { onTvAction(tvHost, "dp_center") },
                                enabled = tvHost.isNotBlank(),
                                shape = RoundedCornerShape(16.dp),
                                color = AnshAmberDim,
                                border = BorderStroke(1.dp, AnshAmberBorder),
                                modifier = Modifier.size(width = 66.dp, height = 46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "OK",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.8.sp,
                                        ),
                                        color = AnshAmber,
                                    )
                                }
                            }
                            DPadKey(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                label = "Right",
                                enabled = tvHost.isNotBlank(),
                                onClick = { onTvAction(tvHost, "dp_right") },
                            )
                        }
                        DPadKey(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            label = "Down",
                            enabled = tvHost.isNotBlank(),
                            onClick = { onTvAction(tvHost, "dp_down") },
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    // Bottom 3 pill controls matching Figma 12
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RemotePillButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            label = "Back",
                            enabled = tvHost.isNotBlank(),
                            onClick = { onTvAction(tvHost, "back") },
                            modifier = Modifier.weight(1f),
                        )
                        RemotePillButton(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            label = "Volume",
                            enabled = tvHost.isNotBlank(),
                            onClick = { showVolumeRow = !showVolumeRow },
                            modifier = Modifier.weight(1f),
                        )
                        RemotePillButton(
                            icon = Icons.Rounded.PowerSettingsNew,
                            label = "Power",
                            enabled = tvHost.isNotBlank(),
                            onClick = { onTvAction(tvHost, "power") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    AnimatedVisibility(visible = showVolumeRow) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { onTvAction(tvHost, "vol_down") },
                                enabled = tvHost.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) { Icon(Icons.AutoMirrored.Rounded.VolumeDown, contentDescription = "Volume down", modifier = Modifier.size(16.dp)) }
                            OutlinedButton(
                                onClick = { onTvAction(tvHost, "mute") },
                                enabled = tvHost.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) { Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = "Mute", modifier = Modifier.size(16.dp)) }
                            OutlinedButton(
                                onClick = { onTvAction(tvHost, "vol_up") },
                                enabled = tvHost.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) { Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Volume up", modifier = Modifier.size(16.dp)) }
                            OutlinedButton(
                                onClick = { onTvAction(tvHost, "home") },
                                enabled = tvHost.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) { Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(16.dp)) }
                            OutlinedButton(
                                onClick = { onTvAction(tvHost, "play_pause") },
                                enabled = tvHost.isNotBlank(),
                                modifier = Modifier.weight(1f),
                            ) { Icon(Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", modifier = Modifier.size(16.dp)) }
                        }
                    }
                }
            }

            // DISCOVER & WAKE section matching Figma 12
            item(key = "sec-discover") { AnshSectionLabel("Discover & wake") }

            item(key = "cast-scan-card") {
                AnshSurfaceCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AnshIconBadge(
                            icon = Icons.Rounded.Cast,
                            tint = AnshLavender,
                            containerColor = AnshLavenderDim,
                            size = 42.dp,
                            iconSize = 20.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Cast scan",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                "Find devices on this Wi-Fi",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AmberPillAction(
                            label = if (uiState.isScanningDevices) "..." else "Scan",
                            loading = uiState.isScanningDevices,
                            onClick = onScanCast,
                        )
                    }
                }
            }

            if (uiState.castDevices.isNotEmpty()) {
                items(items = uiState.castDevices, key = { it.id }) { dev ->
                    AnshSurfaceCard(
                        onClick = {
                            tvHost = dev.host
                            onSaveConfig(dev.host, pcHost, pcMac)
                        },
                        contentPadding = 14.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${dev.model.ifBlank { "Cast device" }}  ·  ${dev.host}:${dev.port}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AnshStatusChip(label = if (tvHost == dev.host) "Selected" else "Use", active = tvHost == dev.host)
                        }
                    }
                }
            }

            item(key = "studio-pc-card") {
                AnshSurfaceCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        AnshIconBadge(
                            icon = Icons.Rounded.PowerSettingsNew,
                            tint = AnshLavender,
                            containerColor = AnshLavenderDim,
                            size = 42.dp,
                            iconSize = 20.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Studio PC",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            )
                            Text(
                                if (pcMac.isNotBlank()) "Wake-on-LAN  ·  Ready" else "Wake-on-LAN  ·  Add MAC below",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        AmberPillAction(
                            label = "Wake",
                            enabled = pcMac.isNotBlank(),
                            onClick = { onWakePc(pcMac, pcHost) },
                        )
                    }
                }
            }

            item(key = "addresses-toggle") {
                OutlinedButton(
                    onClick = { showAddresses = !showAddresses },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (showAddresses) "Hide target IP & MAC addresses" else "Configure TV IP & PC MAC")
                }
            }

            if (showAddresses) {
                item(key = "addresses-card") {
                    AnshSurfaceCard {
                        OutlinedTextField(
                            value = tvHost,
                            onValueChange = { tvHost = it },
                            label = { Text("TV IP address (e.g. 192.168.1.42)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pcMac,
                            onValueChange = { pcMac = it },
                            label = { Text("PC MAC (AA:BB:CC:DD:EE:FF)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pcHost,
                            onValueChange = { pcHost = it },
                            label = { Text("Optional PC LAN IP (for /24 broadcast)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = {
                                onSaveConfig(tvHost, pcHost, pcMac)
                                showAddresses = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Save device targets") }
                    }
                }
            }
        }
    }
}

@Composable
private fun DPadKey(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.size(width = 66.dp, height = 46.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun RemotePillButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AmberPillAction(
    label: String,
    enabled: Boolean = true,
    loading: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(999.dp),
        color = AnshAmberDim,
        border = BorderStroke(1.dp, AnshAmberBorder),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = AnshAmber,
                )
            } else {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = AnshAmber,
                )
            }
        }
    }
}
