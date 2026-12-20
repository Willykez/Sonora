package com.example.core.domain.model

import androidx.compose.runtime.Immutable

enum class VisualizerMode(val label: String) {
    BARS("Bars"),
    MIRRORED_WAVE("Mirrored Wave"),
    RADIAL_RING("Radial Ring"),
    MINIMAL_PULSE("Minimal Pulse")
}

@Immutable
data class VisualizerState(
    val bands: List<Float> = List(32) { 0f },
    val peak: Float = 0f,
    val mode: VisualizerMode = VisualizerMode.BARS,
    val isActive: Boolean = false,
    val usingHardwareApi: Boolean = false,
    val sourceNote: String = "Reactive waveform"
)

enum class HomeSectionId(val title: String, val subtitle: String) {
    STORAGE_OVERVIEW("Storage Overview", "Library size, track, video & favorite totals"),
    QUICK_ACCESS("Quick Access", "Shortcuts to Music, Video, Player & Visualizer"),
    CONTINUE_LISTENING("Continue Listening", "Resume in-progress local audio tracks"),
    CONTINUE_WATCHING("Continue Watching", "Resume local videos where you left off"),
    RECENTLY_PLAYED("Recently Played", "Latest tracks & videos from history"),
    RECENTLY_ADDED("Recently Added", "Newest media indexed from storage"),
    FREQUENTLY_PLAYED("Frequently Played", "Your most-played offline favorites"),
    FAVORITE_SONGS("Favorite Songs", "Hearted audio tracks for quick play"),
    RECENT_PLAYLISTS("Recent Playlists", "Custom & imported M3U playlists"),
    LAST_SCAN_STATUS("Last Scan Status", "Index timestamp and scan summary")
}

@Immutable
data class HomeSectionConfig(
    val id: HomeSectionId,
    val visible: Boolean = true
) {
    companion object {
        val DEFAULT_LAYOUT: List<HomeSectionConfig> = HomeSectionId.entries.map {
            HomeSectionConfig(id = it, visible = true)
        }
    }
}

enum class ReplayGainMode(val label: String) {
    OFF("Off"),
    TRACK("Track"),
    ALBUM("Album")
}

enum class DecoderPreference(val label: String) {
    AUTO("Auto"),
    HARDWARE("Hardware"),
    SOFTWARE("Software")
}

enum class AccentPreset(val label: String, val darkHex: Long, val lightHex: Long) {
    VIOLET("Violet", 0xFFA78BFA, 0xFF7550D8),
    BLUE("Blue", 0xFF6D9AFF, 0xFF426FE0),
    EMERALD("Emerald", 0xFF4ADE80, 0xFF15803D),
    AMBER("Amber", 0xFFFBBF24, 0xFFB45309)
}

@Immutable
data class DeviceDiagnostics(
    val appVersion: String = "1.0",
    val androidVersion: String = "",
    val hasEqualizer: Boolean = false,
    val hasBassBoost: Boolean = false,
    val hasVirtualizer: Boolean = false,
    val hasLoudnessEnhancer: Boolean = false,
    val hasHardwareVisualizer: Boolean = false,
    val audioDecodersSummary: String = "Unavailable",
    val videoDecodersSummary: String = "Unavailable",
    val artworkCacheBytes: Long = 0L,
    val lyricsCount: Int = 0,
    val historyCount: Int = 0
)
