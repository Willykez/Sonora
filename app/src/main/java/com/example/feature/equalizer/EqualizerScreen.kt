package com.example.feature.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.SentimentSatisfied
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AudioEffectsState
import com.example.core.domain.model.AudioPresetModel
import com.example.playback.effects.AudioEffectsManager
import com.example.playback.effects.EqCurvePresetSpec
import kotlin.math.abs

@Composable
fun EqualizerScreen(
    state: AudioEffectsState,
    tenBandDb: List<Int> = List(10) { 0 },
    outputDeviceName: String = "Phone speaker",
    onBack: () -> Unit,
    onMasterToggle: (Boolean) -> Unit,
    onBandChange: (Short, Short) -> Unit,
    onTenBandDbChange: (Int, Int) -> Unit = { _, _ -> },
    onApplyCurvePreset: (EqCurvePresetSpec) -> Unit = {},
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onLoudnessChange: (Int) -> Unit,
    onReplayGainToggle: (Boolean) -> Unit,
    onApplyPreset: (AudioPresetModel) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    val activeFill = colors.accent
    val onActiveFill = MaterialTheme.colorScheme.onPrimary

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("eq_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Equalizer",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = if (outputDeviceName.contains("bluetooth", true)) Icons.Rounded.Bluetooth else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = outputDeviceName,
                        style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Switch(
                checked = state.isEnabled,
                onCheckedChange = onMasterToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = activeFill),
                modifier = Modifier.testTag("eq_master_switch")
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 10-band vertical EQ curve
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AudioEffectsManager.TEN_BAND_LABELS.forEachIndexed { idx, label ->
                    val valDb = tenBandDb.getOrElse(idx) { 0 }.coerceIn(-10, 10)
                    EqBandColumn(
                        label = label,
                        valueDb = valDb,
                        enabled = state.isEnabled,
                        activeColor = if (state.isEnabled) colors.textPrimary else colors.textSecondary.copy(alpha = 0.4f),
                        trackColor = colors.outline.copy(alpha = 0.4f),
                        labelColor = colors.textSecondary,
                        onValueChange = { onTenBandDbChange(idx, it) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 2x2 Boosters
            EqScreenPresetGrid(
                presets = AudioEffectsManager.BOOSTER_PRESETS,
                activePresetName = state.activePresetName,
                surfaceColor = colors.surface,
                borderColor = colors.outline.copy(alpha = 0.35f),
                activeBg = activeFill,
                activeFg = onActiveFill,
                normalFg = colors.textPrimary,
                onSelect = onApplyCurvePreset
            )

            HorizontalDivider(color = colors.outline.copy(alpha = 0.3f))

            // 12 Genre presets
            EqScreenPresetGrid(
                presets = AudioEffectsManager.GENRE_PRESETS,
                activePresetName = state.activePresetName,
                surfaceColor = colors.surface,
                borderColor = colors.outline.copy(alpha = 0.35f),
                activeBg = activeFill,
                activeFg = onActiveFill,
                normalFg = colors.textPrimary,
                onSelect = onApplyCurvePreset
            )

            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun EqBandColumn(
    label: String,
    valueDb: Int,
    enabled: Boolean,
    activeColor: Color,
    trackColor: Color,
    labelColor: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (valueDb > 0) "+$valueDb" else "$valueDb",
            style = MaterialTheme.typography.labelSmall.copy(color = if (valueDb != 0) activeColor else labelColor, fontSize = 10.sp)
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
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val midY = size.height / 2f
                drawLine(trackColor, Offset(cx, 6.dp.toPx()), Offset(cx, size.height - 6.dp.toPx()), 1.5.dp.toPx())
                val usableHalf = size.height / 2f - 10.dp.toPx()
                val valY = midY - (valueDb / 10f) * usableHalf
                val pillW = 6.dp.toPx()
                if (abs(midY - valY) > 2f) {
                    drawRoundRect(
                        color = activeColor,
                        topLeft = Offset(cx - pillW / 2f, minOf(midY, valY)),
                        size = Size(pillW, abs(midY - valY)),
                        cornerRadius = CornerRadius(pillW / 2f, pillW / 2f)
                    )
                }
                drawCircle(activeColor, 4.5.dp.toPx(), Offset(cx, valY))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = labelColor, fontSize = 10.sp))
    }
}

@Composable
private fun EqScreenPresetGrid(
    presets: List<EqCurvePresetSpec>,
    activePresetName: String,
    surfaceColor: Color,
    borderColor: Color,
    activeBg: Color,
    activeFg: Color,
    normalFg: Color,
    onSelect: (EqCurvePresetSpec) -> Unit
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
                            .clickable { onSelect(preset) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) activeBg else surfaceColor,
                        border = BorderStroke(0.75.dp, if (active) Color.Transparent else borderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                imageVector = presetIconFor(preset.name),
                                contentDescription = null,
                                tint = if (active) activeFg else normalFg.copy(alpha = 0.72f),
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = if (active) activeFg else normalFg,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

private fun presetIconFor(name: String): ImageVector = when (name.lowercase()) {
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
