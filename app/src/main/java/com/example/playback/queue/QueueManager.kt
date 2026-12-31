package com.example.playback.queue

import com.example.core.database.dao.MediaDao
import com.example.core.database.dao.PlaylistDao
import com.example.core.database.entity.MediaItemEntity
import com.example.core.database.entity.PlaylistEntity
import com.example.core.database.entity.PlaylistItemEntity
import com.example.core.datastore.PersistedQueueState
import com.example.core.datastore.SonoraPreferences
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.core.domain.model.RepeatModeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QueueSnapshot(
    val items: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f
) {
    val currentItem: MediaItemModel? get() = items.getOrNull(currentIndex)
}

/**
 * Manages the temporary playback session queue independently from saved Room playlists.
 * Supports add, play next, remove, reorder, shuffle (preserving original order), repeat,
 * save-as-playlist, and automatic persistence across process death via DataStore + Room.
 */
class QueueManager(
    private val mediaDao: MediaDao,
    private val playlistDao: PlaylistDao,
    private val preferences: SonoraPreferences,
    private val scope: CoroutineScope
) {
    private var originalOrder: List<MediaItemModel> = emptyList()

    private val _snapshot = MutableStateFlow(QueueSnapshot())
    val snapshot: StateFlow<QueueSnapshot> = _snapshot.asStateFlow()

    suspend fun restoreFromPersistence(): Pair<QueueSnapshot, Long> = withContext(Dispatchers.IO) {
        val persisted = preferences.getPersistedQueueState()
        if (persisted.mediaIds.isEmpty()) return@withContext QueueSnapshot() to 0L

        val foundMap = mediaDao.getByIds(persisted.mediaIds).associateBy { it.id }
        val orderedItems = persisted.mediaIds.mapNotNull { id -> foundMap[id]?.toDomain() }
        if (orderedItems.isEmpty()) return@withContext QueueSnapshot() to 0L

        val safeIndex = persisted.currentIndex.coerceIn(orderedItems.indices)
        originalOrder = orderedItems
        val restored = QueueSnapshot(
            items = orderedItems,
            currentIndex = safeIndex,
            shuffleEnabled = persisted.shuffleEnabled,
            repeatMode = persisted.repeatMode,
            playbackSpeed = persisted.playbackSpeed
        )
        _snapshot.value = restored
        restored to persisted.positionMs
    }

    fun replaceQueue(items: List<MediaItemModel>, startIndex: Int = 0, positionMs: Long = 0L): QueueSnapshot {
        originalOrder = items
        val safeStart = if (items.isEmpty()) 0 else startIndex.coerceIn(items.indices)
        val current = _snapshot.value
        val activeItems = if (current.shuffleEnabled && items.size > 1) {
            val chosen = items[safeStart]
            listOf(chosen) + items.filterIndexed { i, _ -> i != safeStart }.shuffled()
        } else {
            items
        }
        val activeIndex = if (current.shuffleEnabled && items.size > 1) 0 else safeStart
        val updated = current.copy(items = activeItems, currentIndex = activeIndex)
        _snapshot.value = updated
        persistAsync(updated, positionMs)
        return updated
    }

    fun addToQueue(item: MediaItemModel): QueueSnapshot {
        val current = _snapshot.value
        if (current.items.isEmpty()) return replaceQueue(listOf(item), 0)
        originalOrder = originalOrder + item
        val updated = current.copy(items = current.items + item)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun playNext(item: MediaItemModel): QueueSnapshot {
        val current = _snapshot.value
        if (current.items.isEmpty()) return replaceQueue(listOf(item), 0)
        val insertIdx = (current.currentIndex + 1).coerceAtMost(current.items.size)
        val mutable = current.items.toMutableList().apply { add(insertIdx, item) }
        originalOrder = originalOrder.toMutableList().apply { add(item) }
        val updated = current.copy(items = mutable)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun removeAt(index: Int): QueueSnapshot {
        val current = _snapshot.value
        if (index !in current.items.indices) return current
        val removed = current.items[index]
        val mutable = current.items.toMutableList().apply { removeAt(index) }
        originalOrder = originalOrder.filterNot { it.id == removed.id }
        val newIndex = when {
            mutable.isEmpty() -> 0
            index < current.currentIndex -> current.currentIndex - 1
            index == current.currentIndex -> current.currentIndex.coerceAtMost(mutable.lastIndex)
            else -> current.currentIndex
        }
        val updated = current.copy(items = mutable, currentIndex = newIndex)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun moveItem(fromIndex: Int, toIndex: Int): QueueSnapshot {
        val current = _snapshot.value
        if (fromIndex !in current.items.indices || toIndex !in current.items.indices || fromIndex == toIndex) {
            return current
        }
        val mutable = current.items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        val newCurrentIdx = when (current.currentIndex) {
            fromIndex -> toIndex
            in (fromIndex + 1)..toIndex -> current.currentIndex - 1
            in toIndex until fromIndex -> current.currentIndex + 1
            else -> current.currentIndex
        }
        val updated = current.copy(items = mutable, currentIndex = newCurrentIdx)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun selectIndex(index: Int): QueueSnapshot {
        val current = _snapshot.value
        if (index !in current.items.indices) return current
        val updated = current.copy(currentIndex = index)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun clear(): QueueSnapshot {
        originalOrder = emptyList()
        val updated = _snapshot.value.copy(items = emptyList(), currentIndex = 0)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun toggleShuffle(): QueueSnapshot {
        val current = _snapshot.value
        val nextShuffle = !current.shuffleEnabled
        val activeItem = current.currentItem
        val reordered = if (nextShuffle && current.items.size > 1 && activeItem != null) {
            listOf(activeItem) + current.items.filterIndexed { idx, _ -> idx != current.currentIndex }.shuffled()
        } else if (!nextShuffle && originalOrder.isNotEmpty()) {
            originalOrder
        } else {
            current.items
        }
        val newIdx = if (activeItem != null) reordered.indexOfFirst { it.id == activeItem.id }.coerceAtLeast(0) else 0
        val updated = current.copy(items = reordered, currentIndex = newIdx, shuffleEnabled = nextShuffle)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun cycleRepeatMode(): QueueSnapshot {
        val current = _snapshot.value
        val nextRepeat = when (current.repeatMode) {
            RepeatModeState.OFF -> RepeatModeState.ALL
            RepeatModeState.ALL -> RepeatModeState.ONE
            RepeatModeState.ONE -> RepeatModeState.OFF
        }
        return setRepeatMode(nextRepeat)
    }

    fun setRepeatMode(mode: RepeatModeState): QueueSnapshot {
        val updated = _snapshot.value.copy(repeatMode = mode)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun setPlaybackSpeed(speed: Float): QueueSnapshot {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        val updated = _snapshot.value.copy(playbackSpeed = clamped)
        _snapshot.value = updated
        persistAsync(updated, 0L)
        return updated
    }

    fun persistCurrentPosition(positionMs: Long) {
        persistAsync(_snapshot.value, positionMs)
    }

    suspend fun saveQueueAsPlaylist(name: String): Long? = withContext(Dispatchers.IO) {
        val items = _snapshot.value.items
        if (name.isBlank() || items.isEmpty()) return@withContext null
        val playlistId = playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
        val entries = items.mapIndexed { idx, media ->
            PlaylistItemEntity(
                playlistId = playlistId,
                mediaId = media.id,
                position = idx
            )
        }
        playlistDao.addItems(entries)
        playlistId
    }

    private fun persistAsync(snapshot: QueueSnapshot, positionMs: Long) {
        scope.launch(Dispatchers.IO) {
            preferences.savePersistedQueueState(
                PersistedQueueState(
                    mediaIds = snapshot.items.map { it.id },
                    currentIndex = snapshot.currentIndex,
                    positionMs = positionMs.coerceAtLeast(0L),
                    shuffleEnabled = snapshot.shuffleEnabled,
                    repeatMode = snapshot.repeatMode,
                    playbackSpeed = snapshot.playbackSpeed
                )
            )
        }
    }

    private fun MediaItemEntity.toDomain(): MediaItemModel {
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
            lastPlayedAt = lastPlayedAt
        )
    }
}
