package com.example.feature.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.*
import com.example.feature.player.MiniPlayingEqualizerOverlay
import com.example.feature.player.TrackMetadataBadge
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
    activeTrackId: Long? = null,
    isTrackPlaying: Boolean = false,
    lyricsMediaIds: Set<Long> = emptySet(),
    onCategoryChange: (LibraryCategory) -> Unit,
    onCycleSort: () -> Unit,
    onToggleGridView: () -> Unit,
    onCycleColumns: () -> Unit,
    onSearchClick: () -> Unit,
    onAlbumClick: (AlbumSummary) -> Unit,
    onArtistClick: (ArtistSummary) -> Unit = {},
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
    onOpenVideos: () -> Unit = {},
    onOpenFolders: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var activePill by remember(category) {
        mutableStateOf(
            when (category) {
                LibraryCategory.PLAYLISTS -> UnifiedLibraryPill.PLAYLISTS
                LibraryCategory.ARTISTS -> UnifiedLibraryPill.ARTISTS
                LibraryCategory.ALBUMS -> UnifiedLibraryPill.ALBUMS
                LibraryCategory.FOLDERS -> UnifiedLibraryPill.FOLDERS
                else -> UnifiedLibraryPill.SONGS
            }
        )
    }
    var musicSort by remember { mutableStateOf(MusicSortCategory.DATE_ADDED) }
    var sortAscending by remember { mutableStateOf(false) }
    var showSortSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val sortedSongs = remember(songs, musicSort, sortAscending) {
        val base = when (musicSort) {
            MusicSortCategory.DATE_ADDED -> songs.sortedByDescending { it.dateAddedSec }
            MusicSortCategory.MOST_PLAYED -> songs.sortedByDescending { it.playCount }
            MusicSortCategory.NAME -> songs.sortedBy { Formatters.formatSmartTitle(it.title).lowercase(Locale.US) }
            MusicSortCategory.ARTIST -> songs.sortedBy { it.artist.lowercase(Locale.US) }
            MusicSortCategory.DURATION -> songs.sortedByDescending { it.durationMs }
            else -> songs.sortedBy { it.title.lowercase(Locale.US) }
        }
        if (sortAscending && (musicSort == MusicSortCategory.DATE_ADDED || musicSort == MusicSortCategory.MOST_PLAYED || musicSort == MusicSortCategory.DURATION)) {
            base.reversed()
        } else if (!sortAscending && (musicSort == MusicSortCategory.NAME || musicSort == MusicSortCategory.ARTIST)) {
            base.reversed()
        } else base
    }

    val likedSongs = remember(songs) { songs.filter { it.isFavorite } }
    val recentSongs = remember(songs) { songs.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt } }
    val mostPlayedSongs = remember(songs) { songs.filter { it.playCount > 0 }.sortedByDescending { it.playCount } }
    val lyricsSongs = remember(songs, lyricsMediaIds) { songs.filter { it.id in lyricsMediaIds } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            SonoraLibraryHeader(
                title = "SONORA",
                showSortButton = activePill == UnifiedLibraryPill.SONGS,
                onSearchClick = onSearchClick,
                onSortClick = { showSortSheet = true },
                onSettingsClick = onOpenSettings
            )

            SonoraUnifiedPillStrip(
                activePill = activePill,
                onPillSelected = { pill ->
                    when (pill) {
                        UnifiedLibraryPill.VIDEOS -> onOpenVideos()
                        UnifiedLibraryPill.FOLDERS -> onOpenFolders()
                        UnifiedLibraryPill.SONGS -> {
                            activePill = pill
                            onCategoryChange(LibraryCategory.SONGS)
                        }
                        UnifiedLibraryPill.PLAYLISTS -> {
                            activePill = pill
                            onCategoryChange(LibraryCategory.PLAYLISTS)
                        }
                        UnifiedLibraryPill.ARTISTS -> {
                            activePill = pill
                            onCategoryChange(LibraryCategory.ARTISTS)
                        }
                        UnifiedLibraryPill.ALBUMS -> {
                            activePill = pill
                            onCategoryChange(LibraryCategory.ALBUMS)
                        }
                    }
                }
            )

            if (!hasPermission && songs.isEmpty()) {
                LibraryPermissionBanner(
                    isScanning = isScanning,
                    onRequestPermission = onRequestPermission,
                    onPickSafFolder = onPickSafFolder
                )
            } else {
                when (activePill) {
                    UnifiedLibraryPill.SONGS -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(top = 6.dp, bottom = 148.dp)
                        ) {
                            if (sortedSongs.isEmpty()) {
                                item {
                                    EmptyLibraryHint(
                                        icon = Icons.Rounded.MusicNote,
                                        title = "No songs indexed yet",
                                        actionLabel = if (isScanning) "Scanning..." else "Scan storage",
                                        onAction = onScanLibrary
                                    )
                                }
                            } else {
                                items(sortedSongs, key = { it.id }) { song ->
                                    CleanSongRow(
                                        song = song,
                                        isActive = song.id == activeTrackId,
                                        isPlaying = song.id == activeTrackId && isTrackPlaying,
                                        hasLyrics = song.id in lyricsMediaIds,
                                        onClick = { onSongClick(song, sortedSongs) }
                                    )
                                }
                            }
                        }
                    }

                    UnifiedLibraryPill.PLAYLISTS -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 148.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(60.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { showCreatePlaylistDialog = true }
                                        .testTag("new_playlist_button"),
                                    shape = RoundedCornerShape(18.dp),
                                    color = colors.surface.copy(alpha = 0.94f),
                                    border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.35f))
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = colors.textPrimary,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "New playlist",
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                color = colors.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 15.5.sp
                                            )
                                        )
                                    }
                                }
                            }

                            item {
                                RichCollectionCard(
                                    title = "Liked songs",
                                    count = likedSongs.size,
                                    leadingIcon = Icons.Outlined.FavoriteBorder,
                                    artworkUri = likedSongs.firstOrNull()?.artworkUri,
                                    previewTitles = likedSongs.take(2).map { it.title },
                                    circularArtwork = false,
                                    onClick = {
                                        if (likedSongs.isNotEmpty()) onSongClick(likedSongs.first(), likedSongs)
                                    }
                                )
                            }
                            item {
                                RichCollectionCard(
                                    title = "Recently played",
                                    count = recentSongs.size,
                                    leadingIcon = Icons.Outlined.History,
                                    artworkUri = recentSongs.firstOrNull()?.artworkUri,
                                    previewTitles = recentSongs.take(2).map { it.title },
                                    circularArtwork = false,
                                    onClick = {
                                        if (recentSongs.isNotEmpty()) onSongClick(recentSongs.first(), recentSongs)
                                    }
                                )
                            }
                            item {
                                RichCollectionCard(
                                    title = "Most played",
                                    count = mostPlayedSongs.size,
                                    leadingIcon = Icons.Outlined.LocalFireDepartment,
                                    artworkUri = mostPlayedSongs.firstOrNull()?.artworkUri,
                                    previewTitles = mostPlayedSongs.take(2).map { it.title },
                                    circularArtwork = false,
                                    onClick = {
                                        if (mostPlayedSongs.isNotEmpty()) onSongClick(mostPlayedSongs.first(), mostPlayedSongs)
                                    }
                                )
                            }
                            item {
                                RichCollectionCard(
                                    title = "With Lyrics",
                                    count = lyricsSongs.size,
                                    leadingIcon = Icons.Outlined.Lyrics,
                                    artworkUri = lyricsSongs.firstOrNull()?.artworkUri,
                                    previewTitles = lyricsSongs.take(2).map { it.title },
                                    circularArtwork = false,
                                    onClick = {
                                        if (lyricsSongs.isNotEmpty()) onSongClick(lyricsSongs.first(), lyricsSongs)
                                    }
                                )
                            }

                            items(playlists, key = { it.id }) { pl ->
                                RichCollectionCard(
                                    title = pl.name,
                                    count = pl.itemCount,
                                    leadingIcon = Icons.Rounded.QueueMusic,
                                    artworkUri = pl.artworkUri,
                                    previewTitles = pl.previewTrackTitles,
                                    circularArtwork = false,
                                    onClick = { onPlayPlaylist(pl.id) }
                                )
                            }
                        }
                    }

                    UnifiedLibraryPill.ARTISTS -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 148.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(artists, key = { it.name }) { artist ->
                                val artistSongs = remember(songs, artist.name) {
                                    songs.filter { it.artist == artist.name }
                                }
                                RichCollectionCard(
                                    title = artist.name,
                                    count = artist.trackCount,
                                    leadingIcon = null,
                                    artworkUri = artist.artworkUri,
                                    previewTitles = artist.previewTrackTitles.ifEmpty {
                                        artistSongs.take(2).map { it.title }
                                    },
                                    circularArtwork = true,
                                    onClick = {
                                        if (artistSongs.isNotEmpty()) onSongClick(artistSongs.first(), artistSongs)
                                        else onArtistClick(artist)
                                    }
                                )
                            }
                        }
                    }

                    UnifiedLibraryPill.ALBUMS -> {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 148.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(albums, key = { "${it.id}_${it.title}_${it.artist}" }) { album ->
                                val albumSongs = remember(songs, album.title, album.artist) {
                                    songs.filter { it.album == album.title && it.artist == album.artist }
                                }
                                RichCollectionCard(
                                    title = album.title,
                                    count = album.trackCount,
                                    leadingIcon = null,
                                    artworkUri = album.artworkUri,
                                    previewTitles = album.previewTrackTitles.ifEmpty {
                                        albumSongs.take(2).map { it.title }
                                    },
                                    circularArtwork = true,
                                    insetDiscArtwork = true,
                                    onClick = {
                                        if (albumSongs.isNotEmpty()) onSongClick(albumSongs.first(), albumSongs)
                                        else onAlbumClick(album)
                                    }
                                )
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }

        if (showSortSheet) {
            SongsSortBottomSheet(
                activeSort = musicSort,
                ascending = sortAscending,
                onSelectSort = { chosen ->
                    if (musicSort == chosen) {
                        sortAscending = !sortAscending
                    } else {
                        musicSort = chosen
                        sortAscending = chosen == MusicSortCategory.NAME || chosen == MusicSortCategory.ARTIST
                    }
                },
                onDismiss = { showSortSheet = false }
            )
        }
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = newPlaylistName.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreatePlaylist(trimmed)
                        newPlaylistName = ""
                    }
                    showCreatePlaylistDialog = false
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CleanSongRow(
    song: MediaItemModel,
    isActive: Boolean,
    isPlaying: Boolean,
    hasLyrics: Boolean,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    val activeBlue = Color(0xFF2E80FF)
    val isMv = song.kind == MediaKind.VIDEO

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("song_row_${song.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surface)
        ) {
            SonoraArtwork(
                model = song.artworkUri,
                contentDescription = song.album,
                downsamplePx = 160,
                cornerRadius = 10.dp,
                showMusicNoteWhenNull = true,
                modifier = Modifier.fillMaxSize()
            )
            if (isActive) {
                MiniPlayingEqualizerOverlay(
                    isPlaying = isPlaying,
                    barColor = Color.White,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = Formatters.formatSmartTitle(song.title),
                style = MaterialTheme.typography.titleSmall.copy(
                    color = if (isActive) activeBlue else colors.textPrimary,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = 15.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (isMv) {
                    TrackMetadataBadge(
                        label = "MV",
                        borderColor = colors.textSecondary.copy(alpha = 0.42f),
                        textColor = colors.textSecondary
                    )
                }
                if (hasLyrics) {
                    TrackMetadataBadge(
                        label = "LYRICS",
                        borderColor = colors.textSecondary.copy(alpha = 0.42f),
                        textColor = colors.textSecondary
                    )
                }
                Text(
                    text = "${song.artist} - ${song.album}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = colors.textSecondary.copy(alpha = 0.85f),
                        fontSize = 12.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RichCollectionCard(
    title: String,
    count: Int,
    leadingIcon: ImageVector?,
    artworkUri: String?,
    previewTitles: List<String>,
    circularArtwork: Boolean,
    insetDiscArtwork: Boolean = false,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = colors.surface.copy(alpha = 0.92f),
        border = BorderStroke(0.65.dp, colors.outline.copy(alpha = 0.32f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (insetDiscArtwork) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.elevated.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    SonoraArtwork(
                        model = artworkUri,
                        contentDescription = title,
                        downsamplePx = 240,
                        cornerRadius = 999.dp,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                    )
                }
            } else if (circularArtwork) {
                SonoraArtwork(
                    model = artworkUri,
                    contentDescription = title,
                    downsamplePx = 240,
                    cornerRadius = 999.dp,
                    modifier = Modifier
                        .size(82.dp)
                        .clip(CircleShape)
                )
            } else {
                SonoraArtwork(
                    model = artworkUri,
                    contentDescription = title,
                    downsamplePx = 240,
                    cornerRadius = 14.dp,
                    modifier = Modifier.size(82.dp)
                )
            }

            Spacer(Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leadingIcon != null) {
                        Icon(
                            imageVector = leadingIcon,
                            contentDescription = null,
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    )
                }
                if (previewTitles.isEmpty()) {
                    Text(
                        text = if (count == 0) "Empty" else "$count tracks",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = colors.textSecondary.copy(alpha = 0.72f),
                            fontSize = 12.5.sp
                        )
                    )
                } else {
                    previewTitles.take(2).forEach { songTitle ->
                        PreviewTrackLine(title = Formatters.formatSmartTitle(songTitle))
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPermissionBanner(
    isScanning: Boolean,
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit
) {
    val colors = SonoraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.LibraryMusic,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(48.dp)
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Grant media access",
            style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "SONORA plays local audio and video files directly from your device — 100% offline.",
            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary)
        )
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onRequestPermission, enabled = !isScanning) {
                Text(if (isScanning) "Scanning..." else "Allow access")
            }
            OutlinedButton(onClick = onPickSafFolder) {
                Text("Add folder")
            }
        }
    }
}

@Composable
private fun EmptyLibraryHint(
    icon: ImageVector,
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    val colors = SonoraTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.5f),
            modifier = Modifier.size(44.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
        Spacer(Modifier.height(14.dp))
        FilledTonalButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
