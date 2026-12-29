package com.ansh.ai.data.repository

import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Key-free direct HTTPS web search (replaces Tavily).
 * Combines:
 * 1. DuckDuckGo HTML search (titles, URLs, snippets)
 * 2. Google News RSS (for news / latest / today queries, India region)
 * 3. Wikipedia REST summary fallback (factual lookups)
 */
object DirectWebSearch {

    data class SearchResult(
        val title: String,
        val snippet: String,
        val url: String,
    )

    private val SEARCH_TRIGGER = Regex(
        "\\b(search|google|find online|web search|latest|news|today|aaj|current|score|price|weather|stock|who is|what happened|breaking|update on|rate of|release date)\\b|खोज|सर्च|न्यूज़|खबर|आज|मौसम|कीमत|स्कोर",
        RegexOption.IGNORE_CASE,
    )

    fun shouldAutoSearch(query: String): Boolean {
        val clean = query.trim()
        if (clean.length < 4 || clean.length > 260) return false
        return SEARCH_TRIGGER.containsMatchIn(clean)
    }

    fun cleanQuery(raw: String): String =
        raw.trim()
            .replace(Regex("^(?:hey\\s+ansh[, ]+)?(?:please\\s+)?(?:search|google|web search|find online)(?:\\s+(?:for|about|on))?\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+(?:search karo|google karo|dhundho|batao)$", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifEmpty { raw.trim() }

    suspend fun search(rawQuery: String, maxResults: Int = 5): List<SearchResult> = withContext(Dispatchers.IO) {
        val q = cleanQuery(rawQuery)
        if (q.isBlank()) return@withContext emptyList()
        val isNews = Regex("\\b(news|latest|breaking|today|aaj|khabar|headlines)\\b|न्यूज़|खबर", RegexOption.IGNORE_CASE).containsMatchIn(rawQuery)

        val collected = mutableListOf<SearchResult>()
        if (isNews) {
            collected.addAll(searchGoogleNewsRss(q, maxResults))
        }
        if (collected.size < maxResults) {
            collected.addAll(searchDuckDuckGoHtml(q, maxResults - collected.size))
        }
        if (collected.isEmpty() && !isNews) {
            collected.addAll(searchGoogleNewsRss(q, maxResults))
        }
        if (collected.isEmpty()) {
            searchWikipediaSummary(q)?.let { collected.add(it) }
        }
        collected.distinctBy { it.url.ifBlank { it.title } }.take(maxResults)
    }

    fun formatForPrompt(results: List<SearchResult>): String {
        if (results.isEmpty()) return ""
        return buildString {
            appendLine("Live web search results:")
            results.forEachIndexed { idx, r ->
                append("${idx + 1}. ${r.title}")
                if (r.snippet.isNotBlank()) append(" — ${r.snippet}")
                if (r.url.isNotBlank()) append(" (${r.url})")
                appendLine()
            }
        }.trim()
    }

    fun formatForToolReply(results: List<SearchResult>): String {
        if (results.isEmpty()) return "No live web results found."
        return results.joinToString("\n") { r ->
            buildString {
                append("• ${r.title}")
                if (r.snippet.isNotBlank()) append(": ${r.snippet}")
                if (r.url.isNotBlank()) append("\n  ${r.url}")
            }
        }
    }

    private fun searchDuckDuckGoHtml(query: String, limit: Int): List<SearchResult> = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val html = fetchText("https://html.duckduckgo.com/html/?q=$enc")
        val linkPattern = Pattern.compile("<a[^>]*class=\"result__a\"[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>", Pattern.DOTALL)
        val snippetPattern = Pattern.compile("<a[^>]*class=\"result__snippet\"[^>]*>(.*?)</a>|<div[^>]*class=\"result__snippet\"[^>]*>(.*?)</div>", Pattern.DOTALL)
        val linkMatcher = linkPattern.matcher(html)
        val snippetMatcher = snippetPattern.matcher(html)
        val out = mutableListOf<SearchResult>()
        while (linkMatcher.find() && out.size < limit) {
            val rawHref = stripHtml(linkMatcher.group(1).orEmpty())
            val title = stripHtml(linkMatcher.group(2).orEmpty())
            val snippet = if (snippetMatcher.find()) {
                stripHtml(snippetMatcher.group(1) ?: snippetMatcher.group(2).orEmpty())
            } else {
                ""
            }
            val url = unwrapDuckDuckGoUrl(rawHref)
            if (title.isNotBlank()) {
                out.add(SearchResult(title = title.take(140), snippet = snippet.take(240), url = url))
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun searchGoogleNewsRss(query: String, limit: Int): List<SearchResult> = runCatching {
        val enc = URLEncoder.encode(query, "UTF-8")
        val xml = fetchText("https://news.google.com/rss/search?q=$enc&hl=en-IN&gl=IN&ceid=IN:en")
        val itemPattern = Pattern.compile("<item>(.*?)</item>", Pattern.DOTALL)
        val titlePattern = Pattern.compile("<title>(.*?)</title>", Pattern.DOTALL)
        val linkPattern = Pattern.compile("<link>(.*?)</link>", Pattern.DOTALL)
        val pubPattern = Pattern.compile("<pubDate>(.*?)</pubDate>", Pattern.DOTALL)
        val out = mutableListOf<SearchResult>()
        val items = itemPattern.matcher(xml)
        while (items.find() && out.size < limit) {
            val block = items.group(1).orEmpty()
            val tMatch = titlePattern.matcher(block)
            val lMatch = linkPattern.matcher(block)
            val pMatch = pubPattern.matcher(block)
            val title = if (tMatch.find()) stripHtml(tMatch.group(1).orEmpty()) else ""
            val url = if (lMatch.find()) stripHtml(lMatch.group(1).orEmpty()) else ""
            val date = if (pMatch.find()) stripHtml(pMatch.group(1).orEmpty()).take(16) else ""
            if (title.isNotBlank()) {
                out.add(SearchResult(title = title.take(150), snippet = date, url = url))
            }
        }
        out
    }.getOrDefault(emptyList())

    private fun searchWikipediaSummary(query: String): SearchResult? = runCatching {
        val slug = Uri.encode(query.replace(' ', '_'))
        val raw = fetchText("https://en.wikipedia.org/api/rest_v1/page/summary/$slug")
        val obj = JSONObject(raw)
        val title = obj.optString("title").trim()
        val extract = obj.optString("extract").trim()
        val url = obj.optJSONObject("content_urls")?.optJSONObject("desktop")?.optString("page").orEmpty()
        if (title.isNotBlank() && extract.isNotBlank()) {
            SearchResult(title = title, snippet = extract.take(260), url = url)
        } else {
            null
        }
    }.getOrNull()

    private fun unwrapDuckDuckGoUrl(href: String): String {
        val idx = href.indexOf("uddg=")
        if (idx == -1) return href
        val encoded = href.substring(idx + 5).substringBefore('&')
        return runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(href)
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<!\\[CDATA\\[(.*?)]]>", RegexOption.DOT_MATCHES_ALL), "$1")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun fetchText(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 7_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android; ANSH Assistant)")
            setRequestProperty("Accept", "text/html,application/xml,application/json;q=0.9,*/*;q=0.8")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
