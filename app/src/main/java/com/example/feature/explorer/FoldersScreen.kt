package com.example.feature.explorer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.FolderSummary

private enum class FolderSort(val label: String) {
    NAME("Name"),
    SIZE("Size"),
    COUNT("Items")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    folders: List<FolderSummary>,
    safTreeCount: Int,
    onAddSafFolder: () -> Unit,
    onOpenSingleFile: () -> Unit,
    onScanLibrary: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onExcludeFolder: (FolderSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var sort by remember { mutableStateOf(FolderSort.NAME) }
    var propsTarget by remember { mutableStateOf<FolderSummary?>(null) }

    val sortedFolders = remember(folders, sort) {
        when (sort) {
            FolderSort.NAME -> folders.sortedBy { it.name.lowercase() }
            FolderSort.SIZE -> folders.sortedByDescending { it.totalSizeBytes }
            FolderSort.COUNT -> folders.sortedByDescending { it.itemCount }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Storage Explorer", style = MaterialTheme.typography.headlineLarge.copy(color = colors.textPrimary))
                Text(
                    "SAF & MediaStore directories · $safTreeCount mounted",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                )
            }
            IconButton(onClick = onScanLibrary, modifier = Modifier.testTag("folders_rescan")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan folders", tint = colors.accent)
            }
        }

        // Primary SAF actions
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onAddSafFolder,
                modifier = Modifier.weight(1f).height(48.dp).testTag("folders_add_saf"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color(0xFF140D2A))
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

        // Quick Library Manager Tools (Duplicates, History, Playlists)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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

        // Sort Chips
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Sort:", style = MaterialTheme.typography.labelMedium.copy(color = colors.textSecondary))
            FolderSort.entries.forEach { option ->
                FilterChip(
                    selected = sort == option,
                    onClick = { sort = option },
                    label = { Text(option.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accent,
                        selectedLabelColor = Color(0xFF140D2A)
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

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
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sortedFolders, key = { it.path }) { folder ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { propsTarget = folder }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.accentBlue, modifier = Modifier.size(34.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(folder.name, style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${folder.audioCount} audio · ${folder.videoCount} video · ${Formatters.formatFileSize(folder.totalSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                )
                            }
                            IconButton(onClick = { propsTarget = folder }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Folder properties", tint = colors.textSecondary)
                            }
                        }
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
