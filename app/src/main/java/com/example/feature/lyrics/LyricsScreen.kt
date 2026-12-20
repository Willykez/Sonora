package com.example.feature.lyrics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.LyricsState
import kotlinx.coroutines.launch

/**
 * Reusable synced/plain lyrics viewport with smooth auto-scrolling, manual scroll pause + Sync
 * pill button, tap-a-line-to-seek for `.lrc` lyrics, generous line spacing, and source pill.
 */
@Composable
fun SonoraLyricsViewport(
    lyricsState: LyricsState,
    positionMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    centeredText: Boolean = false,
    emptyAction: (@Composable () -> Unit)? = null
) {
    val colors = SonoraTheme.colors
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var autoScrollPaused by remember(lyricsState.mediaId, lyricsState.sourceLabel) { mutableStateOf(false) }

    val activeIndex = remember(lyricsState.lines, positionMs, lyricsState.offsetMs, lyricsState.isSynced) {
        if (lyricsState.isSynced) {
            LrcParser.findActiveLineIndex(lyricsState.lines, positionMs, lyricsState.offsetMs)
        } else -1
    }

    // Pause auto-scroll when the user manually drags the list
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress && lyricsState.isSynced) {
            autoScrollPaused = true
        }
    }

    LaunchedEffect(activeIndex, autoScrollPaused) {
        if (lyricsState.isSynced && !autoScrollPaused && activeIndex >= 0) {
            listState.animateScrollToItem(index = (activeIndex - 2).coerceAtLeast(0))
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        if (lyricsState.lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No Lyrics Found",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "SONORA auto-detects matching .lrc or .txt files in the song's folder and embedded ID3 tags.",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        textAlign = TextAlign.Center
                    )
                    emptyAction?.invoke()
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Subtle source badge row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp),
                    horizontalArrangement = if (centeredText) Arrangement.Center else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = colors.elevated.copy(alpha = 0.85f),
                        border = BorderStroke(0.75.dp, colors.outline.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (lyricsState.isSynced) Icons.Rounded.Sync else Icons.Rounded.Subject,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${lyricsState.sourceLabel} · ${if (lyricsState.isSynced) "Synced" else "Plain"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("lyrics_list"),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    itemsIndexed(lyricsState.lines, key = { idx, line -> "${idx}_${line.startTimeMs}" }) { index, line ->
                        val isActive = lyricsState.isSynced && index == activeIndex
                        val targetAlpha = when {
                            !lyricsState.isSynced -> 0.92f
                            isActive -> 1f
                            kotlin.math.abs(index - activeIndex) == 1 -> 0.62f
                            else -> 0.36f
                        }
                        val animatedAlpha by animateFloatAsState(targetAlpha, label = "lyric_alpha")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(animatedAlpha)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = lyricsState.isSynced) {
                                    autoScrollPaused = false
                                    onSeekTo((line.startTimeMs - lyricsState.offsetMs).coerceAtLeast(0L))
                                }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = if (centeredText) Arrangement.Center else Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = if (isActive) colors.accent else colors.textPrimary,
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = if (isActive) 22.sp else 18.sp,
                                    lineHeight = if (isActive) 31.sp else 27.sp
                                ),
                                textAlign = if (centeredText) TextAlign.Center else TextAlign.Start,
                                modifier = Modifier.weight(1f, fill = !centeredText)
                            )
                            if (lyricsState.isSynced && !centeredText) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = Formatters.formatDuration(line.startTimeMs),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isActive) colors.accent else colors.textMuted,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating "Sync" resume pill when user manually scrolls away from active line
        AnimatedVisibility(
            visible = lyricsState.isSynced && autoScrollPaused && activeIndex >= 0,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Surface(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable {
                        autoScrollPaused = false
                        scope.launch {
                            listState.animateScrollToItem((activeIndex - 2).coerceAtLeast(0))
                        }
                    }
                    .testTag("lyrics_resume_sync"),
                shape = RoundedCornerShape(999.dp),
                color = colors.accent,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Sync",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = MaterialTheme.colorScheme.onPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(colors.accent.copy(alpha = 0.18f), colors.background, colors.background)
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
                    Text(
                        text = Formatters.formatSmartTitle(trackTitle),
                        style = MaterialTheme.typography.titleMedium.copy(color = colors.textPrimary, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$trackArtist · ${lyricsState.sourceLabel}",
                        style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary),
                        maxLines = 1
                    )
                }
                IconButton(onClick = onImportLrc, modifier = Modifier.testTag("lyrics_import_lrc")) {
                    Icon(Icons.Rounded.FileOpen, contentDescription = "Import .lrc or .txt file", tint = colors.accent)
                }
                IconButton(onClick = { showEditor = true }, modifier = Modifier.testTag("lyrics_edit")) {
                    Icon(Icons.Rounded.EditNote, contentDescription = "Edit lyrics", tint = colors.textPrimary)
                }
                IconButton(onClick = { fullScreen = true }, modifier = Modifier.testTag("lyrics_fullscreen")) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen lyrics", tint = colors.textPrimary)
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                IconButton(
                    onClick = { fullScreen = false },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit fullscreen", tint = colors.textPrimary)
                }
            }
        }

        SonoraLyricsViewport(
            lyricsState = lyricsState,
            positionMs = positionMs,
            onSeekTo = onSeekTo,
            modifier = Modifier.weight(1f),
            emptyAction = {
                Row(
                    modifier = Modifier.padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onImportLrc,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Import .LRC / .TXT", fontWeight = FontWeight.Bold)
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
        )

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
                        text = "Offset: ${lyricsState.offsetMs} ms",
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
