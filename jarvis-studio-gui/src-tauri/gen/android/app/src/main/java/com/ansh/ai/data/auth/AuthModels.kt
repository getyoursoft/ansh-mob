package com.ansh.ai.data.auth

data class AuthUser(
    val id: String,
    val displayName: String,
    val email: String?,
    val emailVerified: Boolean,
    val provider: String = "google",
)

data class AuthSession(
    val accessToken: String,
    val accessTokenExpiresAt: Long,
    val refreshToken: String,
    val refreshTokenExpiresAt: Long,
    val user: AuthUser,
)

enum class AuthStatus {
    SIGNED_OUT,
    RESTORING,
    SIGNING_IN,
    SIGNED_IN,
    ERROR,
}

data class AuthUiState(
    val status: AuthStatus = AuthStatus.SIGNED_OUT,
    val user: AuthUser? = null,
    val errorMessage: String? = null,
    val isConfigured: Boolean = false,
)
