package com.ansh.ai.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.OpenableColumns
import com.ansh.ai.data.models.DocChunk
import com.ansh.ai.data.models.DocSearchHit
import com.ansh.ai.data.models.IndexedDocMeta
import com.ansh.ai.platform.vision.VisionAnalyzer
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.zip.Inflater
import kotlin.math.ln
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-first Document Intelligence pipeline:
 * `File Picker → Document Import → Parser/OCR → Chunking → Indexing → Retrieval → AI Answer`
 *
 * - Supports PDF (real on-device stream text extraction + `FlateDecode` inflation +
 *   automatic `PdfRenderer` → ML Kit OCR for scanned pages!), plain text/MD/CSV, and images.
 * - Persists page-aware overlapping chunks and metadata locally under `filesDir/doc_intel/`.
 * - Ranks queries offline via BM25-lite with exact `[Page N]` references.
 * - Zero cloud uploads for indexing or keyword search.
 */
class DocumentIntelligence(context: Context) {
    private val appCtx = context.applicationContext
    private val storeDir = File(appCtx.filesDir, "doc_intel").apply { mkdirs() }

    private data class StoredDoc(
        val meta: IndexedDocMeta,
        val chunks: List<DocChunk>,
    )

    private data class PageText(val page: Int, val text: String, val usedOcr: Boolean)

    fun listDocuments(): List<IndexedDocMeta> =
        storeDir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            .orEmpty()
            .mapNotNull { runCatching { parseMeta(JSONObject(it.readText(StandardCharsets.UTF_8)).getJSONObject("meta")) }.getOrNull() }
            .sortedByDescending { it.createdAtMs }

    fun deleteDocument(docId: String) {
        val safe = docId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        File(storeDir, "$safe.json").delete()
    }

