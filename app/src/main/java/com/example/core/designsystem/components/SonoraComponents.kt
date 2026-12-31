package com.example.core.designsystem.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.core.navigation.SonoraRoutes

data class BottomTabItem(
    val route: String,
    val label: String,
    val activeIcon: ImageVector,
    val inactiveIcon: ImageVector,
    val tag: String
)

val SonoraBottomTabs = listOf(
    BottomTabItem(SonoraRoutes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    BottomTabItem(SonoraRoutes.MUSIC, "Music", Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_music"),
    BottomTabItem(SonoraRoutes.VIDEO, "Video", Icons.Rounded.Slideshow, Icons.Outlined.Slideshow, "nav_video"),
    BottomTabItem(SonoraRoutes.FOLDERS, "Folders", Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_folders"),
    BottomTabItem(SonoraRoutes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun SonoraArtwork(
    model: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    downsamplePx: Int? = 320,
    showMusicNoteWhenNull: Boolean = false,
    @DrawableRes fallbackRes: Int = R.drawable.sonora_ambient_art_1797774646560
) {
    val colors = SonoraTheme.colors
    val context = LocalContext.current

    if (showMusicNoteWhenNull && model.isNullOrBlank()) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(colors.elevated.copy(alpha = 0.86f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = contentDescription,
                tint = colors.textSecondary.copy(alpha = 0.56f),
                modifier = Modifier.fillMaxSize(0.46f)
            )
        }
        return
    }

    val request = remember(context, model, fallbackRes, downsamplePx) {
        ImageRequest.Builder(context)
            .data(model ?: fallbackRes)
            .error(fallbackRes)
            .placeholder(fallbackRes)
            .crossfade(true)
            .apply {
                if (downsamplePx != null && downsamplePx > 0) {
                    size(downsamplePx)
                }
            }
            .build()
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(colors.elevated)
    ) {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
fun AudioQualityBadge(
    label: String,
    modifier: Modifier = Modifier,
    showIcon: Boolean = false
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = colors.badgeGoldBg.copy(alpha = 0.85f),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, colors.badgeGold.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (showIcon) 10.dp else 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = colors.badgeGold,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.badgeGold,
                    fontSize = if (showIcon) 11.sp else 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
fun SonoraGlassPill(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 999.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0x9E171923),
        border = androidx.compose.foundation.BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
        shadowElevation = 6.dp
    ) {
        Box(content = content)
    }
}

@Composable
fun SonoraMiniPlayer(
    track: MediaItemModel,
    isPlaying: Boolean,
    progressFraction: Float,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    contentColor: Color? = null,
    secondaryContentColor: Color? = null,
    repeatMode: com.example.core.domain.model.RepeatModeState? = null,
    onCycleRepeat: (() -> Unit)? = null
) {
    val colors = SonoraTheme.colors
    val bg = containerColor ?: colors.surface.copy(alpha = 0.96f)
    val fg = contentColor ?: colors.textPrimary
    val fgSub = secondaryContentColor ?: fg.copy(alpha = 0.68f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onExpand)
            .testTag("mini_player_card"),
        shape = RoundedCornerShape(22.dp),
        color = bg,
        shadowElevation = 10.dp,
        tonalElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(
            0.75.dp,
            if (containerColor != null) Color.White.copy(alpha = 0.08f) else colors.outline.copy(alpha = 0.72f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SonoraArtwork(
                    model = track.artworkUri,
                    contentDescription = track.album,
                    downsamplePx = 144,
                    modifier = Modifier.size(46.dp),
                    cornerRadius = 11.dp
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = fg,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall.copy(color = fgSub),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (repeatMode != null && onCycleRepeat != null) {
                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.testTag("mini_player_repeat")
                    ) {
                        val icon = when (repeatMode) {
                            com.example.core.domain.model.RepeatModeState.ONE -> Icons.Rounded.RepeatOne
                            else -> Icons.Rounded.Repeat
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = "Repeat mode",
                            tint = if (repeatMode == com.example.core.domain.model.RepeatModeState.OFF) {
                                fg.copy(alpha = 0.56f)
                            } else {
                                fg
                            },
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("mini_player_play_pause")
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(fg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = bg,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                if (repeatMode == null) {
                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier.testTag("mini_player_next")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = fg,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(fg.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                        .background(
                            if (containerColor != null) {
                                Brush.horizontalGradient(listOf(fg.copy(alpha = 0.9f), fg))
                            } else {
                                Brush.horizontalGradient(listOf(colors.accent, colors.accentBlue))
                            }
                        )
                )
            }
        }
    }
}

@Composable
fun SonoraBottomNavigationBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.surface.copy(alpha = 0.97f),
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 0.5.dp, color = colors.outline.copy(alpha = 0.55f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .height(66.dp)
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SonoraBottomTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val tint by androidx.compose.animation.animateColorAsState(
                        if (selected) colors.accent else colors.textSecondary, label = "tab_tint"
                    )
                    val pill by androidx.compose.animation.animateColorAsState(
                        if (selected) colors.accent.copy(alpha = 0.16f) else Color.Transparent, label = "tab_pill"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onNavigate(tab.route) }
                            .testTag(tab.tag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(pill)
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.activeIcon else tab.inactiveIcon,
                                contentDescription = null,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = tint,
                                fontSize = 10.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SonoraWaveformSeekBar(
    amplitudes: List<Float>,
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var scrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(progress) }
    val displayFraction = if (scrubbing) scrubFraction else progress.coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onSeekFraction(frac)
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            scrubbing = true
                            scrubFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        },
                        onDragEnd = {
                            onSeekFraction(scrubFraction)
                            scrubbing = false
                        },
                        onDragCancel = { scrubbing = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        }
                    )
                }
                .testTag("waveform_seekbar"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = amplitudes.size.coerceAtLeast(1)
                val step = size.width / count
                val barWidth = (step * 0.50f).coerceAtLeast(2.dp.toPx())
                val centerY = size.height / 2f
                val maxHalfHeight = size.height * 0.44f

                amplitudes.forEachIndexed { idx, amp ->
                    val frac = idx.toFloat() / count
                    val isPlayed = frac <= displayFraction
                    val barColor = if (isPlayed) {
                        val playedProgress = (frac / displayFraction.coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                        lerp(colors.textPrimary.copy(alpha = 0.92f), colors.accent, playedProgress * 0.55f)
                    } else {
                        colors.accentBlue.copy(alpha = 0.28f)
                    }
                    val halfH = (amp.coerceIn(0.12f, 1f) * maxHalfHeight).coerceAtLeast(2.dp.toPx())
                    val x = idx * step + (step - barWidth) / 2f
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, centerY - halfH),
                        size = Size(barWidth, halfH * 2f),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val shownPos = if (scrubbing) (scrubFraction * durationMs).toLong() else positionMs
            Text(
                text = Formatters.formatDuration(shownPos),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            )
            Text(
                text = Formatters.formatDuration(durationMs),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            )
        }
    }
}
