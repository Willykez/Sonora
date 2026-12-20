package com.example.feature.video

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.VideoFilterCategory
import com.example.core.domain.model.VideoSortCategory
import java.util.Locale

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
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val onAccent = MaterialTheme.colorScheme.onPrimary
    val context = LocalContext.current

    var filterCategory by remember { mutableStateOf(VideoFilterCategory.ALL) }
    var sortCategory by remember { mutableStateOf(VideoSortCategory.DATE_ADDED) }
    var sortAscending by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var localQuery by remember { mutableStateOf("") }
    var infoTarget by remember { mutableStateOf<MediaItemModel?>(null) }

    val filteredSortedVideos = remember(videos, filterCategory, sortCategory, sortAscending, localQuery) {
        val byCategory = videos.filter { video ->
            val combined = "${video.title} ${video.displayName} ${video.folderName}".lowercase(Locale.US)
            when (filterCategory) {
                VideoFilterCategory.ALL -> true
                VideoFilterCategory.SERIES -> {
                    Regex("""\bs\d{1,2}e\d{1,2}\b|\bepisode\b|\bep\.?\s*\d+\b|\bseason\b""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(combined)
                }
                VideoFilterCategory.AUDIOBOOKS -> {
                    combined.contains("audiobook") || combined.contains("podcast") || combined.contains("lecture") ||
                        combined.contains("book")
                }
                VideoFilterCategory.DOWNLOADED -> {
                    combined.contains("download") || combined.contains("telegram") || combined.contains("whatsapp") ||
                        combined.contains("browser")
                }
                VideoFilterCategory.MOVIES -> {
                    val isSeries = Regex("""\bs\d{1,2}e\d{1,2}\b|\bepisode\b|\bseason\b""", RegexOption.IGNORE_CASE)
                        .containsMatchIn(combined)
                    !isSeries && (video.durationMs >= 25L * 60L * 1000L || combined.contains("movie") || combined.contains("film"))
                }
            }
        }

        val byQuery = if (localQuery.isBlank()) byCategory else {
            val q = localQuery.trim().lowercase(Locale.US)
            byCategory.filter {
                Formatters.cleanVideoTitle(it.title.ifBlank { it.displayName }).lowercase(Locale.US).contains(q) ||
                    it.folderName.lowercase(Locale.US).contains(q)
            }
        }

        val sorted = when (sortCategory) {
            VideoSortCategory.NAME -> byQuery.sortedBy {
                Formatters.cleanVideoTitle(it.title.ifBlank { it.displayName }).lowercase(Locale.US)
            }
            VideoSortCategory.DATE_ADDED -> byQuery.sortedBy { it.dateAddedSec }
            VideoSortCategory.DURATION -> byQuery.sortedBy { it.durationMs }
            VideoSortCategory.FILE_SIZE -> byQuery.sortedBy { it.sizeBytes }
            VideoSortCategory.RESOLUTION -> byQuery.sortedBy { it.width.toLong() * it.height.toLong() }
            VideoSortCategory.FOLDER -> byQuery.sortedBy { it.folderName.lowercase(Locale.US) }
            VideoSortCategory.RECENTLY_WATCHED -> byQuery.sortedBy { it.lastPlayedAt }
        }
        if (sortAscending) sorted else sorted.reversed()
    }

    fun shareVideo(video: MediaItemModel) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = video.mimeType
            putExtra(Intent.EXTRA_STREAM, Uri.parse(video.contentUri))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share video")) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Clean Top Header: Videos + count | Search, Sort, Grid/List, Add Video File
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Videos",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "${filteredSortedVideos.size} of ${videos.size} videos",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                )
            }

            IconButton(
                onClick = { showSearch = !showSearch; if (!showSearch) localQuery = "" },
                modifier = Modifier.testTag("video_search_button")
            ) {
                Icon(
                    imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Search videos",
                    tint = colors.textPrimary
                )
            }

            Box {
                IconButton(
                    onClick = { showSortMenu = true },
                    modifier = Modifier.testTag("video_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Sort videos",
                        tint = colors.accentBlue
                    )
                }
                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { showSortMenu = false },
                    containerColor = colors.elevated
                ) {
                    VideoSortCategory.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = option.label,
                                    color = if (option == sortCategory) colors.accent else colors.textPrimary,
                                    fontWeight = if (option == sortCategory) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            trailingIcon = if (option == sortCategory) {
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
                                if (option == sortCategory) {
                                    sortAscending = !sortAscending
                                } else {
                                    sortCategory = option
                                    sortAscending = option == VideoSortCategory.NAME || option == VideoSortCategory.FOLDER
                                }
                                showSortMenu = false
                            }
                        )
                    }
                }
            }

            IconButton(
                onClick = { isGridView = !isGridView },
                modifier = Modifier.testTag("video_layout_toggle")
            ) {
                Icon(
                    imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                    contentDescription = "Toggle grid or list",
                    tint = colors.textPrimary
                )
            }

            IconButton(
                onClick = onPickVideoFile,
                modifier = Modifier.testTag("pick_video_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideoFile,
                    contentDescription = "Add or open local video",
                    tint = colors.accent
                )
            }
        }

        AnimatedVisibility(visible = showSearch) {
            OutlinedTextField(
                value = localQuery,
                onValueChange = { localQuery = it },
                placeholder = { Text("Filter videos by title or folder…", color = colors.textSecondary) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.textSecondary) },
                trailingIcon = if (localQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { localQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear filter")
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("video_filter_search_input")
            )
        }

        // Horizontal Filter Chips: All Videos | Series / Episodes | Movies | Audiobooks | Downloaded
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(VideoFilterCategory.entries, key = { it.name }) { cat ->
                val selected = cat == filterCategory
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { filterCategory = cat }
                        .testTag("video_filter_${cat.name.lowercase(Locale.US)}"),
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) colors.accent else colors.elevated,
                    border = BorderStroke(
                        0.75.dp,
                        if (selected) colors.accent else colors.outline.copy(alpha = 0.6f)
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cat.label,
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

        // Active Sort Status Indicator Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { sortAscending = !sortAscending }
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Sorted by ${sortCategory.label} ${if (sortAscending) "↑" else "↓"}",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.accentBlue, fontWeight = FontWeight.SemiBold)
                )
            }
        }

        AnimatedVisibility(visible = isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                color = colors.accent
            )
        }

        if (videos.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenPortraitDemo)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.sonora_video_poster_1797774662181),
                                contentDescription = "Video player showcase",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)))
                                    )
                            )
                            Text(
                                text = "Media3 Gesture Video Player",
                                style = MaterialTheme.typography.titleLarge.copy(color = Color.White),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(16.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenPortraitDemo,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = onAccent)
                            ) {
                                Text("Open Player", fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenLandscapeDemo(null) },
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Fullscreen", maxLines = 1)
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (hasPermission) "No local videos found" else "Grant media access",
                            style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary)
                        )
                        Text(
                            text = "Open any MP4, MKV, WebM, MOV, or 3GP file from your device or scan MediaStore.",
                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = if (hasPermission) onScanLibrary else onRequestPermission,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = onAccent),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(if (hasPermission) "Re-scan" else "Grant Access")
                            }
                            OutlinedButton(
                                onClick = onPickVideoFile,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Open File")
                            }
                        }
                    }
                }
            }
        } else if (filteredSortedVideos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.MovieFilter, contentDescription = null, tint = colors.accent, modifier = Modifier.size(34.dp))
                        Text("No matching videos", style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary))
                        TextButton(onClick = { filterCategory = VideoFilterCategory.ALL; localQuery = "" }) {
                            Text("Show All Videos", color = colors.accent)
                        }
                    }
                }
            }
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredSortedVideos, key = { it.id }) { video ->
                    VideoGridCard(
                        video = video,
                        onPlay = { onVideoClick(video) },
                        onPlayFullscreen = { onOpenLandscapeDemo(video) },
                        onShare = { shareVideo(video) },
                        onShowInfo = { infoTarget = video }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 164.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredSortedVideos, key = { it.id }) { video ->
                    VideoListRow(
                        video = video,
                        onPlay = { onVideoClick(video) },
                        onPlayFullscreen = { onOpenLandscapeDemo(video) },
                        onShare = { shareVideo(video) },
                        onShowInfo = { infoTarget = video }
                    )
                }
            }
        }
    }

    infoTarget?.let { video ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            containerColor = colors.elevated,
            title = { Text(Formatters.cleanVideoTitle(video.title.ifBlank { video.displayName }), color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    VideoInfoRow("File", video.displayName)
                    VideoInfoRow("Folder", video.folderName)
                    VideoInfoRow("Duration", Formatters.formatDuration(video.durationMs))
                    VideoInfoRow("Size", Formatters.formatFileSize(video.sizeBytes))
                    VideoInfoRow(
                        "Resolution",
                        if (video.width > 0 && video.height > 0) "${video.width} × ${video.height}" else "—"
                    )
                    VideoInfoRow("MIME", video.mimeType)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text("Close", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun VideoGridCard(
    video: MediaItemModel,
    onPlay: () -> Unit,
    onPlayFullscreen: () -> Unit,
    onShare: () -> Unit,
    onShowInfo: () -> Unit
) {
    val colors = SonoraTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val cleanTitle = remember(video.title, video.displayName) {
        Formatters.cleanVideoTitle(video.title.ifBlank { video.displayName })
    }
    val progress = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
        ) {
            SonoraArtwork(
                model = video.artworkUri,
                contentDescription = cleanTitle,
                cornerRadius = 14.dp,
                fallbackRes = R.drawable.sonora_video_poster_1797774662181,
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = if (progress > 0f) 10.dp else 7.dp, end = 7.dp),
                shape = RoundedCornerShape(7.dp),
                color = Color.Black.copy(alpha = 0.72f)
            ) {
                Text(
                    text = Formatters.formatDuration(video.durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontSize = 10.5.sp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            if (progress > 0f) {
                LinearProgressIndicator(
                    progress = { progress },
                    color = colors.accent,
                    trackColor = Color.White.copy(alpha = 0.28f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cleanTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${video.folderName} · ${Formatters.formatFileSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary, fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Video options",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                VideoActionMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onPlay = onPlay,
                    onPlayFullscreen = onPlayFullscreen,
                    onShare = onShare,
                    onShowInfo = onShowInfo
                )
            }
        }
    }
}

@Composable
private fun VideoListRow(
    video: MediaItemModel,
    onPlay: () -> Unit,
    onPlayFullscreen: () -> Unit,
    onShare: () -> Unit,
    onShowInfo: () -> Unit
) {
    val colors = SonoraTheme.colors
    var menuExpanded by remember { mutableStateOf(false) }
    val cleanTitle = remember(video.title, video.displayName) {
        Formatters.cleanVideoTitle(video.title.ifBlank { video.displayName })
    }
    val progress = if (video.durationMs > 0L && video.lastPositionMs > 0L) {
        (video.lastPositionMs.toFloat() / video.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                SonoraArtwork(
                    model = video.artworkUri,
                    contentDescription = cleanTitle,
                    cornerRadius = 10.dp,
                    fallbackRes = R.drawable.sonora_video_poster_1797774662181,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp),
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f)
                ) {
                    Text(
                        text = Formatters.formatDuration(video.durationMs),
                        style = MaterialTheme.typography.labelSmall.copy(color = Color.White, fontSize = 10.sp),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
                if (progress > 0f) {
                    LinearProgressIndicator(
                        progress = { progress },
                        color = colors.accent,
                        trackColor = Color.White.copy(alpha = 0.28f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cleanTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${video.folderName} · ${Formatters.formatFileSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (video.width > 0 && video.height > 0) {
                    Text(
                        text = "${video.width}×${video.height}",
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.accentBlue)
                    )
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Video options",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                VideoActionMenu(
                    expanded = menuExpanded,
                    onDismiss = { menuExpanded = false },
                    onPlay = onPlay,
                    onPlayFullscreen = onPlayFullscreen,
                    onShare = onShare,
                    onShowInfo = onShowInfo
                )
            }
        }
    }
}

@Composable
private fun VideoActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onPlayFullscreen: () -> Unit,
    onShare: () -> Unit,
    onShowInfo: () -> Unit
) {
    val colors = SonoraTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = colors.elevated
    ) {
        DropdownMenuItem(
            text = { Text("Play", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.accent) },
            onClick = { onDismiss(); onPlay() }
        )
        DropdownMenuItem(
            text = { Text("Play Fullscreen", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onPlayFullscreen() }
        )
        DropdownMenuItem(
            text = { Text("Share", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onShare() }
        )
        DropdownMenuItem(
            text = { Text("Video Info", color = colors.textPrimary) },
            leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = colors.textSecondary) },
            onClick = { onDismiss(); onShowInfo() }
        )
    }
}

@Composable
private fun VideoInfoRow(label: String, value: String) {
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
