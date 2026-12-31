package com.example.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.core.domain.model.VisualizerStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pure Compose procedural audio visualizer rendered directly above the seek bar.
 * Zero RECORD_AUDIO permission or hardware Visualizer session required.
 * Styles match the reference presets exactly:
 * - HARMONY: layered smooth translucent undulating wave hills
 * - BOUNCE: thin vertical mirrored segmented bars radiating symmetrically from the baseline
 * - RISE: upward-growing rounded vertical bar equalizer spectrum
 * - FLOW: sleek single-contour liquid wave mound above the seek line
 */
@Composable
fun MusicVisualizerBar(
    style: VisualizerStyle,
    enabled: Boolean,
    isPlaying: Boolean,
    tintColor: Color,
    trackSeed: Long,
    positionMs: Long,
    modifier: Modifier = Modifier
) {
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(enabled, isPlaying) {
        if (!enabled || !isPlaying) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { nowNs ->
                if (lastNs != 0L) {
                    val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    phase += dt * 3.0f
                }
                lastNs = nowNs
            }
        }
    }

    val seedOffset = remember(trackSeed) { ((abs(trackSeed) % 97L).toFloat() / 97f) * 6.283f }
    val posBlend = (positionMs / 1000f) * 0.62f
    val animTime = if (isPlaying && enabled) phase + posBlend + seedOffset else seedOffset + 0.9f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || !enabled) return@Canvas

        when (style) {
            VisualizerStyle.HARMONY -> drawHarmonyWaves(w, h, animTime, tintColor, active = isPlaying)
            VisualizerStyle.BOUNCE -> drawBounceMirroredBars(w, h, animTime, tintColor, active = isPlaying)
            VisualizerStyle.RISE -> drawRiseSpectrumBars(w, h, animTime, tintColor, active = isPlaying)
            VisualizerStyle.FLOW -> drawFlowLiquidMound(w, h, animTime, tintColor, active = isPlaying)
        }
    }
}

