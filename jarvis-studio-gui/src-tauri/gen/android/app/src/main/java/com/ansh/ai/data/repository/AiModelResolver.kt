package com.ansh.ai.data.repository

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import org.json.JSONObject

/**
 * Resolves currently active Gemini and Groq model IDs dynamically so retired models
 * (like gemini-2.0-flash or llama-3.3-70b-versatile) never permanently break ANSH with HTTP 404.
 * Caches discovered lists in memory for 30 minutes.
 */
object AiModelResolver {
    private const val CACHE_TTL_MS = 30 * 60 * 1000L

    private val defaultGeminiModels = listOf(
        "gemini-flash-latest",
        "gemini-3.8-flash",
        "gemini-2.5-flash",
        "gemini-2.5-flash-lite",
    )

    private val defaultGroqModels = listOf(
        "openai/gpt-oss-120b",
        "openai/gpt-oss-20b",
        "qwen/qwen3.8-27b",
    )

    @Volatile private var cachedGemini: Pair<Long, List<String>>? = null
    @Volatile private var cachedGeminiLive: Pair<Long, List<String>>? = null
    @Volatile private var cachedGroq: Pair<Long, List<String>>? = null

    private val defaultGeminiLiveModels = listOf(
        "models/gemini-live-1",
        "models/gemini-4-live",
        "models/gemini-2.5-flash-native-audio-preview-12-2025",
        "models/gemini-2.5-flash-native-audio-latest",
        "models/gemini-3.8-live",
    )

