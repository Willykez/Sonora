package com.example.feature.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun AlbumsScreen(
    category: LibraryCategory,
    sortOrder: SortOrder,
    isGridView: Boolean,
    gridColumns: Int,
    albums: List<AlbumSummary>,
    songs: List<MediaItemModel>,
    artists: List<ArtistSummary>,
    playlists: List<PlaylistSummary>,
    folders: List<FolderSummary>,
    hasPermission: Boolean,
    isScanning: Boolean,
    onCategoryChange: (LibraryCategory) -> Unit,
    onCycleSort: () -> Unit,
    onToggleGridView: () -> Unit,
    onCycleColumns: () -> Unit,
    onSearchClick: () -> Unit,
    onAlbumClick: (AlbumSummary) -> Unit,
    onSongClick: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayNext: (MediaItemModel) -> Unit,
    onAddToQueue: (MediaItemModel) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onAddTrackToPlaylist: (Long, Long) -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    onOpenPlayer: () -> Unit,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onScanLibrary: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary

    var activeTab by remember(category) {
        mutableStateOf(
            when (category) {
                LibraryCategory.SONGS, LibraryCategory.GENRES, LibraryCategory.FOLDERS -> MusicLibraryTab.SONGS
                LibraryCategory.PLAYLISTS -> MusicLibraryTab.PLAYLISTS
                LibraryCategory.ALBUMS -> MusicLibraryTab.ALBUMS
                LibraryCategory.ARTISTS -> MusicLibraryTab.ARTISTS
            }
        )
    }
    var musicSort by remember { mutableStateOf(MusicSortCategory.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistPickerTrack by remember { mutableStateOf<MediaItemModel?>(null) }
    var infoTrack by remember { mutableStateOf<MediaItemModel?>(null) }

    val numberFormatter = remember { NumberFormat.getIntegerInstance(Locale.US) }

    fun applySongSort(list: List<MediaItemModel>): List<MediaItemModel> {
        val sorted = when (musicSort) {
            MusicSortCategory.NAME -> list.sortedBy { Formatters.formatSmartTitle(it.title).lowercase(Locale.US) }
            MusicSortCategory.ARTIST -> list.sortedBy { it.artist.lowercase(Locale.US) }
            MusicSortCategory.ALBUM -> list.sortedBy { it.album.lowercase(Locale.US) }
            MusicSortCategory.DATE_ADDED -> list.sortedBy { it.dateAddedSec }
            MusicSortCategory.DURATION -> list.sortedBy { it.durationMs }
            MusicSortCategory.FILE_SIZE -> list.sortedBy { it.sizeBytes }
            MusicSortCategory.MOST_PLAYED -> list.sortedBy { it.playCount }
            MusicSortCategory.FILE_FORMAT -> list.sortedBy { Formatters.formatShortBadge(it.mimeType, it.sampleRate) }
        }
        return if (sortAscending) sorted else sorted.reversed()
    }

    val sortedSongs = remember(songs, musicSort, sortAscending) { applySongSort(songs) }

    val mixesSongs = remember(songs, musicSort, sortAscending) {
        val filtered = songs.filter { item ->
            item.durationMs >= 15L * 60L * 1000L ||
                item.title.contains("mix", ignoreCase = true) ||
                item.album.contains("mix", ignoreCase = true) ||
                item.genre.contains("mix", ignoreCase = true)
        }
        applySongSort(filtered)
    }

    val sortedAlbums = remember(albums, musicSort, sortAscending) {
        val sorted = when (musicSort) {
            MusicSortCategory.ARTIST -> albums.sortedBy { it.artist.lowercase(Locale.US) }
            MusicSortCategory.DATE_ADDED -> albums.sortedBy { it.id }
            MusicSortCategory.DURATION, MusicSortCategory.MOST_PLAYED -> albums.sortedBy { it.trackCount }
            else -> albums.sortedBy { it.title.lowercase(Locale.US) }
        }
        if (sortAscending) sorted else sorted.reversed()
    }

    val sortedArtists = remember(artists, musicSort, sortAscending) {
        val sorted = when (musicSort) {
            MusicSortCategory.MOST_PLAYED, MusicSortCategory.DURATION -> artists.sortedBy { it.trackCount }
            else -> artists.sortedBy { it.name.lowercase(Locale.US) }
        }
        if (sortAscending) sorted else sorted.reversed()
    }

    val subtitleText = when (activeTab) {
        MusicLibraryTab.SONGS -> "${numberFormatter.format(songs.size)} Tracks"
        MusicLibraryTab.PLAYLISTS -> "${playlists.size} Playlists"
        MusicLibraryTab.ALBUMS -> "${albums.size} Albums"
        MusicLibraryTab.ARTISTS -> "${artists.size} Artists"
        MusicLibraryTab.MIXES -> "${mixesSongs.size} Mixes & Sets"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Compact Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { dropdownExpanded = true }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                        .testTag("category_dropdown_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.accentBlue, colors.accent))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (activeTab) {
                                MusicLibraryTab.SONGS -> Icons.Rounded.MusicNote
                                MusicLibraryTab.PLAYLISTS -> Icons.Rounded.QueueMusic
                                MusicLibraryTab.ALBUMS -> Icons.Rounded.Album
                                MusicLibraryTab.ARTISTS -> Icons.Rounded.Person
                                MusicLibraryTab.MIXES -> Icons.Rounded.Equalizer
                            },
                            contentDescription = null,
                            tint = onAccent,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = activeTab.label,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = colors.textPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Select music tab",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                            maxLines = 1
                        )
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    containerColor = colors.elevated
                ) {
                    MusicLibraryTab.entries.forEach { tab ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = tab.label,
                                    color = if (tab == activeTab) colors.accent else colors.textPrimary,
                                    fontWeight = if (tab == activeTab) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (tab) {
                                        MusicLibraryTab.SONGS -> Icons.Rounded.MusicNote
                                        MusicLibraryTab.PLAYLISTS -> Icons.Rounded.QueueMusic
                                        MusicLibraryTab.ALBUMS -> Icons.Rounded.Album
                                        MusicLibraryTab.ARTISTS -> Icons.Rounded.Person
                                        MusicLibraryTab.MIXES -> Icons.Rounded.Equalizer
                                    },
                                    contentDescription = null,
                                    tint = if (tab == activeTab) colors.accent else colors.textSecondary
                                )
                            },
                            onClick = {
                                dropdownExpanded = false
                                activeTab = tab
                                val mapped = when (tab) {
                                    MusicLibraryTab.SONGS, MusicLibraryTab.MIXES -> LibraryCategory.SONGS
                                    MusicLibraryTab.PLAYLISTS -> LibraryCategory.PLAYLISTS
                                    MusicLibraryTab.ALBUMS -> LibraryCategory.ALBUMS
                                    MusicLibraryTab.ARTISTS -> LibraryCategory.ARTISTS
                                }
                                onCategoryChange(mapped)
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            IconButton(
                onClick = onSearchClick,
                modifier = Modifier.testTag("music_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search library",
                    tint = colors.textPrimary
                )
            }

            IconButton(
                onClick = { sortAscending = !sortAscending },
                modifier = Modifier.testTag("music_sort_direction_button")
            ) {
                Icon(
                    imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = if (sortAscending) "Ascending sort" else "Descending sort",
                    tint = colors.accentBlue
                )
            }

            IconButton(
                onClick = onToggleGridView,
                modifier = Modifier.testTag("music_layout_button")
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Toggle list or grid view",
                    tint = colors.textPrimary
                )
            }
        }

        // Horizontal Pill Tab Bar: Songs | Playlists | Albums | Artists | Mixes
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MusicLibraryTab.entries, key = { it.name }) { tab ->
                val selected = tab == activeTab
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable {
                            activeTab = tab
                            val mapped = when (tab) {
                                MusicLibraryTab.SONGS, MusicLibraryTab.MIXES -> LibraryCategory.SONGS
                                MusicLibraryTab.PLAYLISTS -> LibraryCategory.PLAYLISTS
                                MusicLibraryTab.ALBUMS -> LibraryCategory.ALBUMS
                                MusicLibraryTab.ARTISTS -> LibraryCategory.ARTISTS
                            }
                            onCategoryChange(mapped)
                        }
                        .testTag("music_tab_${tab.name.lowercase(Locale.US)}"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.accent else colors.elevated,
                    border = BorderStroke(
                        0.75.dp,
                        if (selected) colors.accent else colors.outline.copy(alpha = 0.6f)
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) onAccent else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Toolbar Row: Sort Category Dropdown + Asc/Desc | Count + View Density
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { sortMenuExpanded = true }
                        .testTag("music_sort_toggle"),
                    shape = RoundedCornerShape(999.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Choose sort category",
                            tint = colors.accentBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${musicSort.label} ${if (sortAscending) "↑" else "↓"}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = colors.accentBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false },
                    containerColor = colors.elevated
                ) {
                    MusicSortCategory.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    color = if (option == musicSort) colors.accent else colors.textPrimary,
                                    fontWeight = if (option == musicSort) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (option == musicSort) {
                                {
                                    Icon(
                                        imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            onClick = {
                                if (option == musicSort) {
                                    sortAscending = !sortAscending
                                } else {
                                    musicSort = option
                                    sortAscending = option == MusicSortCategory.NAME ||
                                        option == MusicSortCategory.ARTIST ||
                                        option == MusicSortCategory.ALBUM ||
                                        option == MusicSortCategory.FILE_FORMAT
                                }
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (activeTab == MusicLibraryTab.ALBUMS && isGridView) onCycleColumns()
                        else onToggleGridView()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("music_grid_columns_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Layout mode",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (activeTab == MusicLibraryTab.ALBUMS && isGridView) {
                        "Grid ($gridColumns)"
                    } else if (isGridView) {
                        "Grid"
                    } else {
                        "List"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary)
                )
            }
        }

        AnimatedVisibility(visible = isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = colors.accent,
                trackColor = colors.elevated
            )
        }

        val isEmpty = when (activeTab) {
            MusicLibraryTab.SONGS -> sortedSongs.isEmpty()
            MusicLibraryTab.ALBUMS -> sortedAlbums.isEmpty()
            MusicLibraryTab.ARTISTS -> sortedArtists.isEmpty()
            MusicLibraryTab.MIXES -> mixesSongs.isEmpty()
            MusicLibraryTab.PLAYLISTS -> false
        }

        if (isEmpty && activeTab != MusicLibraryTab.MIXES) {
            EmptyLibraryCard(
                hasPermission = hasPermission,
                onRequestPermission = onRequestPermission,
                onPickSafFolder = onPickSafFolder,
                onScanLibrary = onScanLibrary,
                onOpenPlayer = onOpenPlayer
            )
        } else {
            when (activeTab) {
                MusicLibraryTab.SONGS -> {
                    SongsCollectionView(
                        songs = sortedSongs,
                        isGridView = isGridView,
                        onSongClick = { song -> onSongClick(song, sortedSongs) },
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = { playlistPickerTrack = it },
                        onShowInfo = { infoTrack = it }
                    )
                }

                MusicLibraryTab.MIXES -> {
                    if (mixesSongs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = colors.surface,
                                border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Equalizer,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "No Mixes Found",
                                        style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold)
                                    )
                                    Text(
                                        text = "Long tracks (15+ min) and songs labeled \"mix\" automatically appear here.",
                                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        SongsCollectionView(
                            songs = mixesSongs,
                            isGridView = isGridView,
                            onSongClick = { song -> onSongClick(song, mixesSongs) },
                            onPlayNext = onPlayNext,
                            onAddToQueue = onAddToQueue,
                            onToggleFavorite = onToggleFavorite,
                            onAddToPlaylist = { playlistPickerTrack = it },
                            onShowInfo = { infoTrack = it }
                        )
                    }
                }

                MusicLibraryTab.ALBUMS -> {
                    if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns.coerceIn(2, 4)),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = sortedAlbums,
                                key = { "${it.id}_${it.title}_${it.artist}" },
                                contentType = { "album_grid_card" }
                            ) { album ->
                                AlbumGridCard(album = album, onClick = { onAlbumClick(album) })
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(
                                items = sortedAlbums,
                                key = { "${it.id}_${it.title}_${it.artist}" },
                                contentType = { "album_list_row" }
                            ) { album ->
                                AlbumListRow(album = album, onClick = { onAlbumClick(album) })
                            }
                        }
                    }
                }

                MusicLibraryTab.ARTISTS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(sortedArtists, key = { it.name }) { artist ->
                            val artistTracks = remember(songs, artist.name) {
                                songs.filter { it.artist == artist.name }
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        artistTracks.firstOrNull()?.let { onSongClick(it, artistTracks) }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SonoraArtwork(
                                        model = artist.artworkUri,
                                        contentDescription = artist.name,
                                        modifier = Modifier.size(50.dp),
                                        cornerRadius = 25.dp
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = Formatters.formatSmartTitle(artist.name),
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.albumCount} albums · ${artist.trackCount} tracks",
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play artist",
                                        tint = colors.accentBlue
                                    )
                                }
                            }
                        }
                    }
                }

                MusicLibraryTab.PLAYLISTS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            OutlinedButton(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("create_playlist_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.65f))
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("New Local Playlist", color = colors.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onPlayPlaylist(pl.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.elevated),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            pl.name,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${pl.itemCount} items",
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                        )
                                    }
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play playlist", tint = colors.accentBlue)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = colors.elevated,
            title = { Text("Create Playlist", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) onCreatePlaylist(name.trim())
                    showCreatePlaylistDialog = false
                }) { Text("Create", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    playlistPickerTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { playlistPickerTrack = null },
            containerColor = colors.elevated,
            title = { Text("Add to Playlist", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = Formatters.formatSmartTitle(track.title),
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (playlists.isEmpty()) {
                        Text(
                            text = "No playlists yet. Create one below.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
                        )
                    } else {
                        playlists.forEach { pl ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onAddTrackToPlaylist(pl.id, track.id)
                                        playlistPickerTrack = null
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Text(pl.name, color = colors.textPrimary, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${pl.itemCount}", color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    playlistPickerTrack = null
                    showCreatePlaylistDialog = true
                }) { Text("New Playlist", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { playlistPickerTrack = null }) { Text("Close") }
            }
        )
    }

    infoTrack?.let { track ->
        AlertDialog(
            onDismissRequest = { infoTrack = null },
            containerColor = colors.elevated,
            title = { Text(Formatters.formatSmartTitle(track.title), color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MusicInfoRow("Artist", track.artist)
                    MusicInfoRow("Album", track.album)
                    MusicInfoRow("Format", Formatters.formatAudioQuality(track.mimeType, track.bitrate, track.sampleRate))
                    MusicInfoRow("Duration", Formatters.formatDuration(track.durationMs))
                    MusicInfoRow("Size", Formatters.formatFileSize(track.sizeBytes))
                    MusicInfoRow("Folder", track.folderName)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTrack = null }) { Text("Close", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun SongsCollectionView(
    songs: List<MediaItemModel>,
    isGridView: Boolean,
    onSongClick: (MediaItemModel) -> Unit,
    onPlayNext: (MediaItemModel) -> Unit,
    onAddToQueue: (MediaItemModel) -> Unit,
    onToggleFavorite: (MediaItemModel) -> Unit,
    onAddToPlaylist: (MediaItemModel) -> Unit,
    onShowInfo: (MediaItemModel) -> Unit
) {
    if (isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(songs, key = { it.id }, contentType = { "song_grid_card" }) { song ->
                SongGridCard(
                    song = song,
                    onClick = { onSongClick(song) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onShowInfo = { onShowInfo(song) }
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(songs, key = { it.id }, contentType = { "song_list_row" }) { song ->
                SongListRow(
                    song = song,
                    onClick = { onSongClick(song) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onToggleFavorite = { onToggleFavorite(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onShowInfo = { onShowInfo(song) }
                )
            }
        }
    }
}

@Composable
private fun SongGridCard(
    song: MediaItemModel,
    onClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowInfo: () -> Unit
) {
    val colors = SonoraTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val formatShort = Formatters.formatShortBadge(song.mimeType, song.sampleRate)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                SonoraArtwork(
                    model = song.artworkUri,
                    contentDescription = song.album,
                    downsamplePx = 320,
                    modifier = Modifier.fillMaxSize(),
                    cornerRadius = 12.dp
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = colors.background.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                ) {
                    Text(
                        text = Formatters.formatDuration(song.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textPrimary, fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = Formatters.formatSmartTitle(song.title),
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} · $formatShort",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    SongActionMenu(
                        expanded = menuExpanded,
                        isFavorite = song.isFavorite,
                        onDismiss = { menuExpanded = false },
                        onPlayNow = onClick,
                        onPlayNext = onPlayNext,
                        onAddToQueue = onAddToQueue,
                        onToggleFavorite = onToggleFavorite,
                        onAddToPlaylist = onAddToPlaylist,
                        onShowInfo = onShowInfo
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumSummary,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
            shape = RoundedCornerShape(14.dp),
            color = colors.surface,
            border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.55f)),
            shadowElevation = 2.dp
        ) {
            SonoraArtwork(
                model = album.artworkUri,
                contentDescription = album.title,
                downsamplePx = 320,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = Formatters.formatSmartTitle(album.title),
            style = MaterialTheme.typography.titleSmall.copy(
                color = colors.textPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(1.dp))
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall.copy(
                color = colors.accentBlue,
                fontSize = 11.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AlbumListRow(
    album: AlbumSummary,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SonoraArtwork(
                model = album.artworkUri,
                contentDescription = album.title,
                modifier = Modifier.size(54.dp),
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    Formatters.formatSmartTitle(album.title),
                    style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    album.artist,
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.accentBlue),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                "${album.trackCount} tracks",
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
            )
        }
    }
}

@Composable
fun SongListRow(
    song: MediaItemModel,
    onClick: () -> Unit,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null
) {
    val colors = SonoraTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val formatShort = Formatters.formatShortBadge(song.mimeType, song.sampleRate)
    val hasActions = onPlayNext != null || onAddToQueue != null || onToggleFavorite != null || onAddToPlaylist != null || onShowInfo != null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = if (hasActions) 2.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SonoraArtwork(
                model = song.artworkUri,
                contentDescription = song.album,
                modifier = Modifier.size(50.dp),
                cornerRadius = 11.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    Formatters.formatSmartTitle(song.title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "${song.artist} · $formatShort",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                Formatters.formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
            )
            if (hasActions) {
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    SongActionMenu(
                        expanded = menuExpanded,
                        isFavorite = song.isFavorite,
                        onDismiss = { menuExpanded = false },
                        onPlayNow = onClick,
                        onPlayNext = { onPlayNext?.invoke() },
                        onAddToQueue = { onAddToQueue?.invoke() },
                        onToggleFavorite = { onToggleFavorite?.invoke() },
                        onAddToPlaylist = { onAddToPlaylist?.invoke() },
                        onShowInfo = { onShowInfo?.invoke() }
                    )
                }
            }
        }
    }
}

@Composable
private fun SongActionMenu(
    expanded: Boolean,
    isFavorite: Boolean,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShowInfo: () -> Unit
) {
    val colors = SonoraTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.elevated
    ) {
        DropdownMenuItem(
            text = { Text("Play Now", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accent) },
            onClick = { onDismiss(); onPlayNow() }
        )
        DropdownMenuItem(
            text = { Text("Play Next", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onPlayNext() }
        )
        DropdownMenuItem(
            text = { Text("Add to Queue", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onAddToQueue() }
        )
        DropdownMenuItem(
            text = { Text(if (isFavorite) "Remove Favorite" else "Favorite", color = colors.textPrimary) },
            leadingIcon = {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = if (isFavorite) colors.error else colors.textSecondary
                )
            },
            onClick = { onDismiss(); onToggleFavorite() }
        )
        DropdownMenuItem(
            text = { Text("Add to Playlist", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onAddToPlaylist() }
        )
        DropdownMenuItem(
            text = { Text("Track Info", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onShowInfo() }
        )
    }
}

@Composable
private fun MusicInfoRow(label: String, value: String) {
    val colors = SonoraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyLibraryCard(
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onScanLibrary: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(colors.elevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasPermission) Icons.Rounded.LibraryMusic else Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (hasPermission) "No local audio files indexed" else "Local Media Access",
                    style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (hasPermission) {
                        "SONORA scanned MediaStore and found no audio tracks yet. Pick a folder with SAF or re-scan after adding music files."
                    } else {
                        "SONORA is 100% offline. Grant media access or choose a folder via Storage Access Framework to browse and play your local library."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = if (hasPermission) onScanLibrary else onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("library_primary_action"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = onAccent
                    )
                ) {
                    Icon(
                        imageVector = if (hasPermission) Icons.Rounded.Refresh else Icons.Rounded.LockOpen,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (hasPermission) "Scan Device Media" else "Grant Media Access", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onPickSafFolder,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_saf_folder_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Pick Folder", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenPlayer,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_player_view_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Open Player", maxLines = 1)
                    }
                }
            }
        }
    }
}
