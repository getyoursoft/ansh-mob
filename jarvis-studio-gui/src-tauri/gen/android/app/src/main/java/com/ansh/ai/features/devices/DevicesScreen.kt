package com.ansh.ai.features.devices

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.models.AnshUiState

/**
 * Native PC Companion & Android TV Control screen backed directly by existing
 * `CastDiscovery` (mDNS), `TvAdb` (allowlisted remote keys), and `WakeOnLan` (UDP).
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        AnshTopBar(
            title = "PC & TV Devices",
            subtitle = "LAN Cast · Network ADB · Wake-on-LAN",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "sec-tv") { AnshSectionLabel("Android TV Remote (ADB over Wi-Fi :5555)") }
            item(key = "tv-card") {
                AnshSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tv,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Android TV Target", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Enable USB/Network Debugging on your Android TV. First press asks \"Allow USB debugging?\" once on the TV.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = tvHost,
                        onValueChange = { tvHost = it },
                        label = { Text("TV IP address (e.g. 192.168.1.42)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveConfig(tvHost, pcHost, pcMac) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Save") }
                        OutlinedButton(
                            onClick = onScanCast,
                            enabled = !uiState.isScanningDevices,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (uiState.isScanningDevices) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (uiState.isScanningDevices) "Scanning" else "Find TVs")
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    // D-Pad + OK
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        FilledTonalButton(
                            onClick = { onTvAction(tvHost, "dp_up") },
                            enabled = tvHost.isNotBlank(),
                        ) { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    ) {
                        FilledTonalButton(
                            onClick = { onTvAction(tvHost, "dp_left") },
                            enabled = tvHost.isNotBlank(),
                        ) { Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Left") }
                        Button(
                            onClick = { onTvAction(tvHost, "dp_center") },
                            enabled = tvHost.isNotBlank(),
                        ) { Text("OK") }
                        FilledTonalButton(
                            onClick = { onTvAction(tvHost, "dp_right") },
                            enabled = tvHost.isNotBlank(),
                        ) { Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "Right") }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        FilledTonalButton(
                            onClick = { onTvAction(tvHost, "dp_down") },
                            enabled = tvHost.isNotBlank(),
                        ) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down") }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { onTvAction(tvHost, "back") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(onClick = { onTvAction(tvHost, "home") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(onClick = { onTvAction(tvHost, "play_pause") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play or pause", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(onClick = { onTvAction(tvHost, "power") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = { onTvAction(tvHost, "vol_down") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.VolumeDown, contentDescription = "Volume down", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(onClick = { onTvAction(tvHost, "mute") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.VolumeOff, contentDescription = "Mute", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(onClick = { onTvAction(tvHost, "vol_up") }, enabled = tvHost.isNotBlank(), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume up", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (uiState.castDevices.isNotEmpty()) {
                item(key = "sec-cast") { AnshSectionLabel("Discovered Cast / TV devices on Wi-Fi") }
                items(items = uiState.castDevices, key = { it.id }) { dev ->
                    AnshSurfaceCard(onClick = {
                        tvHost = dev.host
                        onSaveConfig(dev.host, pcHost, pcMac)
                    }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Cast, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(dev.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${dev.model.ifBlank { "Cast device" }} · ${dev.host}:${dev.port}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            AnshStatusChip(label = "Select", active = tvHost == dev.host)
                        }
                    }
                }
            }

            item(key = "sec-pc") { AnshSectionLabel("Windows PC Companion (Wake-on-LAN)") }
            item(key = "pc-card") {
                AnshSurfaceCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Computer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Wake-on-LAN Magic Packet", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Sends a LAN UDP broadcast magic packet to wake your PC (requires Wake-on-LAN enabled in BIOS / adapter settings).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pcHost,
                        onValueChange = { pcHost = it },
                        label = { Text("Optional PC LAN IP (for /24 broadcast)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSaveConfig(tvHost, pcHost, pcMac) },
                            modifier = Modifier.weight(1f),
                        ) { Text("Save") }
                        Button(
                            onClick = { onWakePc(pcMac, pcHost) },
                            enabled = pcMac.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        ) { Text("Wake PC") }
                    }
                }
            }
        }
    }
}