@Composable
fun VisualizerStylePreview(
    style: VisualizerStyle,
    tintColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        when (style) {
            VisualizerStyle.HARMONY -> drawHarmonyWaves(w, h, 1.35f, tintColor, active = true)
            VisualizerStyle.BOUNCE -> drawBounceMirroredBars(w, h, 1.35f, tintColor, active = true)
            VisualizerStyle.RISE -> drawRiseSpectrumBars(w, h, 1.35f, tintColor, active = true)
            VisualizerStyle.FLOW -> drawFlowLiquidMound(w, h, 1.35f, tintColor, active = true)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawHarmonyWaves(
    w: Float,
    h: Float,
    t: Float,
    tint: Color,
    active: Boolean
) {
    val ampScale = if (active) 1f else 0.30f
    val layers = listOf(
        Triple(0.32f, 0.92f, 0.24f),
        Triple(0.46f, 1.40f, 0.18f),
        Triple(0.60f, 0.78f, 0.14f)
    )
    layers.forEachIndexed { idx, (heightFrac, freqMul, alpha) ->
        val path = Path()
        val steps = 56
        path.moveTo(0f, h)
        for (i in 0..steps) {
            val u = i.toFloat() / steps
            val envelope = sin(u * PI).toFloat()
            val wave1 = sin((u * 4.5f * freqMul + t * (1.05f + idx * 0.24f) + idx * 1.45f)).toFloat()
            val wave2 = sin((u * 8.2f - t * (0.72f + idx * 0.16f) + idx * 0.85f)).toFloat() * 0.42f
            val combined = ((wave1 + wave2) * 0.45f + 0.62f).coerceIn(0.08f, 1.25f)
            val y = h - (h * heightFrac * ampScale * envelope * combined) - 1.dp.toPx()
            path.lineTo(u * w, y.coerceIn(0f, h))
        }
        path.lineTo(w, h)
        path.close()
        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(tint.copy(alpha = alpha + 0.12f), tint.copy(alpha = 0.03f)),
                startY = h * 0.15f,
                endY = h
            )
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBounceMirroredBars(
    w: Float,
    h: Float,
    t: Float,
    tint: Color,
    active: Boolean
) {
    val barCount = 26
    val step = w / barCount
    val barW = (step * 0.40f).coerceAtLeast(1.8.dp.toPx())
    val centerY = h * 0.56f
    val maxHalf = h * 0.40f
    val ampScale = if (active) 1f else 0.28f
    val segH = 2.6.dp.toPx()
    val segGap = 1.6.dp.toPx()

    for (i in 0 until barCount) {
        val u = i.toFloat() / (barCount - 1).coerceAtLeast(1)
        val centerEnv = 0.30f + 0.70f * sin(u * PI).toFloat()
        val pulse = 0.28f + 0.72f * abs(sin(t * 1.95f + i * 0.50f) * sin(t * 0.92f + i * 0.24f)).toFloat()
        val halfSpan = (maxHalf * ampScale * centerEnv * pulse).coerceAtLeast(segH)
        val x = i * step + (step - barW) / 2f
        val barAlpha = 0.28f + 0.32f * pulse

        // Segmented mirrored ticks radiating upward & downward from baseline
        var dy = 0f
        while (dy < halfSpan) {
            val hSeg = minOf(segH, halfSpan - dy)
            // Upper tick
            drawRoundRect(
                color = tint.copy(alpha = barAlpha),
                topLeft = Offset(x, centerY - dy - hSeg),
                size = Size(barW, hSeg),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
            // Lower tick
            if (centerY + dy + hSeg <= h) {
                drawRoundRect(
                    color = tint.copy(alpha = barAlpha * 0.65f),
                    topLeft = Offset(x, centerY + dy + 1.dp.toPx()),
                    size = Size(barW, hSeg),
                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                )
            }
            dy += segH + segGap
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRiseSpectrumBars(
    w: Float,
    h: Float,
    t: Float,
    tint: Color,
    active: Boolean
) {
    val barCount = 28
    val step = w / barCount
    val barW = (step * 0.50f).coerceAtLeast(2.dp.toPx())
    val minH = 3.dp.toPx()
    val ampScale = if (active) 0.88f else 0.24f

    for (i in 0 until barCount) {
        val u = i.toFloat() / (barCount - 1).coerceAtLeast(1)
        val envelope = 0.36f + 0.64f * sin(u * PI).toFloat()
        val pulse = 0.5f + 0.5f * sin(t * 2.15f + i * 0.54f).toFloat()
        val shimmer = 0.5f + 0.5f * sin(t * 3.25f - i * 0.88f).toFloat()
        val barH = (h * ampScale * envelope * (0.28f + 0.48f * pulse + 0.24f * shimmer)).coerceAtLeast(minH)
        val x = i * step + (step - barW) / 2f
        drawRoundRect(
            color = tint.copy(alpha = 0.30f + 0.28f * pulse),
            topLeft = Offset(x, h - barH),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFlowLiquidMound(
    w: Float,
    h: Float,
    t: Float,
    tint: Color,
    active: Boolean
) {
    val ampScale = if (active) 1f else 0.28f
    val steps = 64
    val path = Path().apply {
        moveTo(0f, h)
        for (i in 0..steps) {
            val u = i.toFloat() / steps
            val env = sin(u * PI).toFloat().let { it * it }
            val primaryPeak = 0.55f + 0.45f * sin(u * 4.2f + t * 1.45f).toFloat()
            val sideLobe = 0.28f * sin(u * 7.8f - t * 1.15f + 0.9f).toFloat()
            val elevation = (h * 0.72f * ampScale * env * (primaryPeak + sideLobe).coerceIn(0.12f, 1.15f))
            lineTo(u * w, (h - elevation - 1.dp.toPx()).coerceIn(0f, h))
        }
        lineTo(w, h)
        close()
    }
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            listOf(tint.copy(alpha = 0.34f), tint.copy(alpha = 0.04f)),
            startY = h * 0.16f,
            endY = h
        )
    )
}
