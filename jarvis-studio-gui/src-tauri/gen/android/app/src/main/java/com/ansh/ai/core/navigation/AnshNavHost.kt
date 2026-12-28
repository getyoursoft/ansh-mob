package com.ansh.ai.core.navigation

import android.app.Activity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ansh.ai.core.components.AnshBottomBar
import com.ansh.ai.features.artifacts.ArtifactsScreen
import com.ansh.ai.features.auth.AuthScreen
import com.ansh.ai.features.automation.AutomationScreen
import com.ansh.ai.features.camera.CameraAssistantScreen
import com.ansh.ai.features.chat.ChatScreen
import com.ansh.ai.features.diagnostics.DeviceDiagnosticsScreen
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
    onRequestCameraPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestScreenShare: () -> Unit,
    onOpenClassic: () -> Unit,
) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val screenShareState by viewModel.screenShareState.collectAsStateWithLifecycle()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val activity = LocalContext.current as? Activity
    val fragmentActivity = activity as? FragmentActivity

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
                composable(AnshDestination.Camera.route) {
                    CameraAssistantScreen(
                        uiState = uiState,
                        onBack = { navController.popBackStack() },
                        onRequestCameraPermission = onRequestCameraPermission,
                        onAnalyzeBitmap = viewModel::analyzeCameraBitmap,
                    )
                }
                composable(AnshDestination.Diagnostics.route) {
                    DeviceDiagnosticsScreen(
                        uiState = uiState,
                        voiceState = voiceState,
                        onBack = { navController.popBackStack() },
                        onRefresh = { viewModel.refreshSystemState(activity) },
                        onTestVoice = viewModel::testVoice,
                        onTestBiometric = { viewModel.testBiometric(fragmentActivity) },
                    )
                }
                composable(AnshDestination.Automation.route) {
                    AutomationScreen(
                        uiState = uiState,
                        screenShareState = screenShareState,
                        onBack = { navController.popBackStack() },
                        onRefresh = { viewModel.refreshSystemState(activity) },
                        onEmergencyStop = viewModel::emergencyStop,
                        onToggleIslandPreview = viewModel::toggleDynamicIslandPreview,
                        onRequestScreenShare = onRequestScreenShare,
                        onAnalyzeScreen = viewModel::analyzeSharedScreen,
                        onStopScreenShare = viewModel::stopScreenSharing,
                        onOpenCamera = { navigateTo(AnshDestination.Camera) },
                        onReadAccessibleSummary = viewModel::readAccessibleScreenSummary,
                        onRunTool = { toolId -> viewModel.requestToolExecution(activity, toolId) },
                        onStopWakeWord = viewModel::stopWakeWord,
                        onOpenAccessibility = viewModel::openAccessibilitySettings,
                        onOpenOverlay = viewModel::openOverlaySettings,
                        onOpenNotificationListener = viewModel::openNotificationListenerSettings,
                        onOpenClassic = onOpenClassic,
                    )
                }
                composable(AnshDestination.Auth.route) {
                    AuthScreen(
                        authState = authState,
                        onBack = { navController.popBackStack() },
                        onContinueWithGoogle = { viewModel.signInWithGoogle(activity) },
                        onRetryRestore = viewModel::restoreAuthSession,
                        onLogout = { viewModel.logout(activity) },
                        onLogoutAll = { viewModel.logoutAll(activity) },
                    )
                }
                composable(AnshDestination.Settings.route) {
                    SettingsScreen(
                        uiState = uiState,
                        authState = authState,
                        onBack = { navController.popBackStack() },
                        onOpenAccount = { navigateTo(AnshDestination.Auth) },
                        onSetThemeMode = viewModel::setThemeMode,
                        onSetDynamicColor = viewModel::setDynamicColor,
                        onSetLanguage = viewModel::setSpeechLanguage,
                        onSetSttProvider = viewModel::setSttProvider,
                        onSetSpeakReplies = viewModel::setSpeakReplies,
                        onSetNotificationsEnabled = viewModel::setNotificationsEnabled,
                        onSetBiometricLock = viewModel::setBiometricLockEnabled,
                        onSaveApiKey = viewModel::saveApiKey,
                        onDeleteApiKey = viewModel::deleteApiKey,
                        onTestVoice = viewModel::testVoice,
                        onTestBiometric = { viewModel.testBiometric(fragmentActivity) },
                        onOpenDiagnostics = { navigateTo(AnshDestination.Diagnostics) },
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

    // Permission-aware confirmation dialog for Medium / High risk device actions
    uiState.pendingConfirmation?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissToolConfirmation,
            title = { Text("${pending.title} (${pending.risk.label})") },
            text = { Text(pending.description + if (pending.requiresBiometric) "\n\nBiometric verification required." else "") },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmPendingTool(fragmentActivity) }) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissToolConfirmation) {
                    Text("Cancel")
                }
            },
        )
    }
}