    suspend fun importDocument(
        uri: Uri,
        onProgress: (String) -> Unit,
    ): Result<IndexedDocMeta> = withContext(Dispatchers.IO) {
        val t0 = SystemClock.elapsedRealtime()
        runCatching {
            val (fileName, mimeType) = resolveNameAndMime(uri)
            onProgress("Importing $fileName...")
            val lower = fileName.lowercase()

            val pages: List<PageText> = when {
                mimeType.contains("pdf", ignoreCase = true) || lower.endsWith(".pdf") -> {
                    extractPdfPages(uri, onProgress)
                }
                mimeType.startsWith("image/") || lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> {
                    onProgress("Running on-device OCR on image...")
                    val bmp = decodeSampledBitmap(uri, maxDim = 1800)
                        ?: error("Could not decode image.")
                    val text = try {
                        VisionAnalyzer.runOcrOnDevice(bmp)
                    } finally {
                        bmp.recycle()
                    }
                    listOf(PageText(1, text, usedOcr = true))
                }
                else -> {
                    val bytes = readCappedBytes(uri, MAX_TEXT_BYTES)
                    val nulCount = bytes.take(512).count { it == 0.toByte() }
                    if (nulCount > 4) error("Unsupported binary format. Import a PDF, text, Markdown, CSV, or image scan.")
                    val raw = String(bytes, StandardCharsets.UTF_8)
                    splitPlainTextIntoPages(raw)
                }
            }

            if (pages.all { it.text.isBlank() }) {
                error("No readable text found. If this is a handwritten/scanned PDF, ensure Google Play Services ML Kit OCR is available.")
            }

            onProgress("Chunking & building local search index...")
            val (chunks, chapters) = chunkPagesWithChapters(pages)
            val wordCount = pages.sumOf { it.text.split(Regex("\\s+")).count { w -> w.isNotBlank() } }
            val ocrCount = pages.count { it.usedOcr }
            val importMs = (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
            val meta = IndexedDocMeta(
                id = UUID.randomUUID().toString(),
                fileName = fileName,
                pageCount = pages.size,
                ocrPages = ocrCount,
                chunkCount = chunks.size,
                wordCount = wordCount,
                chapters = chapters,
                importMs = importMs,
                createdAtMs = System.currentTimeMillis(),
            )
            persistDoc(StoredDoc(meta, chunks))
            meta
        }
    }

    /** Instant offline BM25-lite search over indexed chunks. Returns `(hits, queryMs)`. */
    fun search(docId: String, query: String, limit: Int = 6): Pair<List<DocSearchHit>, Long> {
        val t0 = SystemClock.elapsedRealtime()
        val stored = loadDoc(docId) ?: return emptyList<DocSearchHit>() to 0L
        val qTokens = tokenize(query)
        if (qTokens.isEmpty()) {
            val preview = stored.chunks.take(limit).map {
                DocSearchHit(it.page, it.chapter, 1.0, it.text.take(260))
            }
            return preview to (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
        }
        val docsTokens = stored.chunks.map { tokenize(it.text) }
        val avgLen = docsTokens.map { it.size }.average().coerceAtLeast(1.0)
        val n = stored.chunks.size.toDouble()
        val df = mutableMapOf<String, Int>()
        docsTokens.forEach { toks ->
            toks.toSet().forEach { t -> df[t] = (df[t] ?: 0) + 1 }
        }
        val phraseLower = query.trim().lowercase()
        val scored = stored.chunks.mapIndexedNotNull { idx, chunk ->
            val toks = docsTokens[idx]
            val freq = mutableMapOf<String, Int>()
            toks.forEach { t -> freq[t] = (freq[t] ?: 0) + 1 }
            var score = 0.0
            qTokens.forEach { qt ->
                val f = freq[qt] ?: 0
                if (f > 0) {
                    val docFreq = df[qt] ?: 1
                    val idf = ln(((n - docFreq + 0.5) / (docFreq + 0.5)) + 1.0)
                    val k1 = 1.2
                    val b = 0.75
                    val norm = f + k1 * (1 - b + b * (toks.size / avgLen))
                    score += idf * ((f * (k1 + 1)) / norm)
                }
            }
            if (phraseLower.length >= 4 && chunk.text.contains(phraseLower, ignoreCase = true)) {
                score += 1.5
            }
            if (score <= 0.0) null else DocSearchHit(
                page = chunk.page,
                chapter = chunk.chapter,
                score = score,
                snippet = makeSnippet(chunk.text, qTokens),
            )
        }.sortedByDescending { it.score }.take(limit)
        return scored to (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1L)
    }

    /** Formats top-K retrieved chunks with exact `[Page N]` tags for grounded AI Q&A. */
    fun buildContextForQuestion(docId: String, question: String, maxChunks: Int = 5): Pair<String, Long> {
        val (hits, ms) = search(docId, question, limit = maxChunks)
        val context = hits.joinToString("\n\n") { hit ->
            val ch = if (hit.chapter.isNotBlank()) " · ${hit.chapter}" else ""
            "[Page ${hit.page}$ch]\n${hit.snippet}"
        }
        return context to ms
    }

    /** Builds representative context spread across the whole document for summaries & key points. */
    fun buildOverviewContext(docId: String, maxChars: Int = 9_000): String {
        val stored = loadDoc(docId) ?: return ""
        val chunks = stored.chunks
        if (chunks.isEmpty()) return ""
        val step = (chunks.size / 14).coerceAtLeast(1)
        val picked = chunks.filterIndexed { i, _ -> i % step == 0 }.take(16)
        val sb = StringBuilder()
        for (c in picked) {
            val block = "[Page ${c.page}${if (c.chapter.isNotBlank()) " · ${c.chapter}" else ""}]\n${c.text}\n\n"
            if (sb.length + block.length > maxChars) break
            sb.append(block)
        }
        return sb.toString().trim()
    }

    /** Groups chunks by detected chapter with page ranges for chapter summaries. */
    fun buildChapterDigestInput(docId: String, maxChars: Int = 9_000): String {
        val stored = loadDoc(docId) ?: return ""
        val grouped = stored.chunks.groupBy { it.chapter.ifBlank { "Pages ${it.page}" } }
        val sb = StringBuilder()
        grouped.entries.take(10).forEach { (chapter, list) ->
            val minP = list.minOf { it.page }
            val maxP = list.maxOf { it.page }
            val excerpt = list.take(2).joinToString(" ") { it.text }.take(700)
            val block = "Chapter: $chapter (Pages $minP-$maxP)\n$excerpt\n\n"
            if (sb.length + block.length <= maxChars) sb.append(block)
        }
        return sb.toString().trim()
    }

    /** Builds a balanced digest used to generate quizzes & revision flashcards. */
    fun buildStudyContext(docId: String, maxChars: Int = 8_500): String =
        buildOverviewContext(docId, maxChars)

    private fun decodeSampledBitmap(uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        appCtx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return appCtx.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        }
    }

    private suspend fun extractPdfPages(uri: Uri, onProgress: (String) -> Unit): List<PageText> {
        val tempPdf = File(appCtx.cacheDir, "doc_import_${System.currentTimeMillis()}.pdf")
        try {
            appCtx.contentResolver.openInputStream(uri)?.use { ins ->
                FileOutputStream(tempPdf).use { out ->
                    val buf = ByteArray(16 * 1024)
                    var total = 0L
                    while (total < MAX_PDF_BYTES) {
                        val r = ins.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        total += r
                    }
                }
            } ?: error("Could not open PDF.")

            val streamTexts = if (tempPdf.length() <= MAX_IN_MEMORY_PDF_BYTES) {
                extractRawPdfTextBlocks(tempPdf.readBytes())
            } else {
                emptyList()
            }

            val pfd = ParcelFileDescriptor.open(tempPdf, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val out = mutableListOf<PageText>()
            try {
                val count = renderer.pageCount.coerceAtMost(MAX_PDF_PAGES)
                var ocrUsed = 0
                for (i in 0 until count) {
                    val pageNum = i + 1
                    onProgress("Extracting page $pageNum/$count...")
                    var text = streamTexts.getOrNull(i).orEmpty().trim()
                    var usedOcr = false
                    // Scanned or image-heavy page: render bitmap & run local ML Kit OCR.
                    if (text.length < 40 && ocrUsed < MAX_OCR_PAGES) {
                        onProgress("OCR scanning page $pageNum/$count...")
                        val ocr = runCatching {
                            renderer.openPage(i).use { page ->
                                val scale = (1400f / maxOf(page.width, page.height).coerceAtLeast(1)).coerceIn(0.6f, 2.0f)
                                val w = (page.width * scale).toInt().coerceAtLeast(1)
                                val h = (page.height * scale).toInt().coerceAtLeast(1)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                try {
                                    VisionAnalyzer.runOcrOnDevice(bmp)
                                } finally {
                                    bmp.recycle()
                                }
                            }
                        }.getOrDefault("")
                        if (ocr.length > text.length) {
                            text = ocr
                            usedOcr = true
                            ocrUsed += 1
                        }
                    }
                    out.add(PageText(pageNum, text, usedOcr))
                }
            } finally {
                runCatching { renderer.close() }
                runCatching { pfd.close() }
            }
            return out
        } finally {
            runCatching { tempPdf.delete() }
        }
    }

    /**
     * Lightweight pure-Kotlin PDF text stream extractor handling both uncompressed and FlateDecode
     * content streams (`BT ... ET`, `Tj`, `TJ`, literal & UTF-16BE hex strings).
     * Pages without cleanly mapped text streams automatically fall back to local ML Kit OCR above.
     */
    private fun extractRawPdfTextBlocks(bytes: ByteArray): List<String> {
        val latin = String(bytes, StandardCharsets.ISO_8859_1)
        val blocks = mutableListOf<String>()
        var pos = 0
        while (pos < latin.length && blocks.size < MAX_PDF_PAGES) {
            val sIdx = latin.indexOf("stream", pos)
            if (sIdx < 0) break
            val prevChar = if (sIdx > 0) latin[sIdx - 1] else '\n'
            if (prevChar != '\n' && prevChar != '\r' && prevChar != ' ' && prevChar != '>' && prevChar != '\t') {
                pos = sIdx + 6
                continue
            }
            var dataStart = sIdx + 6
            if (dataStart < latin.length && latin[dataStart] == '\r') dataStart += 1
            if (dataStart < latin.length && latin[dataStart] == '\n') dataStart += 1
            val eIdx = latin.indexOf("endstream", dataStart)
            if (eIdx < 0) break
            val headerWindow = latin.substring((sIdx - 220).coerceAtLeast(0), sIdx)
            val isFlate = headerWindow.contains("FlateDecode")
            val isImage = headerWindow.contains("/Subtype /Image") || headerWindow.contains("/Subtype/Image")
            if (!isImage && eIdx - dataStart in 8..2_000_000) {
                val slice = bytes.copyOfRange(dataStart, eIdx)
                val decoded = if (isFlate) inflateQuietly(slice) else slice
                if (decoded != null && decoded.isNotEmpty()) {
                    val content = String(decoded, StandardCharsets.ISO_8859_1)
                    if (content.contains("BT") && content.contains("ET")) {
                        val extracted = parsePdfTextOperators(content)
                        if (extracted.length >= 16) blocks.add(extracted)
                    }
                }
            }
            pos = eIdx + 9
        }
        return blocks
    }

    private fun inflateQuietly(input: ByteArray): ByteArray? = runCatching {
        val inf = Inflater()
        inf.setInput(input)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!inf.finished() && out.size() < 2_500_000) {
            val n = inf.inflate(buf)
            if (n <= 0) break
            out.write(buf, 0, n)
        }
        inf.end()
        out.toByteArray()
    }.getOrNull()

    private fun parsePdfTextOperators(content: String): String {
        val sb = StringBuilder()
        val tjLit = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)\\s*Tj")
        tjLit.findAll(content).forEach { m ->
            sb.append(unescapePdfString(m.groupValues[1])).append(' ')
        }
        val tjArr = Regex("\\[(.*?)]\\s*TJ", RegexOption.DOT_MATCHES_ALL)
        val innerLit = Regex("\\(([^()\\\\]*(?:\\\\.[^()\\\\]*)*)\\)|<([0-9A-Fa-f]+)>")
        tjArr.findAll(content).forEach { m ->
            innerLit.findAll(m.groupValues[1]).forEach { part ->
                if (part.groupValues[1].isNotEmpty()) {
                    sb.append(unescapePdfString(part.groupValues[1]))
                } else if (part.groupValues[2].isNotEmpty()) {
                    sb.append(decodePdfHex(part.groupValues[2]))
                }
            }
            sb.append(' ')
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun unescapePdfString(s: String): String =
        s.replace("\\n", "\n")
            .replace("\\r", " ")
            .replace("\\t", " ")
            .replace("\\(", "(")
            .replace("\\)", ")")
            .replace("\\\\", "\\")

    private fun decodePdfHex(hex: String): String = runCatching {
        val clean = if (hex.length % 2 == 1) hex + "0" else hex
        val bytes = ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        } else {
            String(bytes, StandardCharsets.ISO_8859_1)
        }
    }.getOrDefault("")

    private fun splitPlainTextIntoPages(raw: String): List<PageText> {
        val norm = raw.replace("\r\n", "\n")
        if (norm.isBlank()) return emptyList()
        val pages = mutableListOf<PageText>()
        var idx = 0
        var p = 1
        while (idx < norm.length && p <= MAX_PDF_PAGES) {
            val end = (idx + 2200).coerceAtMost(norm.length)
            pages.add(PageText(p, norm.substring(idx, end).trim(), usedOcr = false))
            idx = end
            p += 1
        }
        return pages
    }

    private fun chunkPagesWithChapters(pages: List<PageText>): Pair<List<DocChunk>, List<String>> {
        val headingRegex = Regex("^(#{1,3}\\s+.+|chapter\\s+\\d+.*|\\d+\\.\\s+[A-Z][^\n]{2,60})$", RegexOption.IGNORE_CASE)
        val chunks = mutableListOf<DocChunk>()
        val chapters = mutableListOf<String>()
        var currentChapter = "Introduction"
        var chunkSeq = 1
        pages.forEach { pt ->
            pt.text.lines().firstOrNull { headingRegex.matches(it.trim()) }?.let { h ->
                val cleanHeading = h.removePrefix("###").removePrefix("##").removePrefix("#").trim().take(60)
                if (cleanHeading.isNotBlank()) {
                    currentChapter = cleanHeading
                    if (cleanHeading !in chapters) chapters.add(cleanHeading)
                }
            }
            val clean = pt.text.replace(Regex("\\s+"), " ").trim()
            if (clean.isEmpty()) return@forEach
            var start = 0
            while (start < clean.length) {
                val end = (start + CHUNK_SIZE).coerceAtMost(clean.length)
                chunks.add(
                    DocChunk(
                        id = "c$chunkSeq",
                        page = pt.page,
                        chapter = currentChapter,
                        text = clean.substring(start, end),
                    ),
                )
                chunkSeq += 1
                if (end >= clean.length) break
                start = (end - CHUNK_OVERLAP).coerceAtLeast(start + 1)
            }
        }
        return chunks to chapters.take(20)
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9\\u0900-\\u097f]+"))
            .filter { it.length >= 2 && it !in STOPWORDS }

    private fun makeSnippet(text: String, qTokens: List<String>): String {
        val lower = text.lowercase()
        val firstHit = qTokens.mapNotNull { t -> lower.indexOf(t).takeIf { it >= 0 } }.minOrNull() ?: 0
        val start = (firstHit - 80).coerceAtLeast(0)
        val end = (start + 360).coerceAtMost(text.length)
        return (if (start > 0) "…" else "") + text.substring(start, end).trim() + (if (end < text.length) "…" else "")
    }

    private fun resolveNameAndMime(uri: Uri): Pair<String, String> {
        var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty().ifBlank { "document" }
        val mime = appCtx.contentResolver.getType(uri).orEmpty()
        runCatching {
            appCtx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        }
        return name to mime
    }

    private fun readCappedBytes(uri: Uri, maxBytes: Int): ByteArray =
        appCtx.contentResolver.openInputStream(uri)?.use { ins ->
            val buf = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (total < maxBytes) {
                val r = ins.read(chunk, 0, minOf(chunk.size, maxBytes - total))
                if (r <= 0) break
                buf.write(chunk, 0, r)
                total += r
            }
            buf.toByteArray()
        } ?: ByteArray(0)

    private fun persistDoc(doc: StoredDoc) {
        val root = JSONObject()
            .put(
                "meta",
                JSONObject()
                    .put("id", doc.meta.id)
                    .put("fileName", doc.meta.fileName)
                    .put("pageCount", doc.meta.pageCount)
                    .put("ocrPages", doc.meta.ocrPages)
                    .put("chunkCount", doc.meta.chunkCount)
                    .put("wordCount", doc.meta.wordCount)
                    .put("chapters", JSONArray(doc.meta.chapters))
                    .put("importMs", doc.meta.importMs)
                    .put("createdAtMs", doc.meta.createdAtMs),
            )
            .put(
                "chunks",
                JSONArray().apply {
                    doc.chunks.forEach { c ->
                        put(
                            JSONObject()
                                .put("id", c.id)
                                .put("page", c.page)
                                .put("chapter", c.chapter)
                                .put("text", c.text),
                        )
                    }
                },
            )
        val target = File(storeDir, "${doc.meta.id}.json")
        val tmp = File(storeDir, "${doc.meta.id}.json.tmp")
        tmp.writeText(root.toString(), StandardCharsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(root.toString(), StandardCharsets.UTF_8)
            tmp.delete()
        }
    }

    private fun loadDoc(docId: String): StoredDoc? = runCatching {
        val safe = docId.replace(Regex("[^a-zA-Z0-9_-]"), "")
        val f = File(storeDir, "$safe.json")
        if (!f.exists()) return null
        val root = JSONObject(f.readText(StandardCharsets.UTF_8))
        val meta = parseMeta(root.getJSONObject("meta"))
        val arr = root.getJSONArray("chunks")
        val chunks = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            DocChunk(o.optString("id"), o.optInt("page", 1), o.optString("chapter"), o.optString("text"))
        }
        StoredDoc(meta, chunks)
    }.getOrNull()

