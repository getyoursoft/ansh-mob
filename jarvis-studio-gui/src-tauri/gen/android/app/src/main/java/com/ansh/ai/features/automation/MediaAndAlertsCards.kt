package com.ansh.ai.features.automation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshIconBadge
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshLavenderDim
import com.ansh.ai.data.models.ActiveNotificationItem
import com.ansh.ai.data.models.ContactCandidate
import com.ansh.ai.data.models.NowPlayingState

/**
 * Live `MediaSessionManager` now-playing card with real transport controls.
 */
@Composable
fun NowPlayingCard(
    nowPlaying: NowPlayingState,
    notificationAccessEnabled: Boolean,
    onRefresh: () -> Unit,
    onMediaAction: (String) -> Unit,
    onOpenNotificationAccess: () -> Unit,
) {
    AnshSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(
                icon = Icons.Rounded.MusicNote,
                tint = AnshAmber,
                containerColor = AnshAmberDim,
                size = 40.dp,
                iconSize = 20.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (nowPlaying.ok && nowPlaying.title.isNotBlank()) {
                        nowPlaying.title
                    } else {
                        "Now Playing"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        !notificationAccessEnabled -> "Enable Alerts Access to read active media"
                        nowPlaying.ok -> buildString {
                            if (nowPlaying.artist.isNotBlank()) append("${nowPlaying.artist} · ")
                            append(if (nowPlaying.playing) "Playing" else "Paused")
                        }
                        nowPlaying.message.isNotBlank() -> nowPlaying.message
                        else -> "Nothing playing right now"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh media",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { onMediaAction("media_previous") },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(18.dp))
            }
            Button(
                onClick = { onMediaAction("media_play_pause") },
                modifier = Modifier.weight(1.4f),
            ) {
                Icon(
                    imageVector = if (nowPlaying.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (nowPlaying.playing) "Pause" else "Play",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (nowPlaying.playing) "Pause" else "Play")
            }
            OutlinedButton(
                onClick = { onMediaAction("media_next") },
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(18.dp))
            }
        }
        if (!notificationAccessEnabled) {
            Spacer(Modifier.height(6.dp))
            TextButton(onClick = onOpenNotificationAccess) {
                Text("Grant Notification Access")
            }
        }
    }
}

/**
 * Active notification summary with per-app filtering, safe undoable actions
 * (`mark_read`, `archive`, `mute`), and explicit preview-before-send `RemoteInput` reply.
 */
