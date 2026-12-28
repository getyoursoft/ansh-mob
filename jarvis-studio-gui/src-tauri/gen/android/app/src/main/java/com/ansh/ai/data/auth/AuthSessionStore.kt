package com.ansh.ai.data.auth

import android.content.Context
import com.jarvis.phone.AnshNativeFacade
import org.json.JSONObject

/**
 * Android Keystore AES-256-GCM backed storage for ANSH Google OAuth 2.0 session credentials.
 * Reuses the isolated `SecureSecretStore` instance inside `AnshNativeFacade` — never writes
 * plaintext tokens to SharedPreferences or logs them.
 */
class AuthSessionStore(context: Context) {
    private val appCtx = context.applicationContext

    fun save(session: AuthSession): Boolean {
        val userJson = JSONObject()
            .put("id", session.user.id)
            .put("displayName", session.user.displayName)
            .put("email", session.user.email ?: JSONObject.NULL)
            .put("emailVerified", session.user.emailVerified)
            .put("provider", session.user.provider)
            .toString()
        return AnshNativeFacade.saveAuthSession(
            context = appCtx,
            accessToken = session.accessToken,
            refreshToken = session.refreshToken,
            userProfileJson = userJson,
        )
    }

    fun readAccessToken(): String? = AnshNativeFacade.readAuthAccessToken(appCtx)

    fun readRefreshToken(): String? = AnshNativeFacade.readAuthRefreshToken(appCtx)

    fun readCachedUser(): AuthUser? {
        val raw = AnshNativeFacade.readAuthUserJson(appCtx) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            val id = o.optString("id").trim()
            if (id.isEmpty()) return null
            AuthUser(
                id = id,
                displayName = o.optString("displayName", "ANSH User"),
                email = if (o.isNull("email")) null else o.optString("email").takeIf { it.isNotBlank() },
                emailVerified = o.optBoolean("emailVerified", false),
                provider = o.optString("provider", "google"),
            )
        }.getOrNull()
    }

    fun clear() {
        AnshNativeFacade.clearAuthSession(appCtx)
    }
}
