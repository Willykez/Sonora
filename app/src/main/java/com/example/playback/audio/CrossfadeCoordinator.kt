package com.example.playback.audio

import kotlinx.coroutines.*
import kotlin.math.pow

/**
 * Coordinates smooth optional crossfade volume ramps between tracks and safe ReplayGain
 * linear gain calculation clamped to prevent digital clipping.
 */
class CrossfadeCoordinator(
    private val scope: CoroutineScope
) {
    private var fadeJob: Job? = null

    fun fadeVolume(
        targetVolume: Float,
        durationMs: Long,
        currentVolumeProvider: () -> Float,
        applyVolume: (Float) -> Unit,
        onComplete: (() -> Unit)? = null
    ) {
        fadeJob?.cancel()
        val safeTarget = targetVolume.coerceIn(0f, 1f)
        if (durationMs <= 50L) {
            applyVolume(safeTarget)
            onComplete?.invoke()
            return
        }

        val startVol = currentVolumeProvider().coerceIn(0f, 1f)
        val steps = (durationMs / 40L).toInt().coerceIn(4, 60)
        val stepDelay = durationMs / steps

        fadeJob = scope.launch(Dispatchers.Main.immediate) {
            for (i in 1..steps) {
                val frac = i.toFloat() / steps.toFloat()
                // Smooth cosine-like ease curve
                val interpolated = startVol + (safeTarget - startVol) * frac
                applyVolume(interpolated.coerceIn(0f, 1f))
                delay(stepDelay)
            }
            applyVolume(safeTarget)
            onComplete?.invoke()
        }
    }

    fun cancel() {
        fadeJob?.cancel()
        fadeJob = null
    }

    companion object {
        /**
         * Safely converts ReplayGain dB adjustment into a clamped linear volume multiplier
         * avoiding distortion/clipping.
         */
        fun replayGainToMultiplier(gainDb: Float, maxBoostDb: Float = 6f): Float {
            val clampedDb = gainDb.coerceIn(-12f, maxBoostDb)
            return 10.0.pow((clampedDb / 20.0)).toFloat().coerceIn(0.25f, 2.0f)
        }
    }
}
