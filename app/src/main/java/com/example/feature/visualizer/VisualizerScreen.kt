package com.example.feature.visualizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.designsystem.components.rememberAmbientPalette
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AudioPlayerUiState
import com.example.core.domain.model.VisualizerMode
import com.example.core.domain.model.VisualizerState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen lifecycle-aware audio visualizer supporting 4 rendering modes:
 * Bars, Mirrored Wave, Radial Ring, and Minimal Pulse.
 * Pure UI layer — never touches ExoPlayer or android.media.audiofx.Visualizer directly.
 */
@Composable
fun VisualizerScreen(
    audioState: AudioPlayerUiState,
    visualizerState: VisualizerState,
    onModeSelect: (VisualizerMode) -> Unit,
    onSurfaceVisibilityChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotionEnabled()

    // Strict lifecycle/battery rule: only sample while STARTED and screen is mounted
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onSurfaceVisibilityChange(true)
                Lifecycle.Event.ON_STOP -> onSurfaceVisibilityChange(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onSurfaceVisibilityChange(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onSurfaceVisibilityChange(false)
        }
    }

    val track = audioState.currentTrack
    val ambient = rememberAmbientPalette(
        context = context,
        artworkUri = track?.artworkUri,
        fallbackRes = R.drawable.sonora_ambient_art_1797774646560
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        ambient.topLeft.copy(alpha = 0.28f + (visualizerState.peak * 0.16f)),
                        colors.background
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("visualizer_back")) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to player",
                        tint = colors.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Audio Visualizer",
                        style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "Play local audio to animate",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.elevated,
                    border = BorderStroke(0.75.dp, colors.outline)
                ) {
                    Text(
                        text = visualizerState.sourceNote,
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.accent),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 1
                    )
                }
                Spacer(Modifier.width(8.dp))
            }

            // Visualizer Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .semantics {
                        contentDescription = "Audio visualizer in ${visualizerState.mode.label} mode"
                    },
                contentAlignment = Alignment.Center
            ) {
                SonoraVisualizerCanvas(
                    state = visualizerState,
                    primaryColor = colors.accent,
                    secondaryColor = colors.accentBlue,
                    reducedMotion = reducedMotion,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Mode Picker Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(VisualizerMode.entries, key = { it.name }) { mode ->
                    val selected = visualizerState.mode == mode
                    val bg by animateColorAsState(
                        targetValue = if (selected) colors.accent else colors.surface,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "viz_chip_bg"
                    )
                    Surface(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onModeSelect(mode) }
                            .testTag("visualizer_mode_${mode.name.lowercase()}"),
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                color = if (selected) Color(0xFF140D2A) else colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // Transport Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(52.dp).testTag("visualizer_prev")
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track", tint = colors.textPrimary, modifier = Modifier.size(30.dp))
                }
                Surface(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("visualizer_play_pause"),
                    shape = CircleShape,
                    color = colors.playButtonContainer,
                    shadowElevation = 8.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (audioState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (audioState.isPlaying) "Pause" else "Play",
                            tint = colors.playButtonContent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(52.dp).testTag("visualizer_next")
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = colors.textPrimary, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

/**
 * Compact reactive spectrum overlay embeddable inside NowPlayingScreen.
 */
@Composable
fun VisualizerOverlayStrip(
    state: VisualizerState,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val reducedMotion = rememberReducedMotionEnabled()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onExpand)
            .testTag("now_playing_visualizer_strip"),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface.copy(alpha = 0.72f),
        border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SonoraVisualizerCanvas(
                state = state.copy(mode = VisualizerMode.BARS),
                primaryColor = colors.accent,
                secondaryColor = colors.accentBlue,
                reducedMotion = reducedMotion,
                modifier = Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp)
            )
            Icon(
                imageVector = Icons.Rounded.OpenInFull,
                contentDescription = "Open full visualizer",
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun SonoraVisualizerCanvas(
    state: VisualizerState,
    primaryColor: Color,
    secondaryColor: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val bands = state.bands
    Canvas(modifier = modifier) {
        if (bands.isEmpty() || size.width <= 0f || size.height <= 0f) return@Canvas
        val effectiveFactor = if (reducedMotion) 0.35f else 1f
        val count = bands.size

        when (state.mode) {
            VisualizerMode.BARS -> {
                val step = size.width / count
                val barW = (step * 0.56f).coerceAtLeast(2.dp.toPx())
                val maxH = size.height * 0.92f
                bands.forEachIndexed { idx, raw ->
                    val v = (raw * effectiveFactor).coerceIn(0.05f, 1f)
                    val h = (v * maxH).coerceAtLeast(3.dp.toPx())
                    val x = idx * step + (step - barW) / 2f
                    val y = size.height - h
                    val brush = Brush.verticalGradient(
                        listOf(secondaryColor, primaryColor),
                        startY = y,
                        endY = size.height
                    )
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerMode.MIRRORED_WAVE -> {
                val step = size.width / count
                val barW = (step * 0.52f).coerceAtLeast(2.dp.toPx())
                val centerY = size.height / 2f
                val maxHalf = size.height * 0.45f
                bands.forEachIndexed { idx, raw ->
                    val v = (raw * effectiveFactor).coerceIn(0.06f, 1f)
                    val half = (v * maxHalf).coerceAtLeast(2.dp.toPx())
                    val x = idx * step + (step - barW) / 2f
                    val color = androidx.compose.ui.graphics.lerp(
                        primaryColor,
                        secondaryColor,
                        idx.toFloat() / count.coerceAtLeast(1)
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, centerY - half),
                        size = Size(barW, half * 2f),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerMode.RADIAL_RING -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseRadius = size.minDimension * 0.25f
                val maxSpoke = size.minDimension * 0.22f
                drawCircle(
                    color = primaryColor.copy(alpha = 0.22f),
                    radius = baseRadius,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                bands.forEachIndexed { idx, raw ->
                    val angle = (idx.toFloat() / count) * 2.0 * PI - PI / 2.0
                    val v = (raw * effectiveFactor).coerceIn(0.08f, 1f)
                    val start = Offset(
                        x = center.x + (cos(angle) * baseRadius).toFloat(),
                        y = center.y + (sin(angle) * baseRadius).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (cos(angle) * (baseRadius + v * maxSpoke)).toFloat(),
                        y = center.y + (sin(angle) * (baseRadius + v * maxSpoke)).toFloat()
                    )
                    val color = androidx.compose.ui.graphics.lerp(
                        primaryColor,
                        secondaryColor,
                        idx.toFloat() / count
                    )
                    drawLine(
                        color = color,
                        start = start,
                        end = end,
                        strokeWidth = 4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerMode.MINIMAL_PULSE -> {
                val center = Offset(size.width / 2f, size.height / 2f)
                val p = (state.peak * effectiveFactor).coerceIn(0.05f, 1f)
                val minR = size.minDimension * 0.14f
                val maxR = size.minDimension * 0.44f
                drawCircle(
                    color = secondaryColor.copy(alpha = 0.16f + p * 0.18f),
                    radius = minR + (maxR - minR) * p,
                    center = center
                )
                drawCircle(
                    color = primaryColor.copy(alpha = 0.35f + p * 0.25f),
                    radius = minR + (maxR - minR) * p * 0.65f,
                    center = center
                )
                drawCircle(
                    color = primaryColor,
                    radius = minR + p * 12.dp.toPx(),
                    center = center
                )
            }
        }
    }
}
