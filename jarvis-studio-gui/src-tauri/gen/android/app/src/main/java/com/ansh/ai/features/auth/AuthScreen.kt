package com.ansh.ai.features.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ansh.ai.core.components.AnshDotMatrixLogo
import com.ansh.ai.core.components.AnshKicker
import com.ansh.ai.core.components.AnshSurfaceCard
import com.ansh.ai.core.components.AnshTopBar
import com.ansh.ai.core.theme.AnshAmber
import com.ansh.ai.core.theme.AnshAmberDim
import com.ansh.ai.core.theme.AnshLavender
import com.ansh.ai.core.theme.AnshSuccess
import com.ansh.ai.core.theme.AnshSuccessDim
import com.ansh.ai.data.auth.AuthStatus
import com.ansh.ai.data.auth.AuthUiState

/**
 * Native Jetpack Compose Google OAuth 2.0 screen matching Figma `13` & `13b`.
 * Official Google OAuth 2.0 ONLY — no WhatsApp/SMS OTP, no WebView, no Firebase.
 */
@Composable
fun AuthScreen(
    authState: AuthUiState,
    onBack: (() -> Unit)?,
    onContinueWithGoogle: () -> Unit,
    onRetryRestore: () -> Unit,
    onLogout: () -> Unit,
    onLogoutAll: () -> Unit,
) {
    val context = LocalContext.current
    val openUrl: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .displayCutoutPadding(),
    ) {
        val signedIn = authState.status == AuthStatus.SIGNED_IN && authState.user != null
        AnshTopBar(
            title = if (signedIn) "Account" else "",
            subtitle = if (signedIn) "Manage your profile and what syncs." else null,
            breadcrumb = if (onBack != null || signedIn) "ACCOUNT" else "SIGN IN",
            onBack = onBack,
        )

        AnimatedContent(
            targetState = authState.status,
            label = "ansh_auth_transition",
            modifier = Modifier.weight(1f),
        ) { status ->
            if (status == AuthStatus.SIGNED_IN && authState.user != null) {
                val user = authState.user
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AnshKicker("GOOGLE ACCOUNT")

                    // Profile hero card matching Figma 13b
                    AnshSurfaceCard(contentPadding = 24.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(86.dp)
                                    .clip(CircleShape)
                                    .background(AnshAmberDim),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = user.displayName.firstOrNull()?.uppercase() ?: "A",
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = AnshAmber,
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = user.displayName,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            if (!user.email.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AnshSuccessDim,
                                border = BorderStroke(1.dp, AnshSuccess.copy(alpha = 0.25f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = AnshSuccess, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = if (user.emailVerified) "SIGNED IN" else "CONNECTED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                            letterSpacing = 1.2.sp,
                                        ),
                                        color = AnshSuccess,
                                    )
                                }
                            }
                        }
                    }

                    // Google connected row
                    AnshSurfaceCard(
                        onClick = { openUrl("https://myaccount.google.com/") },
                        contentPadding = 16.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            GoogleMark(size = 22.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Google connected",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    "Manage your Google account",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Sync status card
                    AnshSurfaceCard(contentPadding = 18.dp) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = AnshLavender,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Sync status",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Keystore session encrypted with AES-256-GCM and rotating refresh tokens.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF121418),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = "ID  ·  ${user.id.take(16)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.sp,
                                ),
                                color = AnshSuccess,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Surface(
                        onClick = onLogout,
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Sign out",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    TextButton(
                        onClick = onLogoutAll,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            "Sign out from all devices",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                // Signed-out layout matching Figma 13
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    Spacer(Modifier.height(20.dp))

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.size(104.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AnshDotMatrixLogo(size = 48.dp)
                            }
                        }
                        Spacer(Modifier.height(24.dp))
                        AnshKicker("ANSH   /   ACCOUNT")
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Make it yours.",
                            fontSize = 40.sp,
                            lineHeight = 44.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-1).sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Sign in to keep your notes and routines\nconnected to your Google account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    Spacer(Modifier.height(36.dp))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (!authState.isConfigured) {
                            AnshSurfaceCard(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Text(
                                    text = "Backend configuration needed",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AnshAmber,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Pass ANSH_AUTH_BASE_URL and ANSH_GOOGLE_WEB_CLIENT_ID at build time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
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
                        }

                        val busy = status == AuthStatus.SIGNING_IN || status == AuthStatus.RESTORING
                        Surface(
                            onClick = onContinueWithGoogle,
                            enabled = !busy && authState.isConfigured,
                            shape = RoundedCornerShape(999.dp),
                            color = if (!busy && authState.isConfigured) Color.White else Color(0xFFCCCCCC),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .semantics { contentDescription = "Continue with Google" },
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color(0xFF121317),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (status == AuthStatus.RESTORING) "Restoring session..." else "Signing in...",
                                        color = Color(0xFF121317),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                    )
                                } else {
                                    GoogleMark(size = 18.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "Continue with Google",
                                        color = Color(0xFF121317),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Medium,
                                        ),
                                    )
                                }
                            }
                        }

                        if (status == AuthStatus.ERROR && authState.user != null) {
                            TextButton(onClick = onRetryRestore) {
                                Text("Retry session restore", color = AnshAmber)
                            }
                        }

                        AnshSurfaceCard(contentPadding = 16.dp) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = AnshLavender,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    "You're in control",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Chats stay local on this device. Voice audio streams directly to Gemini Live using your Keystore key.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp, bottom = 6.dp),
                        ) {
                            Text(
                                text = "PRIVACY POLICY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { openUrl("https://ansh-ai.page.gd/privacy.html") },
                            )
                            Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "TERMS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { openUrl("https://ansh-ai.page.gd/terms.html") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleMark(size: Dp) {
    Canvas(modifier = Modifier.size(size)) {
        val stroke = Stroke(width = this.size.minDimension * 0.22f, cap = StrokeCap.Butt)
        val inset = stroke.width / 2f
        val arcSize = Size(this.size.width - stroke.width, this.size.height - stroke.width)
        val topLeft = Offset(inset, inset)
        // Blue, Green, Yellow, Red arcs
        drawArc(Color(0xFF4285F4), -35f, 95f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFF34A853), 60f, 100f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFFFBBC05), 160f, 70f, false, topLeft, arcSize, style = stroke)
        drawArc(Color(0xFFEA4335), 230f, 95f, false, topLeft, arcSize, style = stroke)
        // Crossbar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.50f, this.size.height * 0.50f),
            end = Offset(this.size.width * 0.94f, this.size.height * 0.50f),
            strokeWidth = stroke.width,
        )
    }
}
