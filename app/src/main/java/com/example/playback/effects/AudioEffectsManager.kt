package com.example.playback.effects

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import com.example.core.database.dao.LibraryMetaDao
import com.example.core.database.entity.AudioPresetEntity
import com.example.core.domain.model.AudioEffectsState
import com.example.core.domain.model.AudioPresetModel
import com.example.core.domain.model.EqBandState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln

data class EqCurvePresetSpec(
    val name: String,
    val isBooster: Boolean,
    val bandsDb: List<Int>, // 10 bands: 31, 63, 125, 250, 500, 1K, 2K, 4K, 8K, 16K
    val bassBoost: Int = 0,
    val virtualizer: Int = 0,
    val loudnessMb: Int = 0
)

/**
 * Hardware-aware Android AudioEffect manager attached to ExoPlayer's active audio session ID.
 * Exposes a studio-style 10-band virtual EQ curve (31 Hz .. 16 kHz) that smoothly interpolates
 * onto the device's real hardware Equalizer bands (typically 5 bands on Android).
 */
class AudioEffectsManager(
    private val metaDao: LibraryMetaDao,
    private val scope: CoroutineScope
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val _state = MutableStateFlow(AudioEffectsState(activePresetName = "Normal"))
    val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

    private val _tenBandDb = MutableStateFlow(List(10) { 0 })
    val tenBandDb: StateFlow<List<Int>> = _tenBandDb.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            seedBuiltInPresetsIfNeeded()
        }
        scope.launch {
            metaDao.observeAudioPresets()
                .map { entities -> entities.map { it.toModel() } }
                .collect { presets ->
                    _state.update { it.copy(presets = presets) }
                }
        }
    }

    fun attachToSession(sessionId: Int) {
        if (sessionId == 0 || sessionId == _state.value.sessionId && _state.value.isAttached) return
        releaseEffectsOnly()

        var statusNote: String? = null
        val eq = runCatching {
            Equalizer(0, sessionId).apply { enabled = _state.value.isEnabled }
        }.onFailure {
            statusNote = "Device ROM blocked Equalizer attachment."
        }.getOrNull()

        val bass = runCatching {
            BassBoost(0, sessionId).apply { enabled = _state.value.isEnabled }
        }.getOrNull()

        val virt = runCatching {
            Virtualizer(0, sessionId).apply { enabled = _state.value.isEnabled }
        }.getOrNull()

        val loud = runCatching {
            LoudnessEnhancer(sessionId).apply { enabled = _state.value.isEnabled }
        }.getOrNull()

        equalizer = eq
        bassBoost = bass
        virtualizer = virt
        loudnessEnhancer = loud

        val bands = if (eq != null) {
            val range = eq.bandLevelRange
            val count = eq.numberOfBands
            (0 until count).map { idx ->
                val band = idx.toShort()
                EqBandState(
                    bandIndex = band,
                    centerFreqHz = eq.getCenterFreq(band) / 1000,
                    minLevelMb = range[0],
                    maxLevelMb = range[1],
                    levelMb = runCatching { eq.getBandLevel(band) }.getOrDefault(0)
                )
            }
        } else {
            emptyList()
        }

        _state.update {
            it.copy(
                sessionId = sessionId,
                isAttached = eq != null || bass != null || virt != null || loud != null,
                supportsEqualizer = eq != null && bands.isNotEmpty(),
                supportsBassBoost = bass != null && runCatching { bass.strengthSupported }.getOrDefault(false),
                supportsVirtualizer = virt != null && runCatching { virt.strengthSupported }.getOrDefault(false),
                supportsLoudnessEnhancer = loud != null,
                bands = bands,
                statusNote = if (eq == null && bass == null && virt == null && loud == null) {
                    statusNote ?: "Hardware audio effects unavailable on this device."
                } else null
            )
        }
        // Push currently active 10-band curve onto hardware immediately
        pushTenBandToHardware(_tenBandDb.value)
    }

    fun setMasterEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        runCatching { loudnessEnhancer?.enabled = enabled }
        _state.update { it.copy(isEnabled = enabled) }
    }

    fun setVirtualBandDb(index: Int, db: Int) {
        if (index !in 0..9) return
        val clampedDb = db.coerceIn(-10, 10)
        val updated = _tenBandDb.value.toMutableList().also { it[index] = clampedDb }
        _tenBandDb.value = updated
        pushTenBandToHardware(updated)
        _state.update { it.copy(activePresetName = "Custom") }
    }

    fun applyBuiltInCurvePreset(preset: EqCurvePresetSpec) {
        val curve = preset.bandsDb.take(10).let { if (it.size == 10) it else List(10) { 0 } }
        _tenBandDb.value = curve
        pushTenBandToHardware(curve)
        runCatching { bassBoost?.setStrength(preset.bassBoost.coerceIn(0, 1000).toShort()) }
        runCatching { virtualizer?.setStrength(preset.virtualizer.coerceIn(0, 1000).toShort()) }
        runCatching { loudnessEnhancer?.setTargetGain(preset.loudnessMb.coerceIn(0, 1500)) }
        _state.update {
            it.copy(
                bassBoostStrength = preset.bassBoost,
                virtualizerStrength = preset.virtualizer,
                loudnessGainMb = preset.loudnessMb,
                activePresetName = preset.name
            )
        }
    }

    private fun pushTenBandToHardware(dbLevels: List<Int>) {
        val eq = equalizer
        val hwBands = _state.value.bands
        if (hwBands.isEmpty()) return

        val updatedBands = hwBands.map { band ->
            val hwHz = band.centerFreqHz.coerceAtLeast(20).toDouble()
            val targetMb = interpolateDbAtFrequency(hwHz, dbLevels) * 100
            val clamped = targetMb.toInt().coerceIn(band.minLevelMb.toInt(), band.maxLevelMb.toInt()).toShort()
            runCatching { eq?.setBandLevel(band.bandIndex, clamped) }
            band.copy(levelMb = clamped)
        }
        _state.update { it.copy(bands = updatedBands) }
    }

    private fun interpolateDbAtFrequency(freqHz: Double, dbLevels: List<Int>): Float {
        val targetLog = ln(freqHz)
        var bestIdx = 0
        var bestDist = Double.MAX_VALUE
        TEN_BAND_FREQS_HZ.forEachIndexed { i, f ->
            val dist = abs(ln(f.toDouble()) - targetLog)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        // Weighted blend with neighboring virtual bands in log frequency space
        val left = (bestIdx - 1).coerceAtLeast(0)
        val right = (bestIdx + 1).coerceAtMost(9)
        return (dbLevels[left] * 0.2f + dbLevels[bestIdx] * 0.6f + dbLevels[right] * 0.2f)
    }

    fun setBandLevel(bandIndex: Short, levelMb: Short) {
        val eq = equalizer
        val bands = _state.value.bands.map { band ->
            if (band.bandIndex == bandIndex) {
                val clamped = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb)
                runCatching { eq?.setBandLevel(bandIndex, clamped) }
                band.copy(levelMb = clamped)
            } else band
        }
        _state.update { it.copy(bands = bands, activePresetName = "Custom") }
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { bassBoost?.setStrength(clamped.toShort()) }
        _state.update { it.copy(bassBoostStrength = clamped, activePresetName = "Custom") }
    }

    fun setVirtualizer(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        runCatching { virtualizer?.setStrength(clamped.toShort()) }
        _state.update { it.copy(virtualizerStrength = clamped, activePresetName = "Custom") }
    }

    fun setLoudnessGainMb(gainMb: Int) {
        val clamped = gainMb.coerceIn(0, 1500)
        runCatching { loudnessEnhancer?.setTargetGain(clamped) }
        _state.update { it.copy(loudnessGainMb = clamped, activePresetName = "Custom") }
    }

    fun setReplayGainEnabled(enabled: Boolean) {
        _state.update { it.copy(replayGainEnabled = enabled) }
    }

    fun applyPreset(preset: AudioPresetModel) {
        val builtIn = ALL_PRESETS.firstOrNull { it.name.equals(preset.name, ignoreCase = true) }
        if (builtIn != null) {
            applyBuiltInCurvePreset(builtIn)
            return
        }
        val currentBands = _state.value.bands
        val updatedBands = currentBands.mapIndexed { idx, band ->
            val targetMb = preset.bandLevelsMb.getOrNull(idx)?.coerceIn(band.minLevelMb, band.maxLevelMb) ?: 0
            runCatching { equalizer?.setBandLevel(band.bandIndex, targetMb) }
            band.copy(levelMb = targetMb)
        }
        if (preset.bandLevelsMb.size == 10) {
            _tenBandDb.value = preset.bandLevelsMb.map { (it / 100).coerceIn(-10, 10) }
        }
        runCatching { bassBoost?.setStrength(preset.bassBoostStrength.coerceIn(0, 1000).toShort()) }
        runCatching { virtualizer?.setStrength(preset.virtualizerStrength.coerceIn(0, 1000).toShort()) }
        runCatching { loudnessEnhancer?.setTargetGain(preset.loudnessGainMb.coerceIn(0, 1500)) }

        _state.update {
            it.copy(
                bands = updatedBands,
                bassBoostStrength = preset.bassBoostStrength,
                virtualizerStrength = preset.virtualizerStrength,
                loudnessGainMb = preset.loudnessGainMb,
                activePresetName = preset.name
            )
        }
    }

    fun saveCustomPreset(name: String) {
        if (name.isBlank()) return
        val cur = _state.value
        val levelsStr = _tenBandDb.value.joinToString(",") { (it * 100).toString() }
        scope.launch(Dispatchers.IO) {
            metaDao.upsertAudioPreset(
                AudioPresetEntity(
                    name = name.trim(),
                    bandLevelsJson = levelsStr,
                    bassBoost = cur.bassBoostStrength,
                    virtualizer = cur.virtualizerStrength,
                    loudnessGainMb = cur.loudnessGainMb,
                    isBuiltIn = false
                )
            )
        }
        _state.update { it.copy(activePresetName = name.trim()) }
    }

    fun deleteCustomPreset(id: Long) {
        scope.launch(Dispatchers.IO) {
            metaDao.deleteCustomPreset(id)
        }
    }

    private suspend fun seedBuiltInPresetsIfNeeded() {
        val existing = metaDao.observeAudioPresets().first()
        if (existing.isNotEmpty()) return
        val defaults = GENRE_PRESETS.take(6).map { spec ->
            AudioPresetEntity(
                name = spec.name,
                bandLevelsJson = spec.bandsDb.joinToString(",") { (it * 100).toString() },
                bassBoost = spec.bassBoost,
                virtualizer = spec.virtualizer,
                loudnessGainMb = spec.loudnessMb,
                isBuiltIn = true
            )
        }
        metaDao.upsertAudioPresets(defaults)
    }

    private fun AudioPresetEntity.toModel(): AudioPresetModel {
        val levels = bandLevelsJson.split(',').mapNotNull { it.trim().toShortOrNull() }
        return AudioPresetModel(
            id = id,
            name = name,
            bandLevelsMb = levels,
            bassBoostStrength = bassBoost,
            virtualizerStrength = virtualizer,
            loudnessGainMb = loudnessGainMb,
            isBuiltIn = isBuiltIn
        )
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    fun release() {
        releaseEffectsOnly()
        _state.update { it.copy(isAttached = false, sessionId = 0) }
    }

    companion object {
        val TEN_BAND_LABELS = listOf("31", "63", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
        val TEN_BAND_FREQS_HZ = listOf(31, 63, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

        val BOOSTER_PRESETS = listOf(
            EqCurvePresetSpec("Custom", true, listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
            EqCurvePresetSpec("Bass booster", true, listOf(5, 5, 3, 1, 0, 0, 0, 0, 0, 0), bassBoost = 650, loudnessMb = 150),
            EqCurvePresetSpec("Vocal booster", true, listOf(-2, -1, 0, 2, 4, 4, 3, 1, 0, -1), virtualizer = 180, loudnessMb = 180),
            EqCurvePresetSpec("Treble booster", true, listOf(0, 0, 0, 0, 0, 1, 3, 4, 5, 5), virtualizer = 220)
        )

        val GENRE_PRESETS = listOf(
            EqCurvePresetSpec("Normal", false, listOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0)),
            EqCurvePresetSpec("Pop", false, listOf(-1, 1, 3, 4, 2, 0, -1, 1, 2, 2), bassBoost = 120, virtualizer = 150),
            EqCurvePresetSpec("HipHop", false, listOf(5, 4, 2, 1, -1, -1, 1, 2, 3, 3), bassBoost = 550),
            EqCurvePresetSpec("Rock", false, listOf(4, 3, 1, -1, -2, 0, 2, 4, 4, 3), bassBoost = 250, virtualizer = 200),
            EqCurvePresetSpec("Electronic", false, listOf(4, 3, 1, -1, -2, 1, 2, 3, 4, 5), bassBoost = 400, virtualizer = 380),
            EqCurvePresetSpec("Heavy metal", false, listOf(3, 2, 0, -2, -1, 1, 3, 4, 4, 2), bassBoost = 320, loudnessMb = 150),
            EqCurvePresetSpec("R&B", false, listOf(3, 4, 2, 0, -1, 1, 2, 1, 2, 3), bassBoost = 300, virtualizer = 220),
            EqCurvePresetSpec("Folk", false, listOf(1, 2, 1, 1, 2, 2, 1, 1, 0, -1), virtualizer = 150),
            EqCurvePresetSpec("Dance", false, listOf(5, 4, 2, 0, 0, 1, 2, 3, 3, 2), bassBoost = 480, virtualizer = 320),
            EqCurvePresetSpec("Jazz", false, listOf(2, 1, 0, 1, 2, 2, 1, 2, 2, 1), virtualizer = 260),
            EqCurvePresetSpec("Classic", false, listOf(2, 1, 0, 0, 0, 0, -1, 1, 2, 3), virtualizer = 300),
            EqCurvePresetSpec("Latin", false, listOf(3, 2, 0, 0, -1, 0, 1, 2, 3, 3), bassBoost = 250, virtualizer = 200)
        )

        val ALL_PRESETS = BOOSTER_PRESETS + GENRE_PRESETS
    }
}
