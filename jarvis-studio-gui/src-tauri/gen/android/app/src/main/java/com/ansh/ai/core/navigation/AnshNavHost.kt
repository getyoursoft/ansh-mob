package com.ansh.ai.core.navigation

import android.app.Activity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ansh.ai.core.components.AnshBottomBar
import com.ansh.ai.features.artifacts.ArtifactsScreen
import com.ansh.ai.features.automation.AutomationScreen
import com.ansh.ai.features.chat.ChatScreen
import com.ansh.ai.features.home.HomeScreen
import com.ansh.ai.features.memory.MemoryScreen
import com.ansh.ai.features.routines.RoutinesScreen
import com.ansh.ai.features.settings.SettingsScreen
import com.ansh.ai.features.standby.StandbyScreen
import com.ansh.ai.features.voice.VoiceScreen
import com.ansh.ai.viewmodel.AnshViewModel

@Composable
fun AnshNavHost(
    viewModel: AnshViewModel,
    initialRoute: String?,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenClassic: () -> Unit,
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val activity = LocalContext.current as? Activity

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(initialRoute) {
        if (!initialRoute.isNullOrBlank() && initialRoute != currentRoute) {
            runCatching {
                navController.navigate(AnshDestination.fromRoute(initialRoute).route) {
                    launchSingleTop = true
                }
            }
        }
    }

    val navigateTo: (AnshDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            if (dest in AnshDestination.bottomNav) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                restoreState = true
            }
            launchSingleTop = true
        }
    }

    val showBottomBar = currentRoute in setOf(
        AnshDestination.Home.route,
        AnshDestination.Chat.route,
        AnshDestination.Memory.route,
        AnshDestination.Routines.route,
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                AnshBottomBar(
                    destinations = AnshDestination.bottomNav,
                    currentRoute = currentRoute,
                    onNavigate = navigateTo,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding()),
        ) {
            NavHost(
                navController = navController,
                startDestination = AnshDestination.Home.route,
                enterTransition = { fadeIn() },
                exitTransition = { fadeOut() },
            ) {
                composable(AnshDestination.Home.route) {
                    HomeScreen(
                        uiState = uiState,
                        voiceState = voiceState,
                        onNavigate = navigateTo,
                        onOrbTap = {
                            if (!uiState.permissions.microphone) onRequestMicPermission()
                            else viewModel.toggleVoiceListening()
                        },
                        onQuickTimer = { viewModel.openQuickTimer(15) },
                        onSendPrompt = { viewModel.sendMessage(it) },
                    )
                }
                composable(AnshDestination.Voice.route) {
                    VoiceScreen(
                        uiState = uiState,
                        voiceState = voiceState,
                        onClose = { navController.popBackStack() },
                        onToggleListen = {
                            if (!uiState.permissions.microphone) onRequestMicPermission()
                            else viewModel.toggleVoiceListening()
                        },
                        onInterrupt = viewModel::interruptVoice,
                        onToggleMute = viewModel::toggleMute,
                        onTestVoice = viewModel::testVoice,
                        onSelectLanguage = viewModel::setSpeechLanguage,
                    )
                }
                composable(AnshDestination.Chat.route) {
                    ChatScreen(
                        uiState = uiState,
                        onSend = { viewModel.sendMessage(it) },
                        onClear = viewModel::clearChatHistory,
                        onCopy = viewModel::copyText,
                        onSaveArtifact = viewModel::saveArtifact,
                        onOpenVoice = { navigateTo(AnshDestination.Voice) },
                    )
                }
                composable(AnshDestination.Memory.route) {
                    MemoryScreen(
                        uiState = uiState,
                        onAddMemory = viewModel::addMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                    )
                }
                composable(AnshDestination.Routines.route) {
                    RoutinesScreen(
                        uiState = uiState,
                        onRefresh = { viewModel.refreshSystemState(activity) },
                        onQuickTimer = { viewModel.openQuickTimer(it) },
                        onOpenAlarms = viewModel::openClockAlarms,
                    )
                }
                composable(AnshDestination.Standby.route) {
                    StandbyScreen(
                        uiState = uiState,
                        voiceState = voiceState,
                        onClose = { navController.popBackStack() },
                        onOrbTap = {
                            if (!uiState.permissions.microphone) onRequestMicPermission()
                            else {
                                viewModel.toggleVoiceListening()
                                navigateTo(AnshDestination.Voice)
                            }
                        },
                    )
                }
                composable(AnshDestination.Artifacts.route) {
                    ArtifactsScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onCopy = viewModel::copyText,
                        onShare = viewModel::shareText,
                        onDelete = viewModel::deleteArtifact,
                    )
                }
                composable(AnshDestination.Automation.route) {
                    AutomationScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onRefresh = { viewModel.refreshSystemState(activity) },
                        onEmergencyStop = viewModel::emergencyStop,
                        onToggleIslandPreview = viewModel::toggleDynamicIslandPreview,
                        onStopWakeWord = viewModel::stopWakeWord,
                        onOpenAccessibility = viewModel::openAccessibilitySettings,
                        onOpenOverlay = viewModel::openOverlaySettings,
                        onOpenNotificationListener = viewModel::openNotificationListenerSettings,
                        onOpenClassic = onOpenClassic,
                    )
                }
                composable(AnshDestination.Settings.route) {
                    SettingsScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetDynamicColor = viewModel::setDynamicColor,
                        onSetLanguage = viewModel::setSpeechLanguage,
                        onSetSpeakReplies = viewModel::setSpeakReplies,
                        onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                        onSaveApiKey = viewModel::saveApiKey,
                        onDeleteApiKey = viewModel::deleteApiKey,
                        onTestVoice = viewModel::testVoice,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onRequestMicPermission = onRequestMicPermission,
                        onTestReplyNotification = viewModel::postSampleReplyNotification,
                        onTestProgressNotification = viewModel::postSampleProgressNotification,
                        onCheckUpdates = { viewModel.checkUpdates(activity) },
                        onInstallUpdate = { activity?.let { viewModel.installUpdate(it) } },
                        onOpenAppDetails = viewModel::openAppDetailsSettings,
                        onOpenClassic = onOpenClassic,
                    )
                }
            }
        }
    }
}
