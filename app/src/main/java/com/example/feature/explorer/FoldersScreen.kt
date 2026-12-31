package com.example.feature.explorer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.FolderSortCategory
import com.example.core.domain.model.FolderSummary
import com.example.core.domain.model.LibraryCategory
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.feature.music.SonoraLibraryHeader
import com.example.feature.music.SonoraUnifiedPillStrip
import com.example.feature.music.UnifiedLibraryPill
import java.util.Locale

private enum class FolderFileSort(val label: String) {
    NAME("Name"),
    DATE_ADDED("Date Added"),
    DURATION("Duration"),
    SIZE("Size"),
    FORMAT("Format")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    folders: List<FolderSummary>,
    allMediaItems: List<MediaItemModel>,
    safTreeCount: Int,
    deviceUsedBytes: Long,
    deviceTotalBytes: Long,
    onAddSafFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onScanLibrary: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onExcludeFolder: (FolderSummary) -> Unit,
    onPlayAudioInFolder: (MediaItemModel, List<MediaItemModel>) -> Unit,
    onPlayAllInFolder: (List<MediaItemModel>, Boolean) -> Unit,
    onPlayVideo: (MediaItemModel) -> Unit,
    onSearchClick: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenVideos: () -> Unit = {},
    onOpenMusicCategory: (LibraryCategory) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary

    var selectedFolder by remember { mutableStateOf<FolderSummary?>(null) }
    var sort by remember { mutableStateOf(FolderSortCategory.NAME) }
    var sortAscending by remember { mutableStateOf(true) }
    var fileSort by remember { mutableStateOf(FolderFileSort.NAME) }
    var fileSortAsc by remember { mutableStateOf(true) }
    var propsTarget by remember { mutableStateOf<FolderSummary?>(null) }

    BackHandler(enabled = selectedFolder != null) {
        selectedFolder = null
    }

    val sortedFolders = remember(folders, sort, sortAscending) {
        val list = when (sort) {
            FolderSortCategory.NAME -> folders.sortedBy { it.name.lowercase(Locale.US) }
            FolderSortCategory.TOTAL_SIZE -> folders.sortedBy { it.totalSizeBytes }
            FolderSortCategory.ITEM_COUNT -> folders.sortedBy { it.itemCount }
            FolderSortCategory.DATE_MODIFIED -> folders.sortedBy { it.latestModifiedSec }
            FolderSortCategory.AUDIO_COUNT -> folders.sortedBy { it.audioCount }
            FolderSortCategory.VIDEO_COUNT -> folders.sortedBy { it.videoCount }
        }
        if (sortAscending) list else list.reversed()
    }

