package com.ansh.ai.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshBgDark
import com.ansh.ai.core.theme.AnshTextPrimaryDark
import com.ansh.ai.core.theme.AnshTextSecondaryDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lag-free 1.0-second cold-start splash animation.
 * Uses GPU-composited `graphicsLayer` + zero layout thrashing / allocations per frame.
 */
@Composable
fun AnshSplashScreen(
    onFinished: () -> Unit,
) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.84f) }
    val ringProgress = remember { Animatable(0f) }
    val labelAlpha = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, tween(durationMillis = 480, easing = FastOutSlowInEasing))
        }
        launch {
            ringProgress.animateTo(1f, tween(durationMillis = 760, easing = FastOutSlowInEasing))
        }
        launch {
            delay(180L)
            labelAlpha.animateTo(1f, tween(durationMillis = 320, easing = FastOutSlowInEasing))
        }
        delay(1_000L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AnshBgDark),
        contentAlignment = Alignment.Center,
    ) {
        // Subtle expanding hairline ring drawn entirely on GPU layer
        Canvas(
            modifier = Modifier
                .size(220.dp)
                .graphicsLayer {
                    val s = 0.72f + ringProgress.value * 0.28f
                    scaleX = s
                    scaleY = s
                    alpha = (1f - ringProgress.value * 0.65f).coerceIn(0f, 1f)
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            drawCircle(
                color = AnshAmber.copy(alpha = 0.26f),
                radius = size.minDimension * 0.44f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = Color(0xFF2D313B),
                radius = size.minDimension * 0.50f,
                center = center,
                style = Stroke(width = 1.dp.toPx()),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier.graphicsLayer {
                    alpha = logoAlpha.value
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                },
            ) {
                AnshDotMatrixLogo(
                    size = 76.dp,
                    dotColor = AnshTextPrimaryDark,
                    apexColor = AnshAmber,
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = "ANSH",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 5.sp,
                ),
                color = AnshTextPrimaryDark,
                modifier = Modifier.graphicsLayer {
                    alpha = labelAlpha.value
                    translationY = (1f - labelAlpha.value) * 14f
                },
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "GEMINI LIVE ASSISTANT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                ),
                color = AnshTextSecondaryDark,
                modifier = Modifier.graphicsLayer {
                    alpha = labelAlpha.value
                },
            )
        }
    }
}
