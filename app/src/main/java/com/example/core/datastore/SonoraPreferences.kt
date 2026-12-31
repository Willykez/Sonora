package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.theme.SonoraThemeMode
import com.example.core.domain.model.AccentPreset
import com.example.core.domain.model.DecoderPreference
import com.example.core.domain.model.HomeSectionConfig
import com.example.core.domain.model.HomeSectionId
import com.example.core.domain.model.RepeatModeState
import com.example.core.domain.model.ReplayGainMode
import com.example.core.domain.model.SubtitleColorOption
import com.example.core.domain.model.VisualizerStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_settings"
)

data class PersistedQueueState(
    val mediaIds: List<Long> = emptyList(),
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeState = RepeatModeState.OFF,
    val playbackSpeed: Float = 1.0f
)

data class SonoraSettings(
    val themeMode: SonoraThemeMode = SonoraThemeMode.DARK,
    val dynamicArtworkAccent: Boolean = true,
    val accentPreset: AccentPreset = AccentPreset.VIOLET,
    val albumGridColumns: Int = 3,
    val gaplessPlayback: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val replayGainMode: ReplayGainMode = ReplayGainMode.TRACK,
    val autoResumePlayback: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val decoderPreference: DecoderPreference = DecoderPreference.AUTO,
    val gestureSensitivity: Float = 1.0f,
    val subtitleFontSizeSp: Float = 16f,
    val subtitleColor: SubtitleColorOption = SubtitleColorOption.WHITE,
    val respectNoMedia: Boolean = true,
    val autoScanFrequencyHours: Int = 0,
    val excludedExtensions: Set<String> = emptySet(),
    val safTreeUris: Set<String> = emptySet(),
    val homeLayout: List<HomeSectionConfig> = HomeSectionConfig.DEFAULT_LAYOUT,
    val searchHistory: List<String> = emptyList(),
    val lastAudioMediaId: Long = -1L,
    val lastAudioPositionMs: Long = 0L,
    val visualizerEnabled: Boolean = true,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.HARMONY,
    val sleepPlayLastToEnd: Boolean = true
)

class SonoraPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_ACCENT = booleanPreferencesKey("dynamic_accent")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val ALBUM_GRID_COLUMNS = intPreferencesKey("album_grid_columns")
        val GAPLESS = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_seconds")
        val REPLAY_GAIN_MODE = stringPreferencesKey("replay_gain_mode")
        val AUTO_RESUME = booleanPreferencesKey("auto_resume")
        val DEFAULT_SPEED = floatPreferencesKey("default_playback_speed")
        val DECODER_PREF = stringPreferencesKey("decoder_preference")
        val GESTURE_SENSITIVITY = floatPreferencesKey("gesture_sensitivity")
        val SUBTITLE_FONT_SP = floatPreferencesKey("subtitle_font_sp")
        val SUBTITLE_COLOR = stringPreferencesKey("subtitle_color")
        val RESPECT_NO_MEDIA = booleanPreferencesKey("respect_no_media")
        val AUTO_SCAN_HOURS = intPreferencesKey("auto_scan_hours")
        val EXCLUDED_EXTENSIONS = stringSetPreferencesKey("excluded_extensions")
        val SAF_TREE_URIS = stringSetPreferencesKey("saf_tree_uris")
        val HOME_LAYOUT = stringPreferencesKey("home_layout")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
        val LAST_AUDIO_ID = stringPreferencesKey("last_audio_id")
        val LAST_AUDIO_POS = stringPreferencesKey("last_audio_pos")
        val QUEUE_MEDIA_IDS = stringPreferencesKey("queue_media_ids")
        val QUEUE_INDEX = intPreferencesKey("queue_index")
        val QUEUE_SHUFFLE = booleanPreferencesKey("queue_shuffle")
        val QUEUE_REPEAT = stringPreferencesKey("queue_repeat")
        val QUEUE_SPEED = floatPreferencesKey("queue_speed")
        val VISUALIZER_ENABLED = booleanPreferencesKey("visualizer_enabled")
        val VISUALIZER_STYLE = stringPreferencesKey("visualizer_style")
        val SLEEP_PLAY_LAST_TO_END = booleanPreferencesKey("sleep_play_last_to_end")
    }

    val settings: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { SonoraThemeMode.valueOf(it) }.getOrNull()
        } ?: SonoraThemeMode.DARK
        val accentPreset = prefs[Keys.ACCENT_PRESET]?.let {
            runCatching { AccentPreset.valueOf(it) }.getOrNull()
        } ?: AccentPreset.VIOLET
        val replayGain = prefs[Keys.REPLAY_GAIN_MODE]?.let {
            runCatching { ReplayGainMode.valueOf(it) }.getOrNull()
        } ?: ReplayGainMode.TRACK
        val decoderPref = prefs[Keys.DECODER_PREF]?.let {
            runCatching { DecoderPreference.valueOf(it) }.getOrNull()
        } ?: DecoderPreference.AUTO
        val subColor = prefs[Keys.SUBTITLE_COLOR]?.let {
            runCatching { SubtitleColorOption.valueOf(it) }.getOrNull()
        } ?: SubtitleColorOption.WHITE
        val homeLayout = decodeHomeLayout(prefs[Keys.HOME_LAYOUT])
        val searchHistory = prefs[Keys.SEARCH_HISTORY]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

        SonoraSettings(
            themeMode = theme,
            dynamicArtworkAccent = prefs[Keys.DYNAMIC_ACCENT] ?: true,
            accentPreset = accentPreset,
            albumGridColumns = (prefs[Keys.ALBUM_GRID_COLUMNS] ?: 3).coerceIn(2, 4),
            gaplessPlayback = prefs[Keys.GAPLESS] ?: true,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 12),
            replayGainMode = replayGain,
            autoResumePlayback = prefs[Keys.AUTO_RESUME] ?: true,
            defaultPlaybackSpeed = (prefs[Keys.DEFAULT_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f),
            decoderPreference = decoderPref,
            gestureSensitivity = (prefs[Keys.GESTURE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 1.8f),
            subtitleFontSizeSp = (prefs[Keys.SUBTITLE_FONT_SP] ?: 16f).coerceIn(12f, 28f),
            subtitleColor = subColor,
            respectNoMedia = prefs[Keys.RESPECT_NO_MEDIA] ?: true,
            autoScanFrequencyHours = (prefs[Keys.AUTO_SCAN_HOURS] ?: 0).coerceIn(0, 24),
            excludedExtensions = prefs[Keys.EXCLUDED_EXTENSIONS] ?: emptySet(),
            safTreeUris = prefs[Keys.SAF_TREE_URIS] ?: emptySet(),
            homeLayout = homeLayout,
            searchHistory = searchHistory,
            lastAudioMediaId = prefs[Keys.LAST_AUDIO_ID]?.toLongOrNull() ?: -1L,
            lastAudioPositionMs = prefs[Keys.LAST_AUDIO_POS]?.toLongOrNull() ?: 0L,
            visualizerEnabled = prefs[Keys.VISUALIZER_ENABLED] ?: true,
            visualizerStyle = prefs[Keys.VISUALIZER_STYLE]?.let {
                runCatching { VisualizerStyle.valueOf(it) }.getOrNull()
            } ?: VisualizerStyle.HARMONY,
            sleepPlayLastToEnd = prefs[Keys.SLEEP_PLAY_LAST_TO_END] ?: true
        )
    }

    suspend fun getPersistedQueueState(): PersistedQueueState {
        val prefs = context.sonoraDataStore.data.first()
        val ids = prefs[Keys.QUEUE_MEDIA_IDS]
            ?.split(',')
            ?.mapNotNull { it.trim().toLongOrNull() }
            ?: emptyList()
        val repeat = prefs[Keys.QUEUE_REPEAT]?.let {
            runCatching { RepeatModeState.valueOf(it) }.getOrNull()
        } ?: RepeatModeState.OFF
        return PersistedQueueState(
            mediaIds = ids,
            currentIndex = (prefs[Keys.QUEUE_INDEX] ?: 0).coerceAtLeast(0),
            positionMs = prefs[Keys.LAST_AUDIO_POS]?.toLongOrNull() ?: 0L,
            shuffleEnabled = prefs[Keys.QUEUE_SHUFFLE] ?: false,
            repeatMode = repeat,
            playbackSpeed = (prefs[Keys.QUEUE_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
        )
    }

    suspend fun savePersistedQueueState(state: PersistedQueueState) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.QUEUE_MEDIA_IDS] = state.mediaIds.joinToString(",")
            prefs[Keys.QUEUE_INDEX] = state.currentIndex.coerceAtLeast(0)
            prefs[Keys.LAST_AUDIO_POS] = state.positionMs.coerceAtLeast(0L).toString()
            prefs[Keys.QUEUE_SHUFFLE] = state.shuffleEnabled
            prefs[Keys.QUEUE_REPEAT] = state.repeatMode.name
            prefs[Keys.QUEUE_SPEED] = state.playbackSpeed.coerceIn(0.5f, 2.0f)
            state.mediaIds.getOrNull(state.currentIndex)?.let { id ->
                prefs[Keys.LAST_AUDIO_ID] = id.toString()
            }
        }
    }

    suspend fun setThemeMode(mode: SonoraThemeMode) {
        context.sonoraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicAccent(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.DYNAMIC_ACCENT] = enabled }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.sonoraDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setAlbumGridColumns(cols: Int) {
        context.sonoraDataStore.edit { it[Keys.ALBUM_GRID_COLUMNS] = cols.coerceIn(2, 4) }
    }

    suspend fun setGapless(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.GAPLESS] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.sonoraDataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 12) }
    }

    suspend fun setReplayGainMode(mode: ReplayGainMode) {
        context.sonoraDataStore.edit { it[Keys.REPLAY_GAIN_MODE] = mode.name }
    }

    suspend fun setAutoResume(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.AUTO_RESUME] = enabled }
    }

    suspend fun setDefaultPlaybackSpeed(speed: Float) {
        context.sonoraDataStore.edit { it[Keys.DEFAULT_SPEED] = speed.coerceIn(0.5f, 2.0f) }
    }

    suspend fun setDecoderPreference(pref: DecoderPreference) {
        context.sonoraDataStore.edit { it[Keys.DECODER_PREF] = pref.name }
    }

    suspend fun setGestureSensitivity(value: Float) {
        context.sonoraDataStore.edit { it[Keys.GESTURE_SENSITIVITY] = value.coerceIn(0.5f, 1.8f) }
    }

    suspend fun setSubtitleStyle(fontSizeSp: Float, color: SubtitleColorOption) {
        context.sonoraDataStore.edit {
            it[Keys.SUBTITLE_FONT_SP] = fontSizeSp.coerceIn(12f, 28f)
            it[Keys.SUBTITLE_COLOR] = color.name
        }
    }

    suspend fun setRespectNoMedia(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.RESPECT_NO_MEDIA] = enabled }
    }

    suspend fun setAutoScanFrequencyHours(hours: Int) {
        context.sonoraDataStore.edit { it[Keys.AUTO_SCAN_HOURS] = hours.coerceIn(0, 24) }
    }

    suspend fun setExcludedExtensions(extensions: Set<String>) {
        val cleaned = extensions.map { it.trim().lowercase().removePrefix(".") }.filter { it.isNotEmpty() }.toSet()
        context.sonoraDataStore.edit { it[Keys.EXCLUDED_EXTENSIONS] = cleaned }
    }

    suspend fun saveHomeLayout(layout: List<HomeSectionConfig>) {
        val encoded = layout.joinToString(",") { "${it.id.name}:${if (it.visible) 1 else 0}" }
        context.sonoraDataStore.edit { it[Keys.HOME_LAYOUT] = encoded }
    }

    suspend fun resetHomeLayout() {
        saveHomeLayout(HomeSectionConfig.DEFAULT_LAYOUT)
    }

    suspend fun addSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && !it.equals(trimmed, ignoreCase = true) }
                ?: emptyList()
            val updated = (listOf(trimmed) + current).take(12)
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString("\n")
        }
    }

    suspend fun clearSearchHistory() {
        context.sonoraDataStore.edit { it.remove(Keys.SEARCH_HISTORY) }
    }

    suspend fun addSafTreeUri(uriString: String) {
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current + uriString
        }
    }

    suspend fun removeSafTreeUri(uriString: String) {
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.SAF_TREE_URIS] ?: emptySet()
            prefs[Keys.SAF_TREE_URIS] = current - uriString
        }
    }

    suspend fun saveLastAudioCheckpoint(mediaId: Long, positionMs: Long) {
        context.sonoraDataStore.edit {
            it[Keys.LAST_AUDIO_ID] = mediaId.toString()
            it[Keys.LAST_AUDIO_POS] = positionMs.coerceAtLeast(0L).toString()
        }
    }

    suspend fun setVisualizerEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.VISUALIZER_ENABLED] = enabled }
    }

    suspend fun setVisualizerStyle(style: VisualizerStyle) {
        context.sonoraDataStore.edit { it[Keys.VISUALIZER_STYLE] = style.name }
    }

    suspend fun setSleepPlayLastToEnd(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SLEEP_PLAY_LAST_TO_END] = enabled }
    }

    private fun decodeHomeLayout(raw: String?): List<HomeSectionConfig> {
        if (raw.isNullOrBlank()) return HomeSectionConfig.DEFAULT_LAYOUT
        val parsed = raw.split(',').mapNotNull { entry ->
            val parts = entry.split(':')
            if (parts.size != 2) return@mapNotNull null
            val id = runCatching { HomeSectionId.valueOf(parts[0]) }.getOrNull() ?: return@mapNotNull null
            HomeSectionConfig(id = id, visible = parts[1] == "1")
        }
        val existingIds = parsed.map { it.id }.toSet()
        val missing = HomeSectionId.entries.filter { it !in existingIds }.map { HomeSectionConfig(it, true) }
        return (parsed + missing).distinctBy { it.id }
    }
}
