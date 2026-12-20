package com.example.feature.playlists

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.PlaylistSummary

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistSummary>,
    favoritesCount: Int,
    recentCount: Int,
    onBack: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onPlayPlaylist: (Long) -> Unit,
    onImportM3u: () -> Unit,
    onExportM3u: (PlaylistSummary) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistSummary?>(null) }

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
            IconButton(onClick = onBack, modifier = Modifier.testTag("playlists_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Text("Playlists", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary), modifier = Modifier.weight(1f))
            IconButton(onClick = onImportM3u, modifier = Modifier.testTag("playlists_import_m3u")) {
                Icon(Icons.Rounded.FileOpen, contentDescription = "Import M3U playlist", tint = colors.accent)
            }
            IconButton(onClick = { showCreate = true }, modifier = Modifier.testTag("playlists_add")) {
                Icon(Icons.Rounded.Add, contentDescription = "Create playlist", tint = colors.accent)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Smart local views
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SmartPlaylistChip("Favorites", "$favoritesCount items", Icons.Rounded.Favorite, colors.error, Modifier.weight(1f))
                    SmartPlaylistChip("Recently Played", "$recentCount items", Icons.Rounded.History, colors.accentBlue, Modifier.weight(1f))
                }
            }

            if (playlists.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(40.dp))
                            Text("No custom playlists yet", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Button(
                                onClick = { showCreate = true },
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color(0xFF140D2A)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Create Playlist", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(playlists, key = { it.id }) { pl ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(0.6.dp, colors.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onPlayPlaylist(pl.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(pl.name, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                                Text("${pl.itemCount} items", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onExportM3u(pl) }) {
                                Icon(Icons.Rounded.IosShare, contentDescription = "Export M3U", tint = colors.textSecondary)
                            }
                            IconButton(onClick = { renameTarget = pl }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = colors.textSecondary)
                            }
                            IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = colors.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            containerColor = colors.elevated,
            title = { Text("New Playlist", color = colors.textPrimary) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { if (name.isNotBlank()) { onCreatePlaylist(name); showCreate = false } }) {
                    Text("Create", color = colors.accent)
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var name by remember(target.id) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = colors.elevated,
            title = { Text("Rename Playlist", color = colors.textPrimary) },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("New name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { if (name.isNotBlank()) { onRenamePlaylist(target.id, name); renameTarget = null } }) {
                    Text("Rename", color = colors.accent)
                }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SmartPlaylistChip(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint)
            Column {
                Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
