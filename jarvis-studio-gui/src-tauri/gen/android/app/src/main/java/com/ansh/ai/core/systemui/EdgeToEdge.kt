package com.ansh.ai.core.systemui

import android.graphics.Color
import android.os.Build
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge

/**
 * Configures true modern Android edge-to-edge rendering:
 * - Transparent status bar & transparent gesture navigation bar.
 * - Icon contrast matched strictly to [darkTheme].
 * - Display cutout short-edges support on Android 9+.
 * - Disables contrast scrim on Android 10+ gesture navigation so ANSH surface extends cleanly.
 */
fun ComponentActivity.applyAnshEdgeToEdge(darkTheme: Boolean) {
    val barStyle = if (darkTheme) {
        SystemBarStyle.dark(Color.TRANSPARENT)
    } else {
        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    }
    enableEdgeToEdge(
        statusBarStyle = barStyle,
        navigationBarStyle = barStyle,
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isNavigationBarContrastEnforced = false
        window.isStatusBarContrastEnforced = false
    }
}
