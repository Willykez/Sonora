package com.example.feature.lyrics

import com.example.core.domain.model.LyricLine

/**
 * Safe .lrc parser supporting multi-timestamp lines ([00:12.34][00:45.67]Line),
 * [offset:+/-ms] tags, and unsynchronized plain-text fallback without crashing on corrupt input.
 */
object LrcParser {
    private const val MAX_LRC_CHARS = 512_000
    private val TIMESTAMP_TAG = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d+)\s*]""", RegexOption.IGNORE_CASE)

    data class ParsedLrc(
        val lines: List<LyricLine>,
        val isSynced: Boolean,
        val offsetMs: Long
    )

    fun parse(rawContent: String): ParsedLrc {
        if (rawContent.isBlank() || rawContent.length > MAX_LRC_CHARS) {
            return ParsedLrc(emptyList(), isSynced = false, offsetMs = 0L)
        }
        val text = rawContent.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
        val offsetMs = OFFSET_TAG.find(text)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L

        val syncedLines = mutableListOf<LyricLine>()
        val plainLines = mutableListOf<String>()

        for (rawLine in text.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) continue
            val matches = TIMESTAMP_TAG.findAll(trimmed).toList()
            if (matches.isNotEmpty()) {
                val lyricBody = trimmed.replace(TIMESTAMP_TAG, "").trim()
                if (lyricBody.isNotEmpty()) {
                    for (m in matches) {
                        val min = m.groupValues[1].toLongOrNull() ?: continue
                        val sec = m.groupValues[2].toLongOrNull() ?: continue
                        val fracRaw = m.groupValues[3]
                        val ms = when (fracRaw.length) {
                            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                            3 -> fracRaw.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val timeMs = (min * 60L + sec) * 1000L + ms
                        syncedLines += LyricLine(startTimeMs = timeMs, endTimeMs = null, text = lyricBody)
                    }
                }
            } else if (!trimmed.startsWith("[")) {
                plainLines += trimmed
            }
        }

        if (syncedLines.isNotEmpty()) {
            val sorted = syncedLines.sortedBy { it.startTimeMs }
            val withEndTimes = sorted.mapIndexed { idx, line ->
                line.copy(endTimeMs = sorted.getOrNull(idx + 1)?.startTimeMs)
            }
            return ParsedLrc(withEndTimes, isSynced = true, offsetMs = offsetMs)
        }

        val fallback = plainLines.mapIndexed { idx, txt ->
            LyricLine(startTimeMs = idx * 1000L, endTimeMs = null, text = txt)
        }
        return ParsedLrc(fallback, isSynced = false, offsetMs = 0L)
    }

    fun findActiveLineIndex(lines: List<LyricLine>, positionMs: Long, offsetMs: Long): Int {
        if (lines.isEmpty()) return -1
        val adjusted = positionMs + offsetMs
        var active = 0
        for (i in lines.indices) {
            if (lines[i].startTimeMs <= adjusted) active = i else break
        }
        return active
    }
}
