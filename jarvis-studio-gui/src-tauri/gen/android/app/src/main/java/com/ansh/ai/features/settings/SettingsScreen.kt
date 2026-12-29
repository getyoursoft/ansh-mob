package com.ansh.ai.features.settings

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.BuildConfig
import com.ansh.ai.core.components.AnshIconBadge
import com.ansh.ai.core.components.AnshSectionLabel
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshLavenderDim
import com.ansh.ai.data.auth.AuthStatus
import com.ansh.ai.data.auth.AuthUiState
import com.ansh.ai.data.models.AnshThemeMode
import com.ansh.ai.data.models.AnshUiState
import com.ansh.ai.data.models.GeminiVoice
import com.ansh.ai.data.models.ProviderKeySpec
import com.ansh.ai.data.models.SpeechLanguage
import com.ansh.ai.data.models.SttProvider
import com.ansh.ai.data.models.VoiceSpeed
import com.ansh.ai.data.models.VoiceStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: AnshUiState,
    authState: AuthUiState,
    onBack: () -> Unit,
    onOpenAccount: () -> Unit,
    onSetThemeMode: (AnshThemeMode) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetLanguage: (SpeechLanguage) -> Unit,
    onSetGeminiVoice: (GeminiVoice) -> Unit,
    onSetVoiceStyle: (VoiceStyle) -> Unit = {},
    onSetVoiceSpeed: (VoiceSpeed) -> Unit = {},
    onSetWhisperMode: (Boolean) -> Unit = {},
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
    onOpenDevices: () -> Unit,
    onBugSupport: () -> Unit,
    onCopyDiagnostics: () -> Unit,
) {
    var voiceExpanded by remember { mutableStateOf(false) }
    var keysExpanded by remember { mutableStateOf(false) }
    var updatesExpanded by remember { mutableStateOf(false) }

    val configuredCount = remember(uiState.providers) { uiState.providers.count { it.configured } }

    Column(modifier = Modifier.fillMaxSize()) {
        AnshTopBar(
            title = "Settings",
            subtitle = "Make ANSH work the way you do.",
            breadcrumb = "PREFERENCES",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ACCOUNT
            item(key = "sec-account") { AnshSectionLabel("Account") }
            item(key = "grp-account") {
                GroupedCard {
                    val signedIn = authState.status == AuthStatus.SIGNED_IN && authState.user != null
                    SettingsRow(
                        icon = Icons.Rounded.Person,
                        iconTint = AnshAmber,
                        iconBg = AnshAmberDim,
                        title = "Google account",
                        subtitle = if (signedIn) {
                            "${authState.user!!.displayName}  ·  ${authState.user.email.orEmpty().ifBlank { "Connected" }}"
                        } else {
                            "Sign in with Google to sync & protect sessions"
                        },
                        onClick = onOpenAccount,
                    )
                }
            }

            // ASSISTANT & APPEARANCE
            item(key = "sec-assistant") { AnshSectionLabel("Assistant & Appearance") }
            item(key = "grp-assistant") {
                GroupedCard {
                    SettingsRow(
                        icon = Icons.Rounded.Mic,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Gemini Live Voice",
                        subtitle = "${uiState.speechLanguage.label}  ·  ${uiState.geminiVoice.voiceName} (${uiState.geminiVoice.description})",
                        expanded = voiceExpanded,
                        onClick = { voiceExpanded = !voiceExpanded },
                    )
                    AnimatedVisibility(visible = voiceExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                "CONVERSATION LANGUAGE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text(
                                "GEMINI LIVE VOICE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GeminiVoice.entries.forEach { voice ->
                                    FilterChip(
                                        selected = uiState.geminiVoice == voice,
                                        onClick = { onSetGeminiVoice(voice) },
                                        label = { Text(voice.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Text(
                                "VOICE PERSONALITY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VoiceStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = uiState.voiceStyle == style,
                                        onClick = { onSetVoiceStyle(style) },
                                        label = { Text(style.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Text(
                                "SPEAKING SPEED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VoiceSpeed.entries.forEach { speed ->
                                    FilterChip(
                                        selected = uiState.voiceSpeed == speed,
                                        onClick = { onSetVoiceSpeed(speed) },
                                        label = { Text(speed.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Whisper Mode (low-volume voice output)", style = MaterialTheme.typography.bodyMedium)
                                AnshSwitch(checked = uiState.whisperMode, onCheckedChange = onSetWhisperMode)
                            }
                            Text(
                                "Speaker verification uses Android BiometricPrompt (fingerprint/PIN) rather than unverified voiceprint matching.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "THEME MODE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnshThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.themeMode == mode,
                                        onClick = { onSetThemeMode(mode) },
                                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Speak chat replies via Gemini Live", style = MaterialTheme.typography.bodyMedium)
                                AnshSwitch(checked = uiState.speakReplies, onCheckedChange = onSetSpeakReplies)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onTestVoice) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Live")
                                }
                                OutlinedButton(onClick = onOpenDiagnostics) { Text("Diagnostics") }
                                if (!uiState.permissions.microphone) {
                                    OutlinedButton(onClick = onRequestMicPermission) { Text("Allow Mic") }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

                    SettingsSwitchRow(
                        icon = Icons.Rounded.Palette,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Dynamic Color",
                        subtitle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            "Use your wallpaper palette"
                        } else {
                            "Requires Android 12+"
                        },
                        checked = uiState.dynamicColor,
                        onCheckedChange = onSetDynamicColor,
                    )
                }
            }

            // SECURITY & UPDATES
            item(key = "sec-security") { AnshSectionLabel("Security & Updates") }
            item(key = "grp-security") {
                GroupedCard {
                    SettingsSwitchRow(
                        icon = Icons.Rounded.Lock,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Biometrics",
                        subtitle = "Require fingerprint for sensitive actions",
                        checked = uiState.biometricLockEnabled,
                        onCheckedChange = onSetBiometricLock,
                        onClick = onTestBiometric,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

                    SettingsRow(
                        icon = Icons.Rounded.Key,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Keystore API keys",
                        subtitle = "Stored in Android Keystore  ·  $configuredCount/${uiState.providers.size} set",
                        expanded = keysExpanded,
                        onClick = { keysExpanded = !keysExpanded },
                    )
                    AnimatedVisibility(visible = keysExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            uiState.providers.forEach { spec ->
                                ApiKeyEditor(
                                    spec = spec,
                                    onSave = { value -> onSaveApiKey(spec.secretName, value) },
                                    onDelete = { onDeleteApiKey(spec.secretName) },
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)

                    SettingsRow(
                        icon = Icons.Rounded.Download,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Updates",
                        subtitle = buildString {
                            append("ANSH ${BuildConfig.VERSION_NAME}  ·  ")
                            append(
                                when {
                                    uiState.update.phase == "ready" && uiState.update.latestVersion != null ->
                                        "v${uiState.update.latestVersion} ready"
                                    uiState.update.phase == "checking" -> "Checking..."
                                    uiState.update.error != null -> "Check failed"
                                    else -> "You're up to date"
                                },
                            )
                        },
                        expanded = updatesExpanded,
                        onClick = { updatesExpanded = !updatesExpanded },
                    )
                    AnimatedVisibility(visible = updatesExpanded) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Assistant notifications", style = MaterialTheme.typography.bodyMedium)
                                AnshSwitch(
                                    checked = uiState.notificationsEnabled,
                                    onCheckedChange = onSetNotificationsEnabled,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnshStatusChip(
                                    label = if (uiState.permissions.microphone) "Mic On" else "Mic Off",
                                    active = uiState.permissions.microphone,
                                )
                                AnshStatusChip(
                                    label = if (uiState.permissions.notifications) "Alerts On" else "Alerts Off",
                                    active = uiState.permissions.notifications,
                                )
                                if (!uiState.permissions.notifications) {
                                    OutlinedButton(onClick = onRequestNotificationPermission) { Text("Allow Alerts") }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Button(onClick = onCheckUpdates) { Text("Check updates") }
                                if (uiState.update.phase == "ready" && uiState.update.releaseId != null) {
                                    OutlinedButton(onClick = onInstallUpdate) { Text("Install") }
                                }
                                OutlinedButton(onClick = onTestReplyNotification) {
                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Verify reply")
                                }
                                OutlinedButton(onClick = onTestProgressNotification) { Text("Verify progress") }
                                OutlinedButton(onClick = onOpenDevices) {
                                    Icon(Icons.Rounded.Devices, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("PC & TV")
                                }
                                OutlinedButton(onClick = onOpenAppDetails) { Text("App info") }
                            }
                            uiState.update.error?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // SUPPORT
            item(key = "sec-support") { AnshSectionLabel("Support") }
            item(key = "grp-support") {
                GroupedCard {
                    SettingsRow(
                        icon = Icons.Rounded.BugReport,
                        iconTint = AnshAmber,
                        iconBg = AnshAmberDim,
                        title = "Bug & Support",
                        subtitle = if (BuildConfig.ANSH_SUPPORT_EMAIL.isNotBlank()) {
                            "Email ${BuildConfig.ANSH_SUPPORT_EMAIL}"
                        } else {
                            "Report a bug or contact us on ansh-ai.page.gd"
                        },
                        onClick = onBugSupport,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
                    SettingsRow(
                        icon = Icons.Rounded.ContentCopy,
                        iconTint = AnshLavender,
                        iconBg = AnshLavenderDim,
                        title = "Copy debug info",
                        subtitle = "Copy version, OS & device summary (no keys)",
                        onClick = onCopyDiagnostics,
                    )
                }
            }

            item(key = "footer") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "ANDROID  ·  BUILD ${BuildConfig.VERSION_CODE}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "ANSH ${BuildConfig.VERSION_NAME}  ·  Built by Anshu Dubey",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupedCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    expanded: Boolean? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AnshIconBadge(icon = icon, tint = iconTint, containerColor = iconBg, size = 40.dp, iconSize = 20.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = if (expanded == true) Icons.Rounded.ExpandLess else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AnshIconBadge(icon = icon, tint = iconTint, containerColor = iconBg, size = 40.dp, iconSize = 20.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AnshSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AnshSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.primary,
            checkedTrackColor = MaterialTheme.colorScheme.primaryContainer,
            checkedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            uncheckedThumbColor = Color(0xFFB5BCC8),
            uncheckedTrackColor = Color(0xFF282C35),
            uncheckedBorderColor = Color(0xFF3E4450),
        ),
    )
}

@Composable
private fun ApiKeyEditor(
    spec: ProviderKeySpec,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF121418),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.displayName, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                    Text(spec.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                AnshStatusChip(label = if (spec.configured) "Set" else "Empty", active = spec.configured)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(if (spec.configured) "Replace stored key..." else "Paste API key...") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    ),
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
}
