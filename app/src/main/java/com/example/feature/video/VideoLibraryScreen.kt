package com.example.feature.video

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.LibraryCategory
import com.example.core.domain.model.MediaItemModel
import com.example.feature.music.SonoraLibraryHeader
import com.example.feature.music.SonoraUnifiedPillStrip
import com.example.feature.music.UnifiedLibraryPill

@Composable
fun VideoLibraryScreen(
    videos: List<MediaItemModel>,
    hasPermission: Boolean,
    isScanning: Boolean,
    onVideoClick: (MediaItemModel) -> Unit,
    onOpenPortraitDemo: () -> Unit,
    onOpenLandscapeDemo: (MediaItemModel?) -> Unit,
    onPickVideoFile: () -> Unit,
    onRequestPermission: () -> Unit,
    onScanLibrary: () -> Unit,
    onSearchClick: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenMusicCategory: (LibraryCategory) -> Unit = {},
    onOpenFolders: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var folderGrouped by remember { mutableStateOf(false) }

    val foldersMap = remember(videos) {
        videos.groupBy { it.folderName.ifBlank { "Videos" } }
            .entries
            .sortedBy { it.key.lowercase() }
    }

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
            activePill = UnifiedLibraryPill.VIDEOS,
            onPillSelected = { pill ->
                when (pill) {
                    UnifiedLibraryPill.VIDEOS -> Unit
                    UnifiedLibraryPill.FOLDERS -> onOpenFolders()
                    UnifiedLibraryPill.SONGS -> onOpenMusicCategory(LibraryCategory.SONGS)
                    UnifiedLibraryPill.PLAYLISTS -> onOpenMusicCategory(LibraryCategory.PLAYLISTS)
                    UnifiedLibraryPill.ARTISTS -> onOpenMusicCategory(LibraryCategory.ARTISTS)
                    UnifiedLibraryPill.ALBUMS -> onOpenMusicCategory(LibraryCategory.ALBUMS)
                }
            }
        )

        // Sub-header: "$count videos" + folder toggle icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${videos.size} videos",
                style = MaterialTheme.typography.titleMedium.copy(
                    color = colors.textPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            )
            IconButton(
                onClick = { folderGrouped = !folderGrouped },
                modifier = Modifier.testTag("video_folder_toggle")
            ) {
                Icon(
                    imageVector = if (folderGrouped) Icons.Rounded.GridView else Icons.Outlined.Folder,
                    contentDescription = if (folderGrouped) "Grid view" else "Folder view",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        if (!hasPermission && videos.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Slideshow,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Allow local video access",
                    style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary, fontWeight = FontWeight.Bold)
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onRequestPermission, enabled = !isScanning) {
                        Text(if (isScanning) "Scanning..." else "Allow access")
                    }
                    OutlinedButton(onClick = onPickVideoFile) {
                        Text("Open file")
                    }
                }
            }
        } else if (videos.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = colors.textSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("No videos found", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = onScanLibrary) { Text("Scan storage") }
                    OutlinedButton(onClick = onPickVideoFile) { Text("Pick video") }
                }
            }
        } else if (folderGrouped) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(foldersMap, key = { it.key }) { (folderName, itemsInFolder) ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                itemsInFolder.firstOrNull()?.let(onVideoClick)
                            },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface.copy(alpha = 0.92f),
                        border = BorderStroke(0.65.dp, colors.outline.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Folder,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folderName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${itemsInFolder.size} videos",
                                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary
                            )
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                items(videos, key = { it.id }) { video ->
                    val resLabel = remember(video.width, video.height) {
                        val h = minOf(video.width, video.height).let { if (it > 0) it else video.height }
                        when {
                            h >= 2160 -> "4K"
                            h >= 1080 -> "1080P"
                            h >= 720 -> "720P"
                            h >= 480 -> "480P"
                            h > 0 -> "${h}P"
                            else -> "HD"
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onVideoClick(video) }
                            .testTag("video_card_${video.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface)
                        ) {
                            SonoraArtwork(
                                model = video.artworkUri ?: video.contentUri,
                                contentDescription = video.title,
                                downsamplePx = 360,
                                cornerRadius = 12.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = Formatters.cleanVideoTitle(video.title),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = colors.textPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$resLabel | ${Formatters.formatDuration(video.durationMs)}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = colors.textSecondary.copy(alpha = 0.8f),
                                fontSize = 12.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
