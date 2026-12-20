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

/**
 * Hardware-aware Android AudioEffect manager attached to ExoPlayer's active audio session ID.
 * Dynamically detects device support for Equalizer, BassBoost, Virtualizer, and LoudnessEnhancer.
 * Fails gracefully when a ROM or third-party app blocks audio effect attachment.
 */
class AudioEffectsManager(
    private val metaDao: LibraryMetaDao,
    private val scope: CoroutineScope
) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val _state = MutableStateFlow(AudioEffectsState())
    val state: StateFlow<AudioEffectsState> = _state.asStateFlow()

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
    }

    fun setMasterEnabled(enabled: Boolean) {
        runCatching { equalizer?.enabled = enabled }
        runCatching { bassBoost?.enabled = enabled }
        runCatching { virtualizer?.enabled = enabled }
        runCatching { loudnessEnhancer?.enabled = enabled }
        _state.update { it.copy(isEnabled = enabled) }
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
        val currentBands = _state.value.bands
        val updatedBands = currentBands.mapIndexed { idx, band ->
            val targetMb = preset.bandLevelsMb.getOrNull(idx)?.coerceIn(band.minLevelMb, band.maxLevelMb) ?: 0
            runCatching { equalizer?.setBandLevel(band.bandIndex, targetMb) }
            band.copy(levelMb = targetMb)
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
        val levelsStr = cur.bands.joinToString(",") { it.levelMb.toString() }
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
        val defaults = listOf(
            AudioPresetEntity(name = "Flat", bandLevelsJson = "0,0,0,0,0", bassBoost = 0, virtualizer = 0, loudnessGainMb = 0, isBuiltIn = true),
            AudioPresetEntity(name = "Bass Boost", bandLevelsJson = "600,350,0,100,150", bassBoost = 650, virtualizer = 150, loudnessGainMb = 200, isBuiltIn = true),
            AudioPresetEntity(name = "Acoustic", bandLevelsJson = "200,100,250,350,200", bassBoost = 150, virtualizer = 250, loudnessGainMb = 0, isBuiltIn = true),
            AudioPresetEntity(name = "Vocal", bandLevelsJson = "-200,100,450,350,-100", bassBoost = 0, virtualizer = 100, loudnessGainMb = 150, isBuiltIn = true),
            AudioPresetEntity(name = "Electronic", bandLevelsJson = "500,200,0,300,550", bassBoost = 450, virtualizer = 400, loudnessGainMb = 250, isBuiltIn = true),
            AudioPresetEntity(name = "Studio", bandLevelsJson = "100,0,100,200,150", bassBoost = 100, virtualizer = 300, loudnessGainMb = 100, isBuiltIn = true)
        )
        metaDao.upsertAudioPresets(defaults)
    }

    private fun AudioPresetEntity.toModel(): AudioPresetModel {
        val levels = bandLevelsJson.split(',')
            .mapNotNull { it.trim().toShortOrNull() }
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
}
