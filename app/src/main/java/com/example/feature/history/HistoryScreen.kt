package com.example.feature.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.core.domain.model.MediaKind
import com.example.data.repository.HistoryDisplayItem
import java.util.Calendar

@Composable
fun HistoryScreen(
    entries: List<HistoryDisplayItem>,
    onBack: () -> Unit,
    onItemClick: (MediaItemModel) -> Unit,
    onRemoveEntry: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var confirmClear by remember { mutableStateOf(false) }

    val grouped = remember(entries) {
        val now = Calendar.getInstance()
        val startOfToday = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val startOfYesterday = startOfToday - 24L * 60 * 60 * 1000L

        val today = entries.filter { it.playedAt >= startOfToday }
        val yesterday = entries.filter { it.playedAt in startOfYesterday until startOfToday }
        val earlier = entries.filter { it.playedAt < startOfYesterday }
        buildList {
            if (today.isNotEmpty()) add("Today" to today)
            if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
            if (earlier.isNotEmpty()) add("Earlier" to earlier)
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("history_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("Playback History", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary), modifier = Modifier.weight(1f))
            IconButton(
                onClick = { confirmClear = true },
                enabled = entries.isNotEmpty(),
                modifier = Modifier.testTag("history_clear_all")
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all history", tint = colors.error)
            }
        }

        if (entries.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.History, contentDescription = null, tint = colors.accent, modifier = Modifier.size(44.dp))
                    Text("No playback history yet", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("Tracks and videos you play appear here locally.", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                grouped.forEach { (sectionTitle, sectionItems) ->
                    item(key = "header_$sectionTitle") {
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.labelLarge.copy(color = colors.accent),
                            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(sectionItems, key = { it.historyId }) { entry ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            border = BorderStroke(0.5.dp, colors.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onItemClick(entry.media) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SonoraArtwork(entry.media.artworkUri, entry.media.title, Modifier.size(46.dp), 10.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.media.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${if (entry.media.kind == MediaKind.VIDEO) "Video" else "Audio"} · ${entry.media.artist} · ${Formatters.formatDuration(entry.media.durationMs)}",
                                        color = colors.textSecondary,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onRemoveEntry(entry.historyId) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove entry", tint = colors.textSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = colors.elevated,
            title = { Text("Clear Playback History?", color = colors.textPrimary) },
            text = { Text("This removes your local listening and viewing timeline.", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onClearAll()
                    confirmClear = false
                }) { Text("Clear", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("Cancel") }
            }
        )
    }
}
