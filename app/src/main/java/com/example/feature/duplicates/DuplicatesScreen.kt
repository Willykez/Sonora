package com.example.feature.duplicates

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.MediaItemModel
import com.example.data.scanner.DuplicateGroup

@Composable
fun DuplicatesScreen(
    groups: List<DuplicateGroup>,
    isScanning: Boolean,
    onBack: () -> Unit,
    onRescan: () -> Unit,
    onRemoveRecord: (MediaItemModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var pendingDelete by remember { mutableStateOf<MediaItemModel?>(null) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("duplicates_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Duplicate Finder", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                val totalReclaim = groups.sumOf { it.reclaimableBytes }
                Text(
                    "${groups.size} groups · ${Formatters.formatFileSize(totalReclaim)} potential",
                    style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                )
            }
            IconButton(onClick = onRescan, modifier = Modifier.testTag("duplicates_rescan")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Scan for duplicates", tint = colors.accent)
            }
        }

        if (isScanning) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = colors.accent)
        }

        if (groups.isEmpty() && !isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success, modifier = Modifier.size(44.dp))
                    Text("No duplicates detected", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("Your indexed local media library looks clean.", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(groups, key = { it.signature }) { group ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(group.label, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(Formatters.formatFileSize(group.reclaimableBytes), color = colors.badgeGold, style = MaterialTheme.typography.labelSmall)
                            }
                            group.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    SonoraArtwork(item.artworkUri, item.title, Modifier.size(38.dp), 8.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.displayName, color = colors.textPrimary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.folderName} · ${Formatters.formatFileSize(item.sizeBytes)}", color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(onClick = { pendingDelete = item }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove duplicate from index", tint = colors.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = colors.elevated,
            title = { Text("Remove from Library?", color = colors.textPrimary) },
            text = { Text("Remove \"${item.displayName}\" from SONORA's local index?", color = colors.textSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    onRemoveRecord(item)
                    pendingDelete = null
                }) { Text("Remove", color = colors.error) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}