    fun geminiLiveCandidates(): List<String> {
        val hit = cachedGeminiLive
        return if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) {
            (hit.second + defaultGeminiLiveModels).distinct()
        } else {
            defaultGeminiLiveModels
        }
    }

    /** Dynamically queries `/v1beta/models` for models supporting `bidiGenerateContent`. */
    fun discoverGeminiLiveModels(apiKey: String): List<String> {
        val hit = cachedGeminiLive
        if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) return hit.second
        val found = runCatching {
            val raw = getJson(
                "https://generativelanguage.googleapis.com/v1beta/models",
                mapOf("x-goog-api-key" to apiKey),
            )
            val arr = JSONObject(raw).optJSONArray("models") ?: return@runCatching emptyList()
            val scored = mutableListOf<Pair<Int, String>>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val fullName = m.optString("name").trim()
                if (fullName.isEmpty()) continue
                val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsBidi = false
                for (j in 0 until methods.length()) {
                    if (methods.optString(j).equals("bidiGenerateContent", ignoreCase = true)) {
                        supportsBidi = true
                        break
                    }
                }
                if (!supportsBidi) continue
                val normalized = if (fullName.startsWith("models/")) fullName else "models/$fullName"
                val lower = normalized.lowercase()
                if (lower.contains("translate") || lower.contains("transcribe") || lower.contains("gemini-2.0")) continue
                val score = when {
                    lower == "models/gemini-live-1" -> 100
                    lower == "models/gemini-4-live" -> 95
                    lower.contains("native-audio-latest") -> 90
                    lower.contains("native-audio") -> 88
                    lower.contains("live-duplex") -> 75
                    lower.contains("live") -> 70
                    else -> 40
                }
                scored.add(score to normalized)
            }
            scored.sortedByDescending { it.first }.map { it.second }.distinct().take(8)
        }.getOrDefault(emptyList())
        if (found.isNotEmpty()) cachedGeminiLive = System.currentTimeMillis() to found
        return found
    }

    fun geminiCandidates(): List<String> {
        val hit = cachedGemini
        return if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) {
            (defaultGeminiModels + hit.second).distinct()
        } else {
            defaultGeminiModels
        }
    }

    fun discoverGeminiModels(apiKey: String): List<String> {
        val hit = cachedGemini
        if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) return hit.second
        val found = runCatching {
            val raw = getJson(
                "https://generativelanguage.googleapis.com/v1beta/models",
                mapOf("x-goog-api-key" to apiKey),
            )
            val arr = JSONObject(raw).optJSONArray("models") ?: return@runCatching emptyList()
            val scored = mutableListOf<Pair<Int, String>>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val name = m.optString("name").removePrefix("models/").trim()
                if (name.isEmpty()) continue
                val methods = m.optJSONArray("supportedGenerationMethods") ?: continue
                var supportsGen = false
                for (j in 0 until methods.length()) {
                    if (methods.optString(j) == "generateContent") {
                        supportsGen = true
                        break
                    }
                }
                if (!supportsGen) continue
                val lower = name.lowercase()
                if (lower.contains("embedding") || lower.contains("tts") || lower.contains("imagen") ||
                    lower.contains("veo") || lower.contains("aqa") || lower.contains("audio") ||
                    lower.contains("live") || lower.contains("gemini-2.0") || lower.contains("gemini-1.5") ||
                    lower.contains("gemini-1.0")
                ) continue
                val score = when {
                    lower == "gemini-flash-latest" -> 100
                    lower.contains("flash") && !lower.contains("lite") && !lower.contains("exp") -> 90
                    lower.contains("flash") -> 80
                    lower.contains("pro") && !lower.contains("exp") -> 60
                    else -> 20
                }
                scored.add(score to name)
            }
            scored.sortedByDescending { it.first }.map { it.second }.distinct().take(6)
        }.getOrDefault(emptyList())
        if (found.isNotEmpty()) cachedGemini = System.currentTimeMillis() to found
        return found
    }

    fun groqCandidates(): List<String> {
        val hit = cachedGroq
        return if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) {
            (defaultGroqModels + hit.second).distinct()
        } else {
            defaultGroqModels
        }
    }

    fun discoverGroqModels(apiKey: String): List<String> {
        val hit = cachedGroq
        if (hit != null && System.currentTimeMillis() - hit.first < CACHE_TTL_MS) return hit.second
        val found = runCatching {
            val raw = getJson(
                "https://api.groq.com/openai/v1/models",
                mapOf("Authorization" to "Bearer $apiKey"),
            )
            val arr = JSONObject(raw).optJSONArray("data") ?: return@runCatching emptyList()
            val scored = mutableListOf<Pair<Int, String>>()
            for (i in 0 until arr.length()) {
                val m = arr.optJSONObject(i) ?: continue
                val id = m.optString("id").trim()
                if (id.isEmpty()) continue
                val lower = id.lowercase()
                if (lower.contains("whisper") || lower.contains("guard") || lower.contains("tts") ||
                    lower.contains("orpheus") || lower.contains("embed") || lower.contains("playai") ||
                    lower.contains("safeguard")
                ) continue
                val score = when {
                    lower.contains("gpt-oss-120b") -> 100
                    lower.contains("gpt-oss-20b") -> 92
                    lower.contains("qwen") -> 85
                    lower.contains("llama-4") || lower.contains("llama-3.3") -> 75
                    else -> 40
                }
                scored.add(score to id)
            }
            scored.sortedByDescending { it.first }.map { it.second }.distinct().take(6)
        }.getOrDefault(emptyList())
        if (found.isNotEmpty()) cachedGroq = System.currentTimeMillis() to found
        return found
    }

    fun extractErrorMessage(code: Int, rawBody: String): String {
        val parsed = runCatching {
            val obj = JSONObject(rawBody)
            obj.optJSONObject("error")?.optString("message")
                ?.takeIf { it.isNotBlank() }
                ?: obj.optString("message").takeIf { it.isNotBlank() }
        }.getOrNull()
        return if (!parsed.isNullOrBlank()) {
            "HTTP $code: ${parsed.replace('\n', ' ').take(100)}"
        } else {
            "HTTP $code"
        }
    }

    private fun getJson(urlString: String, headers: Map<String, String>): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 10_000
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            if (code !in 200..299) error(extractErrorMessage(code, text))
            text
        } finally {
            conn.disconnect()
        }
    }
}
