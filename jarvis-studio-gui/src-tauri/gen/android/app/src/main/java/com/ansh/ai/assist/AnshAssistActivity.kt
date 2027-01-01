package com.ansh.ai.assist

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ansh.ai.NativeMainActivity
import com.ansh.ai.core.components.AnshDotMatrixLogo
import com.ansh.ai.core.components.AnshVoiceOrb
import com.ansh.ai.core.components.SmoothLiveTranscript
import com.ansh.ai.core.systemui.applyAnshEdgeToEdge
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshError
import com.ansh.ai.core.theme.AnshErrorBorderDark
import com.ansh.ai.core.theme.AnshErrorContainerDark
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshTheme
import com.ansh.ai.data.models.VoiceSnapshot
import com.ansh.ai.data.models.VoiceState
import com.ansh.ai.data.preferences.AnshPreferences
import com.ansh.ai.notifications.NotificationTemplates
import com.ansh.ai.platform.voice.AnshVoiceHub
import kotlin.math.roundToInt

/**
 * Gemini-style translucent bottom-edge assistant overlay invoked when the user
 * long-presses the Android Home button (when ANSH is selected as Default Digital Assistant).
 * Shares `AnshVoiceHub` so expanding to full ANSH preserves live voice & transcript seamlessly.
 */
class AnshAssistActivity : ComponentActivity() {

    private val micLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startListeningNow()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyAnshEdgeToEdge(darkTheme = true)
        super.onCreate(savedInstanceState)

        // Security guard: exported ACTION_ASSIST must never let random apps silently open the mic.
        if (!authorizeAndStart(intent)) {
            finish()
            return
        }

        val prefs = AnshPreferences(this)
        val engine = AnshVoiceHub.getOrCreate(this)
        AnshVoiceHub.attachActivity(this)

        setContent {
            val voiceState by engine.snapshot.collectAsStateWithLifecycle()
            AnshTheme(themeMode = prefs.themeMode, dynamicColor = prefs.dynamicColor) {
                AssistOverlayContent(
                    voiceState = voiceState,
                    onToggleMute = { engine.setMuted(!voiceState.isMuted) },
                    onStop = {
                        engine.stopSession()
                        finish()
                    },
                    onDismiss = {
                        // Closing overlay leaves active background voice + Dynamic Island running smoothly!
                        finish()
                    },
                    onExpand = {
                        val intent = Intent(this, NativeMainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                            putExtra(NotificationTemplates.EXTRA_ROUTE, "voice")
                        }
                        startActivity(intent)
                        finish()
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!authorizeAndStart(intent)) {
            finish()
        }
    }

    private fun authorizeAndStart(incoming: Intent?): Boolean {
        val fromHistory = (incoming?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val internalAllowed = com.jarvis.phone.AnshNativeFacade.consumeInternalAssistLaunch()
        val isAssistIntent = incoming?.action == Intent.ACTION_ASSIST
        incoming?.action = null
        val authorized = !fromHistory && (
            internalAllowed ||
                (isAssistIntent && com.jarvis.phone.AnshNativeFacade.isDefaultAssistantRoleHeld(this))
            )
        if (!authorized) return false
        AnshVoiceHub.attachActivity(this)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startListeningNow()
        } else {
            micLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        return true
    }

    private fun startListeningNow() {
        val prefs = AnshPreferences(this)
        val engine = AnshVoiceHub.getOrCreate(this)
        engine.setMuted(false)
        engine.startLiveSession(prefs.speechLanguage, streamMic = true)
    }

    @Suppress("DEPRECATION")
    override fun finish() {
        super.finish()
        overridePendingTransition(0, android.R.anim.fade_out)
    }
}

@Composable
private fun AssistOverlayContent(
    voiceState: VoiceSnapshot,
    onToggleMute: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
    onExpand: () -> Unit,
) {
    var entered by remember { mutableStateOf(false) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val slideIn by animateFloatAsState(
        targetValue = if (entered) 0f else 420f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "assist_slide",
    )
    LaunchedEffect(Unit) { entered = true }

    val active = voiceState.state == VoiceState.LISTENING ||
        voiceState.state == VoiceState.THINKING ||
        voiceState.state == VoiceState.GENERATING_AUDIO ||
        voiceState.state == VoiceState.SPEAKING

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x66000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = Color(0xF614161B),
            border = BorderStroke(1.dp, Color(0x44F5A623)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .offset { IntOffset(0, (slideIn + dragOffsetY.coerceAtLeast(0f)).roundToInt()) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffsetY > 140f) onDismiss() else dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                        onVerticalDrag = { _, delta ->
                            dragOffsetY = (dragOffsetY + delta).coerceAtLeast(0f)
                        },
                    )
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
            ) {
                // Signature Amber -> Lavender bottom-edge accent glow bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, AnshAmber, AnshLavender, Color.Transparent),
                            ),
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0x44FFFFFF)),
                    )
                    Spacer(Modifier.height(10.dp))

