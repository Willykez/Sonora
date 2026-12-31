package com.example.core.domain.model

enum class MediaKind {
    AUDIO,
    VIDEO
}

enum class LibraryCategory(val label: String) {
    SONGS("SONGS"),
    ALBUMS("ALBUMS"),
    ARTISTS("ARTISTS"),
    GENRES("GENRES"),
    PLAYLISTS("PLAYLISTS"),
    FOLDERS("FOLDERS")
}

enum class SortOrder(val label: String) {
    AZ("A-Z"),
    ZA("Z-A"),
    RECENT("Recent"),
    DURATION("Duration")
}

enum class MusicLibraryTab(val label: String) {
    SONGS("Songs"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    MIXES("Mixes")
}

enum class MusicSortCategory(val label: String) {
    NAME("A–Z"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DATE_ADDED("Date Added"),
    DURATION("Duration"),
    FILE_SIZE("File Size"),
    MOST_PLAYED("Most Played"),
    FILE_FORMAT("Format")
}

enum class VideoFilterCategory(val label: String) {
    ALL("All Videos"),
    SERIES("Series / Episodes"),
    MOVIES("Movies"),
    AUDIOBOOKS("Audiobooks"),
    DOWNLOADED("Downloaded")
}

enum class VideoSortCategory(val label: String) {
    NAME("A–Z"),
    DATE_ADDED("Date Added"),
    DURATION("Duration"),
    FILE_SIZE("File Size"),
    RESOLUTION("Resolution"),
    FOLDER("Folder"),
    RECENTLY_WATCHED("Recently Watched")
}

enum class FolderSortCategory(val label: String) {
    NAME("Name"),
    TOTAL_SIZE("Size"),
    ITEM_COUNT("Items"),
    DATE_MODIFIED("Date Modified"),
    AUDIO_COUNT("Audio Count"),
    VIDEO_COUNT("Video Count")
}

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

enum class AspectRatioMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
    SIXTEEN_NINE("16:9"),
    FOUR_THREE("4:3")
}

enum class SubtitleColorOption(val label: String, val argb: Long) {
    WHITE("White", 0xFFFFFFFF),
    LAVENDER("Lavender", 0xFFA78BFA),
    CYAN("Cyan", 0xFF6D9AFF),
    AMBER("Amber", 0xFFFDE047)
}

data class MediaItemModel(
    val id: Long,
    val contentUri: String,
    val title: String,
    val displayName: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val genre: String,
    val folderPath: String,
    val folderName: String,
    val kind: MediaKind,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val bitrate: Int,
    val sampleRate: Int,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long,
    val artworkUri: String?,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPositionMs: Long = 0L,
    val lastPlayedAt: Long = 0L,
    val dateModifiedSec: Long = 0L
)

enum class VisualizerStyle(val label: String) {
    HARMONY("Harmony"),
    BOUNCE("Bounce"),
    RISE("Rise"),
    FLOW("Flow")
}

data class AlbumSummary(
    val id: Long,
    val title: String,
    val artist: String,
    val artworkUri: String?,
    val trackCount: Int,
    val year: Int = 0,
    val previewTrackTitles: List<String> = emptyList()
)

data class ArtistSummary(
    val name: String,
    val albumCount: Int,
    val trackCount: Int,
    val artworkUri: String?,
    val previewTrackTitles: List<String> = emptyList()
)

data class FolderSummary(
    val path: String,
    val name: String,
    val itemCount: Int,
    val totalSizeBytes: Long,
    val audioCount: Int,
    val videoCount: Int,
    val latestModifiedSec: Long = 0L
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val itemCount: Int,
    val artworkUri: String?,
    val previewTrackTitles: List<String> = emptyList()
)

enum class AudioFocusOwner {
    NONE,
    MUSIC,
    VIDEO
}

sealed interface PlaybackState {
    data object Idle : PlaybackState
    data class Preparing(val mediaId: Long) : PlaybackState
    data class Ready(val mediaId: Long) : PlaybackState
    data class Playing(val mediaId: Long) : PlaybackState
    data class Paused(val mediaId: Long) : PlaybackState
    data class Buffering(val mediaId: Long) : PlaybackState
    data class Ended(val mediaId: Long) : PlaybackState
    data class Error(
        val mediaId: Long?,
        val message: String,
        val cause: Throwable? = null,
        val isRecoverable: Boolean = true
    ) : PlaybackState
}

data class AudioPlayerUiState(
    val currentTrack: MediaItemModel? = null,
    val queue: List<MediaItemModel> = emptyList(),
    val currentIndex: Int = 0,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.78f,
    val playbackSpeed: Float = 1.0f,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingSec: Long? = null,
    val sleepPlayLastToEnd: Boolean = false,
    val sleepPendingStopAfterTrack: Boolean = false,
    val bassBoostEnabled: Boolean = false,
    val equalizerPreset: String = "Normal",
    val audioOutputDeviceName: String = "Phone speaker",
    val activeFocusOwner: AudioFocusOwner = AudioFocusOwner.NONE
) {
    val isPlaying: Boolean get() = playbackState is PlaybackState.Playing
    val isBuffering: Boolean get() = playbackState is PlaybackState.Buffering || playbackState is PlaybackState.Preparing
    val errorMessage: String? get() = (playbackState as? PlaybackState.Error)?.message
}

data class VideoPlayerUiState(
    val currentVideo: MediaItemModel? = null,
    val playbackState: PlaybackState = PlaybackState.Idle,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val volume: Float = 0.75f,
    val brightness: Float = 0.65f,
    val aspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val isLocked: Boolean = false,
    val isRotationLocked: Boolean = false,
    val repeatSingle: Boolean = false,
    val abRepeatA: Long? = null,
    val abRepeatB: Long? = null,
    val subtitlesEnabled: Boolean = true,
    val subtitleFontSizeSp: Float = 16f,
    val subtitleColor: SubtitleColorOption = SubtitleColorOption.WHITE,
    val selectedAudioTrack: String = "Default",
    val selectedSubtitleTrack: String = "Off",
    val hasMusicResumeSnapshot: Boolean = false
) {
    val isPlaying: Boolean get() = playbackState is PlaybackState.Playing
    val errorMessage: String? get() = (playbackState as? PlaybackState.Error)?.message
}
