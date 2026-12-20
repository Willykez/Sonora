package com.example.feature.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.AudioQualityBadge
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.HomeSectionConfig
import com.example.core.domain.model.HomeSectionId
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.core.domain.model.PlaylistSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeLayout: List<HomeSectionConfig>,
    audioCount: Int,
    videoCount: Int,
    totalSizeBytes: Long,
    deviceUsedBytes: Long,
    deviceTotalBytes: Long,
    activeAudioTrack: MediaItemModel?,
    activeAudioPositionMs: Long,
    activeAudioDurationMs: Long,
    isAudioPlaying: Boolean,
    continueListening: List<MediaItemModel>,
    continueWatching: List<MediaItemModel>,
    recentlyPlayed: List<MediaItemModel>,
    recentlyAdded: List<MediaItemModel>,
    frequentlyPlayed: List<MediaItemModel>,
    favorites: List<MediaItemModel>,
    playlists: List<PlaylistSummary>,
    isScanning: Boolean,
    lastScanMessage: String?,
    onOpenMusic: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSearch: () -> Unit,
    onScanLibrary: () -> Unit,
    onToggleAudioPlayPause: () -> Unit,
    onItemClick: (MediaItemModel) -> Unit,
    onPlaylistClick: (Long) -> Unit,
    onSaveHomeLayout: (List<HomeSectionConfig>) -> Unit,
    onResetHomeLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var showCustomizeSheet by remember { mutableStateOf(false) }

    val visibleSections = remember(homeLayout) {
        homeLayout.filter { it.visible }
    }

    val resumeTrack = activeAudioTrack ?: continueListening.firstOrNull()
    val resumePosMs = if (activeAudioTrack != null && resumeTrack?.id == activeAudioTrack.id) {
        activeAudioPositionMs
    } else resumeTrack?.lastPositionMs ?: 0L
    val resumeDurMs = if (activeAudioTrack != null && resumeTrack?.id == activeAudioTrack.id) {
        activeAudioDurationMs.coerceAtLeast(resumeTrack.durationMs)
    } else resumeTrack?.durationMs ?: 0L

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 164.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Header: App icon + SONORA + live status dot | Grid-add, Search, Refresh
        item(key = "home_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accent.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "SONORA logo",
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SONORA",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.6.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(colors.success)
                            )
                            Text(
                                text = "100% Offline · Unified Media Engine",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                    IconButton(onClick = { showCustomizeSheet = true }, modifier = Modifier.testTag("home_customize")) {
                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = "Customize Home", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.testTag("home_search")) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search library", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onScanLibrary, modifier = Modifier.testTag("home_scan")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Scan storage", tint = colors.accent)
                    }
                }
            }
        }

        items(
            items = visibleSections,
            key = { it.id.name },
            contentType = { it.id.name }
        ) { config ->
            when (config.id) {
                HomeSectionId.STORAGE_OVERVIEW -> {
                    StorageOverviewCard(
                        audioCount = audioCount,
                        videoCount = videoCount,
                        favoritesCount = favorites.size,
                        totalLibraryBytes = totalSizeBytes,
                        deviceUsedBytes = deviceUsedBytes,
                        deviceTotalBytes = deviceTotalBytes,
                        isScanning = isScanning
                    )
                }

                HomeSectionId.QUICK_ACCESS -> {
                    QuickAccessSection(
                        onSeeAll = { showCustomizeSheet = true },
                        onOpenMusic = onOpenMusic,
                        onOpenVideo = onOpenVideo,
                        onOpenNowPlaying = onOpenNowPlaying,
                        onOpenFolders = onOpenFolders,
                        onOpenSearch = onOpenSearch
                    )
                }

                HomeSectionId.CONTINUE_LISTENING -> {
                    if (resumeTrack != null) {
                        ContinueListeningCard(
                            track = resumeTrack,
                            positionMs = resumePosMs,
                            durationMs = resumeDurMs,
                            isPlaying = isAudioPlaying && activeAudioTrack?.id == resumeTrack.id,
                            onPlayPause = {
                                if (activeAudioTrack?.id == resumeTrack.id) onToggleAudioPlayPause()
                                else onItemClick(resumeTrack)
                            },
                            onOpen = {
                                if (activeAudioTrack?.id == resumeTrack.id) onOpenNowPlaying()
                                else onItemClick(resumeTrack)
                            }
                        )
                    }
                }

                HomeSectionId.CONTINUE_WATCHING -> {
                    if (continueWatching.isNotEmpty()) {
                        ContinueWatchingCarousel(
                            items = continueWatching,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.RECENTLY_PLAYED -> {
                    if (recentlyPlayed.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Recently Played",
                            items = recentlyPlayed,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.RECENTLY_ADDED -> {
                    if (recentlyAdded.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Recently Added",
                            items = recentlyAdded,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.FREQUENTLY_PLAYED -> {
                    if (frequentlyPlayed.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Frequently Played",
                            items = frequentlyPlayed,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.FAVORITE_SONGS -> {
                    if (favorites.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Favorite Songs",
                            items = favorites,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.RECENT_PLAYLISTS -> {
                    RecentPlaylistsSection(
                        playlists = playlists,
                        onOpenPlaylists = onOpenPlaylists,
                        onPlaylistClick = onPlaylistClick
                    )
                }

                HomeSectionId.LAST_SCAN_STATUS -> {
                    LastScanCard(
                        isScanning = isScanning,
                        lastScanMessage = lastScanMessage,
                        onScanLibrary = onScanLibrary,
                        onOpenFolders = onOpenFolders
                    )
                }
            }
        }
    }

    if (showCustomizeSheet) {
        CustomizeHomeSheet(
            layout = homeLayout,
            onDismiss = { showCustomizeSheet = false },
            onSave = onSaveHomeLayout,
            onReset = {
                onResetHomeLayout()
                showCustomizeSheet = false
            }
        )
    }
}

@Composable
private fun StorageOverviewCard(
    audioCount: Int,
    videoCount: Int,
    favoritesCount: Int,
    totalLibraryBytes: Long,
    deviceUsedBytes: Long,
    deviceTotalBytes: Long,
    isScanning: Boolean
) {
    val colors = SonoraTheme.colors
    val shownUsedBytes = if (totalLibraryBytes > 0L) totalLibraryBytes else deviceUsedBytes
    val usageFraction = if (deviceTotalBytes > 0L) {
        (deviceUsedBytes.toFloat() / deviceTotalBytes.toFloat()).coerceIn(0.04f, 1f)
    } else 0f

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.28f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.accent.copy(alpha = 0.14f),
                            colors.accentBlue.copy(alpha = 0.08f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Local Library",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${Formatters.formatFileSize(shownUsedBytes)} Used",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(colors.elevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(usageFraction)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(listOf(colors.accent, colors.accentBlue))
                                    )
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile("Audio", audioCount.toString(), Icons.Rounded.MusicNote, colors.accent, Modifier.weight(1f))
                    StatTile("Videos", videoCount.toString(), Icons.Rounded.Slideshow, colors.accentBlue, Modifier.weight(1f))
                    StatTile("Favorites", favoritesCount.toString(), Icons.Rounded.Favorite, colors.error, Modifier.weight(1f))
                }
                if (isScanning) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp)),
                        color = colors.accent,
                        trackColor = colors.elevated
                    )
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = colors.surface.copy(alpha = 0.85f),
        border = BorderStroke(0.6.dp, colors.outline.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = colors.textSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun QuickAccessSection(
    onSeeAll: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val colors = SonoraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Quick Access",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = "See All",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onSeeAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
                    .testTag("home_quick_access_see_all")
            )
        }
        // Clean 5-tile grid: Music, Video, Player, Folders, Search (NO Visualizer tile)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Music", Icons.Rounded.Album, colors.accent, Modifier.weight(1f), "qa_music", onOpenMusic)
            QuickTile("Video", Icons.Rounded.Movie, colors.accentBlue, Modifier.weight(1f), "qa_video", onOpenVideo)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Player", Icons.Rounded.PlayCircle, colors.badgeGold, Modifier.weight(1f), "qa_player", onOpenNowPlaying)
            QuickTile("Folders", Icons.Rounded.FolderOpen, colors.accentBlue, Modifier.weight(1f), "qa_folders", onOpenFolders)
        }
        QuickTile("Search Library", Icons.Rounded.Search, colors.accent, Modifier.fillMaxWidth(), "qa_search", onOpenSearch)
    }
}

@Composable
private fun ContinueListeningCard(
    track: MediaItemModel,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onOpen: () -> Unit
) {
    val colors = SonoraTheme.colors
    val safeDur = durationMs.coerceAtLeast(1L)
    val frac = (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Continue Listening",
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpen)
                .testTag("home_continue_listening_card"),
            shape = RoundedCornerShape(20.dp),
            color = colors.surface,
            border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.7f)),
            shadowElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SonoraArtwork(
                    model = track.artworkUri,
                    contentDescription = track.album,
                    downsamplePx = 224,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(82.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = Formatters.formatSmartTitle(track.title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.album} · ${track.artist}",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AudioQualityBadge(
                        label = Formatters.formatCodecSampleRate(track.mimeType, track.sampleRate)
                    )
                    Spacer(Modifier.height(2.dp))
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = colors.accent,
                        trackColor = colors.elevated
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = Formatters.formatDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary, fontSize = 10.sp)
                        )
                        Text(
                            text = Formatters.formatDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary, fontSize = 10.sp)
                        )
                    }
                }
                IconButton(
                    onClick = onPlayPause,
                    modifier = Modifier.testTag("home_continue_listening_play_pause")
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(colors.elevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Resume",
                            tint = colors.accent,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCarousel(
    items: List<MediaItemModel>,
    onItemClick: (MediaItemModel) -> Unit
) {
    val colors = SonoraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Continue Watching",
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = items.take(12),
                key = { "watch_${it.id}" },
                contentType = { "continue_watch_card" }
            ) { video ->
                val watchFrac = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
                    (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val cleanedTitle = remember(video.title, video.displayName) {
                    Formatters.cleanVideoTitle(video.title.ifBlank { video.displayName })
                }

                Column(
                    modifier = Modifier
                        .width(172.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onItemClick(video) }
                        .semantics { contentDescription = "Resume $cleanedTitle" }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        SonoraArtwork(
                            model = video.artworkUri,
                            contentDescription = null,
                            downsamplePx = 320,
                            cornerRadius = 14.dp,
                            fallbackRes = R.drawable.sonora_video_poster_1797774662181,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.52f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Play video",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (video.durationMs > 0L) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 6.dp, bottom = if (watchFrac > 0f) 9.dp else 6.dp),
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = Formatters.formatDuration(video.durationMs),
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontSize = 10.sp),
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (watchFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.3f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(watchFrac)
                                        .background(colors.accent)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = cleanedTitle,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = video.folderName,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaHorizontalSection(
    title: String,
    items: List<MediaItemModel>,
    onItemClick: (MediaItemModel) -> Unit
) {
    val colors = SonoraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = items.take(15),
                key = { "${title}_${it.id}" },
                contentType = { "media_card" }
            ) { item ->
                val shownTitle = remember(item.title, item.displayName, item.kind) {
                    if (item.kind == MediaKind.VIDEO) Formatters.cleanVideoTitle(item.title.ifBlank { item.displayName })
                    else Formatters.formatSmartTitle(item.title)
                }
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onItemClick(item) }
                        .semantics { contentDescription = "$shownTitle by ${item.artist}" }
                ) {
                    SonoraArtwork(
                        model = item.artworkUri,
                        contentDescription = null,
                        downsamplePx = 256,
                        fallbackRes = if (item.kind == MediaKind.VIDEO) R.drawable.sonora_video_poster_1797774662181 else R.drawable.sonora_ambient_art_1797774646560,
                        modifier = Modifier.size(126.dp),
                        cornerRadius = 14.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        shownTitle,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        item.artist,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentPlaylistsSection(
    playlists: List<PlaylistSummary>,
    onOpenPlaylists: () -> Unit,
    onPlaylistClick: (Long) -> Unit
) {
    val colors = SonoraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Recent Playlists",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            TextButton(onClick = onOpenPlaylists, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Manage", color = colors.accent)
            }
        }
        if (playlists.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenPlaylists),
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(0.75.dp, colors.outline)
            ) {
                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Create a playlist or import an M3U8 file",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                    )
                }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(playlists.take(10), key = { it.id }, contentType = { "playlist_chip" }) { pl ->
                    Surface(
                        modifier = Modifier
                            .widthIn(min = 140.dp)
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onPlaylistClick(pl.id) },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.Center) {
                            Text(pl.name, style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary), maxLines = 1)
                            Text("${pl.itemCount} items", style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LastScanCard(
    isScanning: Boolean,
    lastScanMessage: String?,
    onScanLibrary: () -> Unit,
    onOpenFolders: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpenFolders),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(colors.elevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accentBlue)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isScanning) "Scanning local storage…" else "Last Scan Status",
                    style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary)
                )
                Text(
                    text = lastScanMessage ?: "MediaStore & SAF folders ready offline",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onScanLibrary) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan library", tint = colors.accent)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomizeHomeSheet(
    layout: List<HomeSectionConfig>,
    onDismiss: () -> Unit,
    onSave: (List<HomeSectionConfig>) -> Unit,
    onReset: () -> Unit
) {
    val colors = SonoraTheme.colors
    var draft by remember(layout) { mutableStateOf(layout) }

    ModalBottomSheet(
        onDismissRequest = {
            onSave(draft)
            onDismiss()
        },
        containerColor = colors.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Customize Home", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                    Text("Reorder or hide dashboard sections", style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
                }
                TextButton(onClick = onReset, modifier = Modifier.testTag("home_reset_layout")) {
                    Text("Reset", color = colors.accent)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(draft, key = { _, item -> item.id.name }) { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.elevated,
                        border = BorderStroke(0.5.dp, colors.outline)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.id.title, style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary))
                                Text(
                                    item.id.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (idx > 0) {
                                        val mutable = draft.toMutableList()
                                        val tmp = mutable[idx - 1]
                                        mutable[idx - 1] = mutable[idx]
                                        mutable[idx] = tmp
                                        draft = mutable
                                    }
                                },
                                enabled = idx > 0
                            ) {
                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move ${item.id.title} up", tint = colors.textPrimary)
                            }
                            IconButton(
                                onClick = {
                                    if (idx < draft.lastIndex) {
                                        val mutable = draft.toMutableList()
                                        val tmp = mutable[idx + 1]
                                        mutable[idx + 1] = mutable[idx]
                                        mutable[idx] = tmp
                                        draft = mutable
                                    }
                                },
                                enabled = idx < draft.lastIndex
                            ) {
                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move ${item.id.title} down", tint = colors.textPrimary)
                            }
                            Switch(
                                checked = item.visible,
                                onCheckedChange = { checked ->
                                    draft = draft.toMutableList().also {
                                        it[idx] = item.copy(visible = checked)
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSave(draft)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .height(50.dp)
                    .testTag("home_customize_save"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Save Layout", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
            }
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