                    // Header row: Logo + status + Expand
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AnshDotMatrixLogo(size = 22.dp)
                            Text(
                                text = "ANSH",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 2.sp,
                                ),
                                color = Color(0xFFF2F3F5),
                            )
                            Text(
                                text = voiceState.state.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = AnshAmber,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFF23262E),
                            modifier = Modifier.size(38.dp),
                        ) {
                            IconButton(onClick = onExpand) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Expand ANSH",
                                    tint = Color(0xFFDCE3EA),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Orb + live transcript
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        AnshVoiceOrb(
                            state = voiceState.state,
                            rmsDb = voiceState.rmsDb,
                            size = 76.dp,
                            onClick = onToggleMute,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val isStreamingUser = voiceState.state == VoiceState.LISTENING && voiceState.partialTranscript.isNotBlank()
                            val isStreamingReply = voiceState.state == VoiceState.SPEAKING && voiceState.lastSpokenReply.isNotBlank()
                            val sourceKey = when {
                                voiceState.state == VoiceState.ERROR -> "err"
                                isStreamingReply -> "reply"
                                isStreamingUser -> "user"
                                voiceState.lastSpokenReply.isNotBlank() -> "reply_done"
                                voiceState.partialTranscript.isNotBlank() -> "user_done"
                                else -> "idle"
                            }
                            val display = when {
                                voiceState.state == VoiceState.ERROR -> voiceState.errorMessage ?: "Voice unavailable"
                                isStreamingReply -> voiceState.lastSpokenReply
                                isStreamingUser -> voiceState.partialTranscript
                                voiceState.lastSpokenReply.isNotBlank() -> voiceState.lastSpokenReply
                                voiceState.partialTranscript.isNotBlank() -> voiceState.partialTranscript
                                else -> "Sun raha hoon… bolo!"
                            }
                            SmoothLiveTranscript(
                                text = display,
                                sourceKey = sourceKey,
                                isStreaming = isStreamingUser || isStreamingReply,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Normal,
                                    lineHeight = 22.sp,
                                ),
                                color = if (voiceState.state == VoiceState.ERROR) AnshError else Color(0xFFF2F3F5),
                                maxHeight = 84.dp,
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    // Action pills: Mute / Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            onClick = onToggleMute,
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF23262E),
                            border = BorderStroke(1.dp, Color(0xFF353841)),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = if (voiceState.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                    contentDescription = null,
                                    tint = Color(0xFFF2F3F5),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (voiceState.isMuted) "Unmute" else "Mute", color = Color(0xFFF2F3F5))
                            }
                        }

                        Surface(
                            onClick = onStop,
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) AnshErrorContainerDark else AnshAmber,
                            border = BorderStroke(1.dp, if (active) AnshErrorBorderDark else Color.Transparent),
                            modifier = Modifier.weight(1f).height(46.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = null,
                                    tint = if (active) AnshError else Color(0xFF101114),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (active) "Stop" else "Close",
                                    color = if (active) AnshError else Color(0xFF101114),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}
