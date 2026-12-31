package com.example.data.repository

import com.example.core.database.SonoraDatabase
import com.example.core.database.entity.MediaItemEntity
import com.example.core.database.entity.PlaylistEntity
import com.example.core.database.entity.PlaylistItemEntity
import com.example.core.database.entity.ScanRecordEntity
import com.example.core.domain.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class HistoryDisplayItem(
    val historyId: Long,
    val media: MediaItemModel,
    val playedAt: Long
)

class MediaRepository(private val database: SonoraDatabase) {
    private val mediaDao = database.mediaDao()
    private val progressDao = database.progressDao()
    private val playlistDao = database.playlistDao()
    private val metaDao = database.libraryMetaDao()
    private val lyricsDao = database.lyricsDao()

    val audioItems: Flow<List<MediaItemModel>> = combine(
        mediaDao.observeAudioItems(),
        progressDao.observeAllProgress()
    ) { items, progressList ->
        val progressMap = progressList.associateBy { it.mediaId }
        items.map { it.toDomain(progressMap[it.id]?.positionMs ?: 0L) }
    }

    val videoItems: Flow<List<MediaItemModel>> = combine(
        mediaDao.observeVideoItems(),
        progressDao.observeAllProgress()
    ) { items, progressList ->
        val progressMap = progressList.associateBy { it.mediaId }
        items.map { it.toDomain(progressMap[it.id]?.positionMs ?: 0L) }
    }

    val allMedia: Flow<List<MediaItemModel>> = combine(
        mediaDao.observeAllMedia(),
        progressDao.observeAllProgress()
    ) { items, progressList ->
        val progressMap = progressList.associateBy { it.mediaId }
        items.map { it.toDomain(progressMap[it.id]?.positionMs ?: 0L) }
    }

