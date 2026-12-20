package com.example.feature.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind

private enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos")
}

@Composable
fun SearchScreen(
    query: String,
    results: List<MediaItemModel>,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onResultClick: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var recentQueries by remember { mutableStateOf(listOf<String>()) }

    val filtered = remember(results, filter) {
        when (filter) {
            SearchFilter.ALL -> results
            SearchFilter.SONGS -> results.filter { it.kind == MediaKind.AUDIO }
            SearchFilter.VIDEOS -> results.filter { it.kind == MediaKind.VIDEO }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("search_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Search songs, videos, albums, artists…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.weight(1f).testTag("search_input")
            )
        }

        // Category Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SearchFilter.entries) { chip ->
                FilterChip(
                    selected = filter == chip,
                    onClick = { filter = chip },
                    label = { Text(chip.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = colors.accent,
                        selectedLabelColor = Color(0xFF140D2A)
                    )
                )
            }
        }

        // Local search history when query empty
        if (query.isBlank() && recentQueries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recent Searches", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                TextButton(onClick = { recentQueries = emptyList() }) { Text("Clear", color = colors.accent) }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(recentQueries) { past ->
                    AssistChip(
                        onClick = { onQueryChange(past) },
                        label = { Text(past) },
                        leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }
            }
        }

        if (query.isNotBlank() && filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No local matches for \"$query\"", color = colors.textSecondary)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val trimmed = query.trim()
                                if (trimmed.isNotEmpty() && trimmed !in recentQueries) {
                                    recentQueries = (listOf(trimmed) + recentQueries).take(6)
                                }
                                onResultClick(item)
                            }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            SonoraArtwork(item.artworkUri, item.title, Modifier.size(48.dp), 10.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${if (item.kind == MediaKind.VIDEO) "Video" else "Audio"} · ${item.artist} · ${item.folderName}",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(Formatters.formatDuration(item.durationMs), color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
