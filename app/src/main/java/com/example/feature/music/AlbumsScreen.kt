package com.example.feature.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.AudioQualityBadge
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.*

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
    onSongClick: (MediaItemModel) -> Unit,
    onOpenPlayer: () -> Unit,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onScanLibrary: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var dropdownExpanded by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }

    val sortedAlbums = remember(albums, sortOrder) {
        when (sortOrder) {
            SortOrder.AZ -> albums.sortedBy { it.title.lowercase() }
            SortOrder.ZA -> albums.sortedByDescending { it.title.lowercase() }
            SortOrder.RECENT -> albums.sortedByDescending { it.id }
            SortOrder.DURATION -> albums.sortedByDescending { it.trackCount }
        }
    }

    val sortedSongs = remember(songs, sortOrder) {
        when (sortOrder) {
            SortOrder.AZ -> songs.sortedBy { it.title.lowercase() }
            SortOrder.ZA -> songs.sortedByDescending { it.title.lowercase() }
            SortOrder.RECENT -> songs.sortedByDescending { it.dateAddedSec }
            SortOrder.DURATION -> songs.sortedByDescending { it.durationMs }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Showcase Top Bar: Rounded Pill Category Dropdown + Search + List/Grid toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { dropdownExpanded = true }
                        .testTag("category_dropdown_button"),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.elevated,
                    border = BorderStroke(0.75.dp, colors.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF38BDF8), colors.accent))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = Color(0xFF0A0D14),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                letterSpacing = 0.8.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Select category",
                            tint = colors.textSecondary
                        )
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    containerColor = colors.elevated
                ) {
                    LibraryCategory.entries.forEach { entry ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = entry.label,
                                    color = if (entry == category) colors.accent else colors.textPrimary,
                                    fontWeight = if (entry == category) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (entry) {
                                        LibraryCategory.SONGS -> Icons.Rounded.MusicNote
                                        LibraryCategory.ALBUMS -> Icons.Rounded.Album
                                        LibraryCategory.ARTISTS -> Icons.Rounded.Person
                                        LibraryCategory.GENRES -> Icons.Rounded.Category
                                        LibraryCategory.PLAYLISTS -> Icons.Rounded.QueueMusic
                                        LibraryCategory.FOLDERS -> Icons.Rounded.Folder
                                    },
                                    contentDescription = null,
                                    tint = if (entry == category) colors.accent else colors.textSecondary
                                )
                            },
                            onClick = {
                                dropdownExpanded = false
                                onCategoryChange(entry)
                            }
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(onClick = onSearchClick)
                    .testTag("music_search_button"),
                shape = RoundedCornerShape(15.dp),
                color = colors.elevated,
                border = BorderStroke(0.75.dp, colors.outline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search library",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .clickable(onClick = onToggleGridView)
                    .testTag("music_layout_button"),
                shape = RoundedCornerShape(15.dp),
                color = colors.elevated,
                border = BorderStroke(0.75.dp, colors.outline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                        contentDescription = "Toggle list or grid view",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // Sub-header row: Sort toggle (A-Z) on left, GRID (3) on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleSort)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("music_sort_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort order",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = sortOrder.label,
                    style = MaterialTheme.typography.labelLarge.copy(color = colors.accentBlue)
                )
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCycleColumns)
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("music_grid_columns_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.ViewList,
                    contentDescription = "Grid density",
                    tint = colors.accentBlue,
                    modifier = Modifier.size(17.dp)
                )
                Text(
                    text = if (isGridView) "GRID ($gridColumns)" else "LIST",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = colors.accentBlue,
                        letterSpacing = 0.5.sp
                    )
                )
            }
        }

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = colors.accent,
                trackColor = colors.elevated
            )
        }

        val isEmpty = when (category) {
            LibraryCategory.ALBUMS -> sortedAlbums.isEmpty()
            LibraryCategory.SONGS, LibraryCategory.GENRES -> sortedSongs.isEmpty()
            LibraryCategory.ARTISTS -> artists.isEmpty()
            LibraryCategory.FOLDERS -> folders.isEmpty()
            LibraryCategory.PLAYLISTS -> false
        }

        if (isEmpty) {
            EmptyLibraryCard(
                hasPermission = hasPermission,
                onRequestPermission = onRequestPermission,
                onPickSafFolder = onPickSafFolder,
                onScanLibrary = onScanLibrary,
                onOpenPlayer = onOpenPlayer
            )
        } else {
            when (category) {
                LibraryCategory.ALBUMS -> {
                    if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns.coerceIn(2, 4)),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 152.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 152.dp),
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

                LibraryCategory.SONGS, LibraryCategory.GENRES -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(sortedSongs, key = { it.id }) { song ->
                            SongListRow(song = song, onClick = { onSongClick(song) })
                        }
                    }
                }

                LibraryCategory.ARTISTS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(artists, key = { it.name }) { artist ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                modifier = Modifier.fillMaxWidth()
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
                                            text = artist.name,
                                            style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${artist.albumCount} albums · ${artist.trackCount} tracks",
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryCategory.PLAYLISTS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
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
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.accent)
                                Spacer(Modifier.width(8.dp))
                                Text("New Local Playlist", color = colors.accent)
                            }
                        }
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.elevated),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(pl.name, style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                                        Text("${pl.itemCount} items", style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryCategory.FOLDERS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(folders, key = { it.path }) { folder ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(folder.name, style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${folder.audioCount} audio · ${folder.videoCount} video · ${Formatters.formatFileSize(folder.totalSizeBytes)}",
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                        )
                                    }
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
                    onCreatePlaylist(name)
                    showCreatePlaylistDialog = false
                }) { Text("Create", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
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
            text = album.title,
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
        color = colors.surface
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
                Text(album.title, style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(album.artist, style = MaterialTheme.typography.bodySmall.copy(color = colors.accentBlue), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("${album.trackCount} tracks", style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary))
        }
    }
}

@Composable
fun SongListRow(
    song: MediaItemModel,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SonoraArtwork(
                model = song.artworkUri,
                contentDescription = song.album,
                modifier = Modifier.size(48.dp),
                cornerRadius = 10.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        song.artist,
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    AudioQualityBadge(Formatters.formatShortBadge(song.mimeType, song.sampleRate))
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                Formatters.formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
            )
        }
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
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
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
                        contentColor = Color(0xFF140E2A)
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
