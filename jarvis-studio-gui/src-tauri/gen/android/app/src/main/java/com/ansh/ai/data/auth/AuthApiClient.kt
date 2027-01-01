package com.ansh.ai.data.auth

import com.ansh.ai.BuildConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * HTTPS-only REST adapter for the ANSH Vercel Authentication Backend.
 * Never trusts client-side Google tokens directly; never logs access/refresh/ID tokens.
 */
class AuthApiClient(rawBaseUrl: String) {
    private val baseUrl: String = rawBaseUrl.trim().trimEnd('/')

    sealed interface ApiResult<out T> {
        data class Ok<T>(val value: T) : ApiResult<T>
        data class Err(val statusCode: Int, val code: String, val message: String) : ApiResult<Nothing>
    }

    fun isConfigured(): Boolean =
        baseUrl.isNotEmpty() && (baseUrl.startsWith("https://") || (BuildConfig.DEBUG && baseUrl.startsWith("http://")))

    suspend fun verifyGoogleIdToken(idToken: String, deviceLabel: String): ApiResult<AuthSession> {
        val body = JSONObject()
            .put("idToken", idToken)
            .put("deviceLabel", deviceLabel)
            .toString()
        return when (val r = request("POST", "/api/v1/auth/google/verify", body, null)) {
            is ApiResult.Err -> r
            is ApiResult.Ok -> parseSession(r.value)
        }
    }

    suspend fun fetchMe(accessToken: String): ApiResult<AuthUser> =
        when (val r = request("GET", "/api/v1/auth/me", null, accessToken)) {
            is ApiResult.Err -> r
            is ApiResult.Ok -> runCatching {
                val userObj = JSONObject(r.value).getJSONObject("user")
                ApiResult.Ok(parseUser(userObj))
            }.getOrElse { ApiResult.Err(500, "parse_error", "Invalid server response.") }
        }

    suspend fun refresh(refreshToken: String, deviceLabel: String): ApiResult<AuthSession> {
        val body = JSONObject()
            .put("refreshToken", refreshToken)
            .put("deviceLabel", deviceLabel)
            .toString()
        return when (val r = request("POST", "/api/v1/auth/refresh", body, null)) {
            is ApiResult.Err -> r
            is ApiResult.Ok -> parseSession(r.value)
        }
    }

    suspend fun logout(accessToken: String): ApiResult<Unit> =
        when (val r = request("POST", "/api/v1/auth/logout", "{}", accessToken)) {
            is ApiResult.Err -> r
            is ApiResult.Ok -> ApiResult.Ok(Unit)
        }

    suspend fun logoutAll(accessToken: String): ApiResult<Unit> =
        when (val r = request("POST", "/api/v1/auth/logout-all", "{}", accessToken)) {
            is ApiResult.Err -> r
            is ApiResult.Ok -> ApiResult.Ok(Unit)
        }

    private fun parseSession(raw: String): ApiResult<AuthSession> = runCatching {
        val obj = JSONObject(raw)
        val user = parseUser(obj.getJSONObject("user"))
        ApiResult.Ok(
            AuthSession(
                accessToken = obj.getString("accessToken"),
                accessTokenExpiresAt = obj.getLong("accessTokenExpiresAt"),
                refreshToken = obj.getString("refreshToken"),
                refreshTokenExpiresAt = obj.getLong("refreshTokenExpiresAt"),
                user = user,
            ),
        )
    }.getOrElse { ApiResult.Err(500, "parse_error", "Invalid authentication response.") }

    private fun parseUser(obj: JSONObject): AuthUser = AuthUser(
        id = obj.getString("id"),
        displayName = obj.optString("displayName", "ANSH User"),
        email = if (obj.isNull("email")) null else obj.optString("email").takeIf { it.isNotBlank() },
        emailVerified = obj.optBoolean("emailVerified", false),
        provider = obj.optString("provider", "google"),
    )

    private suspend fun request(
        method: String,
        path: String,
        jsonBody: String?,
        bearerToken: String?,
    ): ApiResult<String> = withContext(Dispatchers.IO) {
        if (!isConfigured()) {
            return@withContext ApiResult.Err(
                0,
                "not_configured",
                if (baseUrl.isEmpty()) "Auth backend URL is not configured in this build."
                else "HTTPS is required for authentication in release builds.",
            )
        }
        val conn = runCatching {
            (URL("$baseUrl$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
        }.getOrElse {
            return@withContext ApiResult.Err(0, "network_error", "Could not connect to auth server.")
        }

        try {
            if (jsonBody != null) {
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use {
                    it.write(jsonBody)
                    it.flush()
                }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
                    val buf = CharArray(4096)
                    val sb = StringBuilder()
                    while (sb.length < 256_000) {
                        val n = reader.read(buf)
                        if (n <= 0) break
                        sb.append(buf, 0, minOf(n, 256_000 - sb.length))
                    }
                    sb.toString()
                }
            } else {
                ""
            }
            if (status in 200..299) {
                ApiResult.Ok(text)
            } else {
                val errObj = runCatching { JSONObject(text) }.getOrNull()
                ApiResult.Err(
                    statusCode = status,
                    code = errObj?.optString("error", "http_$status") ?: "http_$status",
                    message = errObj?.optString("message", "Authentication failed ($status).")
                        ?: "Authentication failed ($status).",
                )
            }
        } catch (_: Throwable) {
            ApiResult.Err(0, "network_error", "Network error. Check your internet connection.")
        } finally {
            conn.disconnect()
        }
    }
}
