package com.example

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.platform.LocalContext
import com.example.core.designsystem.components.SonoraBottomNavigationBar
import com.example.core.designsystem.components.SonoraMiniPlayer
import com.example.core.designsystem.components.rememberAmbientPalette
import com.example.core.designsystem.components.rememberReducedMotionEnabled
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.designsystem.theme.SonoraThemeMode
import com.example.core.domain.model.LibraryCategory
import com.example.core.domain.model.MediaKind
import com.example.core.domain.model.PlaylistSummary
import com.example.core.navigation.SonoraRoutes
import com.example.core.permissions.MediaPermissions
import com.example.feature.SonoraViewModel
import com.example.feature.duplicates.DuplicatesScreen
import com.example.feature.equalizer.EqualizerScreen
import com.example.feature.explorer.FoldersScreen
import com.example.feature.history.HistoryScreen
import com.example.feature.home.HomeScreen
import com.example.feature.lyrics.LyricsScreen
import com.example.feature.music.AlbumsScreen
import com.example.feature.player.LandscapeVideoPlayerScreen
import com.example.feature.player.NowPlayingScreen
import com.example.feature.player.PortraitVideoPlayerScreen
import com.example.feature.playlists.PlaylistsScreen
import com.example.feature.search.SearchScreen
import com.example.feature.settings.SettingsScreen
import com.example.feature.video.VideoLibraryScreen

class MainActivity : ComponentActivity() {

