package com.example.playback.engine

import android.content.ComponentName
import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import com.example.core.domain.model.*
import com.example.playback.audio.AudioPlaybackCoordinator
import com.example.playback.queue.QueueManager
import com.example.playback.queue.QueueSnapshot
import com.example.playback.service.SonoraPlaybackService
import com.example.playback.video.VideoPlaybackCoordinator
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/**
 * Unified playback facade connecting the UI/ViewModel layer to:
 * - SonoraPlaybackService via MediaController (audio)
 * - QueueManager (session queue + process-death persistence)
 * - AudioPlaybackCoordinator (sleep timer + throttled checkpoints)
 * - VideoPlaybackCoordinator (PlayerView surface + A-B repeat + frame stepping)
 *
 * Enforces a single active audio focus owner so Music and Video never compete.
 */
class SonoraPlaybackController(
    private val context: Context,
    private val queueManager: QueueManager,
    private val audioCoordinator: AudioPlaybackCoordinator,
    private val videoCoordinator: VideoPlaybackCoordinator,
    private val scope: CoroutineScope
) {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null
    private var pendingRestorePositionMs: Long = 0L
    private var musicSnapshotBeforeVideo: Pair<Long, Long>? = null // (mediaId, posMs)

    private val _audioState = MutableStateFlow(AudioPlayerUiState())
    val audioState: StateFlow<AudioPlayerUiState> = _audioState.asStateFlow()

    val videoState: StateFlow<VideoPlayerUiState> = videoCoordinator.state

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val current = queueManager.snapshot.value.currentItem
            val mapped = when {
                current == null -> PlaybackState.Idle
                isPlaying -> PlaybackState.Playing(current.id)
                else -> PlaybackState.Paused(current.id)
            }
            _audioState.update {
                it.copy(
                    playbackState = mapped,
                    activeFocusOwner = if (isPlaying) AudioFocusOwner.MUSIC else it.activeFocusOwner
                )
            }
            if (!isPlaying && current != null) {
                val pos = mediaController?.currentPosition ?: _audioState.value.positionMs
                val dur = (mediaController?.duration ?: 0L).coerceAtLeast(current.durationMs)
                audioCoordinator.checkpointProgress(current.id, pos, dur, force = true)
                queueManager.persistCurrentPosition(pos)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val current = queueManager.snapshot.value.currentItem
            val mapped = when (playbackState) {
                Player.STATE_IDLE -> PlaybackState.Idle
                Player.STATE_BUFFERING -> current?.let { PlaybackState.Buffering(it.id) } ?: PlaybackState.Idle
                Player.STATE_READY -> {
                    if (mediaController?.isPlaying == true && current != null) PlaybackState.Playing(current.id)
                    else if (current != null) PlaybackState.Ready(current.id)
                    else PlaybackState.Idle
                }
                Player.STATE_ENDED -> {
                    if (audioCoordinator.consumePendingStopAfterTrack()) {
                        mediaController?.pause()
                    }
                    current?.let { PlaybackState.Ended(it.id) } ?: PlaybackState.Idle
                }
                else -> PlaybackState.Idle
            }
            _audioState.update {
                it.copy(
                    playbackState = mapped,
                    durationMs = (mediaController?.duration ?: 0L).coerceAtLeast(current?.durationMs ?: 0L)
                )
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            if (audioCoordinator.consumePendingStopAfterTrack()) {
                controller.pause()
                val prevTrack = queueManager.snapshot.value.currentItem
                if (prevTrack != null) {
                    audioCoordinator.checkpointProgress(prevTrack.id, 0L, prevTrack.durationMs, force = true)
                }
                _audioState.update {
                    it.copy(
                        sleepPendingStopAfterTrack = false,
                        sleepTimerMinutes = null,
                        sleepTimerRemainingSec = null
                    )
                }
                return
            }
            val index = controller.currentMediaItemIndex
            val snap = queueManager.selectIndex(index)
            val track = snap.currentItem ?: return
            _audioState.update {
                it.copy(
                    currentTrack = track,
                    currentIndex = index,
                    durationMs = track.durationMs,
                    positionMs = 0L
                )
            }
            audioCoordinator.recordTrackStarted(track.id)
        }

        override fun onPlayerError(error: PlaybackException) {
            val current = queueManager.snapshot.value.currentItem
            _audioState.update {
                it.copy(playbackState = SonoraPlayerFactory.toPlaybackError(current?.id, error))
            }
        }
    }

    init {
        // Mirror QueueManager updates & sleep timer countdown into immutable AudioPlayerUiState
        scope.launch {
            queueManager.snapshot.collect { snap ->
                _audioState.update {
                    it.copy(
                        queue = snap.items,
                        currentIndex = snap.currentIndex,
                        currentTrack = snap.currentItem,
                        shuffleEnabled = snap.shuffleEnabled,
                        repeatMode = snap.repeatMode,
                        playbackSpeed = snap.playbackSpeed
                    )
                }
            }
        }
        scope.launch {
            combine(
                audioCoordinator.sleepTimerMinutes,
                audioCoordinator.sleepTimerRemainingSec,
                audioCoordinator.sleepPlayLastToEnd,
                audioCoordinator.sleepPendingStopAfterTrack
            ) { mins, rem, playLast, pending ->
                Quad(mins, rem, playLast, pending)
            }.collect { (mins, rem, playLast, pending) ->
                _audioState.update {
                    it.copy(
                        sleepTimerMinutes = mins,
                        sleepTimerRemainingSec = rem,
                        sleepPlayLastToEnd = playLast,
                        sleepPendingStopAfterTrack = pending
                    )
                }
            }
        }
        refreshAudioOutputDeviceName()
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    fun refreshAudioOutputDeviceName() {
        val deviceName = runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return@runCatching "Phone speaker"
            val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            val bluetooth = outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
            val wired = outputs.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE
            }
            when {
                bluetooth != null -> bluetooth.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth audio"
                wired != null -> wired.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired headphones"
                else -> "Phone speaker"
            }
        }.getOrDefault("Phone speaker")
        _audioState.update { it.copy(audioOutputDeviceName = deviceName) }
    }

    fun connect() {
        if (controllerFuture != null) return
        scope.launch {
            val (restoredSnap, savedPosMs) = queueManager.restoreFromPersistence()
            pendingRestorePositionMs = savedPosMs
            if (restoredSnap.currentItem != null) {
                _audioState.update {
                    it.copy(
                        currentTrack = restoredSnap.currentItem,
                        queue = restoredSnap.items,
                        currentIndex = restoredSnap.currentIndex,
                        positionMs = savedPosMs,
                        durationMs = restoredSnap.currentItem!!.durationMs,
                        shuffleEnabled = restoredSnap.shuffleEnabled,
                        repeatMode = restoredSnap.repeatMode,
                        playbackSpeed = restoredSnap.playbackSpeed,
                        playbackState = PlaybackState.Paused(restoredSnap.currentItem!!.id)
                    )
                }
            }
        }

        val sessionToken = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                controller.addListener(playerListener)
                val snap = queueManager.snapshot.value
                if (controller.mediaItemCount == 0 && snap.items.isNotEmpty()) {
                    prepareControllerQueue(controller, snap, pendingRestorePositionMs, autoPlay = false)
                }
                startPositionTicker()
            }
        }, ContextCompat.getMainExecutor(context))
    }

    private fun startPositionTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val controller = mediaController
                val track = queueManager.snapshot.value.currentItem
                if (controller != null && track != null && controller.isPlaying) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.coerceAtLeast(track.durationMs)
                    _audioState.update { it.copy(positionMs = pos, durationMs = dur) }
                    audioCoordinator.checkpointProgress(track.id, pos, dur, force = false)
                }
                delay(250L)
            }
        }
    }

    private fun prepareControllerQueue(
        controller: MediaController,
        snap: QueueSnapshot,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val mediaItems = snap.items.map { item -> item.toMedia3Item() }
        controller.setMediaItems(mediaItems, snap.currentIndex, startPositionMs.coerceAtLeast(0L))
        controller.shuffleModeEnabled = snap.shuffleEnabled
        controller.repeatMode = snap.repeatMode.toMedia3Repeat()
        controller.setPlaybackSpeed(snap.playbackSpeed)
        controller.prepare()
        if (autoPlay) controller.play()
    }

    fun playAudioQueue(tracks: List<MediaItemModel>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        // Single active audio focus: pause video when music starts
        videoCoordinator.pause()
        musicSnapshotBeforeVideo = null

        val snap = queueManager.replaceQueue(tracks, startIndex, positionMs = 0L)
        val chosen = snap.currentItem ?: return
        _audioState.update {
            it.copy(
                currentTrack = chosen,
                queue = snap.items,
                currentIndex = snap.currentIndex,
                durationMs = chosen.durationMs,
                positionMs = 0L,
                playbackState = PlaybackState.Preparing(chosen.id),
                activeFocusOwner = AudioFocusOwner.MUSIC
            )
        }
        mediaController?.let { prepareControllerQueue(it, snap, 0L, autoPlay = true) }
        audioCoordinator.recordTrackStarted(chosen.id)
    }

    fun addToQueue(item: MediaItemModel) {
        val snap = queueManager.addToQueue(item)
        mediaController?.let { controller ->
            if (controller.mediaItemCount == 0) {
                prepareControllerQueue(controller, snap, 0L, autoPlay = false)
            } else {
                controller.addMediaItem(item.toMedia3Item())
            }
        }
    }

    fun playNextInQueue(item: MediaItemModel) {
        val snap = queueManager.playNext(item)
        mediaController?.let { controller ->
            if (controller.mediaItemCount == 0) {
                prepareControllerQueue(controller, snap, 0L, autoPlay = true)
            } else {
                val insertAt = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
                controller.addMediaItem(insertAt, item.toMedia3Item())
            }
        }
    }

    fun removeQueueItemAt(index: Int) {
        val snap = queueManager.removeAt(index)
        mediaController?.let { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(index)
            }
        }
        if (snap.items.isEmpty()) {
            _audioState.update { it.copy(playbackState = PlaybackState.Idle, positionMs = 0L, durationMs = 0L) }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        queueManager.moveItem(fromIndex, toIndex)
        mediaController?.let { controller ->
            if (fromIndex in 0 until controller.mediaItemCount && toIndex in 0 until controller.mediaItemCount) {
                controller.moveMediaItem(fromIndex, toIndex)
            }
        }
    }

    fun clearQueue() {
        queueManager.clear()
        mediaController?.clearMediaItems()
        _audioState.update { it.copy(playbackState = PlaybackState.Idle, positionMs = 0L, durationMs = 0L) }
    }

    fun selectQueueIndex(index: Int) {
        val snap = queueManager.selectIndex(index)
        val item = snap.currentItem ?: return
        videoCoordinator.pause()
        mediaController?.let { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.play()
            } else {
                prepareControllerQueue(controller, snap, 0L, autoPlay = true)
            }
        }
        audioCoordinator.recordTrackStarted(item.id)
    }

    suspend fun saveQueueAsPlaylist(name: String): Long? = queueManager.saveQueueAsPlaylist(name)

    fun toggleAudioPlayPause() {
        val controller = mediaController
        if (controller != null && controller.mediaItemCount > 0) {
            if (controller.isPlaying) {
                controller.pause()
            } else {
                videoCoordinator.pause()
                _audioState.update { it.copy(activeFocusOwner = AudioFocusOwner.MUSIC) }
                controller.play()
            }
        } else {
            val current = queueManager.snapshot.value.currentItem ?: return
            val nextState = if (_audioState.value.isPlaying) PlaybackState.Paused(current.id) else PlaybackState.Playing(current.id)
            _audioState.update { it.copy(playbackState = nextState) }
        }
    }

    fun skipNext() {
        val controller = mediaController
        if (controller != null && controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        } else if (queueManager.snapshot.value.items.isNotEmpty()) {
            val nextIdx = (queueManager.snapshot.value.currentIndex + 1) % queueManager.snapshot.value.items.size
            selectQueueIndex(nextIdx)
        }
    }

    fun skipPrevious() {
        val controller = mediaController
        if (controller != null) {
            if (controller.currentPosition > 3000L) {
                controller.seekTo(0L)
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
            }
        } else if (queueManager.snapshot.value.items.isNotEmpty()) {
            val size = queueManager.snapshot.value.items.size
            val prevIdx = (queueManager.snapshot.value.currentIndex - 1 + size) % size
            selectQueueIndex(prevIdx)
        }
    }

    fun seekAudioTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _audioState.value.durationMs.coerceAtLeast(1L))
        mediaController?.seekTo(clamped)
        _audioState.update { it.copy(positionMs = clamped) }
        queueManager.snapshot.value.currentItem?.let { track ->
            audioCoordinator.checkpointProgress(track.id, clamped, _audioState.value.durationMs, force = true)
            queueManager.persistCurrentPosition(clamped)
        }
    }

    fun seekAudioBy(deltaMs: Long) {
        seekAudioTo(_audioState.value.positionMs + deltaMs)
    }

    fun setAudioVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        mediaController?.volume = clamped
        _audioState.update { it.copy(volume = clamped) }
    }

    fun setAudioSpeed(speed: Float) {
        val snap = queueManager.setPlaybackSpeed(speed)
        mediaController?.setPlaybackSpeed(snap.playbackSpeed)
    }

    fun toggleShuffle() {
        val snap = queueManager.toggleShuffle()
        mediaController?.shuffleModeEnabled = snap.shuffleEnabled
    }

    fun cycleRepeatMode() {
        val snap = queueManager.cycleRepeatMode()
        mediaController?.repeatMode = snap.repeatMode.toMedia3Repeat()
    }

    fun setRepeatMode(mode: RepeatModeState) {
        val snap = queueManager.setRepeatMode(mode)
        mediaController?.repeatMode = snap.repeatMode.toMedia3Repeat()
    }

    fun setSleepPlayLastToEnd(enabled: Boolean) {
        audioCoordinator.setSleepPlayLastToEnd(enabled)
    }

    fun setSleepTimer(minutes: Int?) {
        audioCoordinator.startSleepTimer(
            minutes = minutes,
            isCurrentlyPlaying = { mediaController?.isPlaying == true || _audioState.value.isPlaying }
        ) {
            mediaController?.pause()
            queueManager.snapshot.value.currentItem?.let { track ->
                audioCoordinator.checkpointProgress(track.id, _audioState.value.positionMs, _audioState.value.durationMs, force = true)
            }
        }
    }

    // --- Video Coordination & Single Audio Focus Handoff ---

    fun selectVideo(video: MediaItemModel?) {
        if (video != null) {
            val activeMusic = queueManager.snapshot.value.currentItem
            val controller = mediaController
            if (activeMusic != null && controller?.isPlaying == true) {
                val pos = controller.currentPosition.coerceAtLeast(0L)
                musicSnapshotBeforeVideo = activeMusic.id to pos
                controller.pause()
                audioCoordinator.checkpointProgress(activeMusic.id, pos, controller.duration.coerceAtLeast(activeMusic.durationMs), force = true)
                queueManager.persistCurrentPosition(pos)
            }
            _audioState.update { it.copy(activeFocusOwner = AudioFocusOwner.VIDEO) }
            videoCoordinator.loadVideo(video, hasMusicSnapshot = musicSnapshotBeforeVideo != null)
        } else {
            restoreMusicAfterVideo()
            videoCoordinator.loadVideo(null, hasMusicSnapshot = false)
        }
    }

    fun restoreMusicAfterVideo() {
        val snapshot = musicSnapshotBeforeVideo
        musicSnapshotBeforeVideo = null
        videoCoordinator.pause()
        if (snapshot != null) {
            val (mediaId, posMs) = snapshot
            val currentTrack = queueManager.snapshot.value.currentItem
            if (currentTrack?.id == mediaId) {
                mediaController?.seekTo(posMs)
                _audioState.update {
                    it.copy(
                        positionMs = posMs,
                        activeFocusOwner = AudioFocusOwner.MUSIC,
                        playbackState = PlaybackState.Paused(mediaId)
                    )
                }
            }
        } else {
            _audioState.update { it.copy(activeFocusOwner = AudioFocusOwner.NONE) }
        }
    }

    val codecInfo: StateFlow<VideoCodecInfo> = videoCoordinator.codecInfo
    val subtitleCues: StateFlow<List<SubtitleCue>> = videoCoordinator.subtitleCues
    val subtitleOffsetMs: StateFlow<Long> = videoCoordinator.subtitleOffsetMs

    fun attachVideoSurface(playerView: PlayerView) = videoCoordinator.attachPlayerView(playerView)
    fun detachVideoSurface(playerView: PlayerView) = videoCoordinator.detachPlayerView(playerView)
    fun applyVideoAspectRatio(playerView: PlayerView, mode: AspectRatioMode) = videoCoordinator.updateAspectRatioOnView(playerView, mode)
    fun toggleVideoPlayPause() = videoCoordinator.togglePlayPause()
    fun seekVideoTo(positionMs: Long) = videoCoordinator.seekTo(positionMs)
    fun seekVideoBy(deltaMs: Long) = videoCoordinator.seekBy(deltaMs)
    fun stepVideoFrame(forward: Boolean) = videoCoordinator.stepFrame(forward)
    fun loadExternalSubtitle(uri: Uri) = videoCoordinator.loadExternalSubtitle(uri)
    fun adjustSubtitleOffset(deltaMs: Long) = videoCoordinator.adjustSubtitleOffset(deltaMs)
    fun updateVideoState(transform: (VideoPlayerUiState) -> VideoPlayerUiState) = videoCoordinator.updateState(transform)
    fun saveVideoProgress() = videoCoordinator.saveCurrentProgress()

    fun release() {
        tickerJob?.cancel()
        audioCoordinator.cancel()
        videoCoordinator.releasePlayer()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun MediaItemModel.toMedia3Item(): MediaItem =
        MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(contentUri))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUri?.let(Uri::parse))
                    .build()
            )
            .build()

    private fun RepeatModeState.toMedia3Repeat(): Int = when (this) {
        RepeatModeState.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeState.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeState.ONE -> Player.REPEAT_MODE_ONE
    }
}
