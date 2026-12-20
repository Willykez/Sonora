package com.example.playback.subtitles

import android.content.Context
import android.net.Uri
import com.example.core.domain.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Resilient subtitle parser treating external .srt, .vtt, and .ass/.ssa files as untrusted input.
 * Caps file read size to prevent OOM, strips BOM, ignores malformed cues without crashing,
 * and supports instant offset-adjusted cue lookup.
 */
object SubtitleParser {
    private const val MAX_SUBTITLE_BYTES = 2 * 1024 * 1024 // 2 MB hard safety cap
    private val TIMESTAMP_REGEX = Regex("""(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})|(\d{2}):(\d{2})[,.](\d{1,3})""")
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val ASS_TAG_REGEX = Regex("""\{[^}]*\}""")

    suspend fun loadFromUri(context: Context, uri: Uri): List<SubtitleCue> = withContext(Dispatchers.IO) {
        val raw = runCatching { readBoundedUtf8(context, uri) }.getOrNull() ?: return@withContext emptyList()
        val ext = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase().orEmpty()
        parse(raw, ext)
    }

    fun parse(content: String, formatHint: String = ""): List<SubtitleCue> {
        val cleaned = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        return when {
            formatHint in listOf("ass", "ssa") || cleaned.contains("[Events]", ignoreCase = true) -> parseAss(cleaned)
            else -> parseSrtOrVtt(cleaned)
        }.sortedBy { it.startTimeMs }
    }

    fun findActiveCue(cues: List<SubtitleCue>, positionMs: Long, offsetMs: Long): SubtitleCue? {
        if (cues.isEmpty()) return null
        val adjusted = positionMs - offsetMs
        return cues.firstOrNull { adjusted in it.startTimeMs..it.endTimeMs }
    }

    private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
        val blocks = text.split(Regex("""\n{2,}"""))
        val cues = mutableListOf<SubtitleCue>()
        for (block in blocks) {
            val lines = block.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val timingIdx = lines.indexOfFirst { it.contains("-->") }
            if (timingIdx < 0) continue
            val timingLine = lines[timingIdx]
            val parts = timingLine.split("-->")
            if (parts.size < 2) continue
            val start = parseTimestampMs(parts[0].trim()) ?: continue
            val end = parseTimestampMs(parts[1].trim().substringBefore(' ')) ?: continue
            if (end <= start) continue
            val body = lines.drop(timingIdx + 1)
                .joinToString("\n")
                .replace(HTML_TAG_REGEX, "")
                .trim()
            if (body.isNotEmpty()) {
                cues += SubtitleCue(startTimeMs = start, endTimeMs = end, text = body)
            }
        }
        return cues
    }

    private fun parseAss(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        var inEvents = false
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.equals("[Events]", ignoreCase = true)) {
                inEvents = true
                continue
            }
            if (!inEvents || !trimmed.startsWith("Dialogue:", ignoreCase = true)) continue
            val fields = trimmed.substringAfter(':').split(',', limit = 10)
            if (fields.size < 10) continue
            val start = parseAssTimeMs(fields[1].trim()) ?: continue
            val end = parseAssTimeMs(fields[2].trim()) ?: continue
            val body = fields[9]
                .replace(ASS_TAG_REGEX, "")
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .trim()
            if (body.isNotEmpty() && end > start) {
                cues += SubtitleCue(startTimeMs = start, endTimeMs = end, text = body)
            }
        }
        return cues
    }

    private fun parseTimestampMs(raw: String): Long? {
        val match = TIMESTAMP_REGEX.find(raw) ?: return null
        val g = match.groupValues
        return if (g[1].isNotEmpty()) {
            val h = g[1].toLongOrNull() ?: 0L
            val m = g[2].toLongOrNull() ?: 0L
            val s = g[3].toLongOrNull() ?: 0L
            val ms = g[4].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            ((h * 3600L) + (m * 60L) + s) * 1000L + ms
        } else {
            val m = g[5].toLongOrNull() ?: 0L
            val s = g[6].toLongOrNull() ?: 0L
            val ms = g[7].padEnd(3, '0').take(3).toLongOrNull() ?: 0L
            ((m * 60L) + s) * 1000L + ms
        }
    }

    private fun parseAssTimeMs(raw: String): Long? {
        val parts = raw.split(':')
        if (parts.size != 3) return null
        val h = parts[0].toLongOrNull() ?: return null
        val m = parts[1].toLongOrNull() ?: return null
        val secParts = parts[2].split('.')
        val s = secParts.getOrNull(0)?.toLongOrNull() ?: return null
        val cs = secParts.getOrNull(1)?.padEnd(2, '0')?.take(2)?.toLongOrNull() ?: 0L
        return ((h * 3600L) + (m * 60L) + s) * 1000L + (cs * 10L)
    }

    private fun readBoundedUtf8(context: Context, uri: Uri): String? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_SUBTITLE_BYTES) return null // Reject oversized untrusted file safely
                out.write(buffer, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
