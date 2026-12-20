package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.core.database.SonoraDatabase
import com.example.core.database.entity.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanResult(
    val audioCount: Int,
    val videoCount: Int,
    val durationMs: Long
)

class LocalMediaScanner(
    private val context: Context,
    private val database: SonoraDatabase
) {
    suspend fun scanMediaStore(): ScanResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val mediaDao = database.mediaDao()
        val metaDao = database.libraryMetaDao()

        val audioItems = queryAudioMediaStore()
        val videoItems = queryVideoMediaStore()

        val allUrisAudio = audioItems.map { it.contentUri }
        val allUrisVideo = videoItems.map { it.contentUri }

        if (audioItems.isNotEmpty()) {
            mediaDao.upsertAll(audioItems)
            mediaDao.deleteStaleByKind("AUDIO", allUrisAudio)
        }
        if (videoItems.isNotEmpty()) {
            mediaDao.upsertAll(videoItems)
            mediaDao.deleteStaleByKind("VIDEO", allUrisVideo)
        }

        val combined = audioItems + videoItems
        val artists = combined.map { ArtistEntity(name = it.artist) }.distinctBy { it.name }
        if (artists.isNotEmpty()) metaDao.insertArtists(artists)

        val albums = audioItems
            .filter { it.albumId != null }
            .distinctBy { it.albumId }
            .map {
                AlbumEntity(
                    mediaStoreAlbumId = it.albumId!!,
                    title = it.album,
                    artist = it.artist,
                    artworkUri = it.artworkUri
                )
            }
        if (albums.isNotEmpty()) metaDao.upsertAlbums(albums)

        val folders = combined
            .distinctBy { it.folderPath }
            .map { FolderEntity(path = it.folderPath, name = it.folderName) }
        if (folders.isNotEmpty()) metaDao.upsertFolders(folders)

        val finishedAt = System.currentTimeMillis()
        metaDao.insertScanRecord(
            ScanRecordEntity(
                startedAt = startedAt,
                finishedAt = finishedAt,
                audioCount = audioItems.size,
                videoCount = videoItems.size,
                source = "MediaStore"
            )
        )

        ScanResult(
            audioCount = audioItems.size,
            videoCount = videoItems.size,
            durationMs = finishedAt - startedAt
        )
    }

    suspend fun scanSafTree(treeUri: Uri): ScanResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
            ?: return@withContext ScanResult(0, 0, 0L)

        val found = mutableListOf<MediaItemEntity>()
        traverseDocumentTree(rootDoc, rootDoc.name ?: "SAF Folder", found, depth = 0)

        if (found.isNotEmpty()) {
            database.mediaDao().upsertAll(found)
            database.libraryMetaDao().upsertFolders(
                listOf(
                    FolderEntity(
                        path = treeUri.toString(),
                        name = rootDoc.name ?: "Picked Folder",
                        isSafTree = true,
                        treeUri = treeUri.toString()
                    )
                )
            )
        }

        val audioCount = found.count { it.kind == "AUDIO" }
        val videoCount = found.count { it.kind == "VIDEO" }
        val finishedAt = System.currentTimeMillis()

        database.libraryMetaDao().insertScanRecord(
            ScanRecordEntity(
                startedAt = startedAt,
                finishedAt = finishedAt,
                audioCount = audioCount,
                videoCount = videoCount,
                source = "SAF: ${rootDoc.name ?: "Folder"}"
            )
        )

        ScanResult(audioCount, videoCount, finishedAt - startedAt)
    }

    private fun traverseDocumentTree(
        dir: DocumentFile,
        folderName: String,
        output: MutableList<MediaItemEntity>,
        depth: Int
    ) {
        if (depth > 4) return
        val children = runCatching { dir.listFiles() }.getOrNull() ?: return
        if (children.any { it.name == ".nomedia" }) return

        for (file in children) {
            if (file.isDirectory) {
                traverseDocumentTree(file, file.name ?: folderName, output, depth + 1)
            } else if (file.isFile) {
                val mime = file.type.orEmpty()
                val name = file.name.orEmpty()
                val isAudio = mime.startsWith("audio/") || AUDIO_EXTENSIONS.any { name.endsWith(it, true) }
                val isVideo = mime.startsWith("video/") || VIDEO_EXTENSIONS.any { name.endsWith(it, true) }
                if (!isAudio && !isVideo) continue

                val title = name.substringBeforeLast('.').ifBlank { name }
                val uriStr = file.uri.toString()
                output += MediaItemEntity(
                    mediaStoreId = uriStr.hashCode().toLong(),
                    contentUri = uriStr,
                    title = title,
                    displayName = name,
                    artist = if (isAudio) "Local Artist" else "Local Video",
                    album = folderName,
                    albumId = null,
                    genre = "Unknown",
                    folderPath = dir.uri.toString(),
                    folderName = folderName,
                    kind = if (isAudio) "AUDIO" else "VIDEO",
                    mimeType = mime.ifBlank { if (isAudio) "audio/*" else "video/*" },
                    durationMs = 0L,
                    sizeBytes = file.length(),
                    bitrate = 0,
                    sampleRate = 0,
                    width = 0,
                    height = 0,
                    dateAddedSec = (file.lastModified() / 1000L),
                    dateModifiedSec = (file.lastModified() / 1000L),
                    artworkUri = if (isVideo) uriStr else null
                )
            }
        }
    }

    private fun queryAudioMediaStore(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DURATION} > 10000"
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
                val relPathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val albumId = if (cursor.isNull(albumIdCol)) null else cursor.getLong(albumIdCol)
                    val artUri = albumId?.let { ContentUris.withAppendedId(albumArtBase, it).toString() }
                    val relPath = if (relPathCol >= 0 && !cursor.isNull(relPathCol)) {
                        cursor.getString(relPathCol).trimEnd('/')
                    } else "Music"
                    val folderName = relPath.substringAfterLast('/').ifBlank { "Music" }
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')

                    result += MediaItemEntity(
                        mediaStoreId = id,
                        contentUri = contentUri,
                        title = title,
                        displayName = displayName,
                        artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: "Unknown Artist",
                        album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" }
                            ?: "Unknown Album",
                        albumId = albumId,
                        genre = "Local Audio",
                        folderPath = relPath,
                        folderName = folderName,
                        kind = "AUDIO",
                        mimeType = cursor.getString(mimeCol).orEmpty().ifBlank { "audio/mpeg" },
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        bitrate = 0,
                        sampleRate = 48000,
                        width = 0,
                        height = 0,
                        dateAddedSec = cursor.getLong(addedCol),
                        dateModifiedSec = cursor.getLong(modCol),
                        artworkUri = artUri
                    )
                }
            }
        }
        return result
    }

    private fun queryVideoMediaStore(): List<MediaItemEntity> {
        val result = mutableListOf<MediaItemEntity>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val addedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val modCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                val relPathCol = cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val relPath = if (relPathCol >= 0 && !cursor.isNull(relPathCol)) {
                        cursor.getString(relPathCol).trimEnd('/')
                    } else "Movies"
                    val folderName = relPath.substringAfterLast('/').ifBlank { "Movies" }
                    val displayName = cursor.getString(nameCol).orEmpty()
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')

                    result += MediaItemEntity(
                        mediaStoreId = id,
                        contentUri = contentUri,
                        title = title,
                        displayName = displayName,
                        artist = folderName,
                        album = folderName,
                        albumId = null,
                        genre = "Video",
                        folderPath = relPath,
                        folderName = folderName,
                        kind = "VIDEO",
                        mimeType = cursor.getString(mimeCol).orEmpty().ifBlank { "video/mp4" },
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        sizeBytes = cursor.getLong(sizeCol).coerceAtLeast(0L),
                        bitrate = 0,
                        sampleRate = 0,
                        width = cursor.getInt(widthCol).coerceAtLeast(0),
                        height = cursor.getInt(heightCol).coerceAtLeast(0),
                        dateAddedSec = cursor.getLong(addedCol),
                        dateModifiedSec = cursor.getLong(modCol),
                        artworkUri = contentUri
                    )
                }
            }
        }
        return result
    }

    companion object {
        private val AUDIO_EXTENSIONS = setOf(".mp3", ".flac", ".wav", ".m4a", ".aac", ".ogg", ".opus", ".aiff")
        private val VIDEO_EXTENSIONS = setOf(".mp4", ".mkv", ".webm", ".mov", ".avi", ".3gp")
    }
}