    val currentFolder = selectedFolder
    if (currentFolder != null) {
        val folderItems = remember(allMediaItems, currentFolder.path, fileSort, fileSortAsc) {
            val filtered = allMediaItems.filter { it.folderPath == currentFolder.path }
            val sorted = when (fileSort) {
                FolderFileSort.NAME -> filtered.sortedBy {
                    if (it.kind == MediaKind.VIDEO) Formatters.cleanVideoTitle(it.title.ifBlank { it.displayName }).lowercase(Locale.US)
                    else Formatters.formatSmartTitle(it.title).lowercase(Locale.US)
                }
                FolderFileSort.DATE_ADDED -> filtered.sortedBy { it.dateAddedSec }
                FolderFileSort.DURATION -> filtered.sortedBy { it.durationMs }
                FolderFileSort.SIZE -> filtered.sortedBy { it.sizeBytes }
                FolderFileSort.FORMAT -> filtered.sortedBy { Formatters.formatShortBadge(it.mimeType, it.sampleRate) }
            }
            if (fileSortAsc) sorted else sorted.reversed()
        }
        val folderAudioItems = remember(folderItems) {
            folderItems.filter { it.kind == MediaKind.AUDIO }
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
        ) {
            // Breadcrumb header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { selectedFolder = null },
                    modifier = Modifier.testTag("folder_contents_back")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to folders",
                        tint = colors.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentFolder.name,
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${folderItems.size} items · ${Formatters.formatFileSize(currentFolder.totalSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                        maxLines = 1
                    )
                }
                IconButton(onClick = { propsTarget = currentFolder }) {
                    Icon(Icons.Rounded.Info, contentDescription = "Folder info", tint = colors.textSecondary)
                }
            }

            // Play All / Shuffle scoped strictly to this folder's audio files
            if (folderAudioItems.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlayAllInFolder(folderAudioItems, false) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("folder_play_all_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = onAccent
                        )
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play All", fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onPlayAllInFolder(folderAudioItems, true) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("folder_shuffle_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle", maxLines = 1)
                    }
                }
            }

            // In-folder Sort Bar
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(FolderFileSort.entries, key = { it.name }) { opt ->
                    val selected = fileSort == opt
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                if (fileSort == opt) fileSortAsc = !fileSortAsc
                                else {
                                    fileSort = opt
                                    fileSortAsc = opt == FolderFileSort.NAME || opt == FolderFileSort.FORMAT
                                }
                            },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) colors.accent else colors.elevated,
                        border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = opt.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (selected) onAccent else colors.textPrimary,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                            if (selected) {
                                Icon(
                                    imageVector = if (fileSortAsc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                    contentDescription = null,
                                    tint = onAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (folderItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No indexed media files found in this folder.",
                        style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 164.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(folderItems, key = { it.id }) { item ->
                        val isVideo = item.kind == MediaKind.VIDEO
                        val title = if (isVideo) {
                            Formatters.cleanVideoTitle(item.title.ifBlank { item.displayName })
                        } else {
                            Formatters.formatSmartTitle(item.title)
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (isVideo) onPlayVideo(item)
                                    else onPlayAudioInFolder(item, folderAudioItems)
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SonoraArtwork(
                                    model = item.artworkUri,
                                    contentDescription = title,
                                    cornerRadius = 10.dp,
                                    fallbackRes = if (isVideo) R.drawable.sonora_video_poster_1797774662181 else R.drawable.sonora_ambient_art_1797774646560,
                                    modifier = Modifier.size(if (isVideo) 58.dp else 50.dp, 50.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = if (isVideo) colors.accentBlue else colors.accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = if (isVideo) {
                                                Formatters.formatFileSize(item.sizeBytes)
                                            } else {
                                                "${item.artist} · ${Formatters.formatShortBadge(item.mimeType, item.sampleRate)}"
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatDuration(item.durationMs),
                                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Root Folders Explorer View
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
                .statusBarsPadding()
        ) {
            SonoraLibraryHeader(
                title = "SONORA",
                showSortButton = false,
                onSearchClick = onSearchClick,
                onSettingsClick = onOpenSettings
            )
            SonoraUnifiedPillStrip(
                activePill = UnifiedLibraryPill.FOLDERS,
                onPillSelected = { pill ->
                    when (pill) {
                        UnifiedLibraryPill.VIDEOS -> onOpenVideos()
                        UnifiedLibraryPill.FOLDERS -> Unit
                        UnifiedLibraryPill.SONGS -> onOpenMusicCategory(LibraryCategory.SONGS)
                        UnifiedLibraryPill.PLAYLISTS -> onOpenMusicCategory(LibraryCategory.PLAYLISTS)
                        UnifiedLibraryPill.ARTISTS -> onOpenMusicCategory(LibraryCategory.ARTISTS)
                        UnifiedLibraryPill.ALBUMS -> onOpenMusicCategory(LibraryCategory.ALBUMS)
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Storage Explorer",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "SAF & MediaStore directories · $safTreeCount mounted",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (deviceTotalBytes > 0L) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.elevated,
                        border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "${Formatters.formatStorageCompact(deviceUsedBytes)} / ${Formatters.formatStorageCompact(deviceTotalBytes)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = colors.textPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }
                IconButton(onClick = onScanLibrary, modifier = Modifier.testTag("folders_rescan")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Rescan folders", tint = colors.accent)
                }
            }

            // Primary SAF actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddSafFolder,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("folders_add_saf"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = onAccent)
                ) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mount Folder", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenSingleFile,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("folders_open_file"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open File", maxLines = 1)
                }
            }

            // Quick Library Manager Tools (Playlists, History, Duplicates)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    AssistChip(
                        onClick = onOpenPlaylists,
                        label = { Text("Playlists & M3U") },
                        leadingIcon = { Icon(Icons.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenHistory,
                        label = { Text("History") },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
                item {
                    AssistChip(
                        onClick = onOpenDuplicates,
                        label = { Text("Duplicates") },
                        leadingIcon = { Icon(Icons.Rounded.FileCopy, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }

            // Sort Chips Row + Asc/Desc Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(FolderSortCategory.entries, key = { it.name }) { option ->
                        val selected = sort == option
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (sort == option) sortAscending = !sortAscending
                                else {
                                    sort = option
                                    sortAscending = option == FolderSortCategory.NAME
                                }
                            },
                            label = { Text(option.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.accent,
                                selectedLabelColor = onAccent
                            )
                        )
                    }
                }
                IconButton(
                    onClick = { sortAscending = !sortAscending },
                    modifier = Modifier.testTag("folders_sort_direction")
                ) {
                    Icon(
                        imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        contentDescription = if (sortAscending) "Sort ascending" else "Sort descending",
                        tint = colors.accentBlue
                    )
                }
            }

            Spacer(Modifier.height(4.dp))

            if (sortedFolders.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline)
                    ) {
                        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Rounded.FolderCopy, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(12.dp))
                            Text("No media folders indexed yet", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Mount any directory via Storage Access Framework — zero MANAGE_EXTERNAL_STORAGE required.",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 164.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(sortedFolders, key = { it.path }) { folder ->
                        FolderRowCard(
                            folder = folder,
                            onOpen = { selectedFolder = folder },
                            onPlayAll = {
                                val tracks = allMediaItems.filter { it.folderPath == folder.path && it.kind == MediaKind.AUDIO }
                                if (tracks.isNotEmpty()) onPlayAllInFolder(tracks, false)
                            },
                            onProperties = { propsTarget = folder },
                            onExclude = { onExcludeFolder(folder) }
                        )
                    }
                }
            }
        }
    }

    propsTarget?.let { folder ->
        ModalBottomSheet(
            onDismissRequest = { propsTarget = null },
            containerColor = colors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(folder.name, style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                Text("Location: ${folder.path}", style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
                Text("Total size: ${Formatters.formatFileSize(folder.totalSizeBytes)}", style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary))
                Text("Contents: ${folder.audioCount} audio · ${folder.videoCount} video", style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary))
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        onExcludeFolder(folder)
                        propsTarget = null
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Exclude Folder from Scans")
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderSummary,
    onOpen: () -> Unit,
    onPlayAll: () -> Unit,
    onProperties: () -> Unit,
    onExclude: () -> Unit
) {
    val colors = SonoraTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.6.dp, colors.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accentBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = colors.accentBlue,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FolderMetaPill(icon = Icons.Rounded.MusicNote, text = "${folder.audioCount}")
                    FolderMetaPill(icon = Icons.Rounded.Movie, text = "${folder.videoCount}")
                    FolderMetaPill(icon = Icons.Rounded.Storage, text = Formatters.formatFileSize(folder.totalSizeBytes))
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "Folder options", tint = colors.textSecondary)
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = colors.elevated
                ) {
                    DropdownMenuItem(
                        text = { Text("Open Folder", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accent) },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    if (folder.audioCount > 0) {
                        DropdownMenuItem(
                            text = { Text("Play All Audio", color = colors.textPrimary) },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.textSecondary) },
                            onClick = { menuExpanded = false; onPlayAll() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Properties", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.textSecondary) },
                        onClick = { menuExpanded = false; onProperties() }
                    )
                    DropdownMenuItem(
                        text = { Text("Exclude from Scans", color = colors.error) },
                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null, tint = colors.error) },
                        onClick = { menuExpanded = false; onExclude() }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderMetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    val colors = SonoraTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textSecondary,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = colors.textSecondary,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
}
