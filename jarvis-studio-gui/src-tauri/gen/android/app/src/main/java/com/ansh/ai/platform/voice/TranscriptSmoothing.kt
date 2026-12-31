package com.ansh.ai.platform.voice

private val PUNCTUATION_ATTACH = setOf('.', ',', '!', '?', ':', ';', ')', ']')

/**
 * Joins streaming Gemini Live transcription chunks smoothly:
 * - Normalizes line breaks / tabs to single spaces
 * - Collapses accidental double spaces
 * - Keeps punctuation flush against the preceding word (`"hello ,"` -> `"hello,"`)
 * - Preserves legitimate mid-word splits (`"Hel"` + `"lo"` -> `"Hello"`) without
 *   injecting bogus spaces.
 */
internal fun appendTranscriptChunkSmart(buf: StringBuilder, rawChunk: String) {
    val cleaned = rawChunk.replace(Regex("[\\r\\n\\t]+"), " ").replace(Regex(" {2,}"), " ")
    if (cleaned.isEmpty()) return
    if (buf.isEmpty()) {
        buf.append(cleaned.trimStart())
        return
    }
    var toAppend = cleaned
    val prev = buf[buf.length - 1]
    if (prev.isWhitespace() && toAppend.startsWith(" ")) {
        toAppend = toAppend.trimStart()
        if (toAppend.isEmpty()) return
    }
    if (prev.isWhitespace() && toAppend[0] in PUNCTUATION_ATTACH) {
        buf.setLength(buf.length - 1)
    }
    buf.append(toAppend)
}
