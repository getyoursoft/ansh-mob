package com.ansh.ai

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ansh.ai.core.navigation.AnshNavHost
import com.ansh.ai.core.systemui.applyAnshEdgeToEdge
import com.ansh.ai.core.theme.AnshTheme
import com.ansh.ai.notifications.NotificationTemplates
import com.ansh.ai.viewmodel.AnshViewModel
import com.jarvis.phone.AnshNativeFacade

/**
 * Fully native Kotlin + Jetpack Compose + Material 3 host for ANSH 4.0.
 * Coexists safely with `MainActivity` (Classic Tauri WebView host) while the remaining
 * TypeScript tool/agent modules are ported to Kotlin in Phase 3.
 */
class NativeMainActivity : ComponentActivity() {
    private val viewModel: AnshViewModel by viewModels()
    private var requestedRoute by mutableStateOf<String?>(null)

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.refreshSystemState(this)
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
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
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.openAppDetailsSettings()
                        }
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
