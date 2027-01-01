package com.ansh.ai.core.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.ui.graphics.vector.ImageVector

sealed class AnshDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
) {
    data object Home : AnshDestination("home", "Home", Icons.Rounded.Home)
    data object Voice : AnshDestination("voice", "Voice", Icons.Rounded.GraphicEq)
    data object Chat : AnshDestination("chat", "Chat", Icons.Rounded.ChatBubbleOutline)
    data object Memory : AnshDestination("memory", "Memory", Icons.Rounded.Memory)
    data object Routines : AnshDestination("routines", "Routines", Icons.Rounded.Schedule)
    data object Settings : AnshDestination("settings", "Settings", Icons.Rounded.Settings)
    data object Standby : AnshDestination("standby", "Standby", Icons.Rounded.Nightlight)
    data object Artifacts : AnshDestination("artifacts", "Artifacts", Icons.Rounded.Code)
    data object Automation : AnshDestination("automation", "Control", Icons.Rounded.AutoAwesome)
    data object Camera : AnshDestination("camera", "Camera", Icons.Rounded.CameraAlt)
    data object Diagnostics : AnshDestination("diagnostics", "Diagnostics", Icons.Rounded.Info)
    data object Devices : AnshDestination("devices", "Devices", Icons.Rounded.Devices)
    data object Workspace : AnshDestination("workspace", "Workspace", Icons.Rounded.Widgets)
    data object CommandCenter : AnshDestination("command", "Command", Icons.Rounded.AutoAwesome)
    data object Auth : AnshDestination("auth", "Account", Icons.Rounded.AccountCircle)

    companion object {
        // Lazy breaks the JVM/ART sealed-class <clinit> cycle where accessing `Home.route`
        // triggered `AnshDestination.<clinit>` before `Home.INSTANCE` was assigned, putting
        // `null` at index 0 and crashing `AnshBottomBar` with NPE on cold launch.
        val bottomNav: List<AnshDestination> by lazy {
            listOf(Home, Chat, Voice, Memory, Routines)
        }

        fun fromRoute(route: String?): AnshDestination = when (route) {
            Voice.route -> Voice
            Chat.route -> Chat
            Memory.route -> Memory
            Routines.route -> Routines
            Settings.route -> Settings
            Standby.route -> Standby
            Artifacts.route -> Artifacts
            Automation.route -> Automation
            Camera.route -> Camera
            Diagnostics.route -> Diagnostics
            Devices.route -> Devices
            Workspace.route -> Workspace
            CommandCenter.route -> CommandCenter
            Auth.route -> Auth
            else -> Home
        }
    }
}
