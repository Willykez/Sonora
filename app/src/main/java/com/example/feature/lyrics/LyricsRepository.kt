package com.example.feature.lyrics

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.core.database.dao.LyricsDao
import com.example.core.database.entity.LyricsEntity
import com.example.core.domain.model.LyricsState
import com.example.core.domain.model.MediaItemModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

class LyricsRepository(
    private val context: Context,
    private val lyricsDao: LyricsDao
) {
    /**
     * Observes saved/imported lyrics for [track] first; if none are stored in Room,
     * automatically scans the track's folder (SAF tree, MediaStore.Files, or direct readable path)
     * for matching `.lrc` (synced) or `.txt` (plain) files, plus embedded ID3v2 `USLT` lyrics tags.
     */
    fun observeLyricsForTrack(track: MediaItemModel?, safTreeUris: Set<String> = emptySet()): Flow<LyricsState> {
        if (track == null || track.id <= 0L) return flowOf(LyricsState())
        return lyricsDao.observeForMedia(track.id).flatMapLatest { entity ->
            if (entity != null) {
                val parsed = LrcParser.parse(entity.content)
                flowOf(
                    LyricsState(
                        mediaId = track.id,
                        lines = parsed.lines,
                        rawText = entity.content,
                        isSynced = parsed.isSynced,
                        offsetMs = entity.offsetMs,
                        sourceLabel = when {
                            entity.sourceUri?.endsWith(".txt", ignoreCase = true) == true -> "Local .txt"
                            entity.sourceUri != null -> "Local .lrc"
                            else -> "Saved"
                        }
                    )
                )
            } else {
                flow {
                    val detected = autoDetectLyrics(track, safTreeUris)
                    emit(detected ?: LyricsState(mediaId = track.id, sourceLabel = "None"))
                }
            }
        }
    }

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
                    sourceLabel = if (entity.sourceUri != null) "Local .lrc" else "Saved"
                )
            }
        }
    }

    private suspend fun autoDetectLyrics(
        track: MediaItemModel,
        safTreeUris: Set<String>
    ): LyricsState? = withContext(Dispatchers.IO) {
        val baseFromFile = track.displayName.substringBeforeLast('.').trim()
        val baseFromTitle = track.title.trim()
        val candidateNorms = buildSet {
            if (baseFromFile.isNotBlank()) add(normalizeName(baseFromFile))
            if (baseFromTitle.isNotBlank()) add(normalizeName(baseFromTitle))
            if (track.artist.isNotBlank() && baseFromTitle.isNotBlank()) {
                add(normalizeName("${track.artist} - $baseFromTitle"))
            }
        }.filter { it.length >= 2 }.toSet()

        if (candidateNorms.isNotEmpty()) {
            // 1. Check same SAF directory if track lives inside a mounted document tree
            if (track.folderPath.startsWith("content://")) {
                findInSafDirectory(Uri.parse(track.folderPath), candidateNorms)?.let { (text, ext, uriStr) ->
                    return@withContext toLyricsState(track.id, text, if (ext == "lrc") "Local .lrc" else "Local .txt", uriStr)
                }
            }

            // 2. Check mounted SAF roots (shallow) in case MediaStore track has a sibling there
            for (treeStr in safTreeUris.take(6)) {
                runCatching { findInSafDirectory(Uri.parse(treeStr), candidateNorms) }.getOrNull()
                    ?.let { (text, ext, uriStr) ->
                        return@withContext toLyricsState(track.id, text, if (ext == "lrc") "Local .lrc" else "Local .txt", uriStr)
                    }
            }

            // 3. Check MediaStore.Files for matching .lrc / .txt in the track's folder
            findInMediaStore(track.folderPath, candidateNorms)?.let { (text, ext, uriStr) ->
                return@withContext toLyricsState(track.id, text, if (ext == "lrc") "Local .lrc" else "Local .txt", uriStr)
            }

            // 4. Direct readable sibling file check (works on older Android or app-owned dirs)
            findDirectSiblingFile(track.folderPath, baseFromFile, baseFromTitle)?.let { (text, ext, path) ->
                return@withContext toLyricsState(track.id, text, if (ext == "lrc") "Local .lrc" else "Local .txt", path)
            }
        }

        // 5. Lightweight embedded ID3v2 USLT lyrics extraction (bounded read, safe on malformed files)
        extractEmbeddedUsltLyrics(Uri.parse(track.contentUri))?.let { embeddedText ->
            val parsed = LrcParser.parse(embeddedText)
            if (parsed.lines.isNotEmpty()) {
                return@withContext LyricsState(
                    mediaId = track.id,
                    lines = parsed.lines,
                    rawText = embeddedText,
                    isSynced = parsed.isSynced,
                    offsetMs = parsed.offsetMs,
                    sourceLabel = "Embedded"
                )
            }
        }
        null
    }

    private fun toLyricsState(mediaId: Long, text: String, sourceLabel: String, sourceUri: String): LyricsState? {
        val parsed = LrcParser.parse(text)
        if (parsed.lines.isEmpty()) return null
        return LyricsState(
            mediaId = mediaId,
            lines = parsed.lines,
            rawText = text,
            isSynced = parsed.isSynced,
            offsetMs = parsed.offsetMs,
            sourceLabel = sourceLabel
        )
    }

    private fun findInSafDirectory(
        dirUri: Uri,
        candidateNorms: Set<String>
    ): Triple<String, String, String>? {
        val dir = runCatching { DocumentFile.fromTreeUri(context, dirUri) }.getOrNull() ?: return null
        val files = runCatching { dir.listFiles() }.getOrNull() ?: return null
        var txtCandidate: DocumentFile? = null
        var lrcCandidate: DocumentFile? = null

        for (file in files) {
            if (!file.isFile) continue
            val name = file.name.orEmpty()
            val ext = name.substringAfterLast('.', "").lowercase()
            if (ext != "lrc" && ext != "txt") continue
            val stemNorm = normalizeName(name.substringBeforeLast('.'))
            if (stemNorm in candidateNorms) {
                if (ext == "lrc") {
                    lrcCandidate = file
                    break
                } else if (txtCandidate == null) {
                    txtCandidate = file
                }
            }
        }
        val chosen = lrcCandidate ?: txtCandidate ?: return null
        val ext = chosen.name.orEmpty().substringAfterLast('.', "txt").lowercase()
        val text = runCatching { readBoundedLrc(chosen.uri) }.getOrNull() ?: return null
        return Triple(text, ext, chosen.uri.toString())
    }

    private fun findInMediaStore(
        folderPath: String,
        candidateNorms: Set<String>
    ): Triple<String, String, String>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val cleanRel = folderPath.trim('/')
        if (cleanRel.isBlank() || cleanRel.startsWith("content:")) return null

        val uri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )
        val selection = "${MediaStore.Files.FileColumns.RELATIVE_PATH} LIKE ? AND (" +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.lrc' OR " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE '%.txt')"
        val args = arrayOf("$cleanRel%")

        var txtMatch: Pair<Uri, String>? = null
        var lrcMatch: Pair<Uri, String>? = null

        runCatching {
            context.contentResolver.query(uri, projection, selection, args, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameCol).orEmpty()
                    val ext = name.substringAfterLast('.', "").lowercase()
                    val stemNorm = normalizeName(name.substringBeforeLast('.'))
                    if (stemNorm in candidateNorms) {
                        val fileUri = ContentUris.withAppendedId(uri, cursor.getLong(idCol))
                        if (ext == "lrc") {
                            lrcMatch = fileUri to "lrc"
                            break
                        } else if (txtMatch == null) {
                            txtMatch = fileUri to "txt"
                        }
                    }
                }
            }
        }
        val chosen = lrcMatch ?: txtMatch ?: return null
        val text = runCatching { readBoundedLrc(chosen.first) }.getOrNull() ?: return null
        return Triple(text, chosen.second, chosen.first.toString())
    }

    private fun findDirectSiblingFile(
        folderPath: String,
        baseFromFile: String,
        baseFromTitle: String
    ): Triple<String, String, String>? {
        if (folderPath.startsWith("content://") || folderPath.isBlank()) return null
        val rootDir = runCatching {
            val direct = File(folderPath)
            if (direct.isDirectory) direct else File(Environment.getExternalStorageDirectory(), folderPath.trim('/'))
        }.getOrNull() ?: return null
        if (!rootDir.canRead()) return null

        val bases = listOf(baseFromFile, baseFromTitle).filter { it.isNotBlank() }.distinct()
        val exts = listOf("lrc", "txt")
        for (ext in exts) {
            for (base in bases) {
                val file = File(rootDir, "$base.$ext")
                if (file.isFile && file.canRead() && file.length() in 1L..(1024L * 1024L)) {
                    val text = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
                    if (!text.isNullOrBlank()) return Triple(text, ext, file.absolutePath)
                }
            }
        }
        return null
    }

    private fun extractEmbeddedUsltLyrics(uri: Uri): String? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val header = ByteArray(10)
                if (input.read(header) < 10) return null
                if (header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() || header[2] != '3'.code.toByte()) {
                    return null
                }
                val versionMajor = header[3].toInt() and 0xFF
                val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
                    ((header[7].toInt() and 0x7F) shl 14) or
                    ((header[8].toInt() and 0x7F) shl 7) or
                    (header[9].toInt() and 0x7F)
                val boundedSize = tagSize.coerceIn(0, 512 * 1024)
                val data = ByteArray(boundedSize)
                var offset = 0
                while (offset < boundedSize) {
                    val read = input.read(data, offset, boundedSize - offset)
                    if (read <= 0) break
                    offset += read
                }
                parseId3Uslt(data, offset, versionMajor)
            }
        }.getOrNull()
    }

    private fun parseId3Uslt(data: ByteArray, length: Int, versionMajor: Int): String? {
        var pos = 0
        while (pos + 10 <= length) {
            val id = String(data, pos, 4, Charsets.ISO_8859_1)
            if (id[0].code == 0) break
            val frameSize = if (versionMajor == 4) {
                ((data[pos + 4].toInt() and 0x7F) shl 21) or
                    ((data[pos + 5].toInt() and 0x7F) shl 14) or
                    ((data[pos + 6].toInt() and 0x7F) shl 7) or
                    (data[pos + 7].toInt() and 0x7F)
            } else {
                ((data[pos + 4].toInt() and 0xFF) shl 24) or
                    ((data[pos + 5].toInt() and 0xFF) shl 16) or
                    ((data[pos + 6].toInt() and 0xFF) shl 8) or
                    (data[pos + 7].toInt() and 0xFF)
            }
            if (frameSize <= 0 || pos + 10 + frameSize > length) break
            if (id == "USLT" && frameSize > 5) {
                val frameStart = pos + 10
                val encoding = data[frameStart].toInt() and 0xFF
                val payloadStart = frameStart + 4 // encoding + 3-byte language code
                val payloadEnd = frameStart + frameSize
                val isWide = encoding == 1 || encoding == 2
                var textStart = payloadStart
                if (isWide) {
                    while (textStart + 1 < payloadEnd) {
                        if (data[textStart] == 0.toByte() && data[textStart + 1] == 0.toByte()) {
                            textStart += 2
                            break
                        }
                        textStart += 2
                    }
                } else {
                    while (textStart < payloadEnd) {
                        if (data[textStart] == 0.toByte()) {
                            textStart += 1
                            break
                        }
                        textStart += 1
                    }
                }
                if (textStart < payloadEnd) {
                    val charset = when (encoding) {
                        1 -> Charsets.UTF_16
                        2 -> Charsets.UTF_16BE
                        3 -> Charsets.UTF_8
                        else -> Charsets.ISO_8859_1
                    }
                    val decoded = String(data, textStart, payloadEnd - textStart, charset).trim('\u0000', ' ', '\r', '\n')
                    if (decoded.length > 4) return decoded
                }
            }
            pos += 10 + frameSize
        }
        return null
    }

    private fun normalizeName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("""[^a-z0-9]+"""), "")
            .trim()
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

    suspend fun clearLyrics(mediaId: Long) {
        withContext(Dispatchers.IO) {
            lyricsDao.deleteForMedia(mediaId)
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
