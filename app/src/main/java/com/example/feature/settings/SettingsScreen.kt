package com.example.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.common.Formatters
import com.example.core.datastore.SonoraSettings
import com.example.core.designsystem.theme.SonoraTheme
import com.example.core.designsystem.theme.SonoraThemeMode
import com.example.core.domain.model.AccentPreset
import com.example.core.domain.model.DecoderPreference
import com.example.core.domain.model.DeviceDiagnostics
import com.example.core.domain.model.ReplayGainMode
import com.example.core.domain.model.SubtitleColorOption
import com.example.core.domain.model.VisualizerMode

@Composable
fun SettingsScreen(
    settings: SonoraSettings,
    diagnostics: DeviceDiagnostics,
    onRefreshDiagnostics: () -> Unit,
    onThemeModeChange: (SonoraThemeMode) -> Unit,
    onDynamicAccentChange: (Boolean) -> Unit,
    onAccentPresetChange: (AccentPreset) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onVisualizerModeChange: (VisualizerMode) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onReplayGainChange: (ReplayGainMode) -> Unit,
    onAutoResumeChange: (Boolean) -> Unit,
    onDefaultSpeedChange: (Float) -> Unit,
    onDecoderPreferenceChange: (DecoderPreference) -> Unit,
    onGestureSensitivityChange: (Float) -> Unit,
    onSubtitleStyleChange: (Float, SubtitleColorOption) -> Unit,
    onRespectNoMediaChange: (Boolean) -> Unit,
    onAutoScanHoursChange: (Int) -> Unit,
    onExcludedExtensionsChange: (Set<String>) -> Unit,
    onScanLibrary: () -> Unit,
    onClearHistory: () -> Unit,
    onClearSearchHistory: () -> Unit,
    onClearArtworkCache: () -> Unit,
    onClearLyricsMetadata: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showExtDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onRefreshDiagnostics()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 152.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Text("Settings", style = MaterialTheme.typography.headlineLarge.copy(color = colors.textPrimary))
            Text(
                "Appearance, playback engine, scanning & offline diagnostics",
                style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
            )
        }

        // 1. Appearance
        item(key = "settings_appearance") {
            SettingsCard(title = "Appearance") {
                Text("Theme Mode", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SonoraThemeMode.entries.forEach { mode ->
                        val selected = settings.themeMode == mode
                        SelectablePill(
                            label = mode.label,
                            selected = selected,
                            modifier = Modifier.weight(1f).testTag("theme_${mode.name.lowercase()}"),
                            onClick = { onThemeModeChange(mode) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                ToggleRow(
                    title = "Dynamic Artwork Accents",
                    subtitle = "Extract WCAG-clamped colors from active album art",
                    checked = settings.dynamicArtworkAccent,
                    onCheckedChange = onDynamicAccentChange
                )
                Spacer(Modifier.height(10.dp))
                Text("Accent Palette", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = settings.accentPreset == preset
                        val swatchColor = Color(if (colors.isDark) preset.darkHex else preset.lightHex)
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onAccentPresetChange(preset) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) swatchColor.copy(alpha = 0.22f) else colors.elevated,
                            border = BorderStroke(if (selected) 1.5.dp else 0.75.dp, if (selected) swatchColor else colors.outline)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(12.dp).clip(CircleShape).background(swatchColor))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    preset.label,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Album Grid Density", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { cols ->
                        SelectablePill(
                            label = "$cols Columns",
                            selected = settings.albumGridColumns == cols,
                            modifier = Modifier.weight(1f),
                            onClick = { onGridColumnsChange(cols) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Default Visualizer Style", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VisualizerMode.entries, key = { it.name }) { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = settings.visualizerMode == mode,
                            onClick = { onVisualizerModeChange(mode) }
                        )
                    }
                }
            }
        }

        // 2. Playback (Audio & Video)
        item(key = "settings_playback") {
            SettingsCard(title = "Playback (Audio & Video)") {
                ToggleRow(
                    title = "Gapless Playback",
                    subtitle = "Seamless track transitions via Media3 ExoPlayer",
                    checked = settings.gaplessPlayback,
                    onCheckedChange = onGaplessChange
                )
                Spacer(Modifier.height(8.dp))
                ToggleRow(
                    title = "Resume After Interruption",
                    subtitle = "Restore playback automatically after transient audio loss",
                    checked = settings.autoResumePlayback,
                    onCheckedChange = onAutoResumeChange
                )
                Spacer(Modifier.height(12.dp))
                SliderHeader("Crossfade Duration", "${settings.crossfadeSeconds}s")
                Slider(
                    value = settings.crossfadeSeconds.toFloat(),
                    onValueChange = { onCrossfadeChange(it.toInt()) },
                    valueRange = 0f..12f,
                    steps = 11,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
                Spacer(Modifier.height(8.dp))
                Text("ReplayGain Normalization", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReplayGainMode.entries.forEach { mode ->
                        SelectablePill(
                            label = mode.label,
                            selected = settings.replayGainMode == mode,
                            modifier = Modifier.weight(1f),
                            onClick = { onReplayGainChange(mode) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SliderHeader("Default Playback Speed", String.format("%.2fx", settings.defaultPlaybackSpeed))
                Slider(
                    value = settings.defaultPlaybackSpeed,
                    onValueChange = { onDefaultSpeedChange(it) },
                    valueRange = 0.5f..2.0f,
                    steps = 5,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
                Spacer(Modifier.height(8.dp))
                Text("Video Decoder Preference", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecoderPreference.entries.forEach { pref ->
                        SelectablePill(
                            label = pref.label,
                            selected = settings.decoderPreference == pref,
                            modifier = Modifier.weight(1f),
                            onClick = { onDecoderPreferenceChange(pref) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                SliderHeader("Video Gesture Sensitivity", "${(settings.gestureSensitivity * 100).toInt()}%")
                Slider(
                    value = settings.gestureSensitivity,
                    onValueChange = { onGestureSensitivityChange(it) },
                    valueRange = 0.5f..1.8f,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
                Spacer(Modifier.height(8.dp))
                SliderHeader("Subtitle Font Size", "${settings.subtitleFontSizeSp.toInt()} sp")
                Slider(
                    value = settings.subtitleFontSizeSp,
                    onValueChange = { onSubtitleStyleChange(it, settings.subtitleColor) },
                    valueRange = 12f..28f,
                    colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SubtitleColorOption.entries.forEach { opt ->
                        SelectablePill(
                            label = opt.label,
                            selected = settings.subtitleColor == opt,
                            modifier = Modifier.weight(1f),
                            onClick = { onSubtitleStyleChange(settings.subtitleFontSizeSp, opt) }
                        )
                    }
                }
            }
        }

        // 3. Library & Scanning
        item(key = "settings_library") {
            SettingsCard(title = "Library & Scanning") {
                ToggleRow(
                    title = "Respect .nomedia Files",
                    subtitle = "Skip folders containing a .nomedia marker",
                    checked = settings.respectNoMedia,
                    onCheckedChange = onRespectNoMediaChange
                )
                Spacer(Modifier.height(12.dp))
                Text("Auto-Scan Frequency (WorkManager)", style = MaterialTheme.typography.labelLarge.copy(color = colors.textSecondary))
                Spacer(Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0 to "Manual", 6 to "6h", 12 to "12h", 24 to "24h").forEach { (hours, label) ->
                        SelectablePill(
                            label = label,
                            selected = settings.autoScanFrequencyHours == hours,
                            modifier = Modifier.weight(1f),
                            onClick = { onAutoScanHoursChange(hours) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                ActionRow(
                    icon = Icons.Rounded.FilterAltOff,
                    title = "Excluded File Extensions",
                    subtitle = if (settings.excludedExtensions.isEmpty()) "None excluded" else settings.excludedExtensions.joinToString(", ") { ".$it" },
                    onClick = { showExtDialog = true }
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                ActionRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Run Full Local Scan",
                    subtitle = "${settings.safTreeUris.size} mounted SAF tree(s) + MediaStore",
                    onClick = onScanLibrary
                )
            }
        }

        // 4. Privacy & Storage
        item(key = "settings_privacy") {
            SettingsCard(title = "Privacy & Storage") {
                ActionRow(
                    icon = Icons.Rounded.History,
                    title = "Erase Playback History",
                    subtitle = "${diagnostics.historyCount} saved entry(ies)",
                    onClick = onClearHistory
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                ActionRow(
                    icon = Icons.Rounded.SearchOff,
                    title = "Erase Search History",
                    subtitle = "${settings.searchHistory.size} recent search query(ies)",
                    onClick = onClearSearchHistory
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                ActionRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Clear Artwork & Palette Cache",
                    subtitle = "Currently ${Formatters.formatFileSize(diagnostics.artworkCacheBytes)}",
                    onClick = {
                        onClearArtworkCache()
                        onRefreshDiagnostics()
                    }
                )
                HorizontalDivider(color = colors.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 8.dp))
                ActionRow(
                    icon = Icons.Rounded.SubtitlesOff,
                    title = "Clear Local Lyrics Metadata",
                    subtitle = "${diagnostics.lyricsCount} cached lyrics record(s)",
                    onClick = {
                        onClearLyricsMetadata()
                        onRefreshDiagnostics()
                    }
                )
            }
        }

        // 5. About & Diagnostics
        item(key = "settings_diagnostics") {
            SettingsCard(title = "About & Diagnostics") {
                DiagnosticRow("App Version", "SONORA ${diagnostics.appVersion}")
                DiagnosticRow("Platform", diagnostics.androidVersion)
                DiagnosticRow("Hardware Equalizer", if (diagnostics.hasEqualizer) "Supported" else "Unavailable")
                DiagnosticRow("Bass Boost / Virtualizer", "${if (diagnostics.hasBassBoost) "Yes" else "No"} / ${if (diagnostics.hasVirtualizer) "Yes" else "No"}")
                DiagnosticRow("Loudness Enhancer", if (diagnostics.hasLoudnessEnhancer) "Supported" else "Unavailable")
                DiagnosticRow("Audio Session Visualizer", if (diagnostics.hasHardwareVisualizer) "API available (fallback active w/o mic perm)" else "Reactive mode")
                Spacer(Modifier.height(6.dp))
                Text("Audio Decoders: ${diagnostics.audioDecodersSummary}", style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary))
                Text("Video Decoders: ${diagnostics.videoDecodersSummary}", style = MaterialTheme.typography.labelSmall.copy(color = colors.textSecondary))
                HorizontalDivider(color = colors.outline.copy(alpha = 0.5f), modifier = Modifier.padding(vertical = 10.dp))
                ActionRow(
                    icon = Icons.Rounded.Description,
                    title = "Open-Source Licenses",
                    subtitle = "AndroidX Media3, Room, Coil, Compose, Palette",
                    onClick = { showLicensesDialog = true }
                )
            }
        }

        // Offline Privacy Badge
        item(key = "settings_offline_badge") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                border = BorderStroke(0.75.dp, colors.success.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = colors.success)
                    Column {
                        Text("Zero Network Permissions", style = MaterialTheme.typography.titleSmall.copy(color = colors.textPrimary))
                        Text(
                            "SONORA declares no INTERNET, RECORD_AUDIO, or MANAGE_EXTERNAL_STORAGE permission. Everything runs offline on device.",
                            style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary)
                        )
                    }
                }
            }
        }
    }

    if (showExtDialog) {
        var text by remember(settings.excludedExtensions) {
            mutableStateOf(settings.excludedExtensions.joinToString(", "))
        }
        AlertDialog(
            onDismissRequest = { showExtDialog = false },
            containerColor = colors.elevated,
            title = { Text("Excluded Extensions", color = colors.textPrimary) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Comma-separated (e.g. ogg, amr, 3gp)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val set = text.split(',').map { it.trim().lowercase().removePrefix(".") }.filter { it.isNotEmpty() }.toSet()
                    onExcludedExtensionsChange(set)
                    showExtDialog = false
                }) { Text("Save", color = colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showExtDialog = false }) { Text("Cancel", color = colors.textSecondary) }
            }
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = colors.elevated,
            title = { Text("Open-Source Licenses", color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("• AndroidX Compose, Material 3 & Navigation (Apache 2.0)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text("• AndroidX Media3 ExoPlayer & Session (Apache 2.0)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text("• AndroidX Room, DataStore, WorkManager & Palette (Apache 2.0)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text("• Coil Image Loading (Apache 2.0)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Text("• Kotlin Coroutines (Apache 2.0)", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicensesDialog = false }) { Text("Close", color = colors.accent) }
            }
        )
    }
}

@Composable
private fun SelectablePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SonoraTheme.colors
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) colors.accent else colors.elevated,
        border = BorderStroke(0.75.dp, if (selected) colors.accent else colors.outline)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) Color(0xFF140D2A) else colors.textPrimary,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SliderHeader(title: String, valueLabel: String) {
    val colors = SonoraTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.bodyMedium)
        Text(valueLabel, color = colors.accent, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val colors = SonoraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        Spacer(Modifier.width(10.dp))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(color = colors.textPrimary, fontWeight = FontWeight.Medium))
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = SonoraTheme.colors
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = colors.surface,
        border = BorderStroke(0.75.dp, colors.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall.copy(color = colors.accent))
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = SonoraTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = SonoraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = colors.accent)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(color = colors.textSecondary))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
    }
}