    private var activeViewModel: SonoraViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as SonoraApplication).container

        setContent {
            val vm: SonoraViewModel = viewModel(
                factory = object : ViewModelProvider.Factory {
                    @Suppress("UNCHECKED_CAST")
                    override fun <T : ViewModel> create(modelClass: Class<T>): T {
                        return SonoraViewModel(application, appContainer) as T
                    }
                }
            )
            activeViewModel = vm

            val settings by vm.settings.collectAsStateWithLifecycle()
            // Position ticks 4x/sec. Keep it out of the root so the whole app isn't recomposed on each tick.
            val liveAudio = vm.audioPlayerState.collectAsStateWithLifecycle()
            val audioState by remember { derivedStateOf { liveAudio.value.copy(positionMs = 0L) } }
            val homePositionMs = remember { derivedStateOf { liveAudio.value.positionMs / 1000L * 1000L } }
            val liveVideo = vm.videoPlayerState.collectAsStateWithLifecycle()
            val albums by vm.albums.collectAsStateWithLifecycle()
            val audioItems by vm.audioItems.collectAsStateWithLifecycle()
            val videoItems by vm.videoItems.collectAsStateWithLifecycle()
            val artists by vm.artists.collectAsStateWithLifecycle()
            val playlists by vm.playlists.collectAsStateWithLifecycle()
            val folders by vm.folders.collectAsStateWithLifecycle()
            val favorites by vm.favorites.collectAsStateWithLifecycle()
            val recentlyPlayed by vm.recentlyPlayed.collectAsStateWithLifecycle()
            val audioCount by vm.audioCount.collectAsStateWithLifecycle()
            val videoCount by vm.videoCount.collectAsStateWithLifecycle()
            val totalSizeBytes by vm.totalSizeBytes.collectAsStateWithLifecycle()
            val category by vm.selectedCategory.collectAsStateWithLifecycle()
            val sortOrder by vm.sortOrder.collectAsStateWithLifecycle()
            val isGridView by vm.isGridView.collectAsStateWithLifecycle()
            val isScanning by vm.isScanning.collectAsStateWithLifecycle()
            val lastScanMessage by vm.lastScanMessage.collectAsStateWithLifecycle()
            val hasPermission by vm.hasPermission.collectAsStateWithLifecycle()
            val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
            val searchResults by vm.searchResults.collectAsStateWithLifecycle()
            val audioEffectsState by vm.audioEffectsState.collectAsStateWithLifecycle()
            val tenBandEqDb by vm.tenBandEqDb.collectAsStateWithLifecycle()
            val lyricsMediaIds by vm.lyricsMediaIds.collectAsStateWithLifecycle()
            val lyricsState by vm.lyricsState.collectAsStateWithLifecycle()
            val codecInfo by vm.codecInfo.collectAsStateWithLifecycle()
            val subtitleCues by vm.subtitleCues.collectAsStateWithLifecycle()
            val subtitleOffsetMs by vm.subtitleOffsetMs.collectAsStateWithLifecycle()
            val historyEntries by vm.historyEntries.collectAsStateWithLifecycle()
            val duplicateGroups by vm.duplicateGroups.collectAsStateWithLifecycle()
            val isDetectingDuplicates by vm.isDetectingDuplicates.collectAsStateWithLifecycle()
            val diagnostics by vm.diagnostics.collectAsStateWithLifecycle()
            val deviceStorage by vm.deviceStorageStats.collectAsStateWithLifecycle()
            val allMediaItems by vm.allMediaItems.collectAsStateWithLifecycle()
            val continueListening by vm.continueListening.collectAsStateWithLifecycle()
            val continueWatching by vm.continueWatching.collectAsStateWithLifecycle()
            val recentlyAdded by vm.recentlyAdded.collectAsStateWithLifecycle()
            val frequentlyPlayed by vm.frequentlyPlayed.collectAsStateWithLifecycle()
            var pendingExportPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }

            val context = LocalContext.current
            val reducedMotion = rememberReducedMotionEnabled()
            val activeAmbient = rememberAmbientPalette(
                context = context,
                artworkUri = audioState.currentTrack?.artworkUri,
                fallbackRes = R.drawable.sonora_ambient_art_1797774646560
            )
            val isDarkEffective = when (settings.themeMode) {
                SonoraThemeMode.LIGHT -> false
                SonoraThemeMode.DARK, SonoraThemeMode.AMOLED -> true
                SonoraThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val dynamicAccentColor = if (settings.dynamicArtworkAccent && audioState.currentTrack != null) {
                if (isDarkEffective) activeAmbient.accent else activeAmbient.lightAccent
            } else null
            val presetHex = if (isDarkEffective) settings.accentPreset.darkHex else settings.accentPreset.lightHex

            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route ?: SonoraRoutes.MUSIC
            val snackbarHostState = remember { SnackbarHostState() }

            LaunchedEffect(lastScanMessage) {
                val msg = lastScanMessage ?: return@LaunchedEffect
                snackbarHostState.showSnackbar(msg)
                vm.clearScanMessage()
            }

            // Handle external open-with VIEW intent once on startup
            LaunchedEffect(intent?.data) {
                // Skip on rotation/recreation so an opened file isn't replayed
                if (savedInstanceState != null) return@LaunchedEffect
                val data = intent?.data ?: return@LaunchedEffect
                if (intent.action == Intent.ACTION_VIEW) {
                    val mime = intent.type ?: contentResolver.getType(data)
                    vm.openExternalUri(data, mime)
                    if (mime?.startsWith("video/") == true) {
                        navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                    } else {
                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                    }
                }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                vm.onPermissionUpdated()
            }

            val safFolderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    vm.addAndScanSafFolder(uri)
                }
            }

            val openFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    val mime = contentResolver.getType(uri)
                    vm.openExternalUri(uri, mime)
                    if (mime?.startsWith("video/") == true) {
                        navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                    } else {
                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                    }
                }
            }

            val lrcFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.importLrcUri(uri)
            }

            val subtitleFileLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.playbackController.loadExternalSubtitle(uri)
            }

            val m3uImportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) vm.importM3uPlaylist(uri)
            }

            val m3uExportLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("audio/x-mpegurl")
            ) { uri ->
                val target = pendingExportPlaylist
                pendingExportPlaylist = null
                if (uri != null && target != null) {
                    vm.exportM3uPlaylist(target, uri)
                }
            }

            val tabRoutes = remember {
                setOf(
                    SonoraRoutes.HOME,
                    SonoraRoutes.MUSIC,
                    SonoraRoutes.VIDEO,
                    SonoraRoutes.FOLDERS,
                    SonoraRoutes.SETTINGS
                )
            }
            val showBottomChrome = currentRoute in tabRoutes

            SonoraTheme(
                themeMode = settings.themeMode,
                dynamicAccent = dynamicAccentColor,
                accentPresetHex = presetHex,
                reducedMotion = reducedMotion
            ) {
                Scaffold(
                    containerColor = SonoraTheme.colors.background,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.padding(bottom = if (showBottomChrome) 128.dp else 16.dp)
                        )
                    }
                ) { _ ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(SonoraTheme.colors.background)
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = SonoraRoutes.MUSIC,
                            enterTransition = {
                                when {
                                    reducedMotion -> EnterTransition.None
                                    targetState.destination.route in tabRoutes ->
                                        fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.98f)
                                    else -> slideInHorizontally(tween(280)) { it / 5 } + fadeIn(tween(220))
                                }
                            },
                            exitTransition = {
                                if (reducedMotion) ExitTransition.None else fadeOut(tween(150))
                            },
                            popEnterTransition = {
                                if (reducedMotion) EnterTransition.None else fadeIn(tween(220))
                            },
                            popExitTransition = {
                                when {
                                    reducedMotion -> ExitTransition.None
                                    initialState.destination.route in tabRoutes -> fadeOut(tween(150))
                                    else -> slideOutHorizontally(tween(240)) { it / 5 } + fadeOut(tween(180))
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(SonoraRoutes.HOME) {
                                HomeScreen(
                                    homeLayout = settings.homeLayout,
                                    audioCount = audioCount,
                                    videoCount = videoCount,
                                    totalSizeBytes = totalSizeBytes,
                                    deviceUsedBytes = deviceStorage.first,
                                    deviceTotalBytes = deviceStorage.second,
                                    activeAudioTrack = audioState.currentTrack,
                                    activeAudioPositionMs = homePositionMs.value,
                                    activeAudioDurationMs = audioState.durationMs,
                                    isAudioPlaying = audioState.isPlaying,
                                    continueListening = continueListening,
                                    continueWatching = continueWatching,
                                    recentlyPlayed = recentlyPlayed,
                                    recentlyAdded = recentlyAdded,
                                    frequentlyPlayed = frequentlyPlayed,
                                    favorites = favorites,
                                    playlists = playlists,
                                    isScanning = isScanning,
                                    lastScanMessage = lastScanMessage,
                                    onOpenMusic = { navController.navigate(SonoraRoutes.MUSIC) { launchSingleTop = true } },
                                    onOpenVideo = { navController.navigate(SonoraRoutes.VIDEO) { launchSingleTop = true } },
                                    onOpenNowPlaying = { navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true } },
                                    onOpenFolders = { navController.navigate(SonoraRoutes.FOLDERS) { launchSingleTop = true } },
                                    onOpenPlaylists = { navController.navigate(SonoraRoutes.PLAYLISTS) { launchSingleTop = true } },
                                    onOpenSearch = { navController.navigate(SonoraRoutes.SEARCH) { launchSingleTop = true } },
                                    onScanLibrary = { vm.scanDeviceMedia() },
                                    onToggleAudioPlayPause = vm.playbackController::toggleAudioPlayPause,
                                    onItemClick = { item ->
                                        if (item.kind == MediaKind.VIDEO) {
                                            vm.playbackController.selectVideo(item)
                                            navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                        } else {
                                            vm.playTrack(item)
                                            navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                        }
                                    },
                                    onPlaylistClick = { playlistId ->
                                        vm.playPlaylist(playlistId)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onSaveHomeLayout = vm::saveHomeLayout,
                                    onResetHomeLayout = vm::resetHomeLayout
                                )
                            }

                            composable(SonoraRoutes.MUSIC) {
                                AlbumsScreen(
                                    category = category,
                                    sortOrder = sortOrder,
                                    isGridView = isGridView,
                                    gridColumns = settings.albumGridColumns,
                                    albums = albums,
                                    songs = audioItems,
                                    artists = artists,
                                    playlists = playlists,
                                    folders = folders,
                                    hasPermission = hasPermission,
                                    isScanning = isScanning,
                                    activeTrackId = audioState.currentTrack?.id,
                                    isTrackPlaying = audioState.isPlaying,
                                    lyricsMediaIds = lyricsMediaIds,
                                    onCategoryChange = vm::setCategory,
                                    onCycleSort = vm::cycleSortOrder,
                                    onToggleGridView = vm::toggleGridView,
                                    onCycleColumns = vm::cycleGridColumns,
                                    onSearchClick = { navController.navigate(SonoraRoutes.SEARCH) { launchSingleTop = true } },
                                    onAlbumClick = { album ->
                                        vm.playAlbum(album)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onSongClick = { song, queue ->
                                        vm.playTrack(song, queue)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onPlayNext = vm::playNext,
                                    onAddToQueue = vm::addToQueue,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onAddTrackToPlaylist = vm::addTrackToPlaylist,
                                    onPlayPlaylist = { playlistId ->
                                        vm.playPlaylist(playlistId)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onOpenPlayer = { navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true } },
                                    onRequestPermission = {
                                        permissionLauncher.launch(MediaPermissions.requiredMediaPermissions())
                                    },
                                    onPickSafFolder = { safFolderLauncher.launch(null) },
                                    onScanLibrary = vm::scanDeviceMedia,
                                    onCreatePlaylist = vm::createPlaylist,
                                    onOpenVideos = {
                                        navController.navigate(SonoraRoutes.VIDEO) { launchSingleTop = true }
                                    },
                                    onOpenFolders = {
                                        navController.navigate(SonoraRoutes.FOLDERS) { launchSingleTop = true }
                                    },
                                    onOpenSettings = {
                                        navController.navigate(SonoraRoutes.SETTINGS) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(SonoraRoutes.VIDEO) {
                                VideoLibraryScreen(
                                    videos = videoItems,
                                    hasPermission = hasPermission,
                                    isScanning = isScanning,
                                    onVideoClick = { video ->
                                        vm.playbackController.selectVideo(video)
                                        navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                    },
                                    onOpenPortraitDemo = { navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true } },
                                    onOpenLandscapeDemo = { targetVideo ->
                                        targetVideo?.let { vm.playbackController.selectVideo(it) }
                                        navController.navigate(SonoraRoutes.LANDSCAPE_VIDEO) { launchSingleTop = true }
                                    },
                                    onPickVideoFile = { openFileLauncher.launch(arrayOf("video/*")) },
                                    onRequestPermission = {
                                        permissionLauncher.launch(MediaPermissions.requiredMediaPermissions())
                                    },
                                    onScanLibrary = vm::scanDeviceMedia,
                                    onSearchClick = { navController.navigate(SonoraRoutes.SEARCH) { launchSingleTop = true } },
                                    onOpenSettings = { navController.navigate(SonoraRoutes.SETTINGS) { launchSingleTop = true } },
                                    onOpenMusicCategory = { cat ->
                                        vm.setCategory(cat)
                                        navController.navigate(SonoraRoutes.MUSIC) { launchSingleTop = true }
                                    },
                                    onOpenFolders = { navController.navigate(SonoraRoutes.FOLDERS) { launchSingleTop = true } }
                                )
                            }

                            composable(SonoraRoutes.FOLDERS) {
                                FoldersScreen(
                                    folders = folders,
                                    allMediaItems = allMediaItems,
                                    safTreeCount = settings.safTreeUris.size,
                                    deviceUsedBytes = deviceStorage.first,
                                    deviceTotalBytes = deviceStorage.second,
                                    onAddSafFolder = { safFolderLauncher.launch(null) },
                                    onOpenSingleFile = { openFileLauncher.launch(arrayOf("audio/*", "video/*")) },
                                    onScanLibrary = vm::scanDeviceMedia,
                                    onOpenDuplicates = {
                                        vm.scanDuplicates()
                                        navController.navigate(SonoraRoutes.DUPLICATES) { launchSingleTop = true }
                                    },
                                    onOpenHistory = { navController.navigate(SonoraRoutes.HISTORY) { launchSingleTop = true } },
                                    onOpenPlaylists = { navController.navigate(SonoraRoutes.PLAYLISTS) { launchSingleTop = true } },
                                    onExcludeFolder = vm::excludeFolder,
                                    onPlayAudioInFolder = { track, folderQueue ->
                                        vm.playTrack(track, folderQueue)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onPlayAllInFolder = { folderAudio, shuffle ->
                                        vm.playAllInFolder(folderAudio, shuffle)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onPlayVideo = { video ->
                                        vm.playbackController.selectVideo(video)
                                        navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                    },
                                    onSearchClick = { navController.navigate(SonoraRoutes.SEARCH) { launchSingleTop = true } },
                                    onOpenSettings = { navController.navigate(SonoraRoutes.SETTINGS) { launchSingleTop = true } },
                                    onOpenVideos = { navController.navigate(SonoraRoutes.VIDEO) { launchSingleTop = true } },
                                    onOpenMusicCategory = { cat: LibraryCategory ->
                                        vm.setCategory(cat)
                                        navController.navigate(SonoraRoutes.MUSIC) { launchSingleTop = true }
                                    }
                                )
                            }

                            composable(SonoraRoutes.HISTORY) {
                                HistoryScreen(
                                    entries = historyEntries,
                                    onBack = { navController.popBackStack() },
                                    onItemClick = { item ->
                                        if (item.kind == MediaKind.VIDEO) {
                                            vm.playbackController.selectVideo(item)
                                            navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                        } else {
                                            vm.playTrack(item)
                                            navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                        }
                                    },
                                    onRemoveEntry = vm::deleteHistoryEntry,
                                    onClearAll = vm::clearHistory
                                )
                            }

                            composable(SonoraRoutes.DUPLICATES) {
                                LaunchedEffect(Unit) {
                                    if (duplicateGroups.isEmpty() && !isDetectingDuplicates) {
                                        vm.scanDuplicates()
                                    }
                                }
                                DuplicatesScreen(
                                    groups = duplicateGroups,
                                    isScanning = isDetectingDuplicates,
                                    onBack = { navController.popBackStack() },
                                    onRescan = vm::scanDuplicates,
                                    onRemoveRecord = vm::removeDuplicateRecord
                                )
                            }

                            composable(SonoraRoutes.PLAYLISTS) {
                                PlaylistsScreen(
                                    playlists = playlists,
                                    favoritesCount = favorites.size,
                                    recentCount = recentlyPlayed.size,
                                    onBack = { navController.popBackStack() },
                                    onCreatePlaylist = vm::createPlaylist,
                                    onRenamePlaylist = vm::renamePlaylist,
                                    onDeletePlaylist = vm::deletePlaylist,
                                    onPlayPlaylist = { playlistId ->
                                        vm.playPlaylist(playlistId)
                                        navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                    },
                                    onImportM3u = { m3uImportLauncher.launch(arrayOf("*/*")) },
                                    onExportM3u = { playlist ->
                                        pendingExportPlaylist = playlist
                                        val safeFileName = playlist.name
                                            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                                            .ifBlank { "playlist" }
                                        m3uExportLauncher.launch("$safeFileName.m3u8")
                                    }
                                )
                            }

                            composable(SonoraRoutes.SETTINGS) {
                                SettingsScreen(
                                    settings = settings,
                                    diagnostics = diagnostics,
                                    onRefreshDiagnostics = vm::refreshDiagnostics,
                                    onThemeModeChange = vm::setThemeMode,
                                    onDynamicAccentChange = vm::setDynamicAccent,
                                    onAccentPresetChange = vm::setAccentPreset,
                                    onGridColumnsChange = vm::setAlbumGridColumns,
                                    onGaplessChange = vm::setGapless,
                                    onCrossfadeChange = vm::setCrossfade,
                                    onReplayGainChange = vm::setReplayGainMode,
                                    onAutoResumeChange = vm::setAutoResume,
                                    onDefaultSpeedChange = vm::setDefaultPlaybackSpeed,
                                    onDecoderPreferenceChange = vm::setDecoderPreference,
                                    onGestureSensitivityChange = vm::setGestureSensitivity,
                                    onSubtitleStyleChange = vm::setSubtitleStyle,
                                    onRespectNoMediaChange = vm::setRespectNoMedia,
                                    onAutoScanHoursChange = vm::setAutoScanFrequencyHours,
                                    onExcludedExtensionsChange = vm::setExcludedExtensions,
                                    onScanLibrary = vm::scanDeviceMedia,
                                    onClearHistory = vm::clearHistory,
                                    onClearSearchHistory = vm::clearSearchHistory,
                                    onClearArtworkCache = vm::clearArtworkCache,
                                    onClearLyricsMetadata = vm::clearLyricsMetadata
                                )
                            }

                            composable(SonoraRoutes.SEARCH) {
                                SearchScreen(
                                    query = searchQuery,
                                    results = searchResults,
                                    onQueryChange = vm::updateSearchQuery,
                                    onBack = { navController.popBackStack() },
                                    onResultClick = { item ->
                                        if (item.kind == MediaKind.VIDEO) {
                                            vm.playbackController.selectVideo(item)
                                            navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                        } else {
                                            vm.playTrack(item)
                                            navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true }
                                        }
                                    }
                                )
                            }

                            composable(
                                route = SonoraRoutes.NOW_PLAYING,
                                enterTransition = {
                                    if (reducedMotion) EnterTransition.None
                                    else slideInVertically(tween(300)) { it / 2 } + fadeIn(tween(260))
                                },
                                exitTransition = {
                                    if (reducedMotion) ExitTransition.None
                                    else slideOutVertically(tween(260)) { it / 2 } + fadeOut(tween(200))
                                }
                            ) {
                                NowPlayingScreen(
                                    state = liveAudio.value,
                                    lyricsState = lyricsState,
                                    effectsState = audioEffectsState,
                                    tenBandDb = tenBandEqDb,
                                    visualizerEnabled = settings.visualizerEnabled,
                                    visualizerStyle = settings.visualizerStyle,
                                    playlists = playlists,
                                    lyricsMediaIds = lyricsMediaIds,
                                    onBack = { navController.popBackStack() },
                                    onTogglePlayPause = vm.playbackController::toggleAudioPlayPause,
                                    onNext = vm.playbackController::skipNext,
                                    onPrevious = vm.playbackController::skipPrevious,
                                    onSeekTo = vm.playbackController::seekAudioTo,
                                    onSeekBy = vm.playbackController::seekAudioBy,
                                    onToggleShuffle = vm.playbackController::toggleShuffle,
                                    onCycleRepeat = vm.playbackController::cycleRepeatMode,
                                    onSetRepeatMode = vm.playbackController::setRepeatMode,
                                    onSetSpeed = vm.playbackController::setAudioSpeed,
                                    onSetSleepTimer = vm.playbackController::setSleepTimer,
                                    onSetSleepPlayLastToEnd = vm.playbackController::setSleepPlayLastToEnd,
                                    onToggleVisualizerEnabled = vm::setVisualizerEnabled,
                                    onSelectVisualizerStyle = vm::setVisualizerStyle,
                                    onToggleEqEnabled = vm.audioEffectsManager::setMasterEnabled,
                                    onSetEqBandDb = vm.audioEffectsManager::setVirtualBandDb,
                                    onApplyEqPreset = vm.audioEffectsManager::applyBuiltInCurvePreset,
                                    onRefreshOutputDevice = vm.playbackController::refreshAudioOutputDeviceName,
                                    onToggleFavorite = vm::toggleFavorite,
                                    onSelectQueueItem = vm.playbackController::selectQueueIndex,
                                    onMoveQueueItem = vm.playbackController::moveQueueItem,
                                    onRemoveQueueItem = vm.playbackController::removeQueueItemAt,
                                    onClearQueue = vm.playbackController::clearQueue,
                                    onSaveQueueAsPlaylist = vm::saveQueueAsPlaylist,
                                    onImportLrc = { lrcFileLauncher.launch(arrayOf("*/*")) },
                                    onSaveLyrics = vm::saveManualLyrics,
                                    onClearLyrics = vm::clearLyricsForCurrentTrack,
                                    onRenameTrack = vm::renameTrack,
                                    onAddTrackToPlaylist = vm::addTrackToPlaylist,
                                    onMakeRingtone = { track ->
                                        vm.showInfoMessage("To set \"${track.title}\" as a ringtone, select it in your device Sound settings.")
                                    },
                                    onHideTrack = vm::hideTrack,
                                    onDeleteTrack = vm::deleteMediaRecordById,
                                    onOpenVideoForMv = { mv ->
                                        vm.playbackController.selectVideo(mv)
                                        navController.navigate(SonoraRoutes.PORTRAIT_VIDEO) { launchSingleTop = true }
                                    },
                                    onPrepareInlineMv = { mv ->
                                        if (mv != null) vm.playbackController.selectVideo(mv)
                                    },
                                    onAttachMvSurface = vm.playbackController::attachVideoSurface,
                                    onDetachMvSurface = vm.playbackController::detachVideoSurface,
                                    onOpenLyrics = { navController.navigate(SonoraRoutes.LYRICS) { launchSingleTop = true } },
                                    onOpenEqualizer = { navController.navigate(SonoraRoutes.EQUALIZER) { launchSingleTop = true } },
                                    onOpenSearch = { navController.navigate(SonoraRoutes.SEARCH) { launchSingleTop = true } }
                                )
                            }

                            composable(SonoraRoutes.EQUALIZER) {
                                EqualizerScreen(
                                    state = audioEffectsState,
                                    tenBandDb = tenBandEqDb,
                                    outputDeviceName = audioState.audioOutputDeviceName,
                                    onBack = { navController.popBackStack() },
                                    onMasterToggle = vm.audioEffectsManager::setMasterEnabled,
                                    onBandChange = vm.audioEffectsManager::setBandLevel,
                                    onTenBandDbChange = vm.audioEffectsManager::setVirtualBandDb,
                                    onApplyCurvePreset = vm.audioEffectsManager::applyBuiltInCurvePreset,
                                    onBassBoostChange = vm.audioEffectsManager::setBassBoost,
                                    onVirtualizerChange = vm.audioEffectsManager::setVirtualizer,
                                    onLoudnessChange = vm.audioEffectsManager::setLoudnessGainMb,
                                    onReplayGainToggle = vm.audioEffectsManager::setReplayGainEnabled,
                                    onApplyPreset = vm.audioEffectsManager::applyPreset,
                                    onSavePreset = vm.audioEffectsManager::saveCustomPreset,
                                    onDeletePreset = vm.audioEffectsManager::deleteCustomPreset
                                )
                            }

                            composable(SonoraRoutes.LYRICS) {
                                LyricsScreen(
                                    trackTitle = audioState.currentTrack?.title ?: "No Track",
                                    trackArtist = audioState.currentTrack?.artist ?: "",
                                    positionMs = liveAudio.value.positionMs,
                                    lyricsState = lyricsState,
                                    onBack = { navController.popBackStack() },
                                    onSeekTo = vm.playbackController::seekAudioTo,
                                    onImportLrc = { lrcFileLauncher.launch(arrayOf("*/*")) },
                                    onSaveLyrics = vm::saveManualLyrics,
                                    onAdjustOffset = vm::adjustLyricsOffset
                                )
                            }

                            composable(SonoraRoutes.PORTRAIT_VIDEO) {
                                // System back must restore music, same as the on-screen back button
                                androidx.activity.compose.BackHandler {
                                    vm.playbackController.restoreMusicAfterVideo()
                                    navController.popBackStack()
                                }
                                PortraitVideoPlayerScreen(
                                    state = liveVideo.value,
                                    codecInfo = codecInfo,
                                    subtitleCues = subtitleCues,
                                    subtitleOffsetMs = subtitleOffsetMs,
                                    onBack = {
                                        vm.playbackController.restoreMusicAfterVideo()
                                        navController.popBackStack()
                                    },
                                    onEnterPip = { enterVideoPip() },
                                    onOpenLandscape = { navController.navigate(SonoraRoutes.LANDSCAPE_VIDEO) { launchSingleTop = true } },
                                    onImportSubtitle = { subtitleFileLauncher.launch(arrayOf("*/*")) },
                                    onAttachSurface = vm.playbackController::attachVideoSurface,
                                    onDetachSurface = vm.playbackController::detachVideoSurface,
                                    onApplyAspectRatio = vm.playbackController::applyVideoAspectRatio,
                                    onTogglePlayPause = vm.playbackController::toggleVideoPlayPause,
                                    onSeekTo = vm.playbackController::seekVideoTo,
                                    onSeekBy = vm.playbackController::seekVideoBy,
                                    onPreviousVideo = { vm.skipVideoBy(-1) },
                                    onNextVideo = { vm.skipVideoBy(1) },
                                    onStateChange = vm.playbackController::updateVideoState,
                                    onSaveSubtitleStyle = vm::setSubtitleStyle
                                )
                            }

                            composable(SonoraRoutes.LANDSCAPE_VIDEO) {
                                LandscapeVideoPlayerScreen(
                                    state = liveVideo.value,
                                    onBack = { navController.popBackStack() },
                                    onEnterPip = { enterVideoPip() },
                                    onAttachSurface = vm.playbackController::attachVideoSurface,
                                    onDetachSurface = vm.playbackController::detachVideoSurface,
                                    onApplyAspectRatio = vm.playbackController::applyVideoAspectRatio,
                                    onTogglePlayPause = vm.playbackController::toggleVideoPlayPause,
                                    onSeekTo = vm.playbackController::seekVideoTo,
                                    onSeekBy = vm.playbackController::seekVideoBy,
                                    onStateChange = vm.playbackController::updateVideoState
                                )
                            }
                        }

                        // Persistent Mini-Player + 5-Tab Bottom Navigation Bar on library tabs
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showBottomChrome,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            enter = if (reducedMotion) EnterTransition.None
                                else slideInVertically(tween(260)) { it } + fadeIn(tween(200)),
                            exit = if (reducedMotion) ExitTransition.None
                                else slideOutVertically(tween(220)) { it } + fadeOut(tween(160))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.Transparent)
                            ) {
                                val activeTrack = audioState.currentTrack
                                if (activeTrack != null) {
                                    val positionMs = liveAudio.value.positionMs
                                    val frac = if (audioState.durationMs > 0L) {
                                        (positionMs.toFloat() / audioState.durationMs.toFloat()).coerceIn(0f, 1f)
                                    } else 0f
                                    SonoraMiniPlayer(
                                        track = activeTrack,
                                        isPlaying = audioState.isPlaying,
                                        progressFraction = frac,
                                        onExpand = { navController.navigate(SonoraRoutes.NOW_PLAYING) { launchSingleTop = true } },
                                        onTogglePlayPause = vm.playbackController::toggleAudioPlayPause,
                                        onSkipNext = vm.playbackController::skipNext,
                                        containerColor = activeAmbient.miniPlayerBg,
                                        contentColor = activeAmbient.onMiniPlayer,
                                        secondaryContentColor = activeAmbient.onMiniPlayer.copy(alpha = 0.72f),
                                        repeatMode = audioState.repeatMode,
                                        onCycleRepeat = vm.playbackController::cycleRepeatMode
                                    )
                                }
                                SonoraBottomNavigationBar(
                                    currentRoute = currentRoute,
                                    onNavigate = { route ->
                                        if (route != currentRoute) {
                                            navController.navigate(route) {
                                                popUpTo(SonoraRoutes.MUSIC) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun enterVideoPip() {
        runCatching {
            val builder = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                builder.setAutoEnterEnabled(true)
            }
            enterPictureInPictureMode(builder.build())
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            activeViewModel?.playbackController?.release()
        }
        super.onDestroy()
    }
}
