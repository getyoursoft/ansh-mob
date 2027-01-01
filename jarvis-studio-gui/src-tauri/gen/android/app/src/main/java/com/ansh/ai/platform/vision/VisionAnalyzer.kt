package com.ansh.ai.platform.vision

import android.graphics.Bitmap
import android.util.Base64
import com.ansh.ai.data.repository.AiModelResolver
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Multimodal visual analysis pipeline for explicitly user-captured camera or screen frames:
 * 1. Downscale & compress (never uploads raw full-res images).
 * 2. On-device OCR via unbundled Google Play Services ML Kit (Latin script, zero APK `.so` bloat).
 * 3. Optional Gemini Vision multimodal reasoning (supports Hindi, Devanagari, diagrams, UI errors)
 *    using the Android Keystore key via `x-goog-api-key` header. Zero disk persistence.
 */
object VisionAnalyzer {
    private const val MAX_DIM = 1080
    private const val JPEG_QUALITY = 70

    data class AnalysisResult(
        val ocrText: String,
        val explanation: String,
        val error: String? = null,
    )

    suspend fun runOcrOnDevice(bitmap: Bitmap): String = suspendCancellableCoroutine { cont ->
        val scaled = downscale(bitmap, MAX_DIM)
        val input = InputImage.fromBitmap(scaled, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(input)
            .addOnSuccessListener { result ->
                recognizer.close()
                if (scaled !== bitmap) scaled.recycle()
                if (cont.isActive) cont.resume(result.text.trim())
            }
            .addOnFailureListener {
                recognizer.close()
                if (scaled !== bitmap) scaled.recycle()
                if (cont.isActive) cont.resume("")
            }
        cont.invokeOnCancellation {
            runCatching { recognizer.close() }
            if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        }
    }

    suspend fun analyzeImage(
        bitmap: Bitmap,
        question: String,
        geminiApiKey: String?,
        languageHint: String = "Hinglish",
    ): AnalysisResult = withContext(Dispatchers.IO) {
        val scaled = downscale(bitmap, MAX_DIM)
        try {
            val ocrText = runOcrOnDevice(scaled)
            if (geminiApiKey.isNullOrBlank()) {
                val fallback = if (ocrText.isNotBlank()) {
                    "On-device OCR text:\n$ocrText\n\n(Add Gemini API key in Settings for full visual explanation.)"
                } else {
                    "No readable Latin text found on-device. Add Gemini API key in Settings for multimodal analysis."
                }
                return@withContext AnalysisResult(ocrText = ocrText, explanation = fallback)
            }

            val jpegBytes = ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
            val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
            val prompt = buildString {
                append(question.trim().ifEmpty { "Explain clearly what is visible, any text, objects, or errors." })
                append(" Respond concisely in $languageHint.")
                if (ocrText.isNotBlank()) {
                    append("\nDetected on-device OCR hint:\n${ocrText.take(1200)}")
                }
            }

            val result = runCatching { callGeminiVision(geminiApiKey, prompt, b64) }
            if (result.isSuccess) {
                AnalysisResult(ocrText = ocrText, explanation = result.getOrThrow())
            } else {
                AnalysisResult(
                    ocrText = ocrText,
                    explanation = if (ocrText.isNotBlank()) "OCR extracted:\n$ocrText" else "",
                    error = result.exceptionOrNull()?.message ?: "Visual analysis failed.",
                )
            }
        } finally {
            if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        }
    }

    private fun downscale(source: Bitmap, maxDim: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxDim || w <= 0 || h <= 0) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        return Bitmap.createScaledBitmap(
            source,
            (w * scale).toInt().coerceAtLeast(1),
            (h * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun callGeminiVision(apiKey: String, prompt: String, jpegBase64: String): String {
        val parts = JSONArray()
            .put(JSONObject().put("text", prompt))
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", jpegBase64),
                ),
            )
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .toString()

        val tried = mutableSetOf<String>()
        val queue = ArrayDeque(AiModelResolver.geminiCandidates())
        var discovered = false
        var lastError = "Gemini Vision failed"
        while (queue.isNotEmpty()) {
            val model = queue.removeFirst()
            if (!tried.add(model)) continue
            val conn = (URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }
            val outcome = try {
                OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { it.write(body) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = if (stream != null) {
                    BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { reader ->
                        val buf = CharArray(8192)
                        val sb = StringBuilder()
                        while (sb.length < 2_000_000) {
                            val n = reader.read(buf)
                            if (n <= 0) break
                            sb.append(buf, 0, minOf(n, 2_000_000 - sb.length))
                        }
                        sb.toString()
                    }
                } else ""
                if (code in 200..299) {
                    val candidates = JSONObject(raw).optJSONArray("candidates") ?: error("Empty candidates")
                    val outParts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: error("Empty reply")
                    val txt = buildString {
                        for (i in 0 until outParts.length()) {
                            append(outParts.optJSONObject(i)?.optString("text").orEmpty())
                        }
                    }.trim()
                    if (txt.isNotEmpty()) return txt
                    "Empty response" to false
                } else {
                    AiModelResolver.extractErrorMessage(code, raw) to (code == 401 || code == 403)
                }
            } catch (e: Throwable) {
                (e.message ?: "Network error") to false
            } finally {
                conn.disconnect()
            }
            lastError = outcome.first
            if (outcome.second) break
            if (queue.isEmpty() && !discovered && (lastError.startsWith("HTTP 404") || lastError.startsWith("HTTP 400"))) {
                discovered = true
                AiModelResolver.discoverGeminiModels(apiKey).filter { it !in tried }.forEach { queue.addLast(it) }
            }
        }
        error("Gemini Vision: $lastError")
    }
}
