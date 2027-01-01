package com.ansh.ai.data.repository

import android.os.SystemClock
import android.util.Base64
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure HTTPS helpers for ANSH Command Center developer tools:
 * - Public GitHub Repository Analyzer (no token required)
 * - SSRF-guarded Public HTTPS API Tester (GET / POST)
 */
object OperatingEngines {

    data class ApiResponse(
        val statusCode: Int,
        val latencyMs: Long,
        val body: String,
    )

    private val GH_REPO_REGEX = Regex("(?:https?://github\\.com/)?([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+?)(?:\\.git)?/?$")

    suspend fun fetchGithubRepoContext(rawInput: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val match = GH_REPO_REGEX.find(rawInput.trim())
                ?: error("Enter a GitHub repo like 'owner/repo' or 'https://github.com/owner/repo'.")
            val owner = match.groupValues[1]
            val repo = match.groupValues[2].removeSuffix("/")
            if (owner.isBlank() || repo.isBlank() || owner.contains("..") || repo.contains("..")) {
                error("Invalid repository name.")
            }

            val headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "User-Agent" to "ANSH-Android-Assistant",
            )
            val meta = executeSafeHttps("GET", "https://api.github.com/repos/$owner/$repo", null, headers)
            if (meta.statusCode !in 200..299) error("GitHub returned HTTP ${meta.statusCode} for $owner/$repo.")
            val obj = JSONObject(meta.body)

            val filesRaw = runCatching {
                executeSafeHttps("GET", "https://api.github.com/repos/$owner/$repo/contents", null, headers)
            }.getOrNull()
            val topFiles = if (filesRaw != null && filesRaw.statusCode in 200..299) {
                runCatching {
                    val arr = JSONArray(filesRaw.body)
                    (0 until arr.length()).mapNotNull { i ->
                        val item = arr.optJSONObject(i) ?: return@mapNotNull null
                        val kind = if (item.optString("type") == "dir") "/" else ""
                        item.optString("name") + kind
                    }.take(30).joinToString(", ")
                }.getOrDefault("")
            } else ""

            val readmeRaw = runCatching {
                executeSafeHttps("GET", "https://api.github.com/repos/$owner/$repo/readme", null, headers)
            }.getOrNull()
            val readmeSnippet = if (readmeRaw != null && readmeRaw.statusCode in 200..299) {
                runCatching {
                    val b64 = JSONObject(readmeRaw.body).optString("content").replace("\n", "")
                    String(Base64.decode(b64, Base64.DEFAULT), StandardCharsets.UTF_8).take(3_500)
                }.getOrDefault("")
            } else ""

            buildString {
                appendLine("Repo: ${obj.optString("full_name", "$owner/$repo")}")
                appendLine("Description: ${obj.optString("description", "None")}")
                appendLine("Primary Language: ${obj.optString("language", "Mixed")}")
                appendLine("Stars: ${obj.optInt("stargazers_count")} | Forks: ${obj.optInt("forks_count")} | Open Issues: ${obj.optInt("open_issues_count")}")
                appendLine("Default Branch: ${obj.optString("default_branch", "main")}")
                if (topFiles.isNotBlank()) appendLine("Top-level Structure: $topFiles")
                if (readmeSnippet.isNotBlank()) {
                    appendLine()
                    appendLine("README Excerpt:")
                    appendLine(readmeSnippet)
                }
            }.trim()
        }
    }

    suspend fun runApiTest(
        method: String,
        rawUrl: String,
        jsonBody: String?,
    ): Result<ApiResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanMethod = if (method.equals("POST", ignoreCase = true)) "POST" else "GET"
            val body = if (cleanMethod == "POST") jsonBody?.trim()?.takeIf { it.isNotEmpty() } else null
            executeSafeHttps(cleanMethod, rawUrl.trim(), body, mapOf("Accept" to "application/json,text/plain;q=0.8,*/*;q=0.5"))
        }
    }

    private fun executeSafeHttps(
        method: String,
        rawUrl: String,
        body: String?,
        headers: Map<String, String>,
    ): ApiResponse {
        val t0 = SystemClock.elapsedRealtime()
        var current = rawUrl
        var redirects = 0
        while (redirects <= 2) {
            val parsed = URL(current)
            if (!parsed.protocol.equals("https", ignoreCase = true)) {
                error("Only public https:// URLs are allowed for security.")
            }
            val host = parsed.host.orEmpty().lowercase()
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) {
                error("Local / private hosts are blocked.")
            }
            val addrs = InetAddress.getAllByName(host)
            if (addrs.any {
                    it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress ||
                        it.isAnyLocalAddress || it.isMulticastAddress
                }
            ) {
                error("Private network IP addresses are blocked.")
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 8_000
                readTimeout = 10_000
                instanceFollowRedirects = false
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
            try {
                if (body != null) {
                    OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use {
                        it.write(body)
                        it.flush()
                    }
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")?.trim().orEmpty()
                    if (loc.isEmpty()) error("Broken redirect (HTTP $code).")
                    current = URL(parsed, loc).toString()
                    redirects += 1
                    continue
                }
                val contentType = conn.contentType.orEmpty().lowercase()
                if (contentType.isNotBlank() &&
                    listOf("image/", "video/", "audio/", "application/pdf", "application/zip", "application/octet-stream")
                        .any { contentType.startsWith(it) }
                ) {
                    error("Binary response ($contentType) cannot be displayed as text.")
                }
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { r ->
                        val buf = CharArray(4096)
                        val sb = StringBuilder()
                        while (sb.length < 180_000) {
                            val n = r.read(buf)
                            if (n <= 0) break
                            sb.append(buf, 0, minOf(n, 180_000 - sb.length))
                        }
                        sb.toString()
                    }
                } else ""
                val latency = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
                return ApiResponse(statusCode = code, latencyMs = latency, body = text)
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects.")
    }
}
