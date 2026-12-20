package com.example

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.SonoraDatabase
import com.example.core.database.entity.MediaItemEntity
import com.example.core.database.entity.MediaProgressEntity
import com.example.core.database.entity.PlaybackHistoryEntity
import com.example.core.database.entity.PlaylistEntity
import com.example.core.database.entity.PlaylistItemEntity
import com.example.core.datastore.SonoraPreferences
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.core.domain.model.RepeatModeState
import com.example.core.filesystem.MediaStorageRepository
import com.example.core.filesystem.StorageResult
import com.example.playback.effects.AudioEffectsManager
import com.example.playback.queue.QueueManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonoraRobolectricIntegrationTest {

    private lateinit var context: Context
    private lateinit var db: SonoraDatabase
    private lateinit var preferences: SonoraPreferences
    private lateinit var scope: CoroutineScope

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SonoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        preferences = SonoraPreferences(context)
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `manifest enforces strictly offline permissions`() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        val forbidden = setOf(
            "android.permission.INTERNET",
            "android.permission.MANAGE_EXTERNAL_STORAGE",
            "android.permission.RECORD_AUDIO",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.READ_CONTACTS",
            "android.permission.CAMERA",
            "android.permission.READ_PHONE_STATE"
        )
        forbidden.forEach { perm ->
            assertFalse("Forbidden permission declared: $perm", perm in perms)
        }
    }

    @Test
    fun `room database persists media items playlists progress and history`() = runTest {
        db.mediaDao().upsertAll(
            listOf(
                MediaItemEntity(
                    id = 101L,
                    mediaStoreId = 101L,
                    contentUri = "content://media/external/audio/media/101",
                    title = "Hallowed Ground",
                    displayName = "hallowed.flac",
                    artist = "How To Destroy Angels",
                    album = "Welcome Oblivion",
                    albumId = 7L,
                    genre = "Industrial",
                    folderPath = "/Music/HTDA",
                    folderName = "HTDA",
                    kind = "AUDIO",
                    mimeType = "audio/flac",
                    durationMs = 439_000L,
                    sizeBytes = 64_000_000L,
                    bitrate = 2304,
                    sampleRate = 96000,
                    width = 0,
                    height = 0,
                    dateAddedSec = 1000L,
                    dateModifiedSec = 1000L,
                    artworkUri = null
                )
            )
        )
        val playlistId = db.playlistDao().createPlaylist(PlaylistEntity(name = "Favorites Mix"))
        db.playlistDao().addItem(
            PlaylistItemEntity(playlistId = playlistId, mediaId = 101L, position = 0)
        )
        db.progressDao().upsertProgress(
            MediaProgressEntity(mediaId = 101L, positionMs = 123_456L, durationMs = 439_000L)
        )
        db.progressDao().insertHistory(
            PlaybackHistoryEntity(
                mediaId = 101L,
                playedAt = System.currentTimeMillis(),
                durationPlayedMs = 123_456L
            )
        )

        val audioList = db.mediaDao().observeAudioItems().first()
        assertEquals(1, audioList.size)
        assertEquals(listOf(101L), db.playlistDao().getMediaIdsForPlaylist(playlistId))
        assertEquals(123_456L, db.progressDao().getProgress(101L)?.positionMs)
        assertEquals(1, db.progressDao().observeHistory().first().size)
    }

    @Test
    fun `queue manager supports add playNext reorder remove repeat and clear`() {
        val manager = QueueManager(db.mediaDao(), db.playlistDao(), preferences, scope)
        val t1 = modelItem(1L, "One")
        val t2 = modelItem(2L, "Two")
        val t3 = modelItem(3L, "Three")

        manager.replaceQueue(listOf(t1, t2), startIndex = 0)
        assertEquals(2, manager.snapshot.value.items.size)
        assertEquals(1L, manager.snapshot.value.currentItem?.id)

        manager.playNext(t3)
        assertEquals(listOf(1L, 3L, 2L), manager.snapshot.value.items.map { it.id })

        manager.moveItem(2, 0)
        assertEquals(listOf(2L, 1L, 3L), manager.snapshot.value.items.map { it.id })
        assertEquals(1, manager.snapshot.value.currentIndex)

        val afterRepeat = manager.cycleRepeatMode()
        assertEquals(RepeatModeState.ALL, afterRepeat.repeatMode)

        manager.removeAt(0)
        assertEquals(listOf(1L, 3L), manager.snapshot.value.items.map { it.id })

        manager.clear()
        assertTrue(manager.snapshot.value.items.isEmpty())
    }

    @Test
    fun `audio effects manager handles unsupported session gracefully`() = runTest {
        val effects = AudioEffectsManager(db.libraryMetaDao(), scope)
        effects.attachToSession(0)
        assertFalse(effects.state.value.supportsEqualizer)
        effects.setMasterEnabled(false)
        assertFalse(effects.state.value.isEnabled)
    }

    @Test
    fun `storage repository returns safe error on unreadable uri`() = runTest {
        val repo = MediaStorageRepository(context)
        val result = repo.listFiles(Uri.parse("content://invalid.sonora.authority/tree/missing"))
        assertTrue(result is StorageResult.Error || result is StorageResult.PermissionRequired)
    }

    private fun modelItem(id: Long, title: String) = MediaItemModel(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        title = title,
        displayName = "$title.flac",
        artist = "Artist",
        album = "Album",
        albumId = 1L,
        genre = "Ambient",
        folderPath = "/Music",
        folderName = "Music",
        kind = MediaKind.AUDIO,
        mimeType = "audio/flac",
        durationMs = 180_000L,
        sizeBytes = 10_000_000L,
        bitrate = 1411,
        sampleRate = 48000,
        width = 0,
        height = 0,
        dateAddedSec = id,
        artworkUri = null
    )
}
