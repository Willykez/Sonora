package com.example.core.common

import java.util.Locale
import kotlin.math.abs

object Formatters {
    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatAudioQuality(mimeType: String?, bitrate: Int, sampleRate: Int): String {
        val codec = when {
            mimeType == null -> "AUDIO"
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("opus", ignoreCase = true) -> "OPUS"
            mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
            mimeType.contains("wav", ignoreCase = true) || mimeType.contains("x-wav", ignoreCase = true) -> "WAV"
            mimeType.contains("alac", ignoreCase = true) -> "ALAC"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
            else -> mimeType.substringAfter('/').uppercase(Locale.US).take(6)
        }
        val khz = if (sampleRate > 0) {
            val valKhz = sampleRate / 1000.0
            if (valKhz == valKhz.toLong().toDouble()) "${valKhz.toLong()} kHz"
            else String.format(Locale.US, "%.1f kHz", valKhz)
        } else null
        val kbps = if (bitrate > 0) "${bitrate / 1000} kbps" else null
        return buildString {
            append(codec)
            if (codec == "FLAC" || codec == "WAV" || codec == "ALAC") {
                append(" · Lossless")
                if (khz != null) append(" / $khz")
            } else {
                if (kbps != null) append(" · $kbps")
                if (khz != null) append(" / $khz")
            }
        }
    }

    fun formatShortBadge(mimeType: String?, sampleRate: Int): String {
        val codec = when {
            mimeType == null -> "AUDIO"
            mimeType.contains("flac", ignoreCase = true) -> if (sampleRate >= 88200) "FLAC 24-bit" else "FLAC 16-bit"
            mimeType.contains("opus", ignoreCase = true) -> "OPUS"
            mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
            mimeType.contains("wav", ignoreCase = true) -> "WAV PCM"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
            else -> mimeType.substringAfter('/').uppercase(Locale.US).take(6)
        }
        return codec
    }

    fun formatCodecSampleRate(mimeType: String?, sampleRate: Int): String {
        val codec = when {
            mimeType == null -> "AUDIO"
            mimeType.contains("flac", ignoreCase = true) -> "FLAC"
            mimeType.contains("opus", ignoreCase = true) -> "OPUS"
            mimeType.contains("vorbis", ignoreCase = true) -> "OGG"
            mimeType.contains("wav", ignoreCase = true) || mimeType.contains("x-wav", ignoreCase = true) -> "WAV"
            mimeType.contains("alac", ignoreCase = true) -> "ALAC"
            mimeType.contains("mp4", ignoreCase = true) || mimeType.contains("aac", ignoreCase = true) -> "AAC"
            mimeType.contains("mpeg", ignoreCase = true) || mimeType.contains("mp3", ignoreCase = true) -> "MP3"
            else -> mimeType.substringAfter('/').uppercase(Locale.US).take(6)
        }
        val khz = if (sampleRate > 0) {
            val valKhz = sampleRate / 1000.0
            if (valKhz == valKhz.toLong().toDouble()) "${valKhz.toLong()} kHz"
            else String.format(Locale.US, "%.1f kHz", valKhz)
        } else null
        return if (khz != null) "$codec / $khz" else codec
    }

