package com.ansh.ai.features.memory

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshBrandHeader
import com.ansh.ai.core.components.AnshKicker
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.data.models.AnshUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MemoryScreen(
    uiState: AnshUiState,
    privateVaultUnlocked: Boolean = false,
    onUnlockVault: () -> Unit = {},
    onAddMemory: (String, String, Int, Boolean) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All notes") }
    var viewMode by remember { mutableStateOf("List") } // "List", "Timeline", "Graph"
    var showAddDialog by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.US) }
    val timeFmt = remember { SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.US) }

    val filtered = remember(uiState.memories, query, activeFilter, privateVaultUnlocked) {
        uiState.memories.filter { m ->
            if (m.isPrivate && !privateVaultUnlocked && activeFilter != "Vault") return@filter false
            val matchesQuery = query.isBlank() ||
                m.content.contains(query, ignoreCase = true) ||
                m.category.contains(query, ignoreCase = true)
            val matchesFilter = when (activeFilter) {
                "Preferences" -> m.category.contains("pref", ignoreCase = true)
                "Routine" -> m.category.contains("routine", ignoreCase = true)
                "Vault" -> m.isPrivate
                else -> true
            }
            matchesQuery && matchesFilter
        }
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
                text = { Text("New note", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = padding.calculateBottomPadding()),
        ) {
            AnshBrandHeader(
                centerBadge = "ON DEVICE",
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

            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                AnshKicker("Remembered for you")
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Memory",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 34.sp,
                        letterSpacing = (-0.7).sp,
                        fontWeight = FontWeight.Normal,
                    ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "The little things worth keeping.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search notes and preferences") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        focusedBorderColor = MaterialTheme.colorScheme.outline,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("All notes", "Preferences", "Vault").forEach { tab ->
                            val selected = activeFilter == tab
                            Surface(
                                onClick = {
                                    activeFilter = tab
                                    if (tab == "Vault" && !privateVaultUnlocked) onUnlockVault()
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = tab,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val nextMode = when (viewMode) {
                            "List" -> "Timeline"
                            "Timeline" -> "Graph"
                            else -> "List"
                        }
                        Surface(
                            onClick = { viewMode = nextMode },
                            shape = RoundedCornerShape(999.dp),
                            color = if (viewMode != "List") MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = viewMode,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = if (viewMode != "List") MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                AnshSectionLabel(
                    text = when (viewMode) {
                        "Graph" -> "Knowledge graph"
                        "Timeline" -> "Memory timeline"
                        else -> "Your notes"
                    },
                    trailing = String.format(Locale.US, "%02d SAVED", filtered.size),
                )
            }

            if (activeFilter == "Vault" && !privateVaultUnlocked) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(10.dp))
                    Text("Private Memory Vault is locked", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text("Vault notes stay hidden from AI prompts.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    TextButton(onClick = onUnlockVault) { Text("Unlock with Biometrics") }
                }
            } else if (viewMode == "Graph") {
                KnowledgeGraphView(
                    memories = filtered,
                    modifier = Modifier.weight(1f),
                )
            } else if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (query.isBlank()) "No saved notes yet" else "No matching notes",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Tap + New note to teach ANSH your preferences.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = filtered, key = { it.id }) { mem ->
                        val icon = when {
                            mem.category.contains("pref", ignoreCase = true) -> Icons.Rounded.PushPin
                            mem.category.contains("routine", ignoreCase = true) -> Icons.Rounded.Schedule
                            else -> Icons.Rounded.Description
                        }
                        val tint = when {
                            mem.category.contains("pref", ignoreCase = true) -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        AnshSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = mem.category,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(onClick = { onDeleteMemory(mem.id) }, modifier = Modifier.size(32.dp)) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete note",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = mem.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = buildString {
                                        if (mem.isPrivate) append("VAULT · ")
                                        append(mem.category.uppercase())
                                        if (mem.expiresAtMs > 0L) append(" · EXPIRES")
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = when {
                                        viewMode == "Timeline" && mem.updatedAtMs > 0 -> timeFmt.format(Date(mem.updatedAtMs)).uppercase()
                                        mem.updatedAtMs > 0 -> dateFmt.format(Date(mem.updatedAtMs)).uppercase()
                                        else -> "SAVED"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var category by remember { mutableStateOf("Preference") }
        var content by remember { mutableStateOf("") }
        var expiresDays by remember { mutableStateOf(0) }
        var isPrivate by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Category") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("What should ANSH remember?") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Never", 1 to "24h", 7 to "7d", 30 to "30d").forEach { (d, lbl) ->
                            FilterChip(selected = expiresDays == d, onClick = { expiresDays = d }, label = { Text(lbl, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(if (isPrivate) Icons.Rounded.Lock else Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Private Vault (hidden from AI)", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (content.isNotBlank()) {
                            onAddMemory(category, content, expiresDays, isPrivate)
                            showAddDialog = false
                        }
                    },
                    enabled = content.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}
