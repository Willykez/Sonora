package com.example.core.domain.model

enum class SleepTimerMode {
    OFF,
    MINUTES,
    END_OF_TRACK
}

data class EqBandState(
    val bandIndex: Short,
    val centerFreqHz: Int,
    val minLevelMb: Short,
    val maxLevelMb: Short,
    val levelMb: Short
) {
    val label: String
        get() = if (centerFreqHz >= 1000) "${centerFreqHz / 1000}k" else "${centerFreqHz}"
}

data class AudioPresetModel(
    val id: Long,
    val name: String,
    val bandLevelsMb: List<Short>,
    val bassBoostStrength: Int = 0,
    val virtualizerStrength: Int = 0,
    val loudnessGainMb: Int = 0,
    val isBuiltIn: Boolean = false
)

data class AudioEffectsState(
    val sessionId: Int = 0,
    val isAttached: Boolean = false,
    val isEnabled: Boolean = true,
    val supportsEqualizer: Boolean = false,
    val supportsBassBoost: Boolean = false,
    val supportsVirtualizer: Boolean = false,
    val supportsLoudnessEnhancer: Boolean = false,
    val bands: List<EqBandState> = emptyList(),
    val bassBoostStrength: Int = 0,     // 0..1000
    val virtualizerStrength: Int = 0,   // 0..1000
    val loudnessGainMb: Int = 0,        // 0..1500 mB
    val replayGainEnabled: Boolean = false,
    val replayGainDb: Float = 0f,
    val activePresetName: String = "Flat",
    val presets: List<AudioPresetModel> = emptyList(),
    val statusNote: String? = null
)

data class LyricLine(
    val startTimeMs: Long,
    val endTimeMs: Long? = null,
    val text: String
)

data class LyricsState(
    val mediaId: Long? = null,
    val lines: List<LyricLine> = emptyList(),
    val rawText: String = "",
    val isSynced: Boolean = false,
    val offsetMs: Long = 0L,
    val sourceLabel: String = "None",
    val isFullScreen: Boolean = false
)

data class SubtitleCue(
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String
)

data class SubtitleTrackModel(
    val id: Long = 0L,
    val label: String,
    val language: String,
    val uri: String,
    val format: String,
    val offsetMs: Long = 0L
)

data class VideoCodecInfo(
    val containerMime: String = "Unknown",
    val videoCodec: String = "Auto",
    val audioCodec: String = "Auto",
    val width: Int = 0,
    val height: Int = 0,
    val frameRate: Float = 0f,
    val videoBitrateBps: Int = 0,
    val audioSampleRateHz: Int = 0,
    val audioChannelCount: Int = 0,
    val language: String = "und",
    val availableAudioTracks: List<String> = emptyList(),
    val availableSubtitleTracks: List<String> = emptyList()
)
