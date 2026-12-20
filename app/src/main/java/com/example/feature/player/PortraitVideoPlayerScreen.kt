package com.example.feature.player

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AspectRatioMode
import com.example.core.domain.model.SubtitleColorOption
import com.example.core.domain.model.SubtitleCue
import com.example.core.domain.model.VideoCodecInfo
import com.example.core.domain.model.VideoPlayerUiState
import com.example.playback.subtitles.SubtitleParser
import kotlinx.coroutines.delay

private enum class VideoSheetTab { CONTROLS, SUBTITLES }

/**
 * Redesigned portrait video player:
 * - Clean top bar: Back + cleaned title | PiP | Fullscreen (NO 3-dots overflow)
 * - Unobstructed video viewport (NO floating vertical right rail) with direct vertical swipe
 *   gestures for brightness (left half) and volume (right half) + minimal auto-fading HUD
 * - Dedicated horizontal scrollable Quick Action Rail between video viewport and bottom sheet
 * - Rounded-top bottom sheet with centered pill playback card, seek bar, Playback Speed pills,
 *   and Aspect Ratio pills (NO redundant Volume/Brightness sliders)
 */
@OptIn(UnstableApi::class)
@Composable
fun PortraitVideoPlayerScreen(
    state: VideoPlayerUiState,
    codecInfo: VideoCodecInfo,
    subtitleCues: List<SubtitleCue>,
    subtitleOffsetMs: Long,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenLandscape: () -> Unit,
    onImportSubtitle: () -> Unit,
    onAttachSurface: (PlayerView) -> Unit,
    onDetachSurface: (PlayerView) -> Unit,
    onApplyAspectRatio: (PlayerView, AspectRatioMode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onStateChange: ((VideoPlayerUiState) -> VideoPlayerUiState) -> Unit,
    onSaveSubtitleStyle: (Float, SubtitleColorOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val reducedMotion = rememberReducedMotionEnabled()
    val video = state.currentVideo
    val cleanTitle = remember(video?.title, video?.displayName) {
        video?.let { Formatters.cleanVideoTitle(it.title.ifBlank { it.displayName }) } ?: "No video loaded"
    }

    var showInfoDialog by remember { mutableStateOf(false) }
    var showAudioTrackDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(VideoSheetTab.CONTROLS) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    // Gesture overlay state
    var showGestureHint by remember { mutableStateOf(true) }
    var draggingSide by remember { mutableStateOf<String?>(null) } // "brightness" or "volume"
    var gestureHudText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(2200L)
        showGestureHint = false
    }

    LaunchedEffect(gestureHudText, draggingSide) {
        if (gestureHudText != null && draggingSide == null) {
            delay(950L)
            gestureHudText = null
        }
    }

    LaunchedEffect(state.brightness) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val lp = window.attributes
        lp.screenBrightness = state.brightness.coerceIn(0.05f, 1.0f)
        window.attributes = lp
    }

    DisposableEffect(Unit) {
        onDispose {
            playerViewRef?.let(onDetachSurface)
        }
    }

    val speeds = remember { listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f) }

    fun shareCurrentVideo() {
        if (video != null) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = video.mimeType
                putExtra(Intent.EXTRA_STREAM, Uri.parse(video.contentUri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share video")) }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Clean Top Bar: Back + Clean Title | PiP | Fullscreen (NO 3-dots button)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("portrait_video_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text(
                text = cleanTitle,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onEnterPip, modifier = Modifier.testTag("portrait_video_pip")) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = colors.textPrimary)
            }
            IconButton(onClick = onOpenLandscape, modifier = Modifier.testTag("portrait_open_landscape")) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen landscape", tint = colors.textPrimary)
            }
        }

        // Unobstructed Video Viewport with Vertical Swipe Gestures (NO floating vertical rail)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .background(Color.Black)
                .pointerInput(state.isLocked) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            if (state.isLocked) return@detectTapGestures
                            val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                            onSeekBy(delta)
                            gestureHudText = if (delta > 0) "+10s" else "-10s"
                        }
                    )
                }
                .pointerInput(state.isLocked, state.brightness, state.volume) {
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            if (!state.isLocked) {
                                showGestureHint = false
                                draggingSide = if (offset.x < size.width / 2f) "brightness" else "volume"
                            }
                        },
                        onDragEnd = { draggingSide = null },
                        onDragCancel = { draggingSide = null },
                        onVerticalDrag = { change, dragAmount ->
                            if (state.isLocked) return@detectVerticalDragGestures
                            change.consume()
                            val delta = -dragAmount / size.height.coerceAtLeast(1).toFloat()
                            if (draggingSide == "brightness") {
                                val nextB = (state.brightness + delta).coerceIn(0.05f, 1.0f)
                                onStateChange { it.copy(brightness = nextB) }
                                gestureHudText = "Brightness ${(nextB * 100).toInt()}%"
                            } else if (draggingSide == "volume") {
                                val nextV = (state.volume + delta).coerceIn(0f, 1f)
                                onStateChange { it.copy(volume = nextV) }
                                audioManager?.let { am ->
                                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                    val target = (nextV * maxVol).toInt().coerceIn(0, maxVol)
                                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
                                }
                                gestureHudText = "Volume ${(nextV * 100).toInt()}%"
                            }
                        }
                    )
                }
        ) {
            if (video != null) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            layoutParams = FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            playerViewRef = this
                            onAttachSurface(this)
                        }
                    },
                    update = { pv ->
                        onApplyAspectRatio(pv, state.aspectRatio)
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.sonora_video_poster_1797774662181),
                    contentDescription = "Video preview backdrop",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.56f))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "Pick a local video to play",
                        style = MaterialTheme.typography.titleMedium.copy(color = Color.White)
                    )
                }
            }

            // Brief subtle swipe gesture hint on entry
            androidx.compose.animation.AnimatedVisibility(
                visible = showGestureHint && !state.isLocked,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(500)),
                modifier = Modifier.fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text(
                            text = "Swipe up / down\nfor Brightness",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Swipe up / down\nfor Volume",
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // Vertical side gesture indicator bar during brightness/volume drag
            androidx.compose.animation.AnimatedVisibility(
                visible = draggingSide == "brightness",
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(280)),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
            ) {
                SideVerticalLevelBar(fraction = state.brightness, accent = colors.accent)
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = draggingSide == "volume",
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(280)),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp)
            ) {
                SideVerticalLevelBar(fraction = state.volume, accent = colors.accent)
            }

            // Minimal centered HUD pill during gestures
            androidx.compose.animation.AnimatedVisibility(
                visible = gestureHudText != null,
                enter = fadeIn(tween(120)),
                exit = fadeOut(tween(250)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = gestureHudText.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
                    )
                }
            }

            // Live styled subtitle cue overlay
            if (state.subtitlesEnabled) {
                val activeCue = remember(subtitleCues, state.positionMs, subtitleOffsetMs) {
                    SubtitleParser.findActiveCue(subtitleCues, state.positionMs, subtitleOffsetMs)
                }
                if (activeCue != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 14.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.68f)
                    ) {
                        Text(
                            text = activeCue.text,
                            color = Color(state.subtitleColor.argb),
                            fontSize = state.subtitleFontSizeSp.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            if (state.errorMessage != null) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.error.copy(alpha = 0.92f)
                ) {
                    Text(
                        text = state.errorMessage.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Dedicated Horizontal Scrollable Quick Action Rail BETWEEN video viewport and bottom sheet
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.background,
            border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.35f))
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    QuickSheetAction(
                        icon = Icons.Rounded.Subtitles,
                        label = "Subtitles",
                        active = activeTab == VideoSheetTab.SUBTITLES || state.subtitlesEnabled
                    ) {
                        activeTab = if (activeTab == VideoSheetTab.SUBTITLES) VideoSheetTab.CONTROLS else VideoSheetTab.SUBTITLES
                    }
                }
                item {
                    QuickSheetAction(
                        icon = Icons.Rounded.MusicNote,
                        label = "Audio Track",
                        active = showAudioTrackDialog
                    ) { showAudioTrackDialog = true }
                }
                item {
                    QuickSheetAction(
                        icon = Icons.Rounded.RepeatOn,
                        label = "A-B Repeat",
                        active = state.abRepeatA != null
                    ) {
                        onStateChange {
                            when {
                                it.abRepeatA == null -> it.copy(abRepeatA = it.positionMs)
                                it.abRepeatB == null -> it.copy(abRepeatB = it.positionMs)
                                else -> it.copy(abRepeatA = null, abRepeatB = null)
                            }
                        }
                    }
                }
                item {
                    QuickSheetAction(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        active = false,
                        onClick = ::shareCurrentVideo
                    )
                }
                item {
                    QuickSheetAction(
                        icon = Icons.Outlined.Info,
                        label = "Info",
                        active = showInfoDialog
                    ) { showInfoDialog = true }
                }
                item {
                    QuickSheetAction(
                        icon = if (state.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        label = "Screen Lock",
                        active = state.isLocked
                    ) {
                        onStateChange { it.copy(isLocked = !it.isLocked) }
                    }
                }
                item {
                    QuickSheetAction(
                        icon = Icons.Rounded.ScreenRotation,
                        label = "Auto Rotate",
                        active = state.isRotationLocked
                    ) {
                        onOpenLandscape()
                    }
                }
            }
        }

        // Rounded-top Bottom Control Sheet (Controls <-> Subtitles Styling)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.55f),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = colors.surface,
            border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.55f)),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag Handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(colors.textMuted.copy(alpha = 0.55f))
                    )
                }

                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        if (reducedMotion) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                    },
                    label = "video_sheet_tab",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    if (tab == VideoSheetTab.CONTROLS) {
                        ControlsSheetBody(
                            state = state,
                            speeds = speeds,
                            onTogglePlayPause = onTogglePlayPause,
                            onSeekTo = onSeekTo,
                            onSeekBy = onSeekBy,
                            onPreviousVideo = onPreviousVideo,
                            onNextVideo = onNextVideo,
                            onStateChange = onStateChange
                        )
                    } else {
                        SubtitlesStylingSheetBody(
                            state = state,
                            hasLoadedCues = subtitleCues.isNotEmpty(),
                            onBackToControls = { activeTab = VideoSheetTab.CONTROLS },
                            onImportSubtitle = onImportSubtitle,
                            onToggleSubtitles = { enabled ->
                                onStateChange { it.copy(subtitlesEnabled = enabled) }
                            },
                            onSaveSubtitleStyle = onSaveSubtitleStyle
                        )
                    }
                }
            }
        }
    }

    if (showInfoDialog) {
        CodecInspectorSheet(
            video = video,
            codecInfo = codecInfo,
            onDismiss = { showInfoDialog = false }
        )
    }

    if (showAudioTrackDialog) {
        AlertDialog(
            onDismissRequest = { showAudioTrackDialog = false },
            containerColor = colors.elevated,
            title = { Text("Audio Track", color = colors.textPrimary) },
            text = {
                val tracks = codecInfo.availableAudioTracks
                if (tracks.isEmpty()) {
                    Text(
                        text = "Default embedded audio track (${codecInfo.audioCodec.ifBlank { "Stereo" }}).",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        tracks.forEach { tr ->
                            val selected = tr == state.selectedAudioTrack
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) colors.accent.copy(alpha = 0.16f) else colors.surface,
                                border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onStateChange { it.copy(selectedAudioTrack = tr) }
                                        showAudioTrackDialog = false
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(tr, color = if (selected) colors.accent else colors.textPrimary, modifier = Modifier.weight(1f))
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAudioTrackDialog = false }) { Text("Close", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun SideVerticalLevelBar(
    fraction: Float,
    accent: Color
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .width(5.dp)
            .height(92.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.25f)),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(clamped)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

@Composable
private fun ControlsSheetBody(
    state: VideoPlayerUiState,
    speeds: List<Float>,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onPreviousVideo: () -> Unit,
    onNextVideo: () -> Unit,
    onStateChange: ((VideoPlayerUiState) -> VideoPlayerUiState) -> Unit
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val duration = state.durationMs.coerceAtLeast(1L)
    val seekFraction = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Centered Elevated Rounded Pill Playback Card (matches reference image)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(999.dp),
            color = colors.elevated,
            border = BorderStroke(0.9.dp, colors.outline.copy(alpha = 0.6f)),
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousVideo, modifier = Modifier.testTag("video_prev_button")) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = "Previous video",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = { onSeekBy(-10_000L) }, modifier = Modifier.testTag("video_back_10")) {
                    Icon(
                        imageVector = Icons.Rounded.Replay10,
                        contentDescription = "Rewind 10 seconds",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .shadow(
                            elevation = 16.dp,
                            shape = CircleShape,
                            ambientColor = colors.accent.copy(alpha = 0.55f),
                            spotColor = colors.accent.copy(alpha = 0.55f)
                        )
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("portrait_video_play_pause"),
                    shape = CircleShape,
                    color = colors.accent
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause video" else "Play video",
                            tint = onAccent,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                IconButton(onClick = { onSeekBy(10_000L) }, modifier = Modifier.testTag("video_forward_10")) {
                    Icon(
                        imageVector = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
                IconButton(onClick = onNextVideo, modifier = Modifier.testTag("video_next_button")) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next video",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Progress Seek Bar directly beneath playback card
        Column {
            Slider(
                value = seekFraction,
                onValueChange = { f -> onSeekTo((f * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = colors.accent,
                    activeTrackColor = colors.accent,
                    inactiveTrackColor = colors.elevated
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("portrait_video_seekbar")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Formatters.formatDuration(state.positionMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                )
                Text(
                    text = Formatters.formatDuration(state.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                )
            }
        }

        if (state.abRepeatA != null) {
            val aLabel = Formatters.formatDuration(state.abRepeatA)
            val bLabel = state.abRepeatB?.let(Formatters::formatDuration) ?: "…"
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.elevated,
                border = BorderStroke(0.75.dp, colors.accent.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "A-B Loop: $aLabel → $bLabel",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.accent),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        // Playback Speed Pill Row
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Playback Speed",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(speeds, key = { it }) { spd ->
                    val selected = kotlin.math.abs(state.playbackSpeed - spd) < 0.01f
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onStateChange { it.copy(playbackSpeed = spd) } },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) colors.accent else colors.elevated,
                        border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline.copy(alpha = 0.6f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (spd % 1f == 0f) String.format(java.util.Locale.US, "%.1fx", spd) else "${spd}x",
                                color = if (selected) onAccent else colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }

        // Aspect Ratio Pill Row
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Aspect Ratio",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AspectRatioMode.entries, key = { it.name }) { mode ->
                    val selected = state.aspectRatio == mode
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { onStateChange { it.copy(aspectRatio = mode) } },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) colors.accent.copy(alpha = 0.2f) else colors.elevated,
                        border = BorderStroke(0.9.dp, if (selected) colors.accent else colors.outline.copy(alpha = 0.55f))
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) colors.accent else colors.textPrimary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dedicated offline Subtitles Styling Sheet.
 * Zero online subtitle download actions — strictly local SAF (.srt / .vtt / .ass) & embedded toggle.
 */
@Composable
private fun SubtitlesStylingSheetBody(
    state: VideoPlayerUiState,
    hasLoadedCues: Boolean,
    onBackToControls: () -> Unit,
    onImportSubtitle: () -> Unit,
    onToggleSubtitles: (Boolean) -> Unit,
    onSaveSubtitleStyle: (Float, SubtitleColorOption) -> Unit
) {
    val colors = SonoraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackToControls, modifier = Modifier.testTag("subtitles_sheet_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to controls", tint = colors.textPrimary)
            }
            Text(
                "Subtitles",
                style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = state.subtitlesEnabled,
                onCheckedChange = onToggleSubtitles,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
            )
        }

        OutlinedButton(
            onClick = onImportSubtitle,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("pick_local_subtitles_button"),
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.7f))
        ) {
            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                text = if (hasLoadedCues) "Replace Local Subtitles (.srt / .vtt / .ass)" else "Local Subtitles (.srt / .vtt / .ass)",
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Text Size", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Text("${state.subtitleFontSizeSp.toInt()} sp", style = MaterialTheme.typography.labelSmall.copy(color = colors.accent))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("A", color = colors.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Slider(
                    value = state.subtitleFontSizeSp,
                    onValueChange = { sz -> onSaveSubtitleStyle(sz, state.subtitleColor) },
                    valueRange = 12f..28f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.elevated
                    )
                )
                Text("A", color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Text Color", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SubtitleColorOption.entries.forEach { option ->
                    val selected = state.subtitleColor == option
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSaveSubtitleStyle(state.subtitleFontSizeSp, option) }
                            .testTag("subtitle_color_${option.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Surface(
                                modifier = Modifier.size(40.dp),
                                shape = CircleShape,
                                color = Color.Transparent,
                                border = BorderStroke(2.2.dp, colors.accent)
                            ) {}
                        }
                        Surface(
                            modifier = Modifier.size(30.dp),
                            shape = CircleShape,
                            color = Color(option.argb),
                            border = BorderStroke(1.dp, colors.outline)
                        ) {}
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickSheetAction(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (active) colors.accent.copy(alpha = 0.14f) else Color.Transparent,
        border = if (active) BorderStroke(0.75.dp, colors.accent.copy(alpha = 0.55f)) else null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (active) colors.accent else colors.textPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (active) colors.accent else colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                ),
                maxLines = 1
            )
        }
    }
}
