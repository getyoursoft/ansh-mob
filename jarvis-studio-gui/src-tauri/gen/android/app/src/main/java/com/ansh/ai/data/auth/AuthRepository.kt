package com.ansh.ai.data.auth

import android.app.Activity
import android.content.Context
import android.os.Build
import com.ansh.ai.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Coordinates official Google OAuth 2.0 (Credential Manager), server-side verification
 * against the Vercel PostgreSQL backend, and persistent Android Keystore session state.
 *
 * Persistence guarantee:
 * - Once signed in, the verified ANSH session lives encrypted in Android Keystore.
 * - App launches enter `SIGNED_IN` immediately with zero login flash.
 * - Background `restoreSession()` is serialized with a `Mutex` so two refreshes can never
 *   race and accidentally trip backend reuse detection.
 * - Offline / timeout / 5xx / 429 NEVER logs the user out — only explicit Sign out or an
 *   explicit HTTP 401/403 from `/refresh` clears the local session.
 */
class AuthRepository(context: Context) {
    private val store = AuthSessionStore(context)
    private val google = GoogleAuthProvider(BuildConfig.ANSH_GOOGLE_WEB_CLIENT_ID)
    private val api = AuthApiClient(BuildConfig.ANSH_AUTH_BASE_URL)
    private val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80)
    private val restoreMutex = Mutex()

    private val configured: Boolean = google.isConfigured() && api.isConfigured()

    private val initialUser: AuthUser? = store.readCachedUser()
    private val hasStoredSession: Boolean =
        (!store.readRefreshToken().isNullOrBlank() || !store.readAccessToken().isNullOrBlank()) &&
            initialUser != null

    private val _state = MutableStateFlow(
        AuthUiState(
            status = if (hasStoredSession) AuthStatus.SIGNED_IN else AuthStatus.SIGNED_OUT,
            user = if (hasStoredSession) initialUser else null,
            isConfigured = configured,
        ),
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    suspend fun restoreSession() = restoreMutex.withLock {
        val access = store.readAccessToken()
        val refresh = store.readRefreshToken()
        val cachedUser = store.readCachedUser()
        if ((access.isNullOrBlank() && refresh.isNullOrBlank()) || cachedUser == null) {
            if (_state.value.status != AuthStatus.SIGNING_IN) {
                _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
            }
            return@withLock
        }

        // Stay immediately signed in locally while verifying silently in background.
        if (_state.value.status != AuthStatus.SIGNED_IN) {
            _state.value = AuthUiState(
                status = AuthStatus.SIGNED_IN,
                user = cachedUser,
                isConfigured = configured,
            )
        }
        if (!api.isConfigured()) return@withLock

        if (!access.isNullOrBlank()) {
            when (val me = api.fetchMe(access)) {
                is AuthApiClient.ApiResult.Ok -> {
                    if (refresh != null) {
                        store.save(
                            AuthSession(
                                accessToken = access,
                                accessTokenExpiresAt = 0L,
                                refreshToken = refresh,
                                refreshTokenExpiresAt = 0L,
                                user = me.value,
                            ),
                        )
                    }
                    _state.value = AuthUiState(
                        status = AuthStatus.SIGNED_IN,
                        user = me.value,
                        isConfigured = configured,
                    )
                    return@withLock
                }
                is AuthApiClient.ApiResult.Err -> {
                    // Only rotate refresh token on explicit 401/403 (expired access token).
                    // Network/5xx/429 keeps the verified local session untouched.
                    if (me.statusCode != 401 && me.statusCode != 403) {
                        return@withLock
                    }
                }
            }
        }

        if (refresh.isNullOrBlank()) {
            store.clear()
            _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
            return@withLock
        }

        when (val rotated = api.refresh(refresh, deviceLabel)) {
            is AuthApiClient.ApiResult.Ok -> {
                store.save(rotated.value)
                _state.value = AuthUiState(
                    status = AuthStatus.SIGNED_IN,
                    user = rotated.value.user,
                    isConfigured = configured,
                )
            }
            is AuthApiClient.ApiResult.Err -> {
                // Only clear local session if the server explicitly rejected/revoked the refresh token.
                if (rotated.statusCode == 401 || rotated.statusCode == 403) {
                    store.clear()
                    _state.value = AuthUiState(
                        status = AuthStatus.SIGNED_OUT,
                        errorMessage = "Session expired. Please sign in again.",
                        isConfigured = configured,
                    )
                }
            }
        }
    }

    suspend fun signInWithGoogle(activity: Activity) = restoreMutex.withLock {
        if (!configured) {
            _state.value = AuthUiState(
                status = AuthStatus.ERROR,
                errorMessage = "Sign-in is not configured in this build.",
                isConfigured = false,
            )
            return@withLock
        }

        val priorState = _state.value
        _state.value = AuthUiState(status = AuthStatus.SIGNING_IN, isConfigured = true)
        when (val cred = google.requestIdToken(activity)) {
            is GoogleAuthProvider.Result.Cancelled -> {
                _state.value = if (priorState.status == AuthStatus.SIGNED_IN && priorState.user != null) {
                    priorState
                } else {
                    AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = true)
                }
            }
            is GoogleAuthProvider.Result.Failure -> {
                _state.value = AuthUiState(status = AuthStatus.ERROR, errorMessage = cred.message, isConfigured = true)
            }
            is GoogleAuthProvider.Result.Success -> {
                when (val verified = api.verifyGoogleIdToken(cred.idToken, deviceLabel)) {
                    is AuthApiClient.ApiResult.Ok -> {
                        val saved = store.save(verified.value)
                        if (!saved) {
                            _state.value = AuthUiState(
                                status = AuthStatus.ERROR,
                                errorMessage = "Could not save your session on this device. Please retry.",
                                isConfigured = true,
                            )
                        } else {
                            _state.value = AuthUiState(
                                status = AuthStatus.SIGNED_IN,
                                user = verified.value.user,
                                isConfigured = true,
                            )
                        }
                    }
                    is AuthApiClient.ApiResult.Err -> {
                        _state.value = AuthUiState(
                            status = AuthStatus.ERROR,
                            errorMessage = verified.message,
                            isConfigured = true,
                        )
                    }
                }
            }
        }
    }

    suspend fun logout(activity: Activity? = null) = restoreMutex.withLock {
        val access = store.readAccessToken()
        if (!access.isNullOrBlank() && api.isConfigured()) {
            api.logout(access)
        }
        store.clear()
        activity?.let { google.clearCredentialState(it) }
        _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
    }

    suspend fun logoutAll(activity: Activity? = null): String = restoreMutex.withLock {
        val access = store.readAccessToken()
        var msg = "Signed out locally."
        if (!access.isNullOrBlank() && api.isConfigured()) {
            when (api.logoutAll(access)) {
                is AuthApiClient.ApiResult.Ok -> msg = "Signed out from all devices."
                is AuthApiClient.ApiResult.Err -> msg = "Server revocation failed; cleared local session."
            }
        }
        store.clear()
        activity?.let { google.clearCredentialState(it) }
        _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
        return@withLock msg
    }
}
