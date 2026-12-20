package com.example.playback.video

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.database.dao.ProgressDao
import com.example.core.database.entity.MediaProgressEntity
import androidx.media3.common.C
import androidx.media3.common.Tracks
import com.example.core.domain.model.AspectRatioMode
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.PlaybackState
import com.example.core.domain.model.SubtitleCue
import com.example.core.domain.model.VideoCodecInfo
import com.example.core.domain.model.VideoPlayerUiState
import com.example.playback.engine.SonoraPlayerFactory
import com.example.playback.subtitles.SubtitleParser
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Coordinates video playback outside Composables so Feature screens never instantiate ExoPlayer.
 * Handles PlayerView surface attach/detach, A-B repeat bounds, frame-by-frame stepping,
 * aspect ratio modes, codec inspection, external subtitle loading, and resume checkpoints.
 */
@OptIn(UnstableApi::class)
class VideoPlaybackCoordinator(
    private val context: Context,
    private val progressDao: ProgressDao,
    private val scope: CoroutineScope
) {
    private var videoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var lastCheckpointEpochMs: Long = 0L

    private val _state = MutableStateFlow(VideoPlayerUiState())
    val state: StateFlow<VideoPlayerUiState> = _state.asStateFlow()

    private val _codecInfo = MutableStateFlow(VideoCodecInfo())
    val codecInfo: StateFlow<VideoCodecInfo> = _codecInfo.asStateFlow()

    private val _subtitleCues = MutableStateFlow<List<SubtitleCue>>(emptyList())
    val subtitleCues: StateFlow<List<SubtitleCue>> = _subtitleCues.asStateFlow()

    private val _subtitleOffsetMs = MutableStateFlow(0L)
    val subtitleOffsetMs: StateFlow<Long> = _subtitleOffsetMs.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val vid = _state.value.currentVideo ?: return
            val next = if (isPlaying) PlaybackState.Playing(vid.id) else PlaybackState.Paused(vid.id)
            _state.update { it.copy(playbackState = next) }
            if (!isPlaying) {
                persistProgress(vid.id, videoPlayer?.currentPosition ?: 0L, videoPlayer?.duration ?: vid.durationMs, force = true)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val vid = _state.value.currentVideo ?: return
            val mapped = when (playbackState) {
                Player.STATE_IDLE -> PlaybackState.Idle
                Player.STATE_BUFFERING -> PlaybackState.Buffering(vid.id)
                Player.STATE_READY -> if (videoPlayer?.isPlaying == true) PlaybackState.Playing(vid.id) else PlaybackState.Ready(vid.id)
                Player.STATE_ENDED -> PlaybackState.Ended(vid.id)
                else -> PlaybackState.Idle
            }
            _state.update {
                it.copy(
                    playbackState = mapped,
                    durationMs = (videoPlayer?.duration ?: 0L).coerceAtLeast(vid.durationMs)
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            var vCodec = "Auto"
            var aCodec = "Auto"
            var w = 0
            var h = 0
            var fps = 0f
            var vBitrate = 0
            var sampleRate = 0
            var channels = 0
            var lang = "und"
            val audioTracks = mutableListOf<String>()
            val subTracks = mutableListOf<String>()

            for (group in tracks.groups) {
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    when (group.type) {
                        C.TRACK_TYPE_VIDEO -> if (group.isTrackSelected(i)) {
                            vCodec = fmt.codecs ?: fmt.sampleMimeType ?: "Video"
                            w = fmt.width.coerceAtLeast(0)
                            h = fmt.height.coerceAtLeast(0)
                            fps = fmt.frameRate.coerceAtLeast(0f)
                            vBitrate = fmt.bitrate.coerceAtLeast(0)
                        }
                        C.TRACK_TYPE_AUDIO -> {
                            val label = fmt.language ?: fmt.label ?: "Audio ${audioTracks.size + 1}"
                            audioTracks += label
                            if (group.isTrackSelected(i)) {
                                aCodec = fmt.codecs ?: fmt.sampleMimeType ?: "Audio"
                                sampleRate = fmt.sampleRate.coerceAtLeast(0)
                                channels = fmt.channelCount.coerceAtLeast(0)
                                lang = fmt.language ?: "und"
                            }
                        }
                        C.TRACK_TYPE_TEXT -> {
                            subTracks += fmt.language ?: fmt.label ?: "Sub ${subTracks.size + 1}"
                        }
                    }
                }
            }
            _codecInfo.value = VideoCodecInfo(
                containerMime = _state.value.currentVideo?.mimeType ?: "Unknown",
                videoCodec = vCodec,
                audioCodec = aCodec,
                width = w,
                height = h,
                frameRate = fps,
                videoBitrateBps = vBitrate,
                audioSampleRateHz = sampleRate,
                audioChannelCount = channels,
                language = lang,
                availableAudioTracks = audioTracks,
                availableSubtitleTracks = subTracks
            )
        }

        override fun onPlayerError(error: PlaybackException) {
            val vid = _state.value.currentVideo
            _state.update {
                it.copy(playbackState = SonoraPlayerFactory.toPlaybackError(vid?.id, error))
            }
        }
    }

    fun loadExternalSubtitle(uri: Uri) {
        scope.launch {
            val cues = SubtitleParser.loadFromUri(context, uri)
            _subtitleCues.value = cues
            _state.update { it.copy(subtitlesEnabled = cues.isNotEmpty(), selectedSubtitleTrack = uri.lastPathSegment ?: "External") }
        }
    }

    fun adjustSubtitleOffset(deltaMs: Long) {
        _subtitleOffsetMs.update { (it + deltaMs).coerceIn(-15_000L, 15_000L) }
    }

    fun loadVideo(video: MediaItemModel?, hasMusicSnapshot: Boolean) {
        if (video == null) {
            releasePlayer()
            _state.update { it.copy(currentVideo = null, playbackState = PlaybackState.Idle, hasMusicResumeSnapshot = false) }
            return
        }

        val currentUri = _state.value.currentVideo?.contentUri
        _state.update {
            it.copy(
                currentVideo = video,
                durationMs = video.durationMs,
                positionMs = if (currentUri == video.contentUri) it.positionMs else video.lastPositionMs,
                playbackState = PlaybackState.Preparing(video.id),
                abRepeatA = null,
                abRepeatB = null,
                hasMusicResumeSnapshot = hasMusicSnapshot
            )
        }

        val player = videoPlayer ?: SonoraPlayerFactory.createVideoPlayer(context).also {
            it.addListener(listener)
            videoPlayer = it
        }

        if (currentUri != video.contentUri) {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(video.contentUri)))
            player.prepare()
            if (video.lastPositionMs > 0L) player.seekTo(video.lastPositionMs)
        }
        player.volume = _state.value.volume
        player.setPlaybackSpeed(_state.value.playbackSpeed)
        player.repeatMode = if (_state.value.repeatSingle) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.playWhenReady = true
        startTicker()
    }

    fun attachPlayerView(playerView: PlayerView) {
        playerView.player = videoPlayer
        applyAspectRatio(playerView, _state.value.aspectRatio)
    }

    fun detachPlayerView(playerView: PlayerView) {
        if (playerView.player === videoPlayer) {
            playerView.player = null
        }
    }

    fun updateAspectRatioOnView(playerView: PlayerView, mode: AspectRatioMode) {
        applyAspectRatio(playerView, mode)
    }

    private fun applyAspectRatio(playerView: PlayerView, mode: AspectRatioMode) {
        playerView.resizeMode = when (mode) {
            AspectRatioMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            AspectRatioMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioMode.SIXTEEN_NINE -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
            AspectRatioMode.FOUR_THREE -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
        }
    }

    fun togglePlayPause() {
        val player = videoPlayer ?: run {
            val vid = _state.value.currentVideo ?: return
            val nextState = if (_state.value.isPlaying) PlaybackState.Paused(vid.id) else PlaybackState.Playing(vid.id)
            _state.update { it.copy(playbackState = nextState) }
            return
        }
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) {
        val dur = _state.value.durationMs.coerceAtLeast(1L)
        val clamped = positionMs.coerceIn(0L, dur)
        videoPlayer?.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped) }
    }

    fun seekBy(deltaMs: Long) {
        seekTo(_state.value.positionMs + deltaMs)
    }

    fun stepFrame(forward: Boolean) {
        videoPlayer?.pause()
        val delta = if (forward) FRAME_STEP_MS else -FRAME_STEP_MS
        seekBy(delta)
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 3.0f)
        videoPlayer?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        videoPlayer?.volume = clamped
        _state.update { it.copy(volume = clamped) }
    }

    fun setRepeatSingle(repeat: Boolean) {
        videoPlayer?.repeatMode = if (repeat) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        _state.update { it.copy(repeatSingle = repeat) }
    }

    fun updateState(transform: (VideoPlayerUiState) -> VideoPlayerUiState) {
        val updated = transform(_state.value)
        _state.value = updated
        videoPlayer?.let { p ->
            p.volume = updated.volume
            p.setPlaybackSpeed(updated.playbackSpeed)
            p.repeatMode = if (updated.repeatSingle) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        }
    }

    fun saveCurrentProgress() {
        val vid = _state.value.currentVideo ?: return
        val pos = videoPlayer?.currentPosition ?: _state.value.positionMs
        val dur = (videoPlayer?.duration ?: 0L).coerceAtLeast(vid.durationMs)
        persistProgress(vid.id, pos, dur, force = true)
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = videoPlayer
                val current = _state.value
                val vid = current.currentVideo
                if (player != null && vid != null && player.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(vid.durationMs)

                    // Enforce A-B repeat bounds when both markers are set
                    val a = current.abRepeatA
                    val b = current.abRepeatB
                    if (a != null && b != null && b > a && pos >= b) {
                        player.seekTo(a)
                        _state.update { it.copy(positionMs = a, durationMs = dur) }
                    } else {
                        _state.update { it.copy(positionMs = pos, durationMs = dur) }
                    }
                    persistProgress(vid.id, pos, dur, force = false)
                }
                delay(250L)
            }
        }
    }

    private fun persistProgress(videoId: Long, positionMs: Long, durationMs: Long, force: Boolean) {
        if (videoId <= 0L) return
        val now = System.currentTimeMillis()
        if (!force && (now - lastCheckpointEpochMs) < 4_000L) return
        lastCheckpointEpochMs = now
        scope.launch(Dispatchers.IO) {
            progressDao.upsertProgress(
                MediaProgressEntity(
                    mediaId = videoId,
                    positionMs = positionMs.coerceAtLeast(0L),
                    durationMs = durationMs.coerceAtLeast(0L),
                    updatedAt = now
                )
            )
        }
    }

    fun pause() {
        videoPlayer?.pause()
    }

    fun releasePlayer() {
        saveCurrentProgress()
        tickerJob?.cancel()
        tickerJob = null
        videoPlayer?.removeListener(listener)
        videoPlayer?.release()
        videoPlayer = null
    }

    companion object {
        private const val FRAME_STEP_MS = 33L // ~30 fps single-frame step
    }
}
