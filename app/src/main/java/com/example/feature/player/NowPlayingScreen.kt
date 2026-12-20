package com.example.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.AudioQualityBadge
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.components.SonoraWaveformSeekBar
import com.example.core.designsystem.components.rememberAmbientPalette
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AudioPlayerUiState
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.RepeatModeState
import com.example.core.domain.model.VisualizerState
import com.example.feature.visualizer.VisualizerOverlayStrip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    state: AudioPlayerUiState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onSetSleepTimer: (Int?) -> Unit,
    onSelectQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSearch: () -> Unit,
    visualizerState: VisualizerState = VisualizerState(),
    onOpenVisualizer: () -> Unit = {},
    onVisualizerSurfaceVisible: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotionEnabled()
    val track = state.currentTrack
    val ambient = rememberAmbientPalette(
        context = context,
        artworkUri = track?.artworkUri,
        fallbackRes = R.drawable.sonora_ambient_art_1797774646560
    )

    val waveform = remember(track?.id) {
        Formatters.deterministicWaveform(track?.id ?: 42L, barCount = 72)
    }
    val duration = state.durationMs.coerceAtLeast(1L)
    val progress = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    var showInfoDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showLyricsSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showVisualizerOverlay by remember { mutableStateOf(false) }

    // Only activate visualizer sampling when compact strip is toggled ON & screen is STARTED
    DisposableEffect(lifecycleOwner, showVisualizerOverlay) {
        val observer = LifecycleEventObserver { _, event ->
            if (showVisualizerOverlay) {
                when (event) {
                    Lifecycle.Event.ON_START -> onVisualizerSurfaceVisible(true)
                    Lifecycle.Event.ON_STOP -> onVisualizerSurfaceVisible(false)
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onVisualizerSurfaceVisible(
            showVisualizerOverlay && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        )
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (showVisualizerOverlay) onVisualizerSurfaceVisible(false)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to ambient.topLeft.copy(alpha = 0.75f),
                    0.28f to ambient.topRight.copy(alpha = 0.45f),
                    0.56f to ambient.bottom.copy(alpha = 0.85f),
                    0.82f to colors.background,
                    1.0f to colors.background
                )
            )
    ) {
        val isWidePane = maxWidth >= 600.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Subtle Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("now_playing_back")) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Collapse player",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.35f))
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showVisualizerOverlay = !showVisualizerOverlay },
                        modifier = Modifier.testTag("now_playing_toggle_visualizer")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Toggle spectrum overlay",
                            tint = if (showVisualizerOverlay) colors.accent else colors.textPrimary
                        )
                    }
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("now_playing_top_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreHoriz,
                            contentDescription = "Playback options",
                            tint = colors.textPrimary
                        )
                    }
                }
            }

            if (!isWidePane) {
                Spacer(Modifier.height(6.dp))

                // Smooth Artwork Crossfade when skipping tracks
                AnimatedContent(
                    targetState = track?.artworkUri to (track?.album ?: "Album artwork"),
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                        }
                    },
                    label = "artwork_crossfade",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .padding(horizontal = 24.dp)
                ) { (artUri, desc) ->
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        SonoraArtwork(
                            model = artUri,
                            contentDescription = desc,
                            cornerRadius = 22.dp,
                            downsamplePx = null,
                            fallbackRes = R.drawable.sonora_ambient_art_1797774646560,
                            modifier = Modifier
                                .fillMaxHeight()
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .shadow(24.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        )
                    }
                }

                if (showVisualizerOverlay) {
                    Spacer(Modifier.height(10.dp))
                    VisualizerOverlayStrip(
                        state = visualizerState,
                        onExpand = onOpenVisualizer,
                        modifier = Modifier.padding(horizontal = 22.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))

                // Custom Vertical-Bar Waveform Seek Bar + timestamps
                SonoraWaveformSeekBar(
                    amplitudes = waveform,
                    progress = progress,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeekFraction = { frac -> onSeekTo((frac * duration).toLong()) },
                    modifier = Modifier.padding(horizontal = 22.dp)
                )

                Spacer(Modifier.height(12.dp))
            } else {
                // Wide / Tablet / Landscape Two-Pane Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = 28.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        SonoraArtwork(
                            model = track?.artworkUri,
                            contentDescription = track?.album ?: "Album artwork",
                            cornerRadius = 22.dp,
                            downsamplePx = null,
                            fallbackRes = R.drawable.sonora_ambient_art_1797774646560,
                            modifier = Modifier
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .shadow(20.dp, RoundedCornerShape(22.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showVisualizerOverlay) {
                            VisualizerOverlayStrip(
                                state = visualizerState,
                                onExpand = onOpenVisualizer
                            )
                        }
                        SonoraWaveformSeekBar(
                            amplitudes = waveform,
                            progress = progress,
                            positionMs = state.positionMs,
                            durationMs = state.durationMs,
                            onSeekFraction = { frac -> onSeekTo((frac * duration).toLong()) }
                        )
                    }
                }
            }

            // Centered Track Title + Artist · Album + Quality Badge
            Text(
                text = track?.title ?: "No track selected",
                style = MaterialTheme.typography.headlineMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (track != null) "${track.artist} · ${track.album}" else "Select a local song from Music Library",
                style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 28.dp)
            )
            Spacer(Modifier.height(10.dp))
            AudioQualityBadge(
                label = if (track != null) {
                    Formatters.formatAudioQuality(track.mimeType, track.bitrate, track.sampleRate)
                } else {
                    "Offline · Media3 Hi-Res"
                },
                showIcon = true
            )
            state.sleepTimerRemainingSec?.let { rem ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Sleep timer · ${rem / 60}:${(rem % 60).toString().padStart(2, '0')}",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.accent)
                )
            }
            state.errorMessage?.let { err ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.error),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            // Action Row: More | Info | Queue Counter | Repeat | Shuffle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    IconButton(onClick = { showMoreMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = colors.textPrimary)
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = colors.elevated
                    ) {
                        DropdownMenuItem(
                            text = { Text("Sleep timer: 15 min", color = colors.textPrimary) },
                            onClick = { onSetSleepTimer(15); showMoreMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep timer: 30 min", color = colors.textPrimary) },
                            onClick = { onSetSleepTimer(30); showMoreMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("Sleep timer: Off", color = colors.textSecondary) },
                            onClick = { onSetSleepTimer(null); showMoreMenu = false }
                        )
                    }
                }

                IconButton(onClick = { showInfoDialog = true }, modifier = Modifier.testTag("player_info_button")) {
                    Icon(Icons.Outlined.Info, contentDescription = "Track info", tint = colors.textPrimary)
                }

                Text(
                    text = if (state.queue.isEmpty()) "0 / 0" else "${state.currentIndex + 1} / ${state.queue.size}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.textSecondary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showQueueSheet = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )

                IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("player_repeat_button")) {
                    Icon(
                        imageVector = if (state.repeatMode == RepeatModeState.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                        contentDescription = "Repeat mode",
                        tint = if (state.repeatMode == RepeatModeState.OFF) colors.textPrimary else colors.accent
                    )
                }

                IconButton(onClick = onToggleShuffle, modifier = Modifier.testTag("player_shuffle_button")) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (state.shuffleEnabled) colors.accent else colors.textPrimary
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Transport Controls matching showcase: outer small circles | outlined Prev/Next | large filled Play/Pause
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { track?.let(onToggleFavorite) }
                        .testTag("player_favorite_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (track?.isFavorite == true) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (track?.isFavorite == true) colors.error else colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onPrevious)
                        .testTag("player_prev_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.4f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FastRewind,
                            contentDescription = "Previous",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button"),
                    shape = CircleShape,
                    color = colors.playButtonContainer,
                    shadowElevation = 12.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = colors.playButtonContent,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onNext)
                        .testTag("player_next_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.4f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.FastForward,
                            contentDescription = "Next",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSeekBy(10_000L) }
                        .testTag("player_forward_10_button"),
                    shape = CircleShape,
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Volume Slider Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeDown,
                    contentDescription = "Volume down",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Slider(
                    value = state.volume,
                    onValueChange = onVolumeChange,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.textSecondary.copy(alpha = 0.28f)
                    )
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "Volume up",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Compact 5-icon Bottom Utility Bar (Lyrics | Equalizer | Visualizer | Search | Queue)
            HorizontalDivider(thickness = 0.5.dp, color = colors.outline.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.78f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenLyrics, modifier = Modifier.testTag("util_lyrics")) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Lyrics", tint = colors.textSecondary)
                }
                IconButton(onClick = onOpenEqualizer, modifier = Modifier.testTag("util_equalizer")) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Equalizer", tint = colors.textSecondary)
                }
                IconButton(onClick = onOpenVisualizer, modifier = Modifier.testTag("util_visualizer")) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = "Visualizer", tint = colors.accent)
                }
                IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("util_search")) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = colors.textSecondary)
                }
                IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.testTag("util_queue")) {
                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = "Queue", tint = colors.textSecondary)
                }
            }
        }
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            containerColor = colors.elevated,
            title = { Text(track?.title ?: "Audio Details", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("Artist", track?.artist ?: "—")
                    InfoLine("Album", track?.album ?: "—")
                    InfoLine("Format", track?.mimeType ?: "—")
                    InfoLine("Duration", Formatters.formatDuration(track?.durationMs ?: 0L))
                    InfoLine("Size", Formatters.formatFileSize(track?.sizeBytes ?: 0L))
                    InfoLine("Folder", track?.folderName ?: "—")
                }
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) { Text("Close", color = colors.accent) }
            }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = state.queue,
            currentIndex = state.currentIndex,
            onDismiss = { showQueueSheet = false },
            onSelectIndex = { idx ->
                onSelectQueueItem(idx)
                showQueueSheet = false
            },
            onMoveItem = onMoveQueueItem,
            onRemoveAt = onRemoveQueueItem,
            onClearQueue = onClearQueue,
            onSaveAsPlaylist = onSaveQueueAsPlaylist
        )
    }

    if (showEqualizerSheet) {
        var bass by remember { mutableFloatStateOf(0.4f) }
        var mid by remember { mutableFloatStateOf(0.55f) }
        var treble by remember { mutableFloatStateOf(0.6f) }
        ModalBottomSheet(
            onDismissRequest = { showEqualizerSheet = false },
            containerColor = colors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Audio Effects", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                Text(
                    "Attached to the active Media3 audio session (device-capability dependent).",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                )
                LabeledEffectSlider("Low / Bass", bass) { bass = it }
                LabeledEffectSlider("Midrange", mid) { mid = it }
                LabeledEffectSlider("Presence / Treble", treble) { treble = it }
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showLyricsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showLyricsSheet = false },
            containerColor = colors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = colors.accent, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(12.dp))
                Text("Local Lyrics", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                Spacer(Modifier.height(6.dp))
                Text(
                    "Place a matching .lrc file alongside ${track?.displayName ?: "your track"} for synchronized offline lyrics.",
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    val colors = SonoraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LabeledEffectSlider(label: String, value: Float, onValueChange: (Float) -> Unit) {
    val colors = SonoraTheme.colors
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
            Text("${((value - 0.5f) * 24).toInt()} dB", color = colors.accent, style = MaterialTheme.typography.labelSmall)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
        )
    }
}
