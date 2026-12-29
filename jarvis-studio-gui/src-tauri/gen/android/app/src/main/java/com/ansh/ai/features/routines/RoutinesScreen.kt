package com.ansh.ai.features.routines

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshBrandHeader
import com.ansh.ai.core.components.AnshKicker
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshSurfaceCard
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
    onOpenSettings: () -> Unit = {},
) {
    val dateFmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    var showAddDialog by remember { mutableStateOf(false) }

    val nextLabel = uiState.routines.firstOrNull()?.let {
        String.format(Locale.US, "NEXT · %02d:%02d", it.hour, it.minute)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(999.dp),
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("New routine", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
            AnshBrandHeader(
                centerBadge = "${uiState.routines.size} ACTIVE",
                trailing = {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(40.dp),
                    ) {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", modifier = Modifier.size(19.dp))
                        }
                    }
                },
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "hero-title") {
                    Column {
                        AnshKicker("Make time for it")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Routines",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 34.sp,
                                letterSpacing = (-0.7).sp,
                                fontWeight = FontWeight.Normal,
                            ),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Timers, alarms and daily automations.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                }

                item(key = "quick-clock-actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            onClick = { onQuickTimer(15) },
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("15m Timer", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Start a countdown",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            onClick = onOpenAlarms,
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.weight(1f),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(26.dp),
                                )
                                Spacer(Modifier.height(12.dp))
                                Text("Alarms", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Manage wake-ups",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                item(key = "routines-header") {
                    AnshSectionLabel(text = "Scheduled", trailing = nextLabel)
                }

                if (uiState.routines.isEmpty()) {
                    item(key = "routines-empty") {
                        AnshSurfaceCard {
                            Text("No scheduled routines yet", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Tap + New routine to schedule real Android exact alarms.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    items(items = uiState.routines, key = { "r-${it.name}-${it.hour}-${it.minute}" }) { r ->
                        val timeStr = String.format(Locale.US, "%02d:%02d", r.hour, r.minute)
                        val daysStr = formatDays(r.days)
                        AnshSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(r.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.displaySmall.copy(
                                            fontSize = 30.sp,
                                            letterSpacing = (-0.5).sp,
                                            fontWeight = FontWeight.Normal,
                                        ),
                                        color = MaterialTheme.colorScheme.onBackground,
                                    )
                                    Text(
                                        text = daysStr + if (r.brief) " · BRIEFING" else "",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 1.sp,
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onDeleteRoutine(r.name) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete routine",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.reminders.isNotEmpty()) {
                    item(key = "reminders-header") {
                        AnshSectionLabel("Upcoming reminders")
                    }
                    items(items = uiState.reminders, key = { "rem-${it.id}" }) { rem ->
                        AnshSurfaceCard {
                            Text(rem.text, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = dateFmt.format(Date(rem.atMs)),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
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
        var hourText by remember { mutableStateOf("07") }
        var minText by remember { mutableStateOf("00") }
        var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
        var brief by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New routine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Routine name") },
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
                        val h = (hourText.toIntOrNull() ?: 7).coerceIn(0, 23)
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

private fun formatDays(days: List<Int>): String = when {
    days.size == 7 -> "EVERY DAY"
    days.sorted() == listOf(1, 2, 3, 4, 5) -> "WEEKDAYS"
    days.sorted() == listOf(0, 6) -> "WEEKENDS"
    else -> days.sorted().joinToString(" ") { DAY_LABELS.getOrElse(it) { "" } }
}
