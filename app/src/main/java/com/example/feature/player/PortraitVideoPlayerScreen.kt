package com.example.feature.player

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.core.designsystem.components.SonoraGlassPill
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AspectRatioMode
import com.example.core.domain.model.SubtitleColorOption
import com.example.core.domain.model.SubtitleCue
import com.example.core.domain.model.VideoCodecInfo
import com.example.core.domain.model.VideoPlayerUiState
import com.example.playback.subtitles.SubtitleParser

private enum class VideoSheetTab { CONTROLS, SUBTITLES }

/**
 * Pure Compose portrait video player matching SONORA reference design:
 * - Floating translucent vertical pill rail along the right video edge
 * - Elevated dark bottom control sheet with highlighted action tabs, Volume/Brightness,
 *   Playback Speed pills, Repeat/Loop & Aspect Ratio selectors
 * - Dedicated offline Subtitles styling sheet (SAF local picker, A/A size slider, color swatches)
 */
@OptIn(UnstableApi::class)
@Composable
fun PortraitVideoPlayerScreen(
    state: VideoPlayerUiState,
    codecInfo: VideoCodecInfo,
    subtitleCues: List<SubtitleCue>,
    subtitleOffsetMs: Long,
    onBack: () -> Unit,
    onOpenLandscape: () -> Unit,
    onImportSubtitle: () -> Unit,
    onAttachSurface: (PlayerView) -> Unit,
    onDetachSurface: (PlayerView) -> Unit,
    onApplyAspectRatio: (PlayerView, AspectRatioMode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onStepFrame: (Boolean) -> Unit,
    onStateChange: ((VideoPlayerUiState) -> VideoPlayerUiState) -> Unit,
    onSaveSubtitleStyle: (Float, SubtitleColorOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current
    val reducedMotion = rememberReducedMotionEnabled()
    val video = state.currentVideo
    var showInfoDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(VideoSheetTab.CONTROLS) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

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

    val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Top Bar: ← filename.mp4  | Fullscreen | Overflow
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
                text = video?.displayName ?: "No video loaded",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onOpenLandscape, modifier = Modifier.testTag("portrait_open_landscape")) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen landscape", tint = colors.textPrimary)
            }
            IconButton(onClick = { showInfoDialog = true }, modifier = Modifier.testTag("portrait_video_more")) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Video options", tint = colors.textPrimary)
            }
        }

        // Video Surface + Floating Translucent Vertical Pill Rail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.46f)
                .background(Color.Black)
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

            // Floating vertical glassmorphic pill toolbar (matching reference)
            SonoraGlassPill(
                cornerRadius = 26.dp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    PillSideIcon(Icons.AutoMirrored.Rounded.PlaylistPlay, "Queue") { activeTab = VideoSheetTab.CONTROLS }
                    PillSideIcon(Icons.Rounded.Audiotrack, "Audio track") { activeTab = VideoSheetTab.CONTROLS }
                    PillSideIcon(Icons.Rounded.CropFree, "Aspect ratio") {
                        val next = AspectRatioMode.entries[(state.aspectRatio.ordinal + 1) % AspectRatioMode.entries.size]
                        onStateChange { it.copy(aspectRatio = next) }
                    }
                    PillSideIcon(Icons.Rounded.Repeat, "Loop") {
                        onStateChange { it.copy(repeatSingle = !it.repeatSingle) }
                    }
                    PillSideIcon(if (state.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen, "Lock controls") {
                        onStateChange { it.copy(isLocked = !it.isLocked) }
                    }
                    PillSideIcon(Icons.Rounded.ScreenRotation, "Rotate to fullscreen") {
                        onOpenLandscape()
                    }
                }
            }
        }

        // Elevated Dark Control Sheet (Controls <-> Dedicated Subtitles Styling Sheet)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.54f),
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = colors.surface,
            border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.55f)),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, bottom = 4.dp),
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
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                        }
                    },
                    label = "video_sheet_tab",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    if (tab == VideoSheetTab.CONTROLS) {
                        ControlsSheetBody(
                            state = state,
                            speeds = speeds,
                            onOpenSubtitles = { activeTab = VideoSheetTab.SUBTITLES },
                            onShowInfo = { showInfoDialog = true },
                            onShare = {
                                if (video != null) {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = video.mimeType
                                        putExtra(Intent.EXTRA_STREAM, Uri.parse(video.contentUri))
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share video")) }
                                }
                            },
                            onTogglePlayPause = onTogglePlayPause,
                            onStepFrame = onStepFrame,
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
}

@Composable
private fun ControlsSheetBody(
    state: VideoPlayerUiState,
    speeds: List<Float>,
    onOpenSubtitles: () -> Unit,
    onShowInfo: () -> Unit,
    onShare: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onStepFrame: (Boolean) -> Unit,
    onStateChange: ((VideoPlayerUiState) -> VideoPlayerUiState) -> Unit
) {
    val colors = SonoraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 5-icon Quick Actions row (with highlighted card styling like Reference 3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            QuickSheetAction(Icons.Rounded.Subtitles, "Subtitles", state.subtitlesEnabled, onOpenSubtitles)
            QuickSheetAction(Icons.Rounded.MusicNote, "Audio Track", false) { }
            QuickSheetAction(Icons.Rounded.RepeatOn, "A-B Repeat", state.abRepeatA != null) {
                onStateChange {
                    when {
                        it.abRepeatA == null -> it.copy(abRepeatA = it.positionMs)
                        it.abRepeatB == null -> it.copy(abRepeatB = it.positionMs)
                        else -> it.copy(abRepeatA = null, abRepeatB = null)
                    }
                }
            }
            QuickSheetAction(Icons.Rounded.Share, "Share", false, onShare)
            QuickSheetAction(Icons.Outlined.Info, "Info", false, onShowInfo)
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

        // Volume Slider
        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Volume", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Text("${(state.volume * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = colors.accent))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                Slider(
                    value = state.volume,
                    onValueChange = { v -> onStateChange { it.copy(volume = v) } },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.elevated
                    )
                )
            }
        }

        // Brightness Slider
        Column {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Brightness", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Text("${(state.brightness * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = colors.accent))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.WbSunny, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
                Slider(
                    value = state.brightness,
                    onValueChange = { b -> onStateChange { it.copy(brightness = b) } },
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.elevated
                    )
                )
            }
        }

        // Playback Speed Pill Chips
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Playback speed", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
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
                            modifier = Modifier.padding(horizontal = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (spd % 1f == 0f) String.format(java.util.Locale.US, "%.1f", spd) else spd.toString(),
                                color = if (selected) Color(0xFF140D2A) else colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }

        // Aspect Ratio quick selector row (matching Reference 3)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Aspect ratio", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AspectRatioMode.entries, key = { it.name }) { mode ->
                    val selected = state.aspectRatio == mode
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onStateChange { it.copy(aspectRatio = mode) } },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) colors.accent.copy(alpha = 0.22f) else colors.elevated,
                        border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline.copy(alpha = 0.55f))
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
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

        // Transport + Frame-by-frame stepping
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { onStepFrame(false) }, modifier = Modifier.testTag("video_step_back")) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous frame", tint = colors.textPrimary)
            }
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("portrait_video_play_pause")) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.PauseCircleFilled else Icons.Rounded.PlayCircleFilled,
                    contentDescription = if (state.isPlaying) "Pause video" else "Play video",
                    tint = colors.accent,
                    modifier = Modifier.size(44.dp)
                )
            }
            IconButton(onClick = { onStepFrame(true) }, modifier = Modifier.testTag("video_step_forward")) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next frame", tint = colors.textPrimary)
            }
            IconButton(onClick = { onStateChange { it.copy(repeatSingle = !it.repeatSingle) } }) {
                Icon(
                    imageVector = if (state.repeatSingle) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Loop video",
                    tint = if (state.repeatSingle) colors.accent else colors.textSecondary
                )
            }
        }
    }
}

/**
 * Dedicated offline Subtitles Styling Sheet matching the right-most panel of Reference 3.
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

        // Offline Local Subtitles Picker (replaces online download in reference)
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

        // Text Size Slider with A / A end indicators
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

        // Text Color selectable swatch dots with active ring indicator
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
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.Transparent)
                                    .then(
                                        Modifier
                                    )
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxSize(),
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(2.2.dp, colors.accent)
                                ) {}
                            }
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
private fun PillSideIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(icon, contentDescription = description, tint = Color.White.copy(alpha = 0.94f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun QuickSheetAction(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (active) colors.accent.copy(alpha = 0.16f) else Color.Transparent,
        border = if (active) BorderStroke(1.dp, colors.accent.copy(alpha = 0.7f)) else null
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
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
