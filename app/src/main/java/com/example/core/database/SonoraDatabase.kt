package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.database.dao.LibraryMetaDao
import com.example.core.database.dao.LyricsDao
import com.example.core.database.dao.MediaDao
import com.example.core.database.dao.PlaylistDao
import com.example.core.database.dao.ProgressDao
import com.example.core.database.dao.SubtitleDao
import com.example.core.database.entity.*

@Database(
    entities = [
        MediaItemEntity::class,
        ArtistEntity::class,
        AlbumEntity::class,
        GenreEntity::class,
        MediaArtistCrossRef::class,
        MediaGenreCrossRef::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        PlaybackHistoryEntity::class,
        MediaProgressEntity::class,
        FolderEntity::class,
        FolderMediaCrossRef::class,
        LyricsEntity::class,
        SubtitleEntity::class,
        ArtworkEntity::class,
        AudioPresetEntity::class,
        ScanRecordEntity::class,
        ExcludedLocationEntity::class,
        MediaTagEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SonoraDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun progressDao(): ProgressDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun libraryMetaDao(): LibraryMetaDao
    abstract fun lyricsDao(): LyricsDao
    abstract fun subtitleDao(): SubtitleDao

    companion object {
        private const val DB_NAME = "sonora_library.db"

        fun create(context: Context): SonoraDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SonoraDatabase::class.java,
                DB_NAME
            ).fallbackToDestructiveMigration(dropAllTables = true).build()
        }
    }
}
