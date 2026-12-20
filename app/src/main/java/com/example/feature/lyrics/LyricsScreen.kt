package com.example.feature.lyrics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.LyricsState

@Composable
fun LyricsScreen(
    trackTitle: String,
    trackArtist: String,
    positionMs: Long,
    lyricsState: LyricsState,
    onBack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onImportLrc: () -> Unit,
    onSaveLyrics: (String) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var fullScreen by remember { mutableStateOf(false) }
    var showEditor by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val activeIndex = remember(lyricsState.lines, positionMs, lyricsState.offsetMs, lyricsState.isSynced) {
        if (lyricsState.isSynced) {
            LrcParser.findActiveLineIndex(lyricsState.lines, positionMs, lyricsState.offsetMs)
        } else -1
    }

    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0) {
            listState.animateScrollToItem(index = (activeIndex - 2).coerceAtLeast(0))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.accent.copy(alpha = 0.2f), colors.background, colors.background)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        if (!fullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("lyrics_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(trackTitle, style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$trackArtist · ${lyricsState.sourceLabel}", style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary), maxLines = 1)
                }
                IconButton(onClick = onImportLrc, modifier = Modifier.testTag("lyrics_import_lrc")) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = "Import .lrc file", tint = colors.accent)
                }
                IconButton(onClick = { showEditor = true }, modifier = Modifier.testTag("lyrics_edit")) {
                    Icon(Icons.Rounded.EditNote, contentDescription = "Edit lyrics", tint = colors.textPrimary)
                }
                IconButton(onClick = { fullScreen = true }, modifier = Modifier.testTag("lyrics_fullscreen")) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen lyrics", tint = colors.textPrimary)
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                IconButton(
                    onClick = { fullScreen = false },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen", tint = colors.textPrimary)
                }
            }
        }

        if (lyricsState.lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = colors.accent, modifier = Modifier.size(44.dp))
                        Text("No Lyrics Loaded", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                        Text(
                            "Import a local .lrc file for synchronized scrolling lyrics or paste your own text.",
                            style = MaterialTheme.typography.bodyMedium.copy(color = colors.textSecondary),
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onImportLrc,
                                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = Color(0xFF140D2A)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Import .LRC", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showEditor = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Add Text")
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(lyricsState.lines, key = { idx, line -> "${idx}_${line.startTimeMs}" }) { index, line ->
                    val isActive = lyricsState.isSynced && index == activeIndex
                    val targetAlpha = if (!lyricsState.isSynced || isActive) 1f else 0.42f
                    val animatedAlpha by animateFloatAsState(targetAlpha, label = "lyric_alpha")

                    Text(
                        text = line.text,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            color = if (isActive) colors.accent else colors.textPrimary,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                            fontSize = if (isActive) 24.sp else 20.sp,
                            lineHeight = 30.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(animatedAlpha)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = lyricsState.isSynced) {
                                onSeekTo((line.startTimeMs - lyricsState.offsetMs).coerceAtLeast(0L))
                            }
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }

        // Sync offset control bar
        if (lyricsState.isSynced && !fullScreen) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = colors.surface,
                border = BorderStroke(0.75.dp, colors.outline)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { onAdjustOffset(lyricsState.offsetMs - 250L) }) {
                        Text("-250ms", color = colors.accentBlue)
                    }
                    Text(
                        text = "Sync: ${lyricsState.offsetMs} ms",
                        style = MaterialTheme.typography.labelLarge.copy(color = colors.textPrimary)
                    )
                    TextButton(onClick = { onAdjustOffset(lyricsState.offsetMs + 250L) }) {
                        Text("+250ms", color = colors.accentBlue)
                    }
                }
            }
        }
    }

    if (showEditor) {
        var draft by remember(lyricsState.rawText) { mutableStateOf(lyricsState.rawText) }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            containerColor = colors.elevated,
            title = { Text("Edit Local Lyrics", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    placeholder = { Text("[00:12.00] First line...") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 300.dp)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveLyrics(draft)
                    showEditor = false
                }) { Text("Save", color = colors.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Cancel") }
            }
        )
    }
}
