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
 * Coordinates music playback policies: gapless defaults, playback speed, sleep timer countdown,
 * resume-after-interruption tracking, and throttled progress checkpoints to Room (never per-ms).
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

    fun startSleepTimer(minutes: Int?, onExpired: () -> Unit) {
        sleepTimerJob?.cancel()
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
                _sleepTimerMinutes.value = null
                _sleepTimerRemainingSec.value = null
                onExpired()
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
