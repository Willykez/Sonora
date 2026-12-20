package com.example.playback.visualizer

import android.media.audiofx.Visualizer
import com.example.core.domain.model.VisualizerMode
import com.example.core.domain.model.VisualizerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Lifecycle-aware audio visualizer coordinator.
 *
 * - Attempts to attach Android's [Visualizer] API to the active ExoPlayer audio session ID
 *   without requesting RECORD_AUDIO or INTERNET permissions.
 * - Falls back gracefully to a smooth, deterministic reactive waveform when the device/OS
 *   denies Visualizer creation without RECORD_AUDIO.
 * - **Strict battery rule:** Sampling runs ONLY while a visualizer surface is visible AND
 *   playback is actively running. Native Visualizer is released immediately on pause/hide.
 */
class AudioVisualizerManager(
    private val scope: CoroutineScope
) {
    private val bandCount = 32
    private var audioSessionId: Int = 0
    private var isSurfaceVisible: Boolean = false
    private var isPlaybackActive: Boolean = false
    private var trackSeed: Long = 1L

    private var nativeVisualizer: Visualizer? = null
    private var usingHardwareApi: Boolean = false
    private var sampleJob: Job? = null
    private var latestFftBands = FloatArray(bandCount)
    private var smoothedBands = FloatArray(bandCount)

    private val _state = MutableStateFlow(VisualizerState())
    val state: StateFlow<VisualizerState> = _state.asStateFlow()

    fun attachToSession(sessionId: Int) {
        if (sessionId == audioSessionId) return
        audioSessionId = sessionId
        releaseNative()
        syncRunningState()
    }

    fun setSurfaceVisible(visible: Boolean) {
        if (isSurfaceVisible == visible) return
        isSurfaceVisible = visible
        syncRunningState()
    }

    fun setPlaybackActive(active: Boolean, seed: Long = trackSeed) {
        trackSeed = seed
        if (isPlaybackActive == active) return
        isPlaybackActive = active
        syncRunningState()
    }

    fun setMode(mode: VisualizerMode) {
        _state.update { it.copy(mode = mode) }
    }

    fun hasNativeVisualizerSupport(): Boolean {
        return runCatching { Visualizer.getCaptureSizeRange().isNotEmpty() }.getOrDefault(false)
    }

    private fun syncRunningState() {
        val shouldRun = isSurfaceVisible && isPlaybackActive
        if (shouldRun) {
            startSampling()
        } else {
            stopSampling()
        }
    }

    private fun startSampling() {
        if (sampleJob?.isActive == true) return

        // Try native hardware Visualizer first (may throw SecurityException without RECORD_AUDIO)
        usingHardwareApi = false
        if (audioSessionId > 0) {
            val attached = runCatching {
                val viz = Visualizer(audioSessionId)
                val range = Visualizer.getCaptureSizeRange()
                if (range.isNotEmpty()) {
                    viz.captureSize = range[0].coerceAtLeast(128).coerceAtMost(range.last())
                }
                viz.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            visualizer: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int
                        ) = Unit

                        override fun onFftDataCapture(
                            visualizer: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int
                        ) {
                            if (fft == null || fft.size < 4) return
                            val bins = (fft.size / 2).coerceAtLeast(1)
                            val binsPerBand = (bins / bandCount).coerceAtLeast(1)
                            for (i in 0 until bandCount) {
                                var sum = 0f
                                val start = (i * binsPerBand).coerceAtMost(bins - 1)
                                val end = (start + binsPerBand).coerceAtMost(bins)
                                for (b in start until end) {
                                    val rfk = fft[b * 2].toFloat()
                                    val ifk = fft.getOrElse(b * 2 + 1) { 0 }.toFloat()
                                    sum += hypot(rfk, ifk)
                                }
                                val avg = sum / (end - start).coerceAtLeast(1)
                                latestFftBands[i] = (avg / 48f).coerceIn(0f, 1f)
                            }
                        }
                    },
                    (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(10000),
                    false,
                    true
                )
                viz.enabled = true
                nativeVisualizer = viz
                true
            }.getOrDefault(false)
            usingHardwareApi = attached
        }

        sampleJob = scope.launch(Dispatchers.Default) {
            var phase = (trackSeed % 1000L).toFloat() * 0.01f
            while (isActive && isSurfaceVisible && isPlaybackActive) {
                phase += 0.14f
                var peak = 0f
                val out = ArrayList<Float>(bandCount)

                for (i in 0 until bandCount) {
                    val target = if (usingHardwareApi) {
                        latestFftBands[i]
                    } else {
                        val norm = i.toFloat() / bandCount.toFloat()
                        val envelope = 1f - abs(norm - 0.38f) * 0.9f
                        val w1 = sin(phase * 1.9f + norm * PI.toFloat() * 3.1f + (trackSeed % 7))
                        val w2 = sin(phase * 3.2f - norm * PI.toFloat() * 5.4f + (trackSeed % 11))
                        val w3 = sin(phase * 0.9f + i * 0.5f)
                        (((w1 * 0.45f + w2 * 0.35f + w3 * 0.2f) * 0.5f + 0.5f) * envelope.coerceIn(0.28f, 1f))
                            .coerceIn(0.06f, 0.98f)
                    }
                    // Smooth attack/decay ballistics
                    val prev = smoothedBands[i]
                    val next = if (target > prev) {
                        prev + (target - prev) * 0.55f
                    } else {
                        prev + (target - prev) * 0.22f
                    }
                    smoothedBands[i] = next
                    if (next > peak) peak = next
                    out.add(next)
                }

                _state.update {
                    it.copy(
                        bands = out,
                        peak = peak,
                        isActive = true,
                        usingHardwareApi = usingHardwareApi,
                        sourceNote = if (usingHardwareApi) "Live session FFT" else "Reactive waveform"
                    )
                }
                delay(40L) // ~25 fps throttled off main thread
            }
        }
    }

    private fun stopSampling() {
        sampleJob?.cancel()
        sampleJob = null
        releaseNative()
        smoothedBands.fill(0f)
        latestFftBands.fill(0f)
        _state.update {
            it.copy(
                bands = List(bandCount) { 0.04f },
                peak = 0f,
                isActive = false,
                usingHardwareApi = false
            )
        }
    }

    private fun releaseNative() {
        runCatching {
            nativeVisualizer?.enabled = false
            nativeVisualizer?.release()
        }
        nativeVisualizer = null
        usingHardwareApi = false
    }

    fun release() {
        isSurfaceVisible = false
        isPlaybackActive = false
        stopSampling()
    }
}
