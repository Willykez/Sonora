package com.example.feature

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.SonoraAppContainer
import com.example.core.common.Formatters
import com.example.core.datastore.SonoraSettings
import com.example.core.designsystem.theme.SonoraThemeMode
import com.example.core.domain.model.*
import com.example.core.permissions.MediaPermissions
import com.example.data.scanner.ScanResult
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class SonoraViewModel(
    application: Application,
    private val container: SonoraAppContainer
) : AndroidViewModel(application) {

    private val repository = container.repository
    private val scanner = container.scanner
    private val preferences = container.preferences
    val playbackController = container.playbackController

    val settings: StateFlow<SonoraSettings> = preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SonoraSettings())

    val audioItems: StateFlow<List<MediaItemModel>> = repository.audioItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val videoItems: StateFlow<List<MediaItemModel>> = repository.videoItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = repository.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = repository.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = repository.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = repository.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favorites: StateFlow<List<MediaItemModel>> = repository.favorites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayed: StateFlow<List<MediaItemModel>> = repository.recentlyPlayed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val audioCount: StateFlow<Int> = repository.audioCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val videoCount: StateFlow<Int> = repository.videoCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val totalSizeBytes: StateFlow<Long> = repository.totalSizeBytes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

    val latestScan = repository.latestScan
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val audioPlayerState: StateFlow<AudioPlayerUiState> = playbackController.audioState
    val videoPlayerState: StateFlow<VideoPlayerUiState> = playbackController.videoState
    val audioEffectsManager = container.audioEffectsManager
    val audioEffectsState: StateFlow<AudioEffectsState> = audioEffectsManager.state
    val tenBandEqDb: StateFlow<List<Int>> = audioEffectsManager.tenBandDb
    val lyricsMediaIds: StateFlow<Set<Long>> = repository.lyricsMediaIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val codecInfo: StateFlow<VideoCodecInfo> = playbackController.codecInfo
    val subtitleCues: StateFlow<List<SubtitleCue>> = playbackController.subtitleCues
    val subtitleOffsetMs: StateFlow<Long> = playbackController.subtitleOffsetMs

    private val _diagnostics = MutableStateFlow(DeviceDiagnostics())
    val diagnostics: StateFlow<DeviceDiagnostics> = _diagnostics.asStateFlow()

    private val _deviceStorageStats = MutableStateFlow(Formatters.deviceStorageStats())
    val deviceStorageStats: StateFlow<Pair<Long, Long>> = _deviceStorageStats.asStateFlow()

    val allMediaItems: StateFlow<List<MediaItemModel>> = combine(audioItems, videoItems) { a, v -> a + v }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueListening: StateFlow<List<MediaItemModel>> = combine(audioItems, settings) { list, cfg ->
        val withProgress = list.filter { it.lastPositionMs > 0L }.sortedByDescending { it.lastPlayedAt }
        val active = list.firstOrNull { it.id == cfg.lastAudioMediaId }
        buildList {
            if (active != null) add(active)
            withProgress.forEach { if (none { ex -> ex.id == it.id }) add(it) }
            if (isEmpty()) addAll(list.take(6))
        }.take(6)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val continueWatching: StateFlow<List<MediaItemModel>> = videoItems
        .map { list ->
            val withProgress = list.filter { it.lastPositionMs > 0L }.sortedByDescending { it.lastPlayedAt }
            val rest = list.filter { it.lastPositionMs <= 0L }.sortedByDescending { it.dateAddedSec }
            (withProgress + rest).take(6)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<MediaItemModel>> = combine(audioItems, videoItems) { a, v ->
        (a + v).sortedByDescending { it.dateAddedSec }.take(15)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val frequentlyPlayed: StateFlow<List<MediaItemModel>> = favorites
        .map { it.take(12) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val lyricsRepository = container.lyricsRepository
    val lyricsState: StateFlow<LyricsState> = combine(
        audioPlayerState.map { it.currentTrack }.distinctUntilChanged { a, b ->
            a?.id == b?.id && a?.contentUri == b?.contentUri
        },
        settings.map { it.safTreeUris }.distinctUntilChanged()
    ) { track, safTrees -> track to safTrees }
        .flatMapLatest { (track, safTrees) ->
            lyricsRepository.observeLyricsForTrack(track, safTrees)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LyricsState())

    fun importLrcUri(uri: Uri) {
        val mediaId = audioPlayerState.value.currentTrack?.id ?: return
        viewModelScope.launch {
            val ok = lyricsRepository.importLrcFromUri(mediaId, uri)
            _lastScanMessage.value = if (ok) "Lyrics imported" else "Could not parse .lrc file"
        }
    }

    fun saveManualLyrics(content: String) {
        val mediaId = audioPlayerState.value.currentTrack?.id ?: return
        viewModelScope.launch {
            lyricsRepository.saveManualLyrics(mediaId, content, lyricsState.value.offsetMs)
        }
    }

    fun adjustLyricsOffset(offsetMs: Long) {
        val mediaId = audioPlayerState.value.currentTrack?.id ?: return
        viewModelScope.launch { lyricsRepository.adjustOffset(mediaId, offsetMs) }
    }

    fun clearLyricsForCurrentTrack() {
        val mediaId = audioPlayerState.value.currentTrack?.id ?: return
        viewModelScope.launch {
            lyricsRepository.clearLyrics(mediaId)
            _lastScanMessage.value = "Lyrics cleared"
        }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setVisualizerEnabled(enabled) }
    }

    fun setVisualizerStyle(style: VisualizerStyle) {
        viewModelScope.launch { preferences.setVisualizerStyle(style) }
    }

    fun renameTrack(mediaId: Long, newTitle: String, newArtist: String? = null) {
        viewModelScope.launch {
            if (newArtist != null) {
                repository.updateTrackMetadata(mediaId, newTitle, newArtist)
            } else {
                repository.updateTrackTitle(mediaId, newTitle)
            }
            _lastScanMessage.value = "Updated \"$newTitle\""
        }
    }

    fun showInfoMessage(message: String) {
        _lastScanMessage.value = message
    }

    fun hideTrack(track: MediaItemModel) {
        viewModelScope.launch {
            repository.addExcludedLocation(track.folderPath, track.folderName)
            _lastScanMessage.value = "Hidden folder \"${track.folderName}\" from scans"
        }
    }

    fun deleteMediaRecordById(mediaId: Long) {
        viewModelScope.launch {
            repository.deleteMediaRecord(mediaId)
            _lastScanMessage.value = "Removed from library index"
        }
    }

    val historyEntries = repository.historyEntries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _duplicateGroups = MutableStateFlow<List<com.example.data.scanner.DuplicateGroup>>(emptyList())
    val duplicateGroups: StateFlow<List<com.example.data.scanner.DuplicateGroup>> = _duplicateGroups.asStateFlow()

    private val _isDetectingDuplicates = MutableStateFlow(false)
    val isDetectingDuplicates: StateFlow<Boolean> = _isDetectingDuplicates.asStateFlow()

    fun scanDuplicates() {
        if (_isDetectingDuplicates.value) return
        viewModelScope.launch {
            _isDetectingDuplicates.value = true
            val combined = audioItems.value + videoItems.value
            _duplicateGroups.value = com.example.data.scanner.DuplicateDetector.detect(combined)
            _isDetectingDuplicates.value = false
        }
    }

    fun removeDuplicateRecord(item: MediaItemModel) {
        viewModelScope.launch {
            repository.deleteMediaRecord(item.id)
            _lastScanMessage.value = "Removed ${item.displayName} from index"
            // The library flows may not have refreshed yet, so exclude the removed item explicitly
            val remaining = (audioItems.value + videoItems.value).filterNot { it.id == item.id }
            _duplicateGroups.value = com.example.data.scanner.DuplicateDetector.detect(remaining)
        }
    }

    fun deleteHistoryEntry(historyId: Long) {
        viewModelScope.launch { repository.deleteHistoryEntry(historyId) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch { repository.renamePlaylist(playlistId, newName) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun playPlaylist(playlistId: Long) {
        viewModelScope.launch {
            val tracks = repository.getPlaylistTracks(playlistId)
            if (tracks.isNotEmpty()) playbackController.playAudioQueue(tracks, 0)
        }
    }

    fun importM3uPlaylist(uri: Uri) {
        viewModelScope.launch {
            val matched = com.example.data.metadata.M3uPlaylistCodec.importAndMatch(
                getApplication(),
                uri,
                audioItems.value + videoItems.value
            )
            if (matched.isNotEmpty()) {
                val name = uri.lastPathSegment?.substringBeforeLast('.')?.ifBlank { "Imported M3U" } ?: "Imported M3U"
                repository.createPlaylistWithItems(name, matched)
                _lastScanMessage.value = "Imported ${matched.size} tracks into \"$name\""
            } else {
                _lastScanMessage.value = "No matching local media found in M3U"
            }
        }
    }

    fun exportM3uPlaylist(playlist: PlaylistSummary, destUri: Uri) {
        viewModelScope.launch {
            val tracks = repository.getPlaylistTracks(playlist.id)
            val m3u = com.example.data.metadata.M3uPlaylistCodec.export(playlist.name, tracks)
            val ok = com.example.data.metadata.M3uPlaylistCodec.writeToUri(getApplication(), destUri, m3u)
            _lastScanMessage.value = if (ok) "Exported ${playlist.name}.m3u8" else "Export failed"
        }
    }

    fun excludeFolder(folder: FolderSummary) {
        viewModelScope.launch {
            repository.addExcludedLocation(folder.path, folder.name)
            _lastScanMessage.value = "Excluded \"${folder.name}\" from future scans"
        }
    }

    private val _selectedCategory = MutableStateFlow(LibraryCategory.ALBUMS)
    val selectedCategory: StateFlow<LibraryCategory> = _selectedCategory.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.AZ)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _isGridView = MutableStateFlow(true)
    val isGridView: StateFlow<Boolean> = _isGridView.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _lastScanMessage = MutableStateFlow<String?>(null)
    val lastScanMessage: StateFlow<String?> = _lastScanMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<MediaItemModel>> = _searchQuery
        .debounce(150L)
        .flatMapLatest { q ->
            if (q.isBlank()) flowOf(emptyList()) else repository.search(q.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _hasPermission = MutableStateFlow(MediaPermissions.hasMediaPermission(application))
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    init {
        if (_hasPermission.value) {
            scanDeviceMedia()
        }
        refreshDiagnostics()
    }

    fun onPermissionUpdated() {
        val granted = MediaPermissions.hasMediaPermission(getApplication())
        _hasPermission.value = granted
        if (granted) scanDeviceMedia()
    }

    fun scanDeviceMedia() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            _deviceStorageStats.value = Formatters.deviceStorageStats()
            val result = runCatching { scanner.scanMediaStore() }.getOrElse {
                ScanResult(0, 0, 0L)
            }
            _lastScanMessage.value = "Indexed ${result.audioCount} audio · ${result.videoCount} video"
            _isScanning.value = false
        }
    }

    fun addAndScanSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isScanning.value = true
            preferences.addSafTreeUri(treeUri.toString())
            val result = runCatching { scanner.scanSafTree(treeUri) }.getOrElse {
                ScanResult(0, 0, 0L)
            }
            _lastScanMessage.value = "Added folder: ${result.audioCount} audio · ${result.videoCount} video"
            _isScanning.value = false
        }
    }

    fun setCategory(category: LibraryCategory) {
        _selectedCategory.value = category
    }

    fun cycleSortOrder() {
        val values = SortOrder.entries
        val next = values[(_sortOrder.value.ordinal + 1) % values.size]
        _sortOrder.value = next
    }

    fun toggleGridView() {
        _isGridView.value = !_isGridView.value
    }

    fun cycleGridColumns() {
        val current = settings.value.albumGridColumns
        val next = if (current >= 3) 2 else 3
        viewModelScope.launch { preferences.setAlbumGridColumns(next) }
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun playAlbum(album: AlbumSummary) {
        val tracks = audioItems.value.filter { it.album == album.title && it.artist == album.artist }
            .ifEmpty { audioItems.value.filter { it.album == album.title } }
        if (tracks.isNotEmpty()) playbackController.playAudioQueue(tracks, 0)
    }

    fun playTrack(track: MediaItemModel, queue: List<MediaItemModel> = audioItems.value) {
        val list = if (queue.isEmpty()) listOf(track) else queue
        val idx = list.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        playbackController.playAudioQueue(list, idx)
    }

    fun playAllInFolder(items: List<MediaItemModel>, shuffle: Boolean = false) {
        val audioOnly = items.filter { it.kind == MediaKind.AUDIO }
        if (audioOnly.isEmpty()) return
        val queue = if (shuffle) audioOnly.shuffled() else audioOnly
        playbackController.playAudioQueue(queue, 0)
    }

    fun playNext(item: MediaItemModel) {
        playbackController.playNextInQueue(item)
        _lastScanMessage.value = "Queued next: ${Formatters.formatSmartTitle(item.title)}"
    }

    fun addToQueue(item: MediaItemModel) {
        playbackController.addToQueue(item)
        _lastScanMessage.value = "Added to queue: ${Formatters.formatSmartTitle(item.title)}"
    }

    fun addTrackToPlaylist(playlistId: Long, mediaId: Long) {
        viewModelScope.launch {
            repository.addToPlaylist(playlistId, mediaId)
            _lastScanMessage.value = "Added track to playlist"
        }
    }

    fun skipVideoBy(delta: Int) {
        val list = videoItems.value
        val current = videoPlayerState.value.currentVideo ?: return
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == current.id }
        if (idx < 0) return
        val nextIdx = (idx + delta).mod(list.size)
        playbackController.selectVideo(list[nextIdx])
    }

    fun openExternalUri(uri: Uri, mimeType: String?) {
        val isVideo = mimeType?.startsWith("video/") == true ||
            listOf(".mp4", ".mkv", ".webm", ".mov", ".avi").any { uri.toString().endsWith(it, true) }
        val name = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.') ?: "Local Media"
        val item = MediaItemModel(
            id = uri.toString().hashCode().toLong(),
            contentUri = uri.toString(),
            title = name,
            displayName = name,
            artist = if (isVideo) "Local Video" else "Local Audio",
            album = "Opened File",
            albumId = null,
            genre = "Local",
            folderPath = uri.toString(),
            folderName = "Device",
            kind = if (isVideo) MediaKind.VIDEO else MediaKind.AUDIO,
            mimeType = mimeType ?: if (isVideo) "video/mp4" else "audio/mpeg",
            durationMs = 0L,
            sizeBytes = 0L,
            bitrate = 0,
            sampleRate = 0,
            width = 0,
            height = 0,
            dateAddedSec = System.currentTimeMillis() / 1000L,
            artworkUri = if (isVideo) uri.toString() else null
        )
        if (isVideo) playbackController.selectVideo(item)
        else playbackController.playAudioQueue(listOf(item), 0)
    }

    fun toggleFavorite(item: MediaItemModel) {
        viewModelScope.launch {
            repository.toggleFavorite(item.id, item.isFavorite)
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun saveQueueAsPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = playbackController.saveQueueAsPlaylist(name)
            if (id != null) {
                _lastScanMessage.value = "Saved playlist \"$name\""
            }
        }
    }

    fun setThemeMode(mode: SonoraThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setDynamicAccent(enabled: Boolean) {
        viewModelScope.launch { preferences.setDynamicAccent(enabled) }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { preferences.setAccentPreset(preset) }
    }

    fun setAlbumGridColumns(cols: Int) {
        viewModelScope.launch { preferences.setAlbumGridColumns(cols) }
    }

    fun setGapless(enabled: Boolean) {
        viewModelScope.launch { preferences.setGapless(enabled) }
    }

    fun setCrossfade(seconds: Int) {
        viewModelScope.launch { preferences.setCrossfadeSeconds(seconds) }
    }

    fun setReplayGainMode(mode: ReplayGainMode) {
        viewModelScope.launch { preferences.setReplayGainMode(mode) }
    }

    fun setAutoResume(enabled: Boolean) {
        viewModelScope.launch { preferences.setAutoResume(enabled) }
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        viewModelScope.launch { preferences.setDefaultPlaybackSpeed(speed) }
    }

    fun setDecoderPreference(pref: DecoderPreference) {
        viewModelScope.launch { preferences.setDecoderPreference(pref) }
    }

    fun setGestureSensitivity(value: Float) {
        viewModelScope.launch { preferences.setGestureSensitivity(value) }
    }

    fun setRespectNoMedia(enabled: Boolean) {
        viewModelScope.launch { preferences.setRespectNoMedia(enabled) }
    }

    fun setAutoScanFrequencyHours(hours: Int) {
        viewModelScope.launch {
            preferences.setAutoScanFrequencyHours(hours)
            com.example.data.scanner.LibraryScanWorker.schedule(getApplication(), hours)
        }
    }

    fun setExcludedExtensions(extensions: Set<String>) {
        viewModelScope.launch { preferences.setExcludedExtensions(extensions) }
    }

    fun saveHomeLayout(layout: List<HomeSectionConfig>) {
        viewModelScope.launch { preferences.saveHomeLayout(layout) }
    }

    fun resetHomeLayout() {
        viewModelScope.launch { preferences.resetHomeLayout() }
    }

    fun setSubtitleStyle(fontSizeSp: Float, color: SubtitleColorOption) {
        viewModelScope.launch { preferences.setSubtitleStyle(fontSizeSp, color) }
        playbackController.updateVideoState {
            it.copy(subtitleFontSizeSp = fontSizeSp, subtitleColor = color)
        }
    }

    fun refreshDiagnostics() {
        viewModelScope.launch {
            _diagnostics.value = container.collectDiagnostics(historyEntries.value.size)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistoryAndProgress()
            _lastScanMessage.value = "Playback history cleared"
            refreshDiagnostics()
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            preferences.clearSearchHistory()
            _lastScanMessage.value = "Search history cleared"
        }
    }

    fun clearArtworkCache() {
        viewModelScope.launch {
            repository.clearArtworkCache()
            container.clearAllArtworkCaches()
            _lastScanMessage.value = "Artwork & palette cache cleared"
            refreshDiagnostics()
        }
    }

    fun clearLyricsMetadata() {
        viewModelScope.launch {
            container.clearAllLyricsMetadata()
            _lastScanMessage.value = "Local lyrics metadata cleared"
            refreshDiagnostics()
        }
    }

    fun clearScanMessage() {
        _lastScanMessage.value = null
    }
}