    private fun parseMeta(o: JSONObject): IndexedDocMeta {
        val chArr = o.optJSONArray("chapters") ?: JSONArray()
        val chapters = (0 until chArr.length()).mapNotNull { chArr.optString(it).takeIf(String::isNotBlank) }
        return IndexedDocMeta(
            id = o.optString("id"),
            fileName = o.optString("fileName"),
            pageCount = o.optInt("pageCount", 1),
            ocrPages = o.optInt("ocrPages", 0),
            chunkCount = o.optInt("chunkCount", 0),
            wordCount = o.optInt("wordCount", 0),
            chapters = chapters,
            importMs = o.optLong("importMs", 0L),
            createdAtMs = o.optLong("createdAtMs", 0L),
        )
    }

    companion object {
        private const val CHUNK_SIZE = 720
        private const val CHUNK_OVERLAP = 120
        private const val MAX_TEXT_BYTES = 512 * 1024
        private const val MAX_PDF_BYTES = 20L * 1024 * 1024
        private const val MAX_IN_MEMORY_PDF_BYTES = 10L * 1024 * 1024
        private const val MAX_PDF_PAGES = 60
        private const val MAX_OCR_PAGES = 16
        private val STOPWORDS = setOf(
            "the", "and", "for", "that", "this", "with", "from", "are", "was", "were",
            "have", "has", "had", "not", "but", "you", "your", "can", "will", "into",
            "about", "what", "which", "when", "where", "how", "is", "in", "on", "at", "of", "to", "a", "an",
        )
    }
}
