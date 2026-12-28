package com.ansh.ai.features.settings

import android.os.Build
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.ansh.ai.BuildConfig
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.models.AnshThemeMode
import com.ansh.ai.data.auth.AuthStatus
import com.ansh.ai.data.auth.AuthUiState
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.ProviderKeySpec
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider

@Composable
fun SettingsScreen(
    uiState: AnshUiState,
    authState: AuthUiState,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onSetThemeMode: (AnshThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetLanguage: (SpeechLanguage) -> Unit,
    onSetSttProvider: (SttProvider) -> Unit,
    onSetSpeakReplies: (Boolean) -> Unit,
    onSetNotificationsEnabled: (Boolean) -> Unit,
    onSetBiometricLock: (Boolean) -> Unit,
    onSaveApiKey: (String, String) -> Unit,
    onDeleteApiKey: (String) -> Unit,
    onTestVoice: () -> Unit,
    onTestBiometric: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onTestReplyNotification: () -> Unit,
    onTestProgressNotification: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenClassic: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        AnshTopBar(
            title = "Settings",
            subtitle = "ANSH ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "sec-account") { AnshSectionLabel("Account (Google OAuth 2.0)") }
            item(key = "account-card") {
                AnshSurfaceCard(onClick = onOpenAccount) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (authState.status == AuthStatus.SIGNED_IN && authState.user != null) {
                                    authState.user.displayName
                                } else {
                                    "ANSH Account"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (authState.status == AuthStatus.SIGNED_IN && authState.user?.email != null) {
                                    authState.user.email
                                } else {
                                    "Sign in with Google to sync & manage sessions"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        AnshStatusChip(
                            label = if (authState.status == AuthStatus.SIGNED_IN) "Signed in" else "Sign in",
                            active = authState.status == AuthStatus.SIGNED_IN,
                        )
                    }
                }
            }

            item(key = "sec-voice") { AnshSectionLabel("Voice & Language") }
            item(key = "voice-card") {
                AnshSurfaceCard {
                    Text("Conversation language", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            SpeechLanguage.HINGLISH,
                            SpeechLanguage.HINDI,
                            SpeechLanguage.ENGLISH_IN,
                        ).forEach { lang ->
                            FilterChip(
                                selected = uiState.speechLanguage == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang.label, style = MaterialTheme.typography.labelSmall) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Speech recognition provider", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SttProvider.entries.forEach { stt ->
                            FilterChip(
                                selected = uiState.sttProvider == stt,
                                onClick = { onSetSttProvider(stt) },
                                label = {
                                    Text(
                                        text = when (stt) {
                                            SttProvider.AUTO_HYBRID -> "Auto"
                                            SttProvider.GROQ_WHISPER -> "Groq v3"
                                            SttProvider.ANDROID_SPEECH -> "Google"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Speak replies automatically", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = uiState.speakReplies, onCheckedChange = onSetSpeakReplies)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onTestVoice) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Test TTS")
                        }
                        OutlinedButton(onClick = onOpenDiagnostics) {
                            Text("Diagnostics")
                        }
                    }
                }
            }

            item(key = "sec-security") { AnshSectionLabel("Security & Biometrics") }
            item(key = "security-card") {
                AnshSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Biometric lock for high-risk actions", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                uiState.permissions.biometricStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.biometricLockEnabled,
                            onCheckedChange = onSetBiometricLock,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onTestBiometric) {
                        Text("Verify fingerprint / PIN")
                    }
                }
            }

            item(key = "sec-appearance") { AnshSectionLabel("Appearance & Dynamic Color") }
            item(key = "appearance-card") {
                AnshSurfaceCard {
                    Text("Theme", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnshThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Material You Dynamic Color", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    "Follows your Android wallpaper palette."
                                } else {
                                    "Requires Android 12+; uses ANSH palette."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.dynamicColor,
                            onCheckedChange = onSetDynamicColor,
                        )
                    }
                }
            }

            item(key = "sec-keys") { AnshSectionLabel("API Keys (Android Keystore AES-256-GCM)") }
            items(items = uiState.providers, key = { it.secretName }) { spec ->
                ApiKeyCard(
                    spec = spec,
                    onSave = { value -> onSaveApiKey(spec.secretName, value) },
                    onDelete = { onDeleteApiKey(spec.secretName) },
                )
            }

            item(key = "sec-notif") { AnshSectionLabel("Notifications & Permissions") }
            item(key = "notif-card") {
                AnshSurfaceCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Assistant notifications", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = uiState.notificationsEnabled, onCheckedChange = onSetNotificationsEnabled)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnshStatusChip("Mic ${if (uiState.permissions.microphone) "On" else "Off"}", uiState.permissions.microphone)
                        AnshStatusChip("Alerts ${if (uiState.permissions.notifications) "On" else "Off"}", uiState.permissions.notifications)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!uiState.permissions.microphone) {
                            OutlinedButton(onClick = onRequestMicPermission) { Text("Allow Mic") }
                        }
                        if (!uiState.permissions.notifications) {
                            OutlinedButton(onClick = onRequestNotificationPermission) { Text("Allow Alerts") }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onTestReplyNotification) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify reply")
                        }
                        OutlinedButton(onClick = onTestProgressNotification) {
                            Text("Verify progress")
                        }
                    }
                }
            }

            item(key = "sec-updates") { AnshSectionLabel("Updates & Host Mode") }
            item(key = "updates-card") {
                AnshSurfaceCard {
                    Text("Signed GitHub Releases updater", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append("Status: ${uiState.update.phase}")
                            uiState.update.latestVersion?.let { append(" · v$it") }
                            uiState.update.error?.let { append(" · $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onCheckUpdates) {
                            Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check updates")
                        }
                        if (uiState.update.phase == "ready" && uiState.update.releaseId != null) {
                            OutlinedButton(onClick = onInstallUpdate) { Text("Install") }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenAppDetails) { Text("App info") }
                        OutlinedButton(onClick = onOpenClassic) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Classic HUD")
                        }
                    }
                }
            }

            item(key = "footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "ANSH Native · v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Built by Anshu Dubey",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ApiKeyCard(
    spec: ProviderKeySpec,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    AnshSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(spec.displayName, style = MaterialTheme.typography.titleMedium)
                Text(spec.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AnshStatusChip(
                label = if (spec.configured) "Configured" else "Empty",
                active = spec.configured,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(if (spec.configured) "Replace stored key..." else "Paste API key...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            imageVector = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (visible) "Hide key" else "Show key",
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        onSave(input)
                        input = ""
                    }
                },
                enabled = input.isNotBlank(),
            ) { Text("Save") }
        }
        if (spec.configured) {
            TextButton(onClick = onDelete) {
                Text("Remove key", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
