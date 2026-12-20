package com.example.feature.lyrics

import android.content.Context
import android.net.Uri
import com.example.core.database.dao.LyricsDao
import com.example.core.database.entity.LyricsEntity
import com.example.core.domain.model.LyricsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class LyricsRepository(
    private val context: Context,
    private val lyricsDao: LyricsDao
) {
    fun observeLyrics(mediaId: Long?): Flow<LyricsState> {
        if (mediaId == null || mediaId <= 0L) return flowOf(LyricsState())
        return lyricsDao.observeForMedia(mediaId).map { entity ->
            if (entity == null) {
                LyricsState(mediaId = mediaId)
            } else {
                val parsed = LrcParser.parse(entity.content)
                LyricsState(
                    mediaId = mediaId,
                    lines = parsed.lines,
                    rawText = entity.content,
                    isSynced = parsed.isSynced,
                    offsetMs = entity.offsetMs,
                    sourceLabel = if (entity.sourceUri != null) "Local .lrc" else "Saved Lyrics"
                )
            }
        }
    }

    suspend fun saveManualLyrics(mediaId: Long, content: String, offsetMs: Long = 0L) {
        val parsed = LrcParser.parse(content)
        withContext(Dispatchers.IO) {
            lyricsDao.upsert(
                LyricsEntity(
                    mediaId = mediaId,
                    content = content,
                    isSynced = parsed.isSynced,
                    offsetMs = offsetMs,
                    sourceUri = null
                )
            )
        }
    }

    suspend fun importLrcFromUri(mediaId: Long, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val text = runCatching { readBoundedLrc(uri) }.getOrNull() ?: return@withContext false
        val parsed = LrcParser.parse(text)
        if (parsed.lines.isEmpty()) return@withContext false
        lyricsDao.upsert(
            LyricsEntity(
                mediaId = mediaId,
                content = text,
                isSynced = parsed.isSynced,
                offsetMs = parsed.offsetMs,
                sourceUri = uri.toString()
            )
        )
        true
    }

    suspend fun adjustOffset(mediaId: Long, newOffsetMs: Long) {
        withContext(Dispatchers.IO) {
            lyricsDao.updateOffset(mediaId, newOffsetMs.coerceIn(-15_000L, 15_000L))
        }
    }

    private fun readBoundedLrc(uri: Uri): String? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        stream.use { input ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > 1024 * 1024) return null // 1 MB safety limit
                out.write(buf, 0, read)
            }
            return out.toString(Charsets.UTF_8.name())
        }
    }
}
