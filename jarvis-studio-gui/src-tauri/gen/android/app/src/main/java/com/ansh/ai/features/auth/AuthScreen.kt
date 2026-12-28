package com.ansh.ai.features.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ansh.ai.core.components.AnshStatusChip
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.data.auth.AuthStatus
import com.ansh.ai.data.auth.AuthUiState

/**
 * Native Jetpack Compose Material 3 Expressive Google OAuth 2.0 screen.
 * Supports Continue with Google ONLY — no WhatsApp/SMS OTP, no WebView, no Firebase.
 */
@Composable
fun AuthScreen(
    authState: AuthUiState,
    onBack: () -> Unit,
    onContinueWithGoogle: () -> Unit,
    onRetryRestore: () -> Unit,
    onLogout: () -> Unit,
    onLogoutAll: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .displayCutoutPadding(),
    ) {
        AnshTopBar(
            title = "Account",
            subtitle = "Google OAuth 2.0",
            onBack = onBack,
        )

        AnimatedContent(
            targetState = authState.status,
            label = "ansh_auth_transition",
            modifier = Modifier.weight(1f),
        ) { status ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (status == AuthStatus.SIGNED_IN && authState.user != null) {
                    val user = authState.user
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Verified Google account",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (!user.email.isNullOrBlank()) {
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    AnshStatusChip(
                        label = if (user.emailVerified) "Google Verified" else "Google Connected",
                        active = user.emailVerified,
                    )

                    Spacer(Modifier.height(22.dp))
                    AnshSurfaceCard {
                        Text(
                            text = "ANSH Account ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = user.id,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Session tokens are encrypted in Android Keystore (AES-256-GCM) with rotating refresh tokens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onLogout,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Sign out")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onLogoutAll,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Text("Sign out from all devices")
                    }
                } else {
                    AnshDotMatrixEmblem(modifier = Modifier.size(72.dp))
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Sign in to ANSH",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Use your official Google account for secure, passwordless session sync.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(28.dp))

                    if (!authState.isConfigured) {
                        AnshSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(
                                text = "Backend configuration needed",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Deploy ansh-auth-backend to Vercel and pass ANSH_AUTH_BASE_URL (https://...) and ANSH_GOOGLE_WEB_CLIENT_ID at build time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    if (!authState.errorMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = authState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    val busy = status == AuthStatus.SIGNING_IN || status == AuthStatus.RESTORING
                    Button(
                        onClick = onContinueWithGoogle,
                        enabled = !busy && authState.isConfigured,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .semantics { contentDescription = "Continue with Google" },
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(if (status == AuthStatus.RESTORING) "Restoring session..." else "Signing in...")
                        } else {
                            Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Continue with Google",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }

                    if (status == AuthStatus.ERROR && authState.user != null) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onRetryRestore,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Retry session restore")
                        }
                    }

                    Spacer(Modifier.height(28.dp))
                    Text(
                        text = "ANSH verifies your Google ID token on its secure backend using Google's public keys. No passwords or Google client secrets are stored on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://ansh-ai.page.gd/")),
                                )
                            }
                        },
                    ) {
                        Text("Privacy & Website", color = MaterialTheme.colorScheme.secondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun AnshDotMatrixEmblem(modifier: Modifier = Modifier) {
    val dotColor = MaterialTheme.colorScheme.onBackground
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = size.minDimension / 9f
            val r = step * 0.30f
            val rows = listOf(
                listOf(4),
                listOf(3, 5),
                listOf(2, 6),
                listOf(1, 2, 3, 4, 5, 6, 7),
                listOf(1, 7),
                listOf(0, 8),
            )
            rows.forEachIndexed { rowIdx, cols ->
                val y = step * (1.8f + rowIdx)
                cols.forEach { col ->
                    val x = step * (0.5f + col)
                    drawCircle(
                        color = if (rowIdx == 0) accent else dotColor,
                        radius = if (rowIdx == 0) r * 1.15f else r,
                        center = Offset(x, y),
                    )
                }
            }
        }
    }
}
