package com.example.feature.player

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.components.rememberAmbientPalette
import com.example.core.domain.model.*
import com.example.playback.effects.EqCurvePresetSpec

private enum class PlayerSheetType {
    NONE,
    EQUALIZER,
    LYRICS,
    QUEUE,
    SPEED,
    SLEEP_TIMER,
    VISUALIZER,
    TRACK_OPTIONS
}

@Composable
fun NowPlayingScreen(
    state: AudioPlayerUiState,
    lyricsState: LyricsState,
    effectsState: AudioEffectsState = AudioEffectsState(),
    tenBandDb: List<Int> = List(10) { 0 },
    visualizerEnabled: Boolean = true,
    visualizerStyle: VisualizerStyle = VisualizerStyle.HARMONY,
    playlists: List<PlaylistSummary> = emptyList(),
    lyricsMediaIds: Set<Long> = emptySet(),
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetRepeatMode: (RepeatModeState) -> Unit = { _ -> onCycleRepeat() },
    onSetSpeed: (Float) -> Unit = {},
    onSetSleepTimer: (Int?) -> Unit = {},
    onSetSleepPlayLastToEnd: (Boolean) -> Unit = {},
    onToggleVisualizerEnabled: (Boolean) -> Unit = {},
    onSelectVisualizerStyle: (VisualizerStyle) -> Unit = {},
    onToggleEqEnabled: (Boolean) -> Unit = {},
    onSetEqBandDb: (Int, Int) -> Unit = { _, _ -> },
    onApplyEqPreset: (EqCurvePresetSpec) -> Unit = {},
    onRefreshOutputDevice: () -> Unit = {},
    onToggleFavorite: (MediaItemModel) -> Unit,
    onSelectQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onImportLrc: () -> Unit = {},
    onSaveLyrics: (String) -> Unit = {},
    onClearLyrics: () -> Unit = {},
    onRenameTrack: (Long, String, String) -> Unit = { _, _, _ -> },
    onAddTrackToPlaylist: (Long, Long) -> Unit = { _, _ -> },
    onMakeRingtone: (MediaItemModel) -> Unit = {},
    onHideTrack: (MediaItemModel) -> Unit = {},
    onDeleteTrack: (Long) -> Unit = {},
    onOpenVideoForMv: (MediaItemModel) -> Unit = {},
    onPrepareInlineMv: (MediaItemModel?) -> Unit = {},
    onAttachMvSurface: (PlayerView) -> Unit = {},
    onDetachMvSurface: (PlayerView) -> Unit = {},
    onOpenLyrics: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val track = state.currentTrack
    val ambient = rememberAmbientPalette(
        context = context,
        artworkUri = track?.artworkUri,
        fallbackRes = R.drawable.sonora_ambient_art_1797774646560
    )

    val bgColor by animateColorAsState(
        targetValue = ambient.playerSurface,
        animationSpec = tween(durationMillis = 520),
        label = "player_bg"
    )
    val primaryInk by animateColorAsState(
        targetValue = ambient.onPlayerPrimary,
        animationSpec = tween(durationMillis = 420),
        label = "player_ink_primary"
    )
    val secondaryInk by animateColorAsState(
        targetValue = ambient.onPlayerSecondary,
        animationSpec = tween(durationMillis = 420),
        label = "player_ink_secondary"
    )

    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }
    var isMvMode by remember(track?.id) { mutableStateOf(false) }

    LaunchedEffect(isMvMode, track?.id) {
        if (isMvMode && track != null && track.kind == MediaKind.VIDEO) {
            onPrepareInlineMv(track)
        } else if (!isMvMode) {
            onPrepareInlineMv(null)
        }
    }

    BackHandler(enabled = activeSheet != PlayerSheetType.NONE) {
        activeSheet = PlayerSheetType.NONE
    }

    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    var scrubbing by remember { mutableStateOf(false) }
    var scrubProgress by remember { mutableFloatStateOf(progress) }
    val shownProgress = if (scrubbing) scrubProgress else progress

    val displayTitle = remember(track?.title) {
        track?.title?.let(Formatters::formatSmartTitle) ?: "No track selected"
    }

    val activeLyricLine = remember(lyricsState.lines, lyricsState.isSynced, state.positionMs, lyricsState.offsetMs) {
        when {
            lyricsState.lines.isEmpty() -> "Lyrics"
            lyricsState.isSynced -> {
                val adj = state.positionMs + lyricsState.offsetMs
                lyricsState.lines.lastOrNull { it.startTimeMs <= adj }?.text ?: lyricsState.lines.first().text
            }
            else -> lyricsState.lines.first().text
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        bgColor,
                        bgColor.copy(alpha = 0.96f),
                        bgColor
                    )
                )
            )
            .pointerInput(activeSheet) {
                if (activeSheet != PlayerSheetType.NONE) return@pointerInput
                var totalDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        totalDrag += dragAmount
                    },
                    onDragEnd = {
                        if (totalDrag > 160f) onBack()
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top area: either edge-to-edge MV video fading smoothly into bg OR Cover Mode rounded artwork
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                if (isMvMode && track != null && track.kind == MediaKind.VIDEO) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    onAttachMvSurface(this)
                                }
                            },
                            update = { view -> onAttachMvSurface(view) },
                            onRelease = { view -> onDetachMvSurface(view) },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Seamless soft vertical gradient melting video into dynamic solid background
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, bgColor.copy(alpha = 0.72f), bgColor)
                                    )
                                )
                        )
                        // Subtle bottom-aligned lyric/caption slot when lyrics exist
                        if (lyricsState.lines.isNotEmpty() && activeLyricLine != "Lyrics") {
                            Text(
                                text = activeLyricLine,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White.copy(alpha = 0.92f),
                                    fontWeight = FontWeight.Medium
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 24.dp, vertical = 14.dp)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(30.dp)
                                .clickable { onBack() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Collapse player",
                                tint = secondaryInk.copy(alpha = 0.65f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            val artSize = minOf(maxWidth, maxHeight).coerceAtLeast(220.dp)
                            Box(
                                modifier = Modifier
                                    .size(artSize)
                                    .shadow(
                                        elevation = 18.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = Color.Black.copy(alpha = 0.35f)
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                            ) {
                                AnimatedContent(
                                    targetState = track?.artworkUri,
                                    transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(240)) },
                                    label = "artwork_swap"
                                ) { uri ->
                                    SonoraArtwork(
                                        model = uri,
                                        contentDescription = track?.album ?: "Album artwork",
                                        downsamplePx = 720,
                                        cornerRadius = 20.dp,
                                        showMusicNoteWhenNull = true,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            Spacer(Modifier.height(18.dp))

            // Track title, artist, optional MV badge, Favorite Heart, MoreVert
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            color = primaryInk,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = track?.artist ?: "Local Library",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = secondaryInk,
                            fontSize = 14.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (track != null && track.kind == MediaKind.VIDEO) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { isMvMode = !isMvMode }
                                .testTag("now_playing_mv_badge"),
                            shape = RoundedCornerShape(6.dp),
                            color = if (isMvMode) primaryInk else Color.Transparent,
                            border = BorderStroke(1.dp, if (isMvMode) primaryInk else secondaryInk.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = "MV",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isMvMode) bgColor else primaryInk,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { track?.let(onToggleFavorite) },
                        modifier = Modifier.testTag("now_playing_favorite")
                    ) {
                        Icon(
                            imageVector = if (track?.isFavorite == true) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (track?.isFavorite == true) primaryInk else secondaryInk,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                    IconButton(
                        onClick = { activeSheet = PlayerSheetType.TRACK_OPTIONS },
                        modifier = Modifier.testTag("now_playing_more")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = secondaryInk,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(if (isMvMode) 36.dp else 20.dp))

            // In Cover Mode show live visualizer along top edge of seek bar; hide in MV Video Mode
            if (!isMvMode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(62.dp)
                        .clickable { activeSheet = PlayerSheetType.VISUALIZER }
                        .testTag("now_playing_visualizer_bar"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    MusicVisualizerBar(
                        style = visualizerStyle,
                        enabled = visualizerEnabled,
                        isPlaying = state.isPlaying,
                        tintColor = primaryInk,
                        trackSeed = track?.id ?: 7L,
                        positionMs = state.positionMs,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Slim seek bar sitting flush below visualizer baseline
            Slider(
                value = shownProgress,
                onValueChange = {
                    scrubbing = true
                    scrubProgress = it
                },
                onValueChangeFinished = {
                    scrubbing = false
                    onSeekTo((scrubProgress * duration).toLong())
                },
                colors = SliderDefaults.colors(
                    thumbColor = primaryInk,
                    activeTrackColor = primaryInk,
                    inactiveTrackColor = primaryInk.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .testTag("now_playing_seekbar")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shownPos = if (scrubbing) (scrubProgress * duration).toLong() else state.positionMs
                Text(
                    text = Formatters.formatDuration(shownPos),
                    style = MaterialTheme.typography.labelSmall.copy(color = secondaryInk, fontSize = 11.5.sp)
                )
                Text(
                    text = Formatters.formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = secondaryInk, fontSize = 11.5.sp)
                )
            }

            Spacer(Modifier.height(14.dp))

            // Clean 3-button centered transport row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("now_playing_previous")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = "Previous track",
                        tint = primaryInk,
                        modifier = Modifier.size(40.dp)
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(74.dp)
                        .testTag("now_playing_play_pause")
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = primaryInk,
                        modifier = Modifier.size(54.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("now_playing_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = "Next track",
                        tint = primaryInk,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // Bottom 3-part bar: EQ (with ON badge) | Live current lyric line | Queue + Loop
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable {
                            onRefreshOutputDevice()
                            activeSheet = PlayerSheetType.EQUALIZER
                        }
                        .testTag("now_playing_eq_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Equalizer",
                        tint = primaryInk,
                        modifier = Modifier.size(22.dp)
                    )
                    if (effectsState.isEnabled) {
                        Text(
                            text = "ON",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = primaryInk,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 4.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { activeSheet = PlayerSheetType.LYRICS }
                        .padding(horizontal = 10.dp)
                        .testTag("now_playing_lyrics_line"),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = activeLyricLine,
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
                        label = "lyric_snippet"
                    ) { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (lyricsState.lines.isNotEmpty()) primaryInk.copy(alpha = 0.88f) else secondaryInk,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.5.sp
                            ),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { activeSheet = PlayerSheetType.QUEUE }
                        .testTag("now_playing_queue_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = "Playback queue",
                        tint = primaryInk,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
            }
        }

        // Overlay sheets with smooth slide/fade transitions
        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.EQUALIZER,
            enter = fadeIn(tween(180)) + slideInVertically { it / 5 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 5 }
        ) {
            EqualizerBottomSheet(
                track = track,
                isPlaying = state.isPlaying,
                progressFraction = shownProgress,
                effectsState = effectsState,
                tenBandDb = tenBandDb,
                outputDeviceName = state.audioOutputDeviceName,
                backdropColor = bgColor,
                sheetColor = ambient.sheetSurface,
                cardColor = ambient.sheetCardSurface,
                accentPillColor = ambient.playerAccentPill,
                onAccentPillColor = ambient.onPlayerAccentPill,
                onTogglePlayPause = onTogglePlayPause,
                onToggleEnabled = onToggleEqEnabled,
                onSetBandDb = onSetEqBandDb,
                onApplyPreset = onApplyEqPreset,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.LYRICS,
            enter = fadeIn(tween(180)) + slideInVertically { it / 5 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 5 }
        ) {
            LyricsBottomSheet(
                track = track,
                isPlaying = state.isPlaying,
                progressFraction = shownProgress,
                lyricsState = lyricsState,
                positionMs = state.positionMs,
                backdropColor = bgColor,
                sheetColor = ambient.sheetSurface,
                accentPillColor = ambient.playerAccentPill,
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onImportLrc = onImportLrc,
                onSaveLyrics = onSaveLyrics,
                onClearLyrics = onClearLyrics,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.QUEUE,
            enter = fadeIn(tween(180)) + slideInVertically { it / 5 },
            exit = fadeOut(tween(150)) + slideOutVertically { it / 5 }
        ) {
            QueueBottomSheet(
                track = track,
                queue = state.queue,
                currentIndex = state.currentIndex,
                isPlaying = state.isPlaying,
                progressFraction = shownProgress,
                shuffleEnabled = state.shuffleEnabled,
                repeatMode = state.repeatMode,
                lyricsMediaIds = lyricsMediaIds,
                backdropColor = bgColor,
                sheetColor = ambient.sheetSurface,
                cardColor = ambient.sheetCardSurface,
                accentPillColor = ambient.playerAccentPill,
                onAccentPillColor = ambient.onPlayerAccentPill,
                onTogglePlayPause = onTogglePlayPause,
                onSelectIndex = onSelectQueueItem,
                onMoveItem = onMoveQueueItem,
                onRemoveAt = onRemoveQueueItem,
                onClearQueue = onClearQueue,
                onSetRepeatMode = onSetRepeatMode,
                onToggleShuffle = onToggleShuffle,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.SPEED,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            SpeedBottomSheet(
                currentSpeed = state.playbackSpeed,
                sheetColor = ambient.sheetSurface,
                accentColor = ambient.playerAccentPill,
                onSelectSpeed = onSetSpeed,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.SLEEP_TIMER,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            SleepTimerBottomSheet(
                activeMinutes = state.sleepTimerMinutes,
                remainingSec = state.sleepTimerRemainingSec,
                playLastToEnd = state.sleepPlayLastToEnd,
                sheetColor = ambient.sheetSurface,
                accentColor = ambient.playerAccentPill,
                onSetTimer = onSetSleepTimer,
                onTogglePlayLastToEnd = onSetSleepPlayLastToEnd,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.VISUALIZER,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            VisualizerPickerSheet(
                enabled = visualizerEnabled,
                selectedStyle = visualizerStyle,
                sheetColor = ambient.sheetSurface,
                cardColor = ambient.sheetCardSurface,
                accentPillColor = ambient.playerAccentPill,
                onToggleEnabled = onToggleVisualizerEnabled,
                onSelectStyle = onSelectVisualizerStyle,
                onDismiss = { activeSheet = PlayerSheetType.NONE }
            )
        }

        AnimatedVisibility(
            visible = activeSheet == PlayerSheetType.TRACK_OPTIONS && track != null,
            enter = fadeIn(tween(160)),
            exit = fadeOut(tween(140))
        ) {
            if (track != null) {
                TrackOptionsBottomSheet(
                    track = track,
                    playlists = playlists,
                    sheetColor = ambient.sheetSurface,
                    onRenameTrack = { newTitle, newArtist -> onRenameTrack(track.id, newTitle, newArtist) },
                    onAddToPlaylist = { plId -> onAddTrackToPlaylist(plId, track.id) },
                    onShare = {
                        runCatching {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = track.mimeType.ifBlank { "audio/*" }
                                putExtra(Intent.EXTRA_STREAM, Uri.parse(track.contentUri))
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share ${track.title}"))
                        }
                    },
                    onOpenVisualizer = { activeSheet = PlayerSheetType.VISUALIZER },
                    onOpenSpeed = { activeSheet = PlayerSheetType.SPEED },
                    onMakeRingtone = { onMakeRingtone(track) },
                    onOpenSleepTimer = { activeSheet = PlayerSheetType.SLEEP_TIMER },
                    onHideTrack = { onHideTrack(track) },
                    onDeleteTrack = { onDeleteTrack(track.id) },
                    onDismiss = { activeSheet = PlayerSheetType.NONE }
                )
            }
        }
    }
}
