package com.example.data.metadata

import android.content.Context
import android.net.Uri
import com.example.core.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/**
 * Safe M3U/M3U8 playlist importer/exporter.
 * Treats imported playlist text as untrusted input with hard size caps and path/URI sanitization.
 */
object M3uPlaylistCodec {
    private const val MAX_M3U_BYTES = 1024 * 1024 // 1 MB

    fun export(playlistName: String, items: List<MediaItemModel>): String {
        val safeName = playlistName.replace(Regex("""[\r\n]+"""), " ").trim()
        return buildString {
            appendLine("#EXTM3U")
            appendLine("#PLAYLIST:$safeName")
            for (item in items) {
                val secs = (item.durationMs / 1000L).coerceAtLeast(0L)
                val label = "${item.artist} - ${item.title}".replace(Regex("""[\r\n]+"""), " ")
                appendLine("#EXTINF:$secs,$label")
                appendLine(item.contentUri)
            }
        }
    }

    suspend fun importAndMatch(
        context: Context,
        uri: Uri,
        library: List<MediaItemModel>
    ): List<MediaItemModel> = withContext(Dispatchers.IO) {
        val text = runCatching { readBoundedUtf8(context, uri) }.getOrNull() ?: return@withContext emptyList()
        val byUri = library.associateBy { it.contentUri }
        val byDisplayName = library.associateBy { it.displayName.lowercase() }
        val matched = mutableListOf<MediaItemModel>()
        val seenIds = mutableSetOf<Long>()

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val direct = byUri[line]
            val byName = byDisplayName[line.substringAfterLast('/').substringAfterLast('\\').lowercase()]
            val found = direct ?: byName
            if (found != null && seenIds.add(found.id)) {
                matched += found
            }
        }
        matched
    }

    suspend fun writeToUri(context: Context, uri: Uri, content: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                true
            } ?: false
        }.getOrDefault(false)
    }

    private fun readBoundedUtf8(context: Context, uri: Uri): String? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > MAX_M3U_BYTES) return null
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
