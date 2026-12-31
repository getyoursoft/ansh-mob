package com.ansh.ai.core.components

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.navigation.AnshDestination
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshSuccess
import com.ansh.ai.core.theme.AnshSuccessDim
import com.ansh.ai.data.models.VoiceState
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.delay

// Dot-matrix "A" coordinates normalized to [0..1] (apex dot rendered in ANSH amber).
private val LOGO_DOTS_WHITE = listOf(
    0.38f to 0.25f, 0.62f to 0.25f,
    0.29f to 0.42f, 0.71f to 0.42f,
    0.21f to 0.59f, 0.36f to 0.59f, 0.50f to 0.59f, 0.64f to 0.59f, 0.79f to 0.59f,
    0.16f to 0.75f, 0.84f to 0.75f,
    0.12f to 0.90f, 0.88f to 0.90f,
)

@Composable
fun AnshDotMatrixLogo(
    size: Dp = 26.dp,
    dotColor: Color = MaterialTheme.colorScheme.onBackground,
    apexColor: Color = AnshAmber,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.068f
        drawCircle(
            color = apexColor,
            radius = r * 1.05f,
            center = Offset(this.size.width * 0.50f, this.size.height * 0.10f),
        )
        LOGO_DOTS_WHITE.forEach { (nx, ny) ->
            drawCircle(
                color = dotColor,
                radius = r,
                center = Offset(this.size.width * nx, this.size.height * ny),
            )
        }
    }
}

@Composable
fun AnshBrandHeader(
    centerBadge: String? = null,
    centerBadgeActive: Boolean = false,
    onCenterBadgeClick: (() -> Unit)? = null,
    showLogo: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showLogo) {
                AnshDotMatrixLogo(size = 24.dp)
            }
            Text(
                text = "ANSH",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.6.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (!centerBadge.isNullOrBlank()) {
            if (onCenterBadgeClick != null) {
                Surface(
                    onClick = onCenterBadgeClick,
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Text(
                        text = centerBadge.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                        ),
                        color = if (centerBadgeActive) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            } else {
                Text(
                    text = centerBadge.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp,
                    ),
                    color = if (centerBadgeActive) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (trailing != null) {
            trailing()
        } else {
            Spacer(Modifier.size(44.dp))
        }
    }
}

@Composable
fun AnshKicker(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.4.sp,
            fontWeight = FontWeight.Medium,
        ),
        color = color,
        modifier = modifier,
    )
}

@Composable
fun AnshIconBadge(
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun AnshSurfaceCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    tonalElevation: Dp = 1.dp,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val border = BorderStroke(1.dp, borderColor)
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            tonalElevation = tonalElevation,
            border = border,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = shape,
            color = containerColor,
            tonalElevation = tonalElevation,
            border = border,
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun AnshSectionLabel(
    text: String,
    trailing: String? = null,
    trailingColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.1.sp,
                ),
                color = trailingColor,
            )
        }
    }
}

