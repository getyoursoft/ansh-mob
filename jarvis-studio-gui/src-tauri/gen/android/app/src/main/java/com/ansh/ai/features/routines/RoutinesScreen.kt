package com.ansh.ai.features.routines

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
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

private val DAY_LABELS = listOf("S", "M", "T", "W", "T", "F", "S")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoutinesScreen(
    uiState: AnshUiState,
    onRefresh: () -> Unit,
    onQuickTimer: (Int) -> Unit,
    onOpenAlarms: () -> Unit,
    onAddRoutine: (name: String, hour: Int, minute: Int, days: List<Int>, brief: Boolean) -> Unit,
    onDeleteRoutine: (name: String) -> Unit,
) {
    val dateFmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add routine")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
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
                            Text("No scheduled routines yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap + to schedule a routine backed by native Android exact alarms.",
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (r.brief) {
                                        AnshStatusChip(label = "Briefing", active = true)
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    IconButton(onClick = { onDeleteRoutine(r.name) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete routine ${r.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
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

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var hourText by remember { mutableStateOf("8") }
        var minText by remember { mutableStateOf("00") }
        var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
        var brief by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New Routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Routine name (e.g. Morning Brief)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = hourText,
                            onValueChange = { hourText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Hour (0–23)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = minText,
                            onValueChange = { minText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Min (0–59)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DAY_LABELS.forEachIndexed { idx, label ->
                            val picked = idx in selectedDays
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedDays = if (picked && selectedDays.size > 1) {
                                        selectedDays - idx
                                    } else {
                                        selectedDays + idx
                                    }
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Include daily briefing", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = brief, onCheckedChange = { brief = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val h = (hourText.toIntOrNull() ?: 8).coerceIn(0, 23)
                        val m = (minText.toIntOrNull() ?: 0).coerceIn(0, 59)
                        if (name.isNotBlank() && selectedDays.isNotEmpty()) {
                            onAddRoutine(name.trim(), h, m, selectedDays.sorted(), brief)
                            showAddDialog = false
                        }
                    },
                    enabled = name.isNotBlank() && selectedDays.isNotEmpty(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
