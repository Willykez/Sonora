package com.example.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "media_items",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["kind"]),
        Index(value = ["albumId"]),
        Index(value = ["folderPath"]),
        Index(value = ["title"]),
        Index(value = ["artist"])
    ]
)
data class MediaItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaStoreId: Long,
    val contentUri: String,
    val title: String,
    val displayName: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val genre: String,
    val folderPath: String,
    val folderName: String,
    val kind: String, // AUDIO or VIDEO
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val bitrate: Int,
    val sampleRate: Int,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val artworkUri: String?,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
)

@Entity(
    tableName = "artists",
    indices = [Index(value = ["name"], unique = true)]
)
data class ArtistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val albumArtistFlag: Boolean = false
)

@Entity(
    tableName = "albums",
    indices = [Index(value = ["mediaStoreAlbumId"], unique = true), Index(value = ["title"])]
)
data class AlbumEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaStoreAlbumId: Long,
    val title: String,
    val artist: String,
    val year: Int = 0,
    val artworkUri: String? = null
)

@Entity(
    tableName = "genres",
    indices = [Index(value = ["name"], unique = true)]
)
data class GenreEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String
)

@Entity(
    tableName = "media_artists",
    primaryKeys = ["mediaId", "artistId"],
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = ArtistEntity::class, parentColumns = ["id"], childColumns = ["artistId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("artistId")]
)
data class MediaArtistCrossRef(
    val mediaId: Long,
    val artistId: Long
)

@Entity(
    tableName = "media_genres",
    primaryKeys = ["mediaId", "genreId"],
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = GenreEntity::class, parentColumns = ["id"], childColumns = ["genreId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("genreId")]
)
data class MediaGenreCrossRef(
    val mediaId: Long,
    val genreId: Long
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(entity = PlaylistEntity::class, parentColumns = ["id"], childColumns = ["playlistId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId")]
)
data class PlaylistItemEntity(
    val playlistId: Long,
    val mediaId: Long,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playback_history",
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId"), Index("playedAt")]
)
data class PlaybackHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: Long,
    val playedAt: Long,
    val durationPlayedMs: Long
)

@Entity(
    tableName = "media_progress",
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ]
)
data class MediaProgressEntity(
    @PrimaryKey val mediaId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "folders",
    indices = [Index(value = ["path"], unique = true)]
)
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val path: String,
    val name: String,
    val isSafTree: Boolean = false,
    val treeUri: String? = null
)

@Entity(
    tableName = "folder_media",
    primaryKeys = ["folderId", "mediaId"],
    foreignKeys = [
        ForeignKey(entity = FolderEntity::class, parentColumns = ["id"], childColumns = ["folderId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId")]
)
data class FolderMediaCrossRef(
    val folderId: Long,
    val mediaId: Long
)

@Entity(
    tableName = "lyrics",
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId")]
)
data class LyricsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: Long,
    val content: String,
    val isSynced: Boolean,
    val offsetMs: Long = 0L,
    val sourceUri: String? = null
)

@Entity(
    tableName = "subtitles",
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId")]
)
data class SubtitleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: Long,
    val label: String,
    val language: String,
    val uri: String,
    val format: String,
    val offsetMs: Long = 0L
)

@Entity(
    tableName = "artwork",
    indices = [Index(value = ["cacheKey"], unique = true)]
)
data class ArtworkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val cacheKey: String,
    val uri: String,
    val dominantColor: Int? = null,
    val accentColor: Int? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_presets")
data class AudioPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val bandLevelsJson: String,
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessGainMb: Int = 0,
    val isBuiltIn: Boolean = false
)

@Entity(tableName = "scan_records")
data class ScanRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startedAt: Long,
    val finishedAt: Long,
    val audioCount: Int,
    val videoCount: Int,
    val source: String
)

@Entity(
    tableName = "excluded_locations",
    indices = [Index(value = ["pathOrUri"], unique = true)]
)
data class ExcludedLocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val pathOrUri: String,
    val label: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "media_tags",
    foreignKeys = [
        ForeignKey(entity = MediaItemEntity::class, parentColumns = ["id"], childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("mediaId"), Index("tag")]
)
data class MediaTagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaId: Long,
    val tag: String
)