    fun formatStorageCompact(bytes: Long): String {
        if (bytes <= 0L) return "0 GB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return when {
            gb >= 100.0 -> String.format(Locale.US, "%.0f GB", gb)
            gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
            else -> formatFileSize(bytes)
        }
    }

    fun deviceStorageStats(): Pair<Long, Long> {
        return runCatching {
            val path = android.os.Environment.getDataDirectory().path
            val stat = android.os.StatFs(path)
            val total = stat.totalBytes.coerceAtLeast(1L)
            val free = stat.availableBytes.coerceIn(0L, total)
            (total - free) to total
        }.getOrDefault(0L to 0L)
    }

    private val VIDEO_EXTENSIONS_REGEX = Regex("""\.(mkv|mp4|avi|webm|mov|3gp|flv|wmv|m4v|ts)$""", RegexOption.IGNORE_CASE)
    private val SITE_PREFIX_REGEX = Regex(
        """^\s*(?:www\.)?(?:the)?(?:nkiri|netnaija|fzmovies|o2tvseries|waploaded|9jarocks|toxicwap|sabishare|naijaonpoint)[a-z0-9.\-]*\s*(?:\|\||\|+|[-–—_:•])\s*""",
        RegexOption.IGNORE_CASE
    )
    private val SITE_TAG_REGEX = Regex(
        """[\[(][^\]\)]*(?:nkiri|netnaija|fzmovies|o2tvseries|waploaded|9jarocks|toxicwap|sabishare|\.com|\.net|\.org|\.co|web-?dl|hdtv|bluray|brrip|x264|x265|hevc|aac|10bit|720p|1080p|2160p|480p)[^\]\)]*[\])]""",
        RegexOption.IGNORE_CASE
    )
    private val EPISODE_CODE_REGEX = Regex("""\b(s\d{1,2}e\d{1,2})\b""", RegexOption.IGNORE_CASE)
    private val ACRONYMS = setOf("MP3", "FLAC", "WAV", "AAC", "OGG", "DJ", "VDJ", "R&B", "VIP", "II", "III", "IV", "UK", "US", "TV", "OST", "HD", "4K", "EP", "LP")

    /**
     * Strips raw file extensions, uploader/site prefixes (e.g. "NKIRI.COM ||"), and website tags
     * (e.g. "(THENKIRI.COM)") while preserving episode markers like S01E01 cleanly.
     */
    fun cleanVideoTitle(raw: String): String {
        if (raw.isBlank()) return "Untitled Video"
        var cleaned = raw.trim()
        cleaned = VIDEO_EXTENSIONS_REGEX.replace(cleaned, "")
        // Strip site prefixes iteratively in case multiple appear
        repeat(2) {
            cleaned = SITE_PREFIX_REGEX.replace(cleaned, "")
        }
        cleaned = SITE_TAG_REGEX.replace(cleaned, " ")
        cleaned = cleaned
            .replace(Regex("""\b(?:the)?(?:nkiri|netnaija|fzmovies|o2tvseries)\.(?:com|net|org|ng)\b""", RegexOption.IGNORE_CASE), " ")
            .replace('_', ' ')
            .replace(Regex("""(?<!\d)\.(?!\d)"""), " ")
            .replace(Regex("""\s*\|\|\s*|\s*\|\s*"""), " · ")
            .replace(Regex("""\s{2,}"""), " ")
            .trim(' ', '-', '–', '—', '·', '.', ',')

        if (cleaned.isBlank()) {
            cleaned = VIDEO_EXTENSIONS_REGEX.replace(raw.trim(), "").trim()
        }
        cleaned = EPISODE_CODE_REGEX.replace(cleaned) { m -> "· ${m.value.uppercase(Locale.US)}" }
            .replace(Regex("""·\s*·"""), "·")
            .replace(Regex("""\s+·\s+"""), " · ")
            .trim(' ', '·')
        return formatSmartTitle(cleaned)
    }

    /**
     * Normalizes spacing, underscores, and jarring ALL-CAPS strings into readable title case
     * while preserving acronyms and intentional mixed casing.
     */
    fun formatSmartTitle(raw: String): String {
        val trimmed = raw.replace('_', ' ').replace(Regex("""\s{2,}"""), " ").trim()
        if (trimmed.isEmpty()) return raw
        val letters = trimmed.filter { it.isLetter() }
        val shouldConvertCaps = letters.length >= 6 && letters.all { it.isUpperCase() }
        if (!shouldConvertCaps) return trimmed
        return trimmed.split(' ').joinToString(" ") { word ->
            val bare = word.trim('(', ')', '[', ']', ',', '.', '-', '·')
            if (bare.uppercase(Locale.US) in ACRONYMS || EPISODE_CODE_REGEX.matches(bare)) {
                word.uppercase(Locale.US)
            } else {
                word.lowercase(Locale.US).replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
        }
    }

    /**
     * Generates deterministic pseudo-waveform amplitudes for tracks that have not yet had
     * an offline PCM peak cache computed, keyed strictly by mediaId so bars stay stable.
     */
    fun deterministicWaveform(seed: Long, barCount: Int = 72): List<Float> {
        var state = seed xor 0x5DEECE66DL
        return List(barCount) { idx ->
            state = (state * 1103515245L + 12345L) and 0x7FFFFFFFL
            val noise = (abs(state % 1000L) / 1000f)
            val envelope = when {
                idx < 6 -> 0.25f + (idx / 6f) * 0.45f
                idx > barCount - 7 -> 0.2f + ((barCount - idx) / 7f) * 0.5f
                else -> 0.5f + 0.3f * kotlin.math.sin(idx * 0.24).toFloat()
            }
            (envelope * 0.65f + noise * 0.55f).coerceIn(0.14f, 1.0f)
        }
    }
}