@Composable
fun AnshTopBar(
    title: String,
    subtitle: String? = null,
    breadcrumb: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .displayCutoutPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        if (onBack != null || !breadcrumb.isNullOrBlank() || trailing != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                if (onBack != null) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.size(48.dp),
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }

                if (trailing != null) {
                    trailing()
                } else if (!breadcrumb.isNullOrBlank()) {
                    Text(
                        text = breadcrumb.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.4.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.displaySmall.copy(
                fontSize = 32.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.6).sp,
                fontWeight = FontWeight.Normal,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun AnshBrandPill(
    active: Boolean,
    label: String = "ANSH",
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = if (active) AnshSuccessDim else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (active) AnshSuccess.copy(alpha = 0.25f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.2.sp,
            ),
            color = if (active) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun AnshStatusChip(
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = if (active) AnshSuccessDim else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) AnshSuccess else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.9.sp,
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

/**
 * Pixel-faithful Compose Canvas Voice Orb matching `Voice Orb.png`:
 * 3 delicate concentric rings + 4 cardinal dots (apex dot colored) + matte dark sphere
 * + 7 symmetrical rounded waveform bars. Cached geometry, zero per-frame allocations.
 */
@Composable
fun AnshVoiceOrb(
    state: VoiceState,
    rmsDb: Float,
    size: Dp = 220.dp,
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
                    durationMillis = if (state == VoiceState.THINKING || state == VoiceState.TRANSCRIBING) 1100 else 1450,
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
        VoiceState.IDLE -> Color(0xFFF5F7FA)
    }
    val sphereColor = Color(0xFF171A20)
    val baseRing = Color(0xFF2D313B)
    val mutedDot = Color(0xFF5A616E)
    val rawEnergy = (rmsDb / 10f).coerceIn(0f, 1f)
    val energy by animateFloatAsState(
        targetValue = if (active) rawEnergy else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "ansh_orb_energy",
    )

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
                val outerR = maxR * 0.96f
                val midR = maxR * 0.84f
                val innerR = maxR * 0.73f
                val sphereR = maxR * 0.62f
                val strokeW = 1.dp.toPx()
                val dotR = 2.3.dp.toPx()
                val barCount = 7
                val barWidth = maxR * 0.042f
                val barGap = maxR * 0.044f
                val totalW = barCount * barWidth + (barCount - 1) * barGap
                val startX = center.x - totalW / 2f
                val heights = floatArrayOf(0.22f, 0.36f, 0.58f, 0.76f, 0.54f, 0.34f, 0.19f)

                onDrawBehind {
                    val ringTint = if (active) accent.copy(alpha = 0.44f + pulse * 0.22f) else baseRing
                    val midTint = if (active) accent.copy(alpha = 0.34f + pulse * 0.18f) else baseRing.copy(alpha = 0.86f)
                    val innerTint = if (active) accent.copy(alpha = 0.24f + pulse * 0.14f) else baseRing.copy(alpha = 0.62f)
                    val breath = if (active) pulse * maxR * 0.022f + energy * maxR * 0.024f else 0f

                    // 3 delicate concentric rings matching `Voice Orb.png`
                    drawCircle(
                        color = ringTint,
                        radius = outerR - breath * 0.18f,
                        center = center,
                        style = Stroke(width = strokeW),
                    )
                    drawCircle(
                        color = midTint,
                        radius = midR + breath * 0.32f,
                        center = center,
                        style = Stroke(width = strokeW),
                    )
                    drawCircle(
                        color = innerTint,
                        radius = innerR + breath * 0.46f,
                        center = center,
                        style = Stroke(width = strokeW * 0.9f),
                    )

                    // 4 subtle cardinal dots on the middle ring (top dot matches state accent)
                    drawCircle(
                        color = if (active) accent else Color(0xFFDCE3EA),
                        radius = dotR,
                        center = Offset(center.x, center.y - midR - breath * 0.32f),
                    )
                    drawCircle(color = mutedDot, radius = dotR * 0.82f, center = Offset(center.x, center.y + midR + breath * 0.32f))
                    drawCircle(color = mutedDot, radius = dotR * 0.82f, center = Offset(center.x - midR - breath * 0.32f, center.y))
                    drawCircle(color = mutedDot, radius = dotR * 0.82f, center = Offset(center.x + midR + breath * 0.32f, center.y))

                    // Matte dark core sphere
                    drawCircle(color = sphereColor, radius = sphereR, center = center)
                    drawCircle(
                        color = if (active) accent.copy(alpha = 0.60f) else Color(0xFF393E4A),
                        radius = sphereR,
                        center = center,
                        style = Stroke(width = strokeW),
                    )

                    // 7 symmetrical vertical rounded waveform bars
                    for (i in 0 until barCount) {
                        val anim = if (active) {
                            val phase = pulse * Math.PI * 2.0 + i * 0.88
                            (0.54f + 0.46f * abs(sin(phase)).toFloat()) * (0.86f + energy * 0.58f)
                        } else {
                            1f
                        }
                        val h = (sphereR * heights[i] * anim).coerceAtLeast(barWidth * 1.4f)
                        drawRoundRect(
                            color = accent,
                            topLeft = Offset(startX + i * (barWidth + barGap), center.y - h / 2f),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {}
}

/**
 * Liquid-smooth streaming transcript viewer:
 * - Frame-paced character reveal with adaptive catch-up (never lags behind speech)
 * - Auto-scrolls smoothly to the latest spoken words (never cuts off the end with `...`)
 * - Gentle crossfade when speaker/mode changes + subtle blinking Amber caret while live
 */
@Composable
fun SmoothLiveTranscript(
    text: String,
    sourceKey: String,
    isStreaming: Boolean,
    style: TextStyle,
    color: Color,
    maxHeight: Dp = 96.dp,
    caretColor: Color = AnshAmber,
    modifier: Modifier = Modifier,
) {
    val cleanTarget = remember(text) { text.replace(Regex("\\s+"), " ").trim() }
    var shown by remember(sourceKey) { mutableStateOf(if (isStreaming) "" else cleanTarget) }
    val scrollState = rememberScrollState()

    LaunchedEffect(cleanTarget, sourceKey, isStreaming) {
        if (!isStreaming) {
            shown = cleanTarget
            return@LaunchedEffect
        }
        // If text was replaced (shorter or unrelated prefix), reset smoothly to the new stream.
        if (!cleanTarget.startsWith(shown)) {
            shown = if (cleanTarget.length <= 24) cleanTarget else cleanTarget.take(12)
        }
        while (shown.length < cleanTarget.length) {
            val remaining = cleanTarget.length - shown.length
            val step = when {
                remaining > 80 -> 8
                remaining > 40 -> 4
                remaining > 18 -> 2
                else -> 1
            }
            val nextLen = (shown.length + step).coerceAtMost(cleanTarget.length)
            shown = cleanTarget.substring(0, nextLen)
            delay(14L)
        }
    }

    LaunchedEffect(shown.length) {
        if (scrollState.maxValue > 0) {
            scrollState.animateScrollTo(
                scrollState.maxValue,
                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
            )
        }
    }

    val caretAlpha = if (isStreaming) {
        val transition = rememberInfiniteTransition(label = "transcript_caret")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "caret_alpha",
        )
        a
    } else {
        0f
    }

    AnimatedContent(
        targetState = sourceKey to isStreaming,
        contentKey = { it.first },
        transitionSpec = {
            fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(120))
        },
        label = "transcript_speaker",
        modifier = modifier,
    ) { (activeKey, streamingNow) ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .sizeIn(maxHeight = maxHeight)
                .verticalScroll(scrollState),
        ) {
            val display = if (streamingNow && activeKey == sourceKey) {
                buildAnnotatedString {
                    append(shown)
                    withStyle(SpanStyle(color = caretColor.copy(alpha = caretAlpha))) {
                        append(" ▍")
                    }
                }
            } else {
                buildAnnotatedString { append(if (activeKey == sourceKey) cleanTarget else shown) }
            }
            Text(
                text = display,
                style = style,
                color = color,
            )
        }
    }
}

/**
 * Figma-matched bottom navigation bar:
 * Compact pill (`58dp x 32dp`) wraps ONLY the active icon in `#3A2B11` with `#F5A623` tint.
 */
@Composable
fun AnshBottomBar(
    destinations: List<AnshDestination>,
    currentRoute: String?,
    onNavigate: (AnshDestination) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF121418)),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp),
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
                val pillBg by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "ansh_nav_bg_${dest.route}",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .sizeIn(minHeight = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onNavigate(dest) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(pillBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = dest.icon,
                            contentDescription = dest.label,
                            tint = tint,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = dest.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 0.2.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Adaptive Material 3 navigation rail used on tablets, foldables & landscape (`>= 600dp`). */
@Composable
fun AnshNavigationRail(
    destinations: List<AnshDestination>,
    currentRoute: String?,
    onNavigate: (AnshDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationRail(
        modifier = modifier.statusBarsPadding().navigationBarsPadding(),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        header = {
            Spacer(Modifier.height(10.dp))
            AnshDotMatrixLogo(size = 24.dp)
            Spacer(Modifier.height(10.dp))
        },
    ) {
        destinations.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                icon = { Icon(imageVector = dest.icon, contentDescription = dest.label) },
                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

@Composable
fun AnshActionTile(
    icon: ImageVector,
    label: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.sizeIn(minHeight = 58.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AnshIconBadge(icon = icon, size = 34.dp, iconSize = 18.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
