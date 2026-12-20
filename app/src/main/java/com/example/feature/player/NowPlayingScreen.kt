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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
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
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.AudioQualityBadge
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.components.SonoraWaveformSeekBar
import com.example.core.designsystem.components.rememberAmbientPalette
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AudioPlayerUiState
import com.example.core.domain.model.LyricsState
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.RepeatModeState
import com.example.feature.lyrics.SonoraLyricsViewport

@Composable
fun NowPlayingScreen(
    state: AudioPlayerUiState,
    lyricsState: LyricsState,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onSelectQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSaveQueueAsPlaylist: (String) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val context = LocalContext.current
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

    var showLyricsInline by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }

    val displayTitle = remember(track?.title) {
        track?.title?.let(Formatters::formatSmartTitle) ?: "No track selected"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to ambient.topLeft.copy(alpha = if (colors.isDark) 0.72f else 0.24f),
                    0.30f to ambient.topRight.copy(alpha = if (colors.isDark) 0.42f else 0.14f),
                    0.58f to ambient.bottom.copy(alpha = if (colors.isDark) 0.75f else 0.08f),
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
            // Minimal Top Bar: Collapse | Handle | Lyrics Toggle (no 3-dots, no visualizer)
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
                        .background(colors.textSecondary.copy(alpha = 0.45f))
                )
                IconButton(
                    onClick = { showLyricsInline = !showLyricsInline },
                    modifier = Modifier.testTag("now_playing_toggle_lyrics")
                ) {
                    Icon(
                        imageVector = if (showLyricsInline) Icons.Rounded.Album else Icons.Rounded.Lyrics,
                        contentDescription = if (showLyricsInline) "Show album art" else "Show lyrics",
                        tint = if (showLyricsInline) colors.accent else colors.textPrimary
                    )
                }
            }

            if (!isWidePane) {
                Spacer(Modifier.height(6.dp))

                // Artwork <-> Inline Synced Lyrics viewport
                AnimatedContent(
                    targetState = showLyricsInline,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(260)) togetherWith fadeOut(tween(200))
                    },
                    label = "artwork_lyrics_switch",
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = true)
                        .padding(horizontal = 24.dp)
                ) { showingLyrics ->
                    if (showingLyrics) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surface.copy(alpha = 0.62f),
                            border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.45f))
                        ) {
                            SonoraLyricsViewport(
                                lyricsState = lyricsState,
                                positionMs = state.positionMs,
                                onSeekTo = onSeekTo,
                                centeredText = true,
                                modifier = Modifier.fillMaxSize(),
                                emptyAction = {
                                    TextButton(onClick = onOpenLyrics) {
                                        Text("Import or Add Lyrics", color = colors.accent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            )
                        }
                    } else {
                        AnimatedContent(
                            targetState = track?.artworkUri to (track?.album ?: "Album artwork"),
                            transitionSpec = {
                                if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                else fadeIn(tween(320)) togetherWith fadeOut(tween(240))
                            },
                            label = "artwork_crossfade",
                            modifier = Modifier.fillMaxSize()
                        ) { (artUri, desc) ->
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                SonoraArtwork(
                                    model = artUri,
                                    contentDescription = desc,
                                    cornerRadius = 24.dp,
                                    downsamplePx = null,
                                    fallbackRes = R.drawable.sonora_ambient_art_1797774646560,
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                        .shadow(
                                            elevation = 22.dp,
                                            shape = RoundedCornerShape(24.dp),
                                            ambientColor = Color.Black,
                                            spotColor = Color.Black
                                        )
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Interactive Waveform Seek Bar (strictly for scrubbing progress)
                SonoraWaveformSeekBar(
                    amplitudes = waveform,
                    progress = progress,
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    onSeekFraction = { frac -> onSeekTo((frac * duration).toLong()) },
                    modifier = Modifier.padding(horizontal = 22.dp)
                )

                Spacer(Modifier.height(14.dp))
            } else {
                // Wide / Tablet / Landscape Two-Pane Header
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
                            cornerRadius = 24.dp,
                            downsamplePx = null,
                            fallbackRes = R.drawable.sonora_ambient_art_1797774646560,
                            modifier = Modifier
                                .aspectRatio(1f, matchHeightConstraintsFirst = true)
                                .shadow(20.dp, RoundedCornerShape(24.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (showLyricsInline) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                shape = RoundedCornerShape(18.dp),
                                color = colors.surface.copy(alpha = 0.65f)
                            ) {
                                SonoraLyricsViewport(
                                    lyricsState = lyricsState,
                                    positionMs = state.positionMs,
                                    onSeekTo = onSeekTo,
                                    centeredText = true
                                )
                            }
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

            // Centered Track Metadata + Clean Format Badge
            Text(
                text = displayTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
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
                    Formatters.formatCodecSampleRate(track.mimeType, track.sampleRate)
                } else {
                    "Offline · Media3"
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

            Spacer(Modifier.height(14.dp))

            // Balanced 5-item Utility Row: Favorite | Info | Queue Index | Repeat | Shuffle (NO 3-dots!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { track?.let(onToggleFavorite) },
                    modifier = Modifier.testTag("player_favorite_button")
                ) {
                    Icon(
                        imageVector = if (track?.isFavorite == true) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (track?.isFavorite == true) colors.error else colors.textPrimary
                    )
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
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showQueueSheet = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("player_queue_counter")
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

            Spacer(Modifier.height(10.dp))

            // Centered Elevated Rounded Pill Playback Card (matching Video Player design)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(999.dp),
                color = colors.elevated.copy(alpha = 0.92f),
                border = BorderStroke(0.9.dp, colors.outline.copy(alpha = 0.65f)),
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.testTag("player_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    IconButton(
                        onClick = { onSeekBy(-10_000L) },
                        modifier = Modifier.testTag("player_back_10_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .size(66.dp)
                            .shadow(
                                elevation = 16.dp,
                                shape = CircleShape,
                                ambientColor = colors.accent.copy(alpha = 0.5f),
                                spotColor = colors.accent.copy(alpha = 0.5f)
                            )
                            .clip(CircleShape)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("player_play_pause_button"),
                        shape = CircleShape,
                        color = colors.accent
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = onAccent,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onSeekBy(10_000L) },
                        modifier = Modifier.testTag("player_forward_10_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("player_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Compact 4-icon Bottom Utility Dock: Lyrics | Equalizer | Search | Queue (NO Visualizer)
            HorizontalDivider(thickness = 0.5.dp, color = colors.outline.copy(alpha = 0.5f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface.copy(alpha = 0.85f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenLyrics, modifier = Modifier.testTag("util_lyrics")) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = "Lyrics", tint = colors.textSecondary)
                }
                IconButton(onClick = onOpenEqualizer, modifier = Modifier.testTag("util_equalizer")) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Equalizer", tint = colors.textSecondary)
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
            title = { Text(displayTitle, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("Artist", track?.artist ?: "—")
                    InfoLine("Album", track?.album ?: "—")
                    InfoLine("Format", Formatters.formatAudioQuality(track?.mimeType, track?.bitrate ?: 0, track?.sampleRate ?: 0))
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
}

@Composable
private fun InfoLine(label: String, value: String) {
    val colors = SonoraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
