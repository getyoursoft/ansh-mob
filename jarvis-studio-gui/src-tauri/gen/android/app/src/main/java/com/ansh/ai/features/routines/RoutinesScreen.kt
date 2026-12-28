package com.ansh.ai.features.routines

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshActionTile
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.models.AnshUiState
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RoutinesScreen(
    uiState: AnshUiState,
    onRefresh: () -> Unit,
    onQuickTimer: (Int) -> Unit,
    onOpenAlarms: () -> Unit,
) {
    val dateFmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)

    Column(modifier = Modifier.fillMaxSize()) {
        AnshTopBar(
            title = "Routines & Alarms",
            subtitle = "${uiState.routines.size} routines · ${uiState.reminders.size} reminders",
            trailing = {
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh routines and alarms")
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "quick-clock-actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AnshActionTile(
                        icon = Icons.Rounded.Timer,
                        label = "15m Timer",
                        onClick = { onQuickTimer(15) },
                        modifier = Modifier.weight(1f),
                    )
                    AnshActionTile(
                        icon = Icons.Rounded.Alarm,
                        label = "Clock Alarms",
                        onClick = onOpenAlarms,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item(key = "routines-header") {
                AnshSectionLabel("Scheduled routines")
            }

            if (uiState.routines.isEmpty()) {
                item(key = "routines-empty") {
                    AnshSurfaceCard {
                        Text("No scheduled routines synced", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Create timed routines in Classic HUD to sync them with Android exact alarms here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(items = uiState.routines, key = { "r-${it.name}-${it.hour}-${it.minute}" }) { r ->
                    AnshSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.name, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(2.dp))
                                val timeStr = String.format(Locale.US, "%02d:%02d", r.hour, r.minute)
                                val nextStr = if (r.nextAtMs > 0) " · Next ${dateFmt.format(Date(r.nextAtMs))}" else ""
                                Text(
                                    text = "$timeStr$nextStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (r.brief) {
                                AnshStatusChip(label = "Briefing", active = true)
                            }
                        }
                    }
                }
            }

            item(key = "reminders-header") {
                AnshSectionLabel("Upcoming reminders")
            }

            if (uiState.reminders.isEmpty()) {
                item(key = "reminders-empty") {
                    AnshSurfaceCard {
                        Text(
                            "No later reminders waiting.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                items(items = uiState.reminders, key = { "rem-${it.id}" }) { rem ->
                    AnshSurfaceCard {
                        Text(rem.text, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = dateFmt.format(Date(rem.atMs)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
