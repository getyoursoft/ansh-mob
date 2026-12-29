package com.ansh.ai.data.auth

import android.app.Activity
import android.content.Context
import android.os.Build
import com.ansh.ai.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates official Google OAuth 2.0 (Credential Manager), server-side verification
 * against the Vercel PostgreSQL backend, and Android Keystore session persistence.
 */
class AuthRepository(context: Context) {
    private val store = AuthSessionStore(context)
    private val google = GoogleAuthProvider(BuildConfig.ANSH_GOOGLE_WEB_CLIENT_ID)
    private val api = AuthApiClient(BuildConfig.ANSH_AUTH_BASE_URL)
    private val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(80)

    private val configured: Boolean = google.isConfigured() && api.isConfigured()

    private val hasStoredSession: Boolean =
        !store.readAccessToken().isNullOrBlank() || !store.readRefreshToken().isNullOrBlank()

    private val _state = MutableStateFlow(
        AuthUiState(
            status = if (hasStoredSession) AuthStatus.RESTORING else AuthStatus.SIGNED_OUT,
            user = store.readCachedUser(),
            isConfigured = configured,
        ),
    )
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    suspend fun restoreSession() {
        val access = store.readAccessToken()
        val refresh = store.readRefreshToken()
        if (access.isNullOrBlank() && refresh.isNullOrBlank()) {
            _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
            return
        }
        if (!api.isConfigured()) {
            _state.value = AuthUiState(
                status = AuthStatus.SIGNED_OUT,
                user = store.readCachedUser(),
                isConfigured = false,
            )
            return
        }

        _state.value = AuthUiState(status = AuthStatus.RESTORING, user = store.readCachedUser(), isConfigured = configured)

        if (!access.isNullOrBlank()) {
            when (val me = api.fetchMe(access)) {
                is AuthApiClient.ApiResult.Ok -> {
                    _state.value = AuthUiState(status = AuthStatus.SIGNED_IN, user = me.value, isConfigured = configured)
                    return
                }
                is AuthApiClient.ApiResult.Err -> {
                    if (me.statusCode == 0) {
                        // Offline: keep stored tokens so user can restore once network returns.
                        _state.value = AuthUiState(
                            status = AuthStatus.ERROR,
                            user = store.readCachedUser(),
                            errorMessage = me.message,
                            isConfigured = configured,
                        )
                        return
                    }
                }
            }
        }

        if (refresh.isNullOrBlank()) {
            store.clear()
            _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
            return
        }

        when (val rotated = api.refresh(refresh, deviceLabel)) {
            is AuthApiClient.ApiResult.Ok -> {
                store.save(rotated.value)
                _state.value = AuthUiState(status = AuthStatus.SIGNED_IN, user = rotated.value.user, isConfigured = configured)
            }
            is AuthApiClient.ApiResult.Err -> {
                if (rotated.statusCode == 401 || rotated.statusCode == 403) {
                    store.clear()
                    _state.value = AuthUiState(
                        status = AuthStatus.SIGNED_OUT,
                        errorMessage = "Session expired. Please sign in again.",
                        isConfigured = configured,
                    )
                } else {
                    _state.value = AuthUiState(
                        status = AuthStatus.ERROR,
                        user = store.readCachedUser(),
                        errorMessage = rotated.message,
                        isConfigured = configured,
                    )
                }
            }
        }
    }

    suspend fun signInWithGoogle(activity: Activity) {
        if (!configured) {
            _state.value = AuthUiState(
                status = AuthStatus.ERROR,
                errorMessage = "Configure ANSH_AUTH_BASE_URL and ANSH_GOOGLE_WEB_CLIENT_ID at build time.",
                isConfigured = false,
            )
            return
        }

        _state.value = AuthUiState(status = AuthStatus.SIGNING_IN, isConfigured = true)
        when (val cred = google.requestIdToken(activity)) {
            is GoogleAuthProvider.Result.Cancelled -> {
                _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = true)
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
                                errorMessage = "Could not securely store session in Android Keystore.",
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

    suspend fun logout(activity: Activity? = null) {
        val access = store.readAccessToken()
        if (!access.isNullOrBlank() && api.isConfigured()) {
            api.logout(access)
        }
        store.clear()
        activity?.let { google.clearCredentialState(it) }
        _state.value = AuthUiState(status = AuthStatus.SIGNED_OUT, isConfigured = configured)
    }

    suspend fun logoutAll(activity: Activity? = null): String {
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
        return msg
    }
}
