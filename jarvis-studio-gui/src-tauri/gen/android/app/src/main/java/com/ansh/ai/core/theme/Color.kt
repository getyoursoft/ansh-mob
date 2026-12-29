package com.ansh.ai.core.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// ANSH 4.0 Native Design Tokens
val AnshBgDark = Color(0xFF101114)
val AnshSurfaceDark = Color(0xFF1A1C21)
val AnshSurfaceElevatedDark = Color(0xFF292C33)
val AnshAmber = Color(0xFFF5A623)
val AnshAmberDim = Color(0xFF3A2B11)
val AnshLavender = Color(0xFFB9A7FF)
val AnshLavenderDim = Color(0xFF2A2540)
val AnshTextPrimaryDark = Color(0xFFDCE3EA)
val AnshTextSecondaryDark = Color(0xFFA7A9B0)
val AnshOutlineDark = Color(0xFF353841)

// Semantic colors
val AnshSuccess = Color(0xFF34C77B)
val AnshWarning = Color(0xFFF5A623)
val AnshError = Color(0xFFFF6B6B)
val AnshErrorContainerDark = Color(0xFF3B1A1D)

// High-contrast light palette fallback (when user picks Light + custom ANSH colors)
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
    onPrimaryContainer = Color(0xFFFFDFA6),
    secondary = AnshLavender,
    onSecondary = Color(0xFF191130),
    secondaryContainer = AnshLavenderDim,
    onSecondaryContainer = Color(0xFFE7DFFF),
    tertiary = AnshSuccess,
    onTertiary = Color(0xFF062113),
    background = AnshBgDark,
    onBackground = AnshTextPrimaryDark,
    surface = AnshSurfaceDark,
    onSurface = AnshTextPrimaryDark,
    surfaceVariant = AnshSurfaceElevatedDark,
    onSurfaceVariant = AnshTextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0B0C0F),
    surfaceContainerLow = Color(0xFF14161A),
    surfaceContainer = AnshSurfaceDark,
    surfaceContainerHigh = Color(0xFF21242B),
    surfaceContainerHighest = AnshSurfaceElevatedDark,
    outline = AnshOutlineDark,
    outlineVariant = Color(0xFF262931),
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
