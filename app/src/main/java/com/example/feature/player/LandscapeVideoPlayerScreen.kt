package com.example.feature.player

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraGlassPill
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AspectRatioMode
import com.example.core.domain.model.VideoPlayerUiState
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Pure Compose fullscreen video player UI — delegates playback & surface ownership cleanly
 * to VideoPlaybackCoordinator via callbacks. Zero direct ExoPlayer dependency.
 */
@OptIn(UnstableApi::class)
@Composable
fun LandscapeVideoPlayerScreen(
    state: VideoPlayerUiState,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onAttachSurface: (PlayerView) -> Unit,
    onDetachSurface: (PlayerView) -> Unit,
    onApplyAspectRatio: (PlayerView, AspectRatioMode) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onStateChange: ((VideoPlayerUiState) -> VideoPlayerUiState) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current
    val activity = context as? Activity
    val reducedMotion = rememberReducedMotionEnabled()
    val video = state.currentVideo

    var controlsVisible by remember { mutableStateOf(true) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var speedBeforeBoost by remember { mutableStateOf<Float?>(null) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    DisposableEffect(Unit) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            playerViewRef?.let(onDetachSurface)
            activity?.requestedOrientation = originalOrientation
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900L)
            gestureHudText = null
        }
    }

    val duration = state.durationMs.coerceAtLeast(1L)
    val seekFraction = (state.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(state.isLocked, state.playbackSpeed) {
                detectTapGestures(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { offset ->
                        if (state.isLocked) return@detectTapGestures
                        val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                        onSeekBy(delta)
                        gestureHudText = if (delta > 0) "+10s" else "-10s"
                    },
                    onLongPress = {
                        if (!state.isLocked && speedBeforeBoost == null) {
                            speedBeforeBoost = state.playbackSpeed
                            onStateChange { it.copy(playbackSpeed = 2.0f) }
                            gestureHudText = "2.0x Boost"
                        }
                    },
                    onPress = {
                        tryAwaitRelease()
                        speedBeforeBoost?.let { saved ->
                            onStateChange { it.copy(playbackSpeed = saved) }
                            speedBeforeBoost = null
                        }
                    }
                )
            }
            .pointerInput(state.isLocked) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (!state.isLocked && zoom != 1f) {
                        zoomScale = (zoomScale * zoom).coerceIn(1f, 3f)
                        gestureHudText = String.format(java.util.Locale.US, "Zoom %.1fx", zoomScale)
                    }
                }
            }
            .pointerInput(state.isLocked, state.brightness, state.volume, state.positionMs) {
                detectDragGestures { change, dragAmount ->
                    if (state.isLocked) return@detectDragGestures
                    change.consume()
                    if (abs(dragAmount.x) > abs(dragAmount.y)) {
                        val seekDelta = (dragAmount.x * 120f).toLong()
                        onSeekBy(seekDelta)
                        gestureHudText = Formatters.formatDuration((state.positionMs + seekDelta).coerceIn(0L, duration))
                    } else if (change.position.x < size.width / 2f) {
                        val nextB = (state.brightness - dragAmount.y / 600f).coerceIn(0.05f, 1f)
                        onStateChange { it.copy(brightness = nextB) }
                        activity?.window?.let { w ->
                            val lp = w.attributes
                            lp.screenBrightness = nextB
                            w.attributes = lp
                        }
                        gestureHudText = "Brightness ${(nextB * 100).toInt()}%"
                    } else {
                        val nextV = (state.volume - dragAmount.y / 600f).coerceIn(0f, 1f)
                        onStateChange { it.copy(volume = nextV) }
                        gestureHudText = "Volume ${(nextV * 100).toInt()}%"
                    }
                }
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
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.sonora_video_poster_1797774662181),
                contentDescription = "Landscape video backdrop",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale)
            )
        }

        if (gestureHudText != null) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 60.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color(0xCC141520)
            ) {
                Text(
                    text = gestureHudText.orEmpty(),
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = controlsVisible,
            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(220)),
            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(180))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.5f),
                            0.25f to Color.Transparent,
                            0.72f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.6f)
                        )
                    )
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                // Top cluster
                Row(
                    modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("landscape_back")) {
                            Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "Exit fullscreen", tint = Color.White)
                        }
                        Text(
                            text = video?.title ?: "Beautiful landscape",
                            style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    SonoraGlassPill {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onSeekTo(0L) }) {
                                Icon(Icons.Rounded.Replay, contentDescription = "Restart", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Text(
                                text = "CC",
                                color = if (state.subtitlesEnabled) colors.accent else Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onStateChange { it.copy(subtitlesEnabled = !it.subtitlesEnabled) } }
                                    .padding(horizontal = 10.dp, vertical = 12.dp)
                            )
                            IconButton(onClick = onBack) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }

                // Center transport
                if (!state.isLocked) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onSeekBy(-10_000L) }) {
                            Icon(Icons.Rounded.FastRewind, contentDescription = "Rewind 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        IconButton(onClick = onTogglePlayPause, modifier = Modifier.testTag("landscape_play_pause")) {
                            Icon(
                                imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (state.isPlaying) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        IconButton(onClick = { onSeekBy(10_000L) }) {
                            Icon(Icons.Rounded.FastForward, contentDescription = "Forward 10s", tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                    }
                }

                // Bottom seek bar + pill clusters
                Column(
                    modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(Formatters.formatDuration(state.positionMs), style = MaterialTheme.typography.labelSmall.copy(color = Color.White))
                        Slider(
                            value = seekFraction,
                            onValueChange = { f -> onSeekTo((f * duration).toLong()) },
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = Color.White,
                                inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                            )
                        )
                        Text(Formatters.formatDuration(state.durationMs), style = MaterialTheme.typography.labelSmall.copy(color = Color.White))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SonoraGlassPill {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = {
                                    val next = AspectRatioMode.entries[(state.aspectRatio.ordinal + 1) % AspectRatioMode.entries.size]
                                    onStateChange { it.copy(aspectRatio = next) }
                                    gestureHudText = "Aspect: ${next.label}"
                                }) {
                                    Icon(Icons.Rounded.AspectRatio, contentDescription = "Aspect ratio", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = onEnterPip, modifier = Modifier.testTag("landscape_pip_button")) {
                                    Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White, modifier = Modifier.size(20.dp))
                                }
                            }
                        }

                        SonoraGlassPill {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${state.playbackSpeed}x",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
                                            val idx = speeds.indexOfFirst { abs(it - state.playbackSpeed) < 0.05f }
                                            val next = speeds[(idx + 1) % speeds.size]
                                            onStateChange { it.copy(playbackSpeed = next) }
                                            gestureHudText = "Speed ${next}x"
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp)
                                )
                                IconButton(onClick = { onStateChange { it.copy(isRotationLocked = !it.isRotationLocked) } }) {
                                    Icon(
                                        imageVector = if (state.isRotationLocked) Icons.Rounded.ScreenLockLandscape else Icons.Rounded.ScreenRotation,
                                        contentDescription = "Rotation lock",
                                        tint = if (state.isRotationLocked) colors.accent else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { onStateChange { it.copy(isLocked = !it.isLocked) } }) {
                                    Icon(
                                        imageVector = if (state.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                        contentDescription = "Lock screen",
                                        tint = if (state.isLocked) colors.accent else Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
