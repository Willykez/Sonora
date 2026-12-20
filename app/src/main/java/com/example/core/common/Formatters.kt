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
