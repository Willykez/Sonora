package com.example.feature.equalizer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.domain.model.AudioEffectsState
import com.example.core.domain.model.AudioPresetModel

@Composable
fun EqualizerScreen(
    state: AudioEffectsState,
    onBack: () -> Unit,
    onMasterToggle: (Boolean) -> Unit,
    onBandChange: (Short, Short) -> Unit,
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
    var showCreatePreset by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("eq_back")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = colors.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Equalizer", style = MaterialTheme.typography.titleLarge.copy(color = colors.textPrimary))
                Text(
                    text = if (state.isAttached) "Active session #${state.sessionId}" else "Waiting for audio session",
                    style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary)
                )
            }
            Switch(
                checked = state.isEnabled,
                onCheckedChange = onMasterToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                modifier = Modifier.testTag("eq_master_switch")
            )
            Spacer(Modifier.width(8.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!state.isAttached || state.statusNote != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.badgeGold.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = colors.badgeGold)
                            Text(
                                text = state.statusNote
                                    ?: "Start playing a local track to detect hardware Equalizer, Bass Boost, Virtualizer, and Loudness Enhancer support.",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                            )
                        }
                    }
                }
            }

            // Preset chips
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Presets", style = MaterialTheme.typography.titleSmall.copy(color = colors.accent))
                            TextButton(onClick = { showCreatePreset = true }, modifier = Modifier.testTag("eq_save_preset")) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save New")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.presets, key = { it.id }) { preset ->
                                val selected = state.activePresetName == preset.name
                                InputChip(
                                    selected = selected,
                                    onClick = { onApplyPreset(preset) },
                                    label = { Text(preset.name, maxLines = 1) },
                                    trailingIcon = if (!preset.isBuiltIn) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Delete preset",
                                                modifier = Modifier
                                                    .size(16.dp)
                                                    .clickable { onDeletePreset(preset.id) }
                                            )
                                        }
                                    } else null,
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = colors.accent,
                                        selectedLabelColor = Color(0xFF140D2A)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Multi-band vertical Equalizer sliders (ONLY shown if hardware supports Equalizer)
            if (state.supportsEqualizer && state.bands.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Graphic Equalizer", style = MaterialTheme.typography.titleSmall.copy(color = colors.accent))
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                state.bands.forEach { band ->
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        val db = band.levelMb / 100f
                                        Text(
                                            text = String.format(java.util.Locale.US, "%+.0f", db),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (band.levelMb != 0.toShort()) colors.accent else colors.textSecondary,
                                                fontSize = 10.sp
                                            )
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxWidth(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Slider(
                                                value = band.levelMb.toFloat(),
                                                onValueChange = { v ->
                                                    onBandChange(band.bandIndex, v.toInt().toShort())
                                                },
                                                valueRange = band.minLevelMb.toFloat()..band.maxLevelMb.toFloat(),
                                                enabled = state.isEnabled,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = colors.accent,
                                                    activeTrackColor = colors.accent,
                                                    inactiveTrackColor = colors.elevated
                                                ),
                                                modifier = Modifier
                                                    .graphicsLayer {
                                                        rotationZ = 270f
                                                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                                                    }
                                                    .layout { measurable, constraints ->
                                                        val placeable = measurable.measure(
                                                            Constraints(
                                                                minWidth = constraints.minHeight,
                                                                maxWidth = constraints.maxHeight,
                                                                minHeight = constraints.minWidth,
                                                                maxHeight = constraints.maxHeight
                                                            )
                                                        )
                                                        layout(placeable.height, placeable.width) {
                                                            placeable.place(
                                                                -(placeable.width - placeable.height) / 2,
                                                                -(placeable.height - placeable.width) / 2
                                                            )
                                                        }
                                                    }
                                            )
                                        }
                                        Text(
                                            text = band.label,
                                            style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hardware-gated audio effect sliders
            if (state.supportsBassBoost || state.supportsVirtualizer || state.supportsLoudnessEnhancer) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surface,
                        border = BorderStroke(0.75.dp, colors.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Enhancements", style = MaterialTheme.typography.titleSmall.copy(color = colors.accent))
                            if (state.supportsBassBoost) {
                                EffectSliderRow(
                                    label = "Bass Boost",
                                    valueText = "${state.bassBoostStrength / 10}%",
                                    value = state.bassBoostStrength.toFloat(),
                                    range = 0f..1000f,
                                    enabled = state.isEnabled,
                                    onChange = { onBassBoostChange(it.toInt()) }
                                )
                            }
                            if (state.supportsVirtualizer) {
                                EffectSliderRow(
                                    label = "Spatial Virtualizer",
                                    valueText = "${state.virtualizerStrength / 10}%",
                                    value = state.virtualizerStrength.toFloat(),
                                    range = 0f..1000f,
                                    enabled = state.isEnabled,
                                    onChange = { onVirtualizerChange(it.toInt()) }
                                )
                            }
                            if (state.supportsLoudnessEnhancer) {
                                EffectSliderRow(
                                    label = "Loudness Enhancer",
                                    valueText = "+${state.loudnessGainMb / 100} dB",
                                    value = state.loudnessGainMb.toFloat(),
                                    range = 0f..1500f,
                                    enabled = state.isEnabled,
                                    onChange = { onLoudnessChange(it.toInt()) }
                                )
                            }
                        }
                    }
                }
            }

            // ReplayGain Normalization Toggle
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = colors.surface,
                    border = BorderStroke(0.75.dp, colors.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ReplayGain Normalization", style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary))
                            Text(
                                "Clamped safely to avoid clipping across loud and quiet albums.",
                                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Switch(
                            checked = state.replayGainEnabled,
                            onCheckedChange = onReplayGainToggle,
                            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                        )
                    }
                }
            }
        }
    }

    if (showCreatePreset) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePreset = false },
            containerColor = colors.elevated,
            title = { Text("Save Equalizer Preset", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Preset name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onSavePreset(name)
                        showCreatePreset = false
                    }
                }) { Text("Save", color = colors.accent, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePreset = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onChange: (Float) -> Unit
) {
    val colors = SonoraTheme.colors
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary))
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(color = colors.accent))
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.elevated
            )
        )
    }
}
