package com.example.feature.music

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Slideshow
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
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MusicSortCategory
import com.example.feature.player.ChevronDismissHandle

enum class UnifiedLibraryPill(val label: String, val tag: String) {
    VIDEOS("Videos", "pill_videos"),
    SONGS("Songs", "pill_songs"),
    PLAYLISTS("Playlists", "pill_playlists"),
    FOLDERS("Folders", "pill_folders"),
    ARTISTS("Artists", "pill_artists"),
    ALBUMS("Albums", "pill_albums")
}

@Composable
fun SonoraLibraryHeader(
    title: String = "SONORA",
    showSortButton: Boolean = true,
    onSearchClick: () -> Unit,
    onSortClick: () -> Unit = {},
    onSettingsClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                color = colors.textPrimary,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp,
                fontSize = 23.sp
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        IconButton(
            onClick = onSearchClick,
            modifier = Modifier.testTag("library_header_search")
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search library",
                tint = colors.textPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
        if (showSortButton) {
            IconButton(
                onClick = onSortClick,
                modifier = Modifier.testTag("library_header_sort")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sort,
                    contentDescription = "Sort options",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }
        }
        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier.testTag("library_header_settings")
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "Settings",
                tint = colors.textPrimary,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
fun SonoraUnifiedPillStrip(
    activePill: UnifiedLibraryPill,
    onPillSelected: (UnifiedLibraryPill) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val activeBg = Color(0xFF1E6EF4)

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = UnifiedLibraryPill.VIDEOS.name) {
            val selected = activePill == UnifiedLibraryPill.VIDEOS
            Surface(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onPillSelected(UnifiedLibraryPill.VIDEOS) }
                    .testTag(UnifiedLibraryPill.VIDEOS.tag),
                shape = RoundedCornerShape(999.dp),
                color = if (selected) activeBg else colors.surface.copy(alpha = 0.9f),
                border = BorderStroke(
                    0.75.dp,
                    if (selected) Color.Transparent else colors.outline.copy(alpha = 0.45f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Slideshow,
                        contentDescription = null,
                        tint = if (selected) Color.White else colors.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = UnifiedLibraryPill.VIDEOS.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (selected) Color.White else colors.textPrimary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.5.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        item(key = "pill_divider") {
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(22.dp)
                    .background(colors.outline.copy(alpha = 0.55f))
            )
        }

        val musicPills = listOf(
            UnifiedLibraryPill.SONGS,
            UnifiedLibraryPill.PLAYLISTS,
            UnifiedLibraryPill.FOLDERS,
            UnifiedLibraryPill.ARTISTS,
            UnifiedLibraryPill.ALBUMS
        )
        musicPills.forEach { pill ->
            item(key = pill.name) {
                val selected = activePill == pill
                Surface(
                    modifier = Modifier
                        .height(38.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onPillSelected(pill) }
                        .testTag(pill.tag),
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) activeBg else colors.surface.copy(alpha = 0.9f),
                    border = BorderStroke(
                        0.75.dp,
                        if (selected) Color.Transparent else colors.outline.copy(alpha = 0.45f)
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 15.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = pill.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) Color.White else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 13.5.sp
                            ),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PreviewTrackLine(
    title: String,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = colors.textSecondary.copy(alpha = 0.72f),
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodySmall.copy(
                color = colors.textSecondary.copy(alpha = 0.85f),
                fontSize = 13.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SongsSortBottomSheet(
    activeSort: MusicSortCategory,
    ascending: Boolean,
    onSelectSort: (MusicSortCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = SonoraTheme.colors
    val activeBlue = Color(0xFF2E80FF)
    val options = listOf(
        MusicSortCategory.DATE_ADDED to "Newest",
        MusicSortCategory.MOST_PLAYED to "Most played",
        MusicSortCategory.NAME to "A to Z",
        MusicSortCategory.ARTIST to "Artist",
        MusicSortCategory.DURATION to "Longest duration"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = colors.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                ChevronDismissHandle(
                    onClick = onDismiss,
                    color = colors.textSecondary.copy(alpha = 0.35f)
                )
                Text(
                    text = "Songs sort",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp)
                )
                options.forEach { (sort, label) ->
                    val selected = activeSort == sort
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectSort(sort)
                                onDismiss()
                            }
                            .padding(horizontal = 24.dp, vertical = 17.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (selected) activeBlue else colors.textPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                fontSize = 15.5.sp
                            )
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = if (ascending) "Ascending" else "Descending",
                                tint = activeBlue,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}
