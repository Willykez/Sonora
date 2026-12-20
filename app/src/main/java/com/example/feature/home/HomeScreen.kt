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
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.HomeSectionConfig
import com.example.core.domain.model.HomeSectionId
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.PlaylistSummary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    homeLayout: List<HomeSectionConfig>,
    audioCount: Int,
    videoCount: Int,
    totalSizeBytes: Long,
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
    onOpenVisualizer: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onOpenSearch: () -> Unit,
    onScanLibrary: () -> Unit,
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

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 152.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "home_header", contentType = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "SONORA",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            color = colors.textPrimary,
                            letterSpacing = 2.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "100% Offline · Unified Media Engine",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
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
                        totalSizeBytes = totalSizeBytes,
                        isScanning = isScanning
                    )
                }

                HomeSectionId.QUICK_ACCESS -> {
                    QuickAccessSection(
                        onOpenMusic = onOpenMusic,
                        onOpenVideo = onOpenVideo,
                        onOpenNowPlaying = onOpenNowPlaying,
                        onOpenVisualizer = onOpenVisualizer,
                        onOpenFolders = onOpenFolders,
                        onOpenSearch = onOpenSearch
                    )
                }

                HomeSectionId.CONTINUE_LISTENING -> {
                    if (continueListening.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Continue Listening",
                            items = continueListening,
                            onItemClick = onItemClick
                        )
                    }
                }

                HomeSectionId.CONTINUE_WATCHING -> {
                    if (continueWatching.isNotEmpty()) {
                        MediaHorizontalSection(
                            title = "Continue Watching",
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
            onSave = { updated -> onSaveHomeLayout(updated) },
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
    totalSizeBytes: Long,
    isScanning: Boolean
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        listOf(colors.accent.copy(alpha = 0.14f), colors.accentBlue.copy(alpha = 0.08f), Color.Transparent)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Local Library", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                    Surface(shape = RoundedCornerShape(999.dp), color = colors.elevated) {
                        Text(
                            text = Formatters.formatFileSize(totalSizeBytes),
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.accent),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatBlock("Audio", audioCount.toString(), Icons.Rounded.MusicNote, colors.accent)
                    StatBlock("Videos", videoCount.toString(), Icons.Rounded.Slideshow, colors.accentBlue)
                    StatBlock("Favorites", favoritesCount.toString(), Icons.Rounded.Favorite, colors.error)
                }
                if (isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = colors.accent)
                }
            }
        }
    }
}

@Composable
private fun QuickAccessSection(
    onOpenMusic: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenVisualizer: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenSearch: () -> Unit
) {
    val colors = SonoraTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Quick Access", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Music", Icons.Rounded.Album, colors.accent, Modifier.weight(1f), onOpenMusic)
            QuickTile("Video", Icons.Rounded.Movie, colors.accentBlue, Modifier.weight(1f), onOpenVideo)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Visualizer", Icons.Rounded.GraphicEq, Color(0xFF4ADE80), Modifier.weight(1f), onOpenVisualizer)
            QuickTile("Player", Icons.Rounded.PlayCircle, Color(0xFFF59E0B), Modifier.weight(1f), onOpenNowPlaying)
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile("Folders", Icons.Rounded.FolderOpen, colors.accentBlue, Modifier.weight(1f), onOpenFolders)
            QuickTile("Search", Icons.Rounded.Search, colors.accent, Modifier.weight(1f), onOpenSearch)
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
        Text(title, style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(
                items = items.take(15),
                key = { "${title}_${it.id}" },
                contentType = { "media_card" }
            ) { item ->
                Column(
                    modifier = Modifier
                        .width(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onItemClick(item) }
                        .semantics { contentDescription = "${item.title} by ${item.artist}" }
                ) {
                    SonoraArtwork(
                        model = item.artworkUri,
                        contentDescription = null,
                        downsamplePx = 256,
                        modifier = Modifier.size(126.dp),
                        cornerRadius = 14.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        item.title,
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
            Text("Recent Playlists", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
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
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color(0xFF140D2A))
            ) {
                Text("Save Layout", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String, icon: ImageVector, tint: Color) {
    val colors = SonoraTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary))
    }
}

@Composable
private fun QuickTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