@Composable
fun NotificationIntelligenceCard(
    notifications: List<ActiveNotificationItem>,
    accessEnabled: Boolean,
    onRefresh: () -> Unit,
    onOpenAccess: () -> Unit,
    onAct: (key: String, action: String) -> Unit,
    onReply: (key: String, text: String) -> Unit,
) {
    var selectedApp by remember { mutableStateOf("All") }
    var replyTarget by remember { mutableStateOf<ActiveNotificationItem?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    val apps = remember(notifications) {
        listOf("All") + notifications.map { it.app }.filter { it.isNotBlank() }.distinct().take(6)
    }
    val filtered = remember(notifications, selectedApp) {
        if (selectedApp == "All") notifications else notifications.filter { it.app == selectedApp }
    }

    AnshSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(
                icon = Icons.Rounded.NotificationsActive,
                tint = AnshLavender,
                containerColor = AnshLavenderDim,
                size = 40.dp,
                iconSize = 20.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Smart Notifications",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    text = if (!accessEnabled) {
                        "Alerts Access off · Nothing is read until enabled"
                    } else {
                        "${notifications.size} active · Manual preview before any reply"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh alerts", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (!accessEnabled) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenAccess) {
                Text("Enable Notification Access")
            }
        } else {
            if (apps.size > 1) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    apps.forEach { appName ->
                        FilterChip(
                            selected = selectedApp == appName,
                            onClick = { selectedApp = appName },
                            label = { Text(appName, maxLines = 1) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (filtered.isEmpty()) {
                Text(
                    text = "No active notifications for this filter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    filtered.take(8).forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = item.app.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                        color = AnshAmber,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(start = 8.dp).weight(1f, fill = false),
                                    )
                                }
                                if (item.text.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (item.canReply) {
                                        TextButton(
                                            onClick = {
                                                replyTarget = item
                                                replyDraft = ""
                                            },
                                        ) {
                                            Text("Reply")
                                        }
                                    }
                                    TextButton(onClick = { onAct(item.key, "mark_read") }) {
                                        Text("Mark read")
                                    }
                                    TextButton(onClick = { onAct(item.key, "mute") }) {
                                        Text("Mute")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { replyTarget = null },
            title = { Text("Reply to ${target.title.ifBlank { target.app }}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${target.app} · Preview before sending:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (target.text.isNotBlank()) {
                        Text(
                            text = "“${target.text.take(140)}”",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        label = { Text("Your reply") },
                        singleLine = false,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = replyDraft.isNotBlank(),
                    onClick = {
                        onReply(target.key, replyDraft.trim())
                        replyTarget = null
                        replyDraft = ""
                    },
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
            },
        )
    }
}

/**
 * Contact lookup + preview-before-send messaging/call assistant reusing `DirectActions.comm`.
 * Never sends a message or dials a call without explicit preview confirmation.
 */
@Composable
fun QuickMessagingPreviewCard(
    candidates: List<ContactCandidate>,
    lookupMessage: String,
    onResolve: (query: String, app: String) -> Unit,
    onSendApproved: (action: String, candidate: ContactCandidate, message: String) -> Unit,
    onClearCandidates: () -> Unit,
) {
    var nameQuery by remember { mutableStateOf("") }
    var selectedApp by remember { mutableStateOf("whatsapp") }
    var draftMessage by remember { mutableStateOf("") }
    var pendingCandidate by remember { mutableStateOf<ContactCandidate?>(null) }
    var pendingAction by remember { mutableStateOf("message") }

    AnshSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AnshIconBadge(
                icon = Icons.Rounded.Sms,
                tint = AnshAmber,
                containerColor = AnshAmberDim,
                size = 40.dp,
                iconSize = 20.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Message & Call Preview",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                )
                Text(
                    text = "Always confirms recipient & text before sending",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("whatsapp" to "WhatsApp", "sms" to "SMS", "phone" to "Call").forEach { (id, lbl) ->
                FilterChip(
                    selected = selectedApp == id,
                    onClick = {
                        selectedApp = id
                        onClearCandidates()
                    },
                    label = { Text(lbl) },
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = nameQuery,
                onValueChange = { nameQuery = it },
                label = { Text("Contact name or number") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                enabled = nameQuery.isNotBlank(),
                onClick = { onResolve(nameQuery.trim(), selectedApp) },
            ) {
                Icon(Icons.Rounded.Search, contentDescription = "Find contact", modifier = Modifier.size(18.dp))
            }
        }
        if (lookupMessage.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = lookupMessage,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (candidates.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                candidates.take(5).forEach { c ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    text = listOf(c.number, c.route).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (selectedApp == "phone") {
                                OutlinedButton(
                                    onClick = {
                                        pendingCandidate = c
                                        pendingAction = "call"
                                    },
                                ) {
                                    Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Call")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        pendingCandidate = c
                                        pendingAction = "message"
                                        draftMessage = ""
                                    },
                                ) {
                                    Text("Draft")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingCandidate?.let { cand ->
        AlertDialog(
            onDismissRequest = { pendingCandidate = null },
            title = {
                Text(
                    if (pendingAction == "call") "Confirm Call" else "Preview ${cand.app.replaceFirstChar { it.uppercase() }} Message",
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "To: ${cand.name}" + if (cand.number.isNotBlank()) " (${cand.number})" else "",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                    if (pendingAction == "message") {
                        OutlinedTextField(
                            value = draftMessage,
                            onValueChange = { draftMessage = it },
                            label = { Text("Message text") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        Text(
                            text = "Confirm placing this call through Android Telecom / dialer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pendingAction == "call" || draftMessage.isNotBlank(),
                    onClick = {
                        onSendApproved(pendingAction, cand, draftMessage.trim())
                        pendingCandidate = null
                        draftMessage = ""
                    },
                ) {
                    Text(if (pendingAction == "call") "Call now" else "Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingCandidate = null }) { Text("Cancel") }
            },
        )
    }
}
