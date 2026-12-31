package com.example.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.domain.model.MediaItemModel
import kotlin.math.sin

/**
 * Shared full-screen overlay matching the reference sheets (Equalizer, Lyrics, Queue):
 * Dimmed backdrop + pinned mini-player bar at top + rounded top sheet with chevron handle.
 */
@Composable
fun PinnedMiniPlayerSheet(
    track: MediaItemModel?,
    isPlaying: Boolean,
    progressFraction: Float,
    backdropColor: Color,
    sheetColor: Color,
    accentPillColor: Color,
    onTogglePlayPause: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val contentPrimary = Color(0xFFF6F4F0)
    val contentSecondary = Color(0xB8F6F4F0)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropColor.copy(alpha = 0.94f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Pinned top mini-player header
            if (track != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onDismiss
                        )
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonoraArtwork(
                        model = track.artworkUri,
                        contentDescription = track.album,
                        downsamplePx = 144,
                        cornerRadius = 10.dp,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = accentPillColor,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = contentSecondary,
                                fontSize = 12.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentPillColor)
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("sheet_mini_play_pause")
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = accentPillColor,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }

            // Rounded top sheet container
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = sheetColor
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                ) {
                    ChevronDismissHandle(onClick = onDismiss)
                    content()
                }
            }
        }
    }
}

@Composable
fun ChevronDismissHandle(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.White.copy(alpha = 0.28f)
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 30.dp, height = 10.dp)) {
            val path = Path().apply {
                moveTo(0f, 1.5.dp.toPx())
                lineTo(size.width / 2f, size.height - 1.dp.toPx())
                lineTo(size.width, 1.5.dp.toPx())
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun TrackMetadataBadge(
    label: String,
    borderColor: Color = Color.White.copy(alpha = 0.34f),
    textColor: Color = Color.White.copy(alpha = 0.72f),
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(4.dp),
        color = Color.Transparent,
        border = BorderStroke(0.75.dp, borderColor)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = textColor,
                fontSize = 8.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp
            ),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
            maxLines = 1
        )
    }
}

@Composable
fun MiniPlayingEqualizerOverlay(
    isPlaying: Boolean,
    barColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNs != 0L) {
                    phase += ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f) * 6.5f
                }
                lastNs = now
            }
        }
    }
    Box(
        modifier = modifier.background(Color.Black.copy(alpha = 0.48f)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(width = 20.dp, height = 14.dp)) {
            val count = 4
            val step = size.width / count
            val bw = step * 0.54f
            for (i in 0 until count) {
                val frac = if (isPlaying) {
                    0.35f + 0.65f * (0.5f + 0.5f * sin(phase + i * 1.45f).toFloat())
                } else {
                    if (i % 2 == 0) 0.45f else 0.72f
                }
                val h = size.height * frac
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(i * step + (step - bw) / 2f, size.height - h),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                )
            }
        }
    }
}
