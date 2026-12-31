package com.example.feature.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.Formatters
import com.example.core.designsystem.components.SonoraArtwork
import com.example.core.domain.model.*
import com.example.playback.effects.AudioEffectsManager
import com.example.playback.effects.EqCurvePresetSpec
import kotlinx.coroutines.launch

@Composable
fun EqualizerBottomSheet(
    track: MediaItemModel?,
    isPlaying: Boolean,
    progressFraction: Float,
    effectsState: AudioEffectsState,
    tenBandDb: List<Int>,
    outputDeviceName: String,
    backdropColor: Color,
    sheetColor: Color,
    cardColor: Color,
    accentPillColor: Color,
    onAccentPillColor: Color,
    onTogglePlayPause: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSetBandDb: (Int, Int) -> Unit,
    onApplyPreset: (EqCurvePresetSpec) -> Unit,
    onDismiss: () -> Unit
) {
    PinnedMiniPlayerSheet(
        track = track,
        isPlaying = isPlaying,
        progressFraction = progressFraction,
        backdropColor = backdropColor,
        sheetColor = sheetColor,
        accentPillColor = accentPillColor,
        onTogglePlayPause = onTogglePlayPause,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Switch(
                    checked = effectsState.isEnabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = onAccentPillColor,
                        checkedTrackColor = accentPillColor,
                        uncheckedThumbColor = Color(0xFFD0CFC9),
                        uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                    ),
                    modifier = Modifier.testTag("eq_master_switch")
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val isBluetooth = outputDeviceName.contains("bluetooth", true) ||
                    outputDeviceName.contains("max", true) ||
                    outputDeviceName.contains("buds", true) ||
                    outputDeviceName.contains("pod", true)
                Icon(
                    imageVector = if (isBluetooth) Icons.Rounded.Bluetooth else Icons.Rounded.VolumeUp,
                    contentDescription = "Audio output device",
                    tint = Color.White.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = outputDeviceName,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 12.5.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(18.dp))

            // 10-band studio vertical EQ sliders
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AudioEffectsManager.TEN_BAND_LABELS.forEachIndexed { idx, label ->
                    val dbVal = tenBandDb.getOrElse(idx) { 0 }.coerceIn(-10, 10)
                    TenBandVerticalSlider(
                        label = label,
                        valueDb = dbVal,
                        enabled = effectsState.isEnabled,
                        activeColor = if (effectsState.isEnabled) Color.White else Color.White.copy(alpha = 0.35f),
                        onValueChange = { onSetBandDb(idx, it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // 2x2 Boosters section
            EqPresetGrid(
                presets = AudioEffectsManager.BOOSTER_PRESETS,
                activePresetName = effectsState.activePresetName,
                cardColor = cardColor,
                accentPillColor = accentPillColor,
                onAccentPillColor = onAccentPillColor,
                onApplyPreset = onApplyPreset
            )

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
            Spacer(Modifier.height(14.dp))

            // 2-column 12 Genre presets section
            EqPresetGrid(
                presets = AudioEffectsManager.GENRE_PRESETS,
                activePresetName = effectsState.activePresetName,
                cardColor = cardColor,
                accentPillColor = accentPillColor,
                onAccentPillColor = onAccentPillColor,
                onApplyPreset = onApplyPreset
            )

            if (!effectsState.statusNote.isNullOrBlank()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = effectsState.statusNote,
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.56f))
                )
            }
            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun TenBandVerticalSlider(
    label: String,
    valueDb: Int,
    enabled: Boolean,
    activeColor: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (valueDb > 0) "+$valueDb" else "$valueDb",
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (valueDb != 0 && enabled) Color.White else Color.White.copy(alpha = 0.5f),
                fontSize = 10.sp
            ),
            maxLines = 1
        )
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        val frac = 1f - (offset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        onValueChange(((frac * 20f) - 10f).toInt().coerceIn(-10, 10))
                    }
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height.toFloat()).coerceIn(0f, 1f)
                        onValueChange(((frac * 20f) - 10f).toInt().coerceIn(-10, 10))
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val midY = size.height / 2f
                val trackW = 1.5.dp.toPx()
                drawLine(
                    color = Color.White.copy(alpha = 0.14f),
                    start = Offset(cx, 6.dp.toPx()),
                    end = Offset(cx, size.height - 6.dp.toPx()),
                    strokeWidth = trackW
                )
                val usableHalf = (size.height / 2f) - 10.dp.toPx()
                val valY = midY - (valueDb / 10f) * usableHalf
                val topY = minOf(midY, valY)
                val barH = kotlin.math.abs(midY - valY)
                val pillW = 6.dp.toPx()

                if (barH > 2f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(cx - pillW / 2f, topY),
                        size = Size(pillW, barH),
                        cornerRadius = CornerRadius(pillW / 2f, pillW / 2f)
                    )
                }
                drawCircle(
                    color = activeColor,
                    radius = 4.5.dp.toPx(),
                    center = Offset(cx, valY)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 10.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun EqPresetGrid(
    presets: List<EqCurvePresetSpec>,
    activePresetName: String,
    cardColor: Color,
    accentPillColor: Color,
    onAccentPillColor: Color,
    onApplyPreset: (EqCurvePresetSpec) -> Unit
) {
    val rows = remember(presets) { presets.chunked(2) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { preset ->
                    val active = activePresetName.equals(preset.name, ignoreCase = true)
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(82.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onApplyPreset(preset) }
                            .testTag("eq_preset_${preset.name.lowercase().replace(' ', '_')}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) accentPillColor else cardColor.copy(alpha = 0.65f),
                        border = BorderStroke(
                            0.8.dp,
                            if (active) Color.Transparent else Color.White.copy(alpha = 0.08f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = eqPresetIcon(preset.name),
                                contentDescription = null,
                                tint = if (active) onAccentPillColor else Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (active) onAccentPillColor else Color.White,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

private fun eqPresetIcon(name: String): ImageVector = when (name.lowercase()) {
    "custom" -> Icons.Rounded.GraphicEq
    "bass booster" -> Icons.Rounded.Speaker
    "vocal booster" -> Icons.Rounded.Mic
    "treble booster" -> Icons.Rounded.SpatialAudioOff
    "normal" -> Icons.Outlined.SentimentSatisfied
    "pop" -> Icons.Rounded.MusicNote
    "hiphop" -> Icons.Rounded.Headphones
    "rock" -> Icons.Rounded.Bolt
    "electronic" -> Icons.Rounded.Album
    "heavy metal" -> Icons.Rounded.Whatshot
    "r&b" -> Icons.Rounded.Nightlight
    "folk" -> Icons.Rounded.Park
    "dance" -> Icons.Rounded.Celebration
    "jazz" -> Icons.Rounded.Piano
    "classic" -> Icons.Rounded.LibraryMusic
    "latin" -> Icons.Rounded.QueueMusic
    else -> Icons.Rounded.Tune
}

@Composable
fun LyricsBottomSheet(
    track: MediaItemModel?,
    isPlaying: Boolean,
    progressFraction: Float,
    lyricsState: LyricsState,
    positionMs: Long,
    backdropColor: Color,
    sheetColor: Color,
    accentPillColor: Color,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onImportLrc: () -> Unit,
    onSaveLyrics: (String) -> Unit,
    onClearLyrics: () -> Unit,
    onDismiss: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var editedText by remember(lyricsState.rawText) { mutableStateOf(lyricsState.rawText) }

    val activeIndex = remember(lyricsState.lines, lyricsState.isSynced, positionMs, lyricsState.offsetMs) {
        if (!lyricsState.isSynced || lyricsState.lines.isEmpty()) -1
        else {
            val adj = positionMs + lyricsState.offsetMs
            lyricsState.lines.indexOfLast { it.startTimeMs <= adj }.coerceAtLeast(0)
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(activeIndex) {
        if (activeIndex >= 0 && lyricsState.lines.isNotEmpty()) {
            val target = (activeIndex - 3).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    PinnedMiniPlayerSheet(
        track = track,
        isPlaying = isPlaying,
        progressFraction = progressFraction,
        backdropColor = backdropColor,
        sheetColor = sheetColor,
        accentPillColor = accentPillColor,
        onTogglePlayPause = onTogglePlayPause,
        onDismiss = onDismiss
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (lyricsState.lines.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lyrics,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.34f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "No lyrics found",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Import a local .lrc file or paste lyrics to display them here.",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.6f))
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(onClick = onImportLrc) {
                            Text("Import .lrc")
                        }
                        OutlinedButton(onClick = { showEditDialog = true }) {
                            Text("Paste lyrics", color = Color.White)
                        }
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    itemsIndexed(lyricsState.lines) { idx, line ->
                        val isCurrent = lyricsState.isSynced && idx == activeIndex
                        Text(
                            text = line.text,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = if (isCurrent) accentPillColor else Color.White.copy(alpha = 0.72f),
                                fontSize = if (isCurrent) 20.sp else 18.sp,
                                lineHeight = 26.sp,
                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = lyricsState.isSynced) {
                                    onSeekTo((line.startTimeMs - lyricsState.offsetMs).coerceAtLeast(0L))
                                }
                        )
                    }
                }
            }

            // Bottom-right floating action pill matching reference screenshot
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp),
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF3E423B),
                border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onImportLrc,
                        modifier = Modifier.testTag("lyrics_sheet_import")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowCircleDown,
                            contentDescription = "Import .lrc lyrics",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { showEditDialog = true },
                        modifier = Modifier.testTag("lyrics_sheet_edit")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit lyrics",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onClearLyrics,
                        modifier = Modifier.testTag("lyrics_sheet_clear")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Clear lyrics",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Lyrics") },
            text = {
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp),
                    placeholder = { Text("[00:12.00] First lyric line...") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveLyrics(editedText)
                    showEditDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun QueueBottomSheet(
    track: MediaItemModel?,
    queue: List<MediaItemModel>,
    currentIndex: Int,
    isPlaying: Boolean,
    progressFraction: Float,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeState,
    lyricsMediaIds: Set<Long>,
    backdropColor: Color,
    sheetColor: Color,
    cardColor: Color,
    accentPillColor: Color,
    onAccentPillColor: Color,
    onTogglePlayPause: () -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveAt: (Int) -> Unit,
    onClearQueue: () -> Unit,
    onSetRepeatMode: (RepeatModeState) -> Unit,
    onToggleShuffle: () -> Unit,
    onDismiss: () -> Unit
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    PinnedMiniPlayerSheet(
        track = track,
        isPlaying = isPlaying,
        progressFraction = progressFraction,
        backdropColor = backdropColor,
        sheetColor = sheetColor,
        accentPillColor = accentPillColor,
        onTogglePlayPause = onTogglePlayPause,
        onDismiss = onDismiss
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Queue header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Queue",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (currentIndex in queue.indices) {
                                scope.launch { listState.animateScrollToItem(currentIndex) }
                            }
                        },
                        modifier = Modifier.testTag("queue_locate_current")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CenterFocusWeak,
                            contentDescription = "Scroll to current track",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                    IconButton(
                        onClick = onClearQueue,
                        modifier = Modifier.testTag("queue_clear_all")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CleaningServices,
                            contentDescription = "Clear queue",
                            tint = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                itemsIndexed(queue, key = { idx, item -> "${item.id}_$idx" }) { idx, item ->
                    val isCurrent = idx == currentIndex
                    val hasLyrics = item.id in lyricsMediaIds
                    val isMv = item.kind == MediaKind.VIDEO

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectIndex(idx) }
                            .padding(start = 18.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            SonoraArtwork(
                                model = item.artworkUri,
                                contentDescription = item.album,
                                downsamplePx = 144,
                                cornerRadius = 10.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                            if (isCurrent) {
                                MiniPlayingEqualizerOverlay(
                                    isPlaying = isPlaying,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (isCurrent) accentPillColor else Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(3.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (hasLyrics) {
                                    TrackMetadataBadge("LYRICS")
                                }
                                if (isMv) {
                                    TrackMetadataBadge("MV")
                                }
                                Text(
                                    text = "${item.artist} - ${item.album}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 12.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (idx > 0) onMoveItem(idx, idx - 1)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DragHandle,
                                contentDescription = "Move track up",
                                tint = Color.White.copy(alpha = 0.56f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Bottom 3-pill segmented mode bar: Repeat One | Repeat All | Shuffle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QueueModePill(
                    icon = Icons.Rounded.RepeatOne,
                    contentDescription = "Repeat one",
                    active = repeatMode == RepeatModeState.ONE,
                    cardColor = cardColor,
                    accentPillColor = accentPillColor,
                    onAccentPillColor = onAccentPillColor,
                    onClick = {
                        onSetRepeatMode(if (repeatMode == RepeatModeState.ONE) RepeatModeState.OFF else RepeatModeState.ONE)
                    },
                    modifier = Modifier.weight(1f)
                )
                QueueModePill(
                    icon = Icons.Rounded.Repeat,
                    contentDescription = "Repeat all",
                    active = repeatMode == RepeatModeState.ALL && !shuffleEnabled,
                    cardColor = cardColor,
                    accentPillColor = accentPillColor,
                    onAccentPillColor = onAccentPillColor,
                    onClick = {
                        onSetRepeatMode(if (repeatMode == RepeatModeState.ALL) RepeatModeState.OFF else RepeatModeState.ALL)
                    },
                    modifier = Modifier.weight(1f)
                )
                QueueModePill(
                    icon = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    active = shuffleEnabled,
                    cardColor = cardColor,
                    accentPillColor = accentPillColor,
                    onAccentPillColor = onAccentPillColor,
                    onClick = onToggleShuffle,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QueueModePill(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    cardColor: Color,
    accentPillColor: Color,
    onAccentPillColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (active) accentPillColor else cardColor.copy(alpha = 0.72f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) onAccentPillColor else Color.White.copy(alpha = 0.78f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun SpeedBottomSheet(
    currentSpeed: Float,
    sheetColor: Color,
    accentColor: Color,
    onSelectSpeed: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    DimmedBottomSheetHost(sheetColor = sheetColor, onDismiss = onDismiss) {
        Text(
            text = "Speed",
            style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
        )
        speeds.forEach { sp ->
            val selected = kotlin.math.abs(currentSpeed - sp) < 0.01f
            val label = if (sp == 1.0f) "1.0X (Default)" else "${sp}X"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectSpeed(sp)
                        onDismiss()
                    }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (selected) accentColor else Color.White,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected speed",
                        tint = accentColor
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
fun SleepTimerBottomSheet(
    activeMinutes: Int?,
    remainingSec: Long?,
    playLastToEnd: Boolean,
    sheetColor: Color,
    accentColor: Color,
    onSetTimer: (Int?) -> Unit,
    onTogglePlayLastToEnd: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var showCustomDialog by remember { mutableStateOf(false) }
    var customInput by remember { mutableStateOf("45") }

    DimmedBottomSheetHost(sheetColor = sheetColor, onDismiss = onDismiss) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Sleep timer",
                style = MaterialTheme.typography.titleLarge.copy(color = Color.White, fontWeight = FontWeight.Bold)
            )
            if (remainingSec != null && remainingSec > 0L) {
                Text(
                    text = Formatters.formatDuration(remainingSec * 1000L),
                    style = MaterialTheme.typography.labelLarge.copy(color = accentColor, fontWeight = FontWeight.SemiBold)
                )
            }
        }
        val options = listOf(
            null to "Turn off",
            10 to "10 minutes later",
            20 to "20 minutes later",
            30 to "30 minutes later",
            60 to "60 minutes later"
        )
        options.forEach { (mins, label) ->
            val selected = activeMinutes == mins
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSetTimer(mins)
                        if (mins == null) onDismiss()
                    }
                    .padding(horizontal = 24.dp, vertical = 15.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        color = if (selected) accentColor else Color.White,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                )
                if (selected) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accentColor)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showCustomDialog = true }
                .padding(horizontal = 24.dp, vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Custom",
                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Set",
                    style = MaterialTheme.typography.bodyMedium.copy(color = Color.White.copy(alpha = 0.56f))
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.56f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onTogglePlayLastToEnd(!playLastToEnd) }
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Play last one to end",
                style = MaterialTheme.typography.bodyLarge.copy(color = Color.White)
            )
            Switch(
                checked = playLastToEnd,
                onCheckedChange = onTogglePlayLastToEnd,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color(0xFF1A1B16),
                    checkedTrackColor = accentColor
                )
            )
        }
        Spacer(Modifier.height(14.dp))
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Custom sleep timer (minutes)") },
            text = {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = { s -> customInput = s.filter { it.isDigit() }.take(3) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val mins = customInput.toIntOrNull()?.coerceIn(1, 360)
                    if (mins != null) onSetTimer(mins)
                    showCustomDialog = false
                }) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun VisualizerPickerSheet(
    enabled: Boolean,
    selectedStyle: VisualizerStyle,
    sheetColor: Color,
    cardColor: Color,
    accentPillColor: Color,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectStyle: (VisualizerStyle) -> Unit,
    onDismiss: () -> Unit
) {
    val warmCream = Color(0xFFF3EBD2)
    val darkCreamInk = Color(0xFF1E1B14)

    // Overlay only the bottom controls (no full-screen dim scrim) so artwork & live visualizer stay crisp
    Box(
        modifier = Modifier
            .fillMaxSize()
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
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = sheetColor,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                ChevronDismissHandle(onClick = onDismiss)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Music visualizer",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                    )
                    Switch(
                        checked = enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = darkCreamInk,
                            checkedTrackColor = warmCream,
                            uncheckedThumbColor = Color(0xFFD0CFC9),
                            uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier.testTag("visualizer_picker_switch")
                    )
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(VisualizerStyle.entries) { style ->
                        val active = enabled && selectedStyle == style
                        Surface(
                            modifier = Modifier
                                .width(102.dp)
                                .height(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    if (!enabled) onToggleEnabled(true)
                                    onSelectStyle(style)
                                }
                                .testTag("visualizer_style_${style.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) warmCream else Color.Transparent,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (active) warmCream else Color.White.copy(alpha = 0.14f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    VisualizerStylePreview(
                                        style = style,
                                        tintColor = if (active) darkCreamInk else Color.White.copy(alpha = 0.78f),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = if (active) darkCreamInk else Color.White.copy(alpha = 0.86f),
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 12.5.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
            }
        }
    }
}

@Composable
fun TrackOptionsBottomSheet(
    track: MediaItemModel,
    playlists: List<PlaylistSummary>,
    sheetColor: Color,
    onRenameTrack: (String, String) -> Unit,
    onAddToPlaylist: (Long) -> Unit,
    onShare: () -> Unit,
    onOpenVisualizer: () -> Unit,
    onOpenSpeed: () -> Unit,
    onMakeRingtone: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onHideTrack: () -> Unit,
    onDeleteTrack: () -> Unit,
    onDismiss: () -> Unit
) {
    var showEditDialog by remember { mutableStateOf(false) }
    var editedTitle by remember(track.id, track.title) { mutableStateOf(track.title) }
    var editedArtist by remember(track.id, track.artist) { mutableStateOf(track.artist) }
    var showPlaylistDialog by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    DimmedBottomSheetHost(sheetColor = sheetColor, onDismiss = onDismiss) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showInfoDialog = true }
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SonoraArtwork(
                model = track.artworkUri,
                contentDescription = track.album,
                downsamplePx = 128,
                cornerRadius = 10.dp,
                showMusicNoteWhenNull = true,
                modifier = Modifier.size(50.dp)
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { showEditDialog = true },
                modifier = Modifier.testTag("track_options_edit_metadata")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit title and artist",
                    tint = Color.White.copy(alpha = 0.85f)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        // Group 1
        OptionRow(Icons.Rounded.PlaylistAdd, "Add to playlist") { showPlaylistDialog = true }
        OptionRow(Icons.Outlined.Share, "Share") { onDismiss(); onShare() }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            color = Color.White.copy(alpha = 0.07f)
        )
        // Group 2
        OptionRow(Icons.Rounded.GraphicEq, "Music visualizer") { onDismiss(); onOpenVisualizer() }
        OptionRow(Icons.Rounded.Speed, "Speed") { onDismiss(); onOpenSpeed() }
        OptionRow(Icons.Outlined.Notifications, "Make as a ringtone") { onDismiss(); onMakeRingtone() }
        OptionRow(Icons.Outlined.Timer, "Sleep timer") { onDismiss(); onOpenSleepTimer() }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            color = Color.White.copy(alpha = 0.07f)
        )
        // Group 3
        OptionRow(Icons.Outlined.VisibilityOff, "Hide") { onDismiss(); onHideTrack() }
        OptionRow(Icons.Outlined.Delete, "Delete") { showDeleteConfirm = true }
        Spacer(Modifier.height(14.dp))
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit metadata") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editedArtist,
                        onValueChange = { editedArtist = it },
                        label = { Text("Artist") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editedTitle.isNotBlank()) {
                        onRenameTrack(editedTitle.trim(), editedArtist.trim().ifEmpty { "Unknown Artist" })
                    }
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }
    if (showPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showPlaylistDialog = false },
            title = { Text("Add to playlist") },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist in the Playlists tab first.")
                } else {
                    Column {
                        playlists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddToPlaylist(pl.id)
                                        showPlaylistDialog = false
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(pl.name, fontWeight = FontWeight.Medium)
                                Text("${pl.itemCount}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPlaylistDialog = false }) { Text("Close") } }
        )
    }
    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text("Track info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Title: ${track.title}")
                    Text("Artist: ${track.artist}")
                    Text("Album: ${track.album}")
                    Text("Format: ${Formatters.formatCodecSampleRate(track.mimeType, track.sampleRate)}")
                    Text("Duration: ${Formatters.formatDuration(track.durationMs)}")
                    Text("Size: ${Formatters.formatFileSize(track.sizeBytes)}")
                    Text("Folder: ${track.folderName}")
                }
            },
            confirmButton = { TextButton(onClick = { showInfoDialog = false }) { Text("OK") } }
        )
    }
    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Remove from SONORA?") },
            text = { Text("This removes \"${track.title}\" from your library index without touching external files.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDismiss()
                    onDeleteTrack()
                }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(color = Color.White, fontSize = 15.5.sp)
        )
    }
}

@Composable
private fun DimmedBottomSheetHost(
    sheetColor: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.48f))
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
            color = sheetColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
            ) {
                ChevronDismissHandle(onClick = onDismiss)
                content()
            }
        }
    }
}
