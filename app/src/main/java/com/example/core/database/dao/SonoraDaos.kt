package com.example.core.database.dao

import androidx.room.*
import com.example.core.database.entity.*
import kotlinx.coroutines.flow.Flow

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items WHERE kind = 'AUDIO' ORDER BY title COLLATE NOCASE ASC")
    fun observeAudioItems(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE kind = 'VIDEO' ORDER BY dateAddedSec DESC")
    fun observeVideoItems(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items ORDER BY dateAddedSec DESC")
    fun observeAllMedia(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 20")
    fun observeRecentlyPlayed(): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE playCount > 0 ORDER BY playCount DESC LIMIT 20")
    fun observeFrequentlyPlayed(): Flow<List<MediaItemEntity>>

    @Query(
        """
        SELECT * FROM media_items 
        WHERE title LIKE '%' || :query || '%' 
           OR artist LIKE '%' || :query || '%' 
           OR album LIKE '%' || :query || '%'
           OR folderName LIKE '%' || :query || '%'
        ORDER BY title COLLATE NOCASE ASC
        LIMIT 100
        """
    )
    fun searchMedia(query: String): Flow<List<MediaItemEntity>>

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MediaItemEntity?

    @Query("SELECT * FROM media_items WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<Long>): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE contentUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): MediaItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<MediaItemEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MediaItemEntity): Long

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :mediaId")
    suspend fun setFavorite(mediaId: Long, favorite: Boolean)

    @Query("UPDATE media_items SET title = :title WHERE id = :mediaId")
    suspend fun updateTitle(mediaId: Long, title: String)

    @Query("UPDATE media_items SET title = :title, artist = :artist WHERE id = :mediaId")
    suspend fun updateMetadata(mediaId: Long, title: String, artist: String)

    @Query("UPDATE media_items SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE id = :mediaId")
    suspend fun recordPlay(mediaId: Long, playedAt: Long)

    @Query("DELETE FROM media_items WHERE kind = :kind AND contentUri NOT IN (:keepUris)")
    suspend fun deleteStaleByKind(kind: String, keepUris: List<String>)

    @Query("DELETE FROM media_items WHERE kind = :kind")
    suspend fun deleteAllByKind(kind: String)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM media_items WHERE kind = 'AUDIO'")
    fun observeAudioCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM media_items WHERE kind = 'VIDEO'")
    fun observeVideoCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(sizeBytes), 0) FROM media_items")
    fun observeTotalSizeBytes(): Flow<Long>
}

@Dao
interface ProgressDao {
    @Query("SELECT * FROM media_progress WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getProgress(mediaId: Long): MediaProgressEntity?

    @Query("SELECT * FROM media_progress")
    fun observeAllProgress(): Flow<List<MediaProgressEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: MediaProgressEntity)

    @Insert
    suspend fun insertHistory(entry: PlaybackHistoryEntity)

    @Query("SELECT * FROM playback_history ORDER BY playedAt DESC LIMIT 100")
    fun observeHistory(): Flow<List<PlaybackHistoryEntity>>

    @Query("DELETE FROM playback_history WHERE id = :entryId")
    suspend fun deleteHistoryEntry(entryId: Long)

    @Query("DELETE FROM playback_history")
    suspend fun clearHistory()

    @Query("DELETE FROM media_progress")
    suspend fun clearAllProgress()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItem(item: PlaylistItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItems(items: List<PlaylistItemEntity>)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun itemCount(playlistId: Long): Int

    @Query("UPDATE playlists SET name = :newName, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT mediaId FROM playlist_items WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getMediaIdsForPlaylist(playlistId: Long): List<Long>

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)
}

@Dao
interface LibraryMetaDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertArtists(artists: List<ArtistEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlbums(albums: List<AlbumEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGenres(genres: List<GenreEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolders(folders: List<FolderEntity>)

    @Query("SELECT * FROM scan_records ORDER BY finishedAt DESC LIMIT 1")
    fun observeLatestScan(): Flow<ScanRecordEntity?>

    @Insert
    suspend fun insertScanRecord(record: ScanRecordEntity)

    @Query("SELECT * FROM excluded_locations ORDER BY addedAt DESC")
    fun observeExcludedLocations(): Flow<List<ExcludedLocationEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addExcludedLocation(location: ExcludedLocationEntity)

    @Query("DELETE FROM excluded_locations WHERE id = :id")
    suspend fun removeExcludedLocation(id: Long)

    @Query("DELETE FROM artwork")
    suspend fun clearArtworkCache()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioPresets(presets: List<AudioPresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioPreset(preset: AudioPresetEntity): Long

    @Query("DELETE FROM audio_presets WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomPreset(id: Long)

    @Query("SELECT * FROM audio_presets ORDER BY isBuiltIn DESC, name ASC")
    fun observeAudioPresets(): Flow<List<AudioPresetEntity>>
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics WHERE mediaId = :mediaId LIMIT 1")
    fun observeForMedia(mediaId: Long): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics WHERE mediaId = :mediaId LIMIT 1")
    suspend fun getForMedia(mediaId: Long): LyricsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LyricsEntity): Long

    @Query("UPDATE lyrics SET offsetMs = :offsetMs WHERE mediaId = :mediaId")
    suspend fun updateOffset(mediaId: Long, offsetMs: Long)

    @Query("DELETE FROM lyrics WHERE mediaId = :mediaId")
    suspend fun deleteForMedia(mediaId: Long)

    @Query("SELECT mediaId FROM lyrics WHERE TRIM(content) != ''")
    fun observeMediaIdsWithLyrics(): Flow<List<Long>>
}

@Dao
interface SubtitleDao {
    @Query("SELECT * FROM subtitles WHERE mediaId = :mediaId ORDER BY label ASC")
    fun observeForMedia(mediaId: Long): Flow<List<SubtitleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubtitleEntity): Long

    @Query("UPDATE subtitles SET offsetMs = :offsetMs WHERE id = :id")
    suspend fun updateOffset(id: Long, offsetMs: Long)

    @Query("DELETE FROM subtitles WHERE id = :id")
    suspend fun delete(id: Long)
}
