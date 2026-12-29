package com.ansh.ai.core.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.navigation.AnshDestination
import com.ansh.ai.core.theme.AnshSuccess
import com.ansh.ai.data.models.VoiceState
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AnshSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            border = border,
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun AnshSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp),
    )
}

@Composable
fun AnshTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(44.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun AnshBrandPill(
    active: Boolean,
    label: String = "ANSH",
    modifier: Modifier = Modifier,
) {
    val dotColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
fun AnshStatusChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) AnshSuccess.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/**
 * State-driven Compose Canvas voice orb matching ANSH's monochrome + amber visual language.
 * Animates strictly when an active voice session is running and respects OS reduced-motion.
 */
@Composable
fun AnshVoiceOrb(
    state: VoiceState,
    rmsDb: Float,
    size: Dp = 200.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }
    val active = state == VoiceState.LISTENING ||
        state == VoiceState.TRANSCRIBING ||
        state == VoiceState.THINKING ||
        state == VoiceState.GENERATING_AUDIO ||
        state == VoiceState.SPEAKING

    val pulse = if (active && animationsEnabled) {
        val transition = rememberInfiniteTransition(label = "ansh_orb")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (state == VoiceState.THINKING || state == VoiceState.TRANSCRIBING) 1100 else 1500,
                    easing = FastOutSlowInEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "ansh_orb_pulse",
        )
        value
    } else {
        0f
    }

    val accent = when (state) {
        VoiceState.LISTENING, VoiceState.SPEAKING, VoiceState.GENERATING_AUDIO -> MaterialTheme.colorScheme.primary
        VoiceState.THINKING, VoiceState.TRANSCRIBING -> MaterialTheme.colorScheme.secondary
        VoiceState.ERROR -> MaterialTheme.colorScheme.error
        VoiceState.INTERRUPTED -> MaterialTheme.colorScheme.onSurfaceVariant
        VoiceState.IDLE -> MaterialTheme.colorScheme.onSurface
    }
    val coreBg = MaterialTheme.colorScheme.surface
    val ringBase = MaterialTheme.colorScheme.outlineVariant
    val energy = (rmsDb / 10f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .semantics {
                role = Role.Button
                contentDescription = "ANSH Voice Orb: ${state.label}. Tap to ${if (active) "stop" else "talk"}."
            }
            .clickable(onClick = onClick)
            .drawWithCache {
                val center = Offset(this.size.width / 2f, this.size.height / 2f)
                val maxR = this.size.minDimension / 2f
                val sphereR = maxR * 0.62f
                // Cached across frames — zero Brush allocations per 120 Hz draw tick.
                val coreBrush = Brush.radialGradient(
                    colors = listOf(coreBg.copy(alpha = 0.96f), Color(0xFF0A0B0E)),
                    center = Offset(center.x, center.y - sphereR * 0.22f),
                    radius = sphereR * 1.25f,
                )
                onDrawBehind {
                    val outerScale = 0.88f + pulse * 0.08f + energy * 0.04f
                    drawCircle(
                        color = if (active) accent.copy(alpha = 0.22f) else ringBase.copy(alpha = 0.55f),
                        radius = maxR * outerScale,
                        center = center,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = if (active) accent.copy(alpha = 0.36f) else ringBase.copy(alpha = 0.85f),
                        radius = maxR * (0.74f + pulse * 0.04f),
                        center = center,
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                    drawCircle(brush = coreBrush, radius = sphereR, center = center)
                    drawCircle(
                        color = if (active) accent.copy(alpha = 0.68f) else ringBase,
                        radius = sphereR,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                    val bars = 7
                    val barWidth = maxR * 0.036f
                    val gap = maxR * 0.056f
                    val totalWidth = bars * barWidth + (bars - 1) * gap
                    val startX = center.x - totalWidth / 2f
                    for (i in 0 until bars) {
                        val distFromCenter = abs(i - bars / 2).toFloat() / (bars / 2f)
                        val baseFactor = 1f - distFromCenter * 0.68f
                        val animWave = if (active) {
                            val phase = (pulse * Math.PI * 2.0 + i * 0.85)
                            (0.45f + 0.55f * abs(sin(phase)).toFloat()) * (0.75f + energy * 0.65f)
                        } else {
                            0.55f
                        }
                        val barHeight = (sphereR * 0.58f * baseFactor * animWave).coerceAtLeast(barWidth * 1.3f)
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(startX + i * (barWidth + gap), center.y - barHeight / 2f),
                            size = Size(barWidth, barHeight),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {}
}

@Composable
fun AnshBottomBar(
    destinations: List<AnshDestination>,
    currentRoute: String?,
    onNavigate: (AnshDestination) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { dest ->
                val selected = currentRoute == dest.route
                val tint by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "ansh_nav_tint_${dest.route}",
                )
                val bg by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "ansh_nav_bg_${dest.route}",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(bg)
                        .clickable { onNavigate(dest) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun AnshActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.sizeIn(minHeight = 56.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
