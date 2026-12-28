package com.ansh.ai

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ansh.ai.core.navigation.AnshNavHost
import com.ansh.ai.core.systemui.applyAnshEdgeToEdge
import com.ansh.ai.core.theme.AnshTheme
import com.ansh.ai.notifications.NotificationTemplates
import com.ansh.ai.platform.screen.ScreenShareService
import com.ansh.ai.viewmodel.AnshViewModel
import com.jarvis.phone.AnshNativeFacade

/**
 * Fully native Kotlin + Jetpack Compose + Material 3 host for ANSH 4.0.
 * Extends `FragmentActivity` so AndroidX `BiometricPrompt` works natively.
 * Coexists safely with `MainActivity` (Classic Tauri WebView host).
 */
class NativeMainActivity : FragmentActivity() {
    private val viewModel: AnshViewModel by viewModels()
    private var requestedRoute by mutableStateOf<String?>(null)

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSystemState(this) }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSystemState(this) }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshSystemState(this) }

    private val screenShareLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenShareService.start(this, result.resultCode, data)
        }
        viewModel.refreshSystemState(this)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyAnshEdgeToEdge(darkTheme = true)
        super.onCreate(savedInstanceState)
        AnshNativeFacade.initializeActivity(this)
        requestedRoute = intent?.getStringExtra(NotificationTemplates.EXTRA_ROUTE)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            AnshTheme(
                themeMode = uiState.themeMode,
                dynamicColor = uiState.dynamicColor,
            ) {
                AnshNavHost(
                    viewModel = viewModel,
                    initialRoute = requestedRoute,
                    onRequestMicPermission = {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestCameraPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.openAppDetailsSettings()
                        }
                    },
                    onRequestScreenShare = {
                        val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                        screenShareLauncher.launch(mgr.createScreenCaptureIntent())
                    },
                    onOpenClassic = {
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                            },
                        )
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedRoute = intent.getStringExtra(NotificationTemplates.EXTRA_ROUTE)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemState(this)
    }
}
