package com.example.playback.audio

import com.example.core.database.dao.MediaDao
import com.example.core.database.dao.ProgressDao
import com.example.core.database.entity.MediaProgressEntity
import com.example.core.database.entity.PlaybackHistoryEntity
import com.example.core.datastore.SonoraPreferences
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates music playback policies: gapless defaults, playback speed, sleep timer countdown
 * (with "Play last one to end" graceful track finish), and throttled progress checkpoints to Room.
 */
class AudioPlaybackCoordinator(
    private val mediaDao: MediaDao,
    private val progressDao: ProgressDao,
    private val preferences: SonoraPreferences,
    private val scope: CoroutineScope
) {
    private var sleepTimerJob: Job? = null
    private var lastCheckpointEpochMs: Long = 0L

    private val _sleepTimerMinutes = MutableStateFlow<Int?>(null)
    val sleepTimerMinutes: StateFlow<Int?> = _sleepTimerMinutes.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingSec: StateFlow<Long?> = _sleepTimerRemainingSec.asStateFlow()

    private val _sleepPlayLastToEnd = MutableStateFlow(true)
    val sleepPlayLastToEnd: StateFlow<Boolean> = _sleepPlayLastToEnd.asStateFlow()

    private val _sleepPendingStopAfterTrack = MutableStateFlow(false)
    val sleepPendingStopAfterTrack: StateFlow<Boolean> = _sleepPendingStopAfterTrack.asStateFlow()

    init {
        scope.launch {
            preferences.settings.collect { settings ->
                _sleepPlayLastToEnd.value = settings.sleepPlayLastToEnd
            }
        }
    }

    fun setSleepPlayLastToEnd(enabled: Boolean) {
        _sleepPlayLastToEnd.value = enabled
        scope.launch(Dispatchers.IO) {
            preferences.setSleepPlayLastToEnd(enabled)
        }
        if (!enabled && _sleepPendingStopAfterTrack.value) {
            _sleepPendingStopAfterTrack.value = false
        }
    }

    fun consumePendingStopAfterTrack(): Boolean {
        return if (_sleepPendingStopAfterTrack.value) {
            _sleepPendingStopAfterTrack.value = false
            _sleepTimerMinutes.value = null
            _sleepTimerRemainingSec.value = null
            true
        } else {
            false
        }
    }

    fun recordTrackStarted(mediaId: Long) {
        if (mediaId <= 0L) return
        val now = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            mediaDao.recordPlay(mediaId, now)
            progressDao.insertHistory(
                PlaybackHistoryEntity(
                    mediaId = mediaId,
                    playedAt = now,
                    durationPlayedMs = 0L
                )
            )
        }
    }

    /**
     * Writes position checkpoints to SQLite at most every 4 seconds while playing,
     * or immediately when force = true (pause, seek, track change, stop).
     */
    fun checkpointProgress(
        mediaId: Long,
        positionMs: Long,
        durationMs: Long,
        force: Boolean = false
    ) {
        if (mediaId <= 0L) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastCheckpointEpochMs) < CHECKPOINT_INTERVAL_MS) return
        lastCheckpointEpochMs = now
        val safePos = positionMs.coerceAtLeast(0L)
        val safeDur = durationMs.coerceAtLeast(0L)

        scope.launch(Dispatchers.IO) {
            progressDao.upsertProgress(
                MediaProgressEntity(
                    mediaId = mediaId,
                    positionMs = safePos,
                    durationMs = safeDur,
                    updatedAt = now
                )
            )
            preferences.saveLastAudioCheckpoint(mediaId, safePos)
        }
    }

    fun startSleepTimer(minutes: Int?, isCurrentlyPlaying: () -> Boolean = { true }, onExpired: () -> Unit) {
        sleepTimerJob?.cancel()
        _sleepPendingStopAfterTrack.value = false
        _sleepTimerMinutes.value = minutes
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingSec.value = null
            return
        }
        var remaining = minutes * 60L
        _sleepTimerRemainingSec.value = remaining
        sleepTimerJob = scope.launch(Dispatchers.Main.immediate) {
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining -= 1L
                _sleepTimerRemainingSec.value = remaining
            }
            if (isActive) {
                if (_sleepPlayLastToEnd.value && isCurrentlyPlaying()) {
                    _sleepTimerRemainingSec.value = 0L
                    _sleepPendingStopAfterTrack.value = true
                } else {
                    _sleepTimerMinutes.value = null
                    _sleepTimerRemainingSec.value = null
                    onExpired()
                }
            }
        }
    }

    fun cancel() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
    }

    companion object {
        const val CHECKPOINT_INTERVAL_MS = 4_000L
    }
}