    val albums: Flow<List<AlbumSummary>> = audioItems.map { songs ->
        songs.groupBy { it.album to it.artist }
            .entries
            .mapIndexed { idx, (key, tracks) ->
                AlbumSummary(
                    id = tracks.firstOrNull()?.albumId ?: idx.toLong(),
                    title = key.first,
                    artist = key.second,
                    artworkUri = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    trackCount = tracks.size,
                    previewTrackTitles = tracks.take(2).map { it.title }
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val artists: Flow<List<ArtistSummary>> = audioItems.map { songs ->
        songs.groupBy { it.artist }
            .map { (artistName, tracks) ->
                ArtistSummary(
                    name = artistName,
                    albumCount = tracks.map { it.album }.distinct().size,
                    trackCount = tracks.size,
                    artworkUri = tracks.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                    previewTrackTitles = tracks.take(2).map { it.title }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val folders: Flow<List<FolderSummary>> = allMedia.map { items ->
        items.groupBy { it.folderPath }
            .map { (path, group) ->
                FolderSummary(
                    path = path,
                    name = group.firstOrNull()?.folderName ?: path.substringAfterLast('/'),
                    itemCount = group.size,
                    totalSizeBytes = group.sumOf { it.sizeBytes },
                    audioCount = group.count { it.kind == MediaKind.AUDIO },
                    videoCount = group.count { it.kind == MediaKind.VIDEO },
                    latestModifiedSec = group.maxOfOrNull { it.dateModifiedSec } ?: 0L
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val playlists: Flow<List<PlaylistSummary>> = combine(
        playlistDao.observePlaylists(),
        allMedia
    ) { list, media ->
        val byId = media.associateBy { it.id }
        list.map { entity ->
            val ids = playlistDao.getMediaIdsForPlaylist(entity.id)
            val resolved = ids.mapNotNull { byId[it] }
            PlaylistSummary(
                id = entity.id,
                name = entity.name,
                itemCount = ids.size,
                artworkUri = resolved.firstOrNull { !it.artworkUri.isNullOrBlank() }?.artworkUri,
                previewTrackTitles = resolved.take(2).map { it.title }
            )
        }
    }

    val lyricsMediaIds: Flow<Set<Long>> = lyricsDao.observeMediaIdsWithLyrics().map { it.toSet() }

    val favorites: Flow<List<MediaItemModel>> = mediaDao.observeFavorites().map { list ->
        list.map { it.toDomain(0L) }
    }

    val recentlyPlayed: Flow<List<MediaItemModel>> = mediaDao.observeRecentlyPlayed().map { list ->
        list.map { it.toDomain(0L) }
    }

    val latestScan: Flow<ScanRecordEntity?> = metaDao.observeLatestScan()
    val audioCount: Flow<Int> = mediaDao.observeAudioCount()
    val videoCount: Flow<Int> = mediaDao.observeVideoCount()
    val totalSizeBytes: Flow<Long> = mediaDao.observeTotalSizeBytes()
    val excludedLocations = metaDao.observeExcludedLocations()

    val historyEntries: Flow<List<HistoryDisplayItem>> = combine(
        progressDao.observeHistory(),
        allMedia
    ) { entries, media ->
        val byId = media.associateBy { it.id }
        entries.mapNotNull { entry ->
            val item = byId[entry.mediaId] ?: return@mapNotNull null
            HistoryDisplayItem(
                historyId = entry.id,
                media = item,
                playedAt = entry.playedAt
            )
        }
    }

    fun search(query: String): Flow<List<MediaItemModel>> {
        return mediaDao.searchMedia(query).map { list -> list.map { it.toDomain(0L) } }
    }

    suspend fun toggleFavorite(mediaId: Long, current: Boolean) {
        mediaDao.setFavorite(mediaId, !current)
    }

    suspend fun updateTrackTitle(mediaId: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            mediaDao.updateTitle(mediaId, cleaned)
        }
    }

    suspend fun updateTrackMetadata(mediaId: Long, newTitle: String, newArtist: String) {
        val title = newTitle.trim()
        val artist = newArtist.trim().ifEmpty { "Unknown Artist" }
        if (title.isNotEmpty()) {
            mediaDao.updateMetadata(mediaId, title, artist)
        }
    }

    suspend fun createPlaylist(name: String, initialMediaId: Long? = null): Long {
        val id = playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
        if (initialMediaId != null) {
            playlistDao.addItem(PlaylistItemEntity(playlistId = id, mediaId = initialMediaId, position = 0))
        }
        return id
    }

    suspend fun createPlaylistWithItems(name: String, items: List<MediaItemModel>): Long {
        val id = playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
        val entries = items.mapIndexed { idx, item ->
            PlaylistItemEntity(playlistId = id, mediaId = item.id, position = idx)
        }
        if (entries.isNotEmpty()) playlistDao.addItems(entries)
        return id
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun getPlaylistTracks(playlistId: Long): List<MediaItemModel> {
        val ids = playlistDao.getMediaIdsForPlaylist(playlistId)
        if (ids.isEmpty()) return emptyList()
        val found = mediaDao.getByIds(ids).associateBy { it.id }
        return ids.mapNotNull { id -> found[id]?.toDomain(0L) }
    }

    suspend fun addToPlaylist(playlistId: Long, mediaId: Long) {
        val next = playlistDao.nextPosition(playlistId)
        playlistDao.addItem(PlaylistItemEntity(playlistId = playlistId, mediaId = mediaId, position = next))
    }

    suspend fun deleteHistoryEntry(historyId: Long) {
        progressDao.deleteHistoryEntry(historyId)
    }

    suspend fun deleteMediaRecord(mediaId: Long) {
        mediaDao.deleteById(mediaId)
    }

    suspend fun addExcludedLocation(pathOrUri: String, label: String) {
        metaDao.addExcludedLocation(
            com.example.core.database.entity.ExcludedLocationEntity(
                pathOrUri = pathOrUri,
                label = label
            )
        )
    }

    suspend fun clearHistoryAndProgress() {
        progressDao.clearHistory()
        progressDao.clearAllProgress()
    }

    suspend fun clearArtworkCache() {
        metaDao.clearArtworkCache()
    }

    private fun MediaItemEntity.toDomain(lastPositionMs: Long): MediaItemModel {
        return MediaItemModel(
            id = id,
            contentUri = contentUri,
            title = title,
            displayName = displayName,
            artist = artist,
            album = album,
            albumId = albumId,
            genre = genre,
            folderPath = folderPath,
            folderName = folderName,
            kind = if (kind == "VIDEO") MediaKind.VIDEO else MediaKind.AUDIO,
            mimeType = mimeType,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            bitrate = bitrate,
            sampleRate = sampleRate,
            width = width,
            height = height,
            dateAddedSec = dateAddedSec,
            artworkUri = artworkUri,
            isFavorite = isFavorite,
            playCount = playCount,
            lastPositionMs = lastPositionMs,
            lastPlayedAt = lastPlayedAt,
            dateModifiedSec = dateModifiedSec
        )
    }
}
