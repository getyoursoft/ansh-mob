package com.ansh.ai.core.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// ANSH Figma Design System Tokens (exact match to exported PNGs)
val AnshBgDark = Color(0xFF101114)
val AnshOledBlack = Color(0xFF000000)
val AnshSurfaceDark = Color(0xFF16181D)
val AnshSurfaceCardDark = Color(0xFF1A1C21)
val AnshSurfaceElevatedDark = Color(0xFF23262E)
val AnshSurfaceHighestDark = Color(0xFF292C33)
val AnshAmber = Color(0xFFF5A623)
val AnshAmberDim = Color(0xFF3A2B11)
val AnshAmberBorder = Color(0xFF6B4C16)
val AnshLavender = Color(0xFFB9A7FF)
val AnshLavenderDim = Color(0xFF2A2540)
val AnshTextPrimaryDark = Color(0xFFDCE3EA)
val AnshTextSecondaryDark = Color(0xFF8F96A3)
val AnshOutlineDark = Color(0xFF353841)
val AnshOutlineSubtleDark = Color(0xFF262A33)

// Semantic colors
val AnshSuccess = Color(0xFF34C77B)
val AnshSuccessDim = Color(0xFF142D22)
val AnshWarning = Color(0xFFF5A623)
val AnshError = Color(0xFFFF6B6B)
val AnshErrorContainerDark = Color(0xFF3B1A1D)
val AnshErrorBorderDark = Color(0xFF6D2C31)

// High-contrast light palette fallback
val AnshBgLight = Color(0xFFF6F6F8)
val AnshSurfaceLight = Color(0xFFFFFFFF)
val AnshSurfaceElevatedLight = Color(0xFFECEDF1)
val AnshAmberLight = Color(0xFFB86E00)
val AnshLavenderLight = Color(0xFF5D46B8)
val AnshTextPrimaryLight = Color(0xFF121317)
val AnshTextSecondaryLight = Color(0xFF565A66)
val AnshOutlineLight = Color(0xFFD5D7DF)

val AnshDarkColorScheme = darkColorScheme(
    primary = AnshAmber,
    onPrimary = Color(0xFF161106),
    primaryContainer = AnshAmberDim,
    onPrimaryContainer = Color(0xFFFFD58A),
    secondary = AnshLavender,
    onSecondary = Color(0xFF191130),
    secondaryContainer = AnshLavenderDim,
    onSecondaryContainer = Color(0xFFE7DFFF),
    tertiary = AnshSuccess,
    onTertiary = Color(0xFF062113),
    background = AnshBgDark,
    onBackground = AnshTextPrimaryDark,
    surface = AnshSurfaceCardDark,
    onSurface = AnshTextPrimaryDark,
    surfaceVariant = AnshSurfaceElevatedDark,
    onSurfaceVariant = AnshTextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0B0C0F),
    surfaceContainerLow = Color(0xFF131519),
    surfaceContainer = AnshSurfaceCardDark,
    surfaceContainerHigh = AnshSurfaceElevatedDark,
    surfaceContainerHighest = AnshSurfaceHighestDark,
    outline = AnshOutlineDark,
    outlineVariant = AnshOutlineSubtleDark,
    error = AnshError,
    onError = Color(0xFF26090B),
    errorContainer = AnshErrorContainerDark,
    onErrorContainer = Color(0xFFFFD1D1),
)

val AnshLightColorScheme = lightColorScheme(
    primary = AnshAmberLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE6B8),
    onPrimaryContainer = Color(0xFF2C1800),
    secondary = AnshLavenderLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBE4FF),
    onSecondaryContainer = Color(0xFF1D1047),
    tertiary = Color(0xFF147A46),
    onTertiary = Color.White,
    background = AnshBgLight,
    onBackground = AnshTextPrimaryLight,
    surface = AnshSurfaceLight,
    onSurface = AnshTextPrimaryLight,
    surfaceVariant = AnshSurfaceElevatedLight,
    onSurfaceVariant = AnshTextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F4F7),
    surfaceContainer = AnshSurfaceElevatedLight,
    surfaceContainerHigh = Color(0xFFE4E6EC),
    surfaceContainerHighest = Color(0xFFDCDEE6),
    outline = AnshOutlineLight,
    outlineVariant = Color(0xFFE4E6EC),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFF410E0B),
)
