package com.ansh.ai.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshBgDark
import com.ansh.ai.core.theme.AnshTextPrimaryDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Lag-free 1.0-second cold-start splash animation (pure logo + expanding hairline ring, no text).
 * Uses GPU-composited `graphicsLayer` + zero allocations per frame.
 */
@Composable
fun AnshSplashScreen(
    onFinished: () -> Unit,
) {
    val logoAlpha = remember { Animatable(0f) }
    val logoScale = remember { Animatable(0.84f) }
    val ringProgress = remember { Animatable(0f) }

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

        Box(
            modifier = Modifier.graphicsLayer {
                alpha = logoAlpha.value
                scaleX = logoScale.value
                scaleY = logoScale.value
            },
        ) {
            AnshDotMatrixLogo(
                size = 80.dp,
                dotColor = AnshTextPrimaryDark,
                apexColor = AnshAmber,
            )
        }
    }
}
