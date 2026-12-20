package com.example

import android.app.Application
import android.media.MediaCodecList
import android.os.Build
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.core.database.SonoraDatabase
import com.example.core.datastore.SonoraPreferences
import com.example.core.designsystem.components.DynamicArtworkThemeExtractor
import com.example.core.domain.model.DeviceDiagnostics
import com.example.core.filesystem.MediaStorageRepository
import com.example.data.repository.MediaRepository
import com.example.data.scanner.LocalMediaScanner
import com.example.feature.lyrics.LyricsRepository
import com.example.playback.audio.AudioPlaybackCoordinator
import com.example.playback.audio.CrossfadeCoordinator
import com.example.playback.effects.AudioEffectsManager
import com.example.playback.engine.SonoraPlaybackController
import com.example.playback.queue.QueueManager
import com.example.playback.video.VideoPlaybackCoordinator
import com.example.playback.visualizer.AudioVisualizerManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
import java.io.File

class SonoraAppContainer(private val application: Application) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val database: SonoraDatabase = SonoraDatabase.create(application)
    val preferences: SonoraPreferences = SonoraPreferences(application)
    val storageRepository: MediaStorageRepository = MediaStorageRepository(application)
    val repository: MediaRepository = MediaRepository(database)
    val scanner: LocalMediaScanner = LocalMediaScanner(application, database)
    val lyricsRepository: LyricsRepository = LyricsRepository(application, database.lyricsDao())
    val audioEffectsManager: AudioEffectsManager = AudioEffectsManager(database.libraryMetaDao(), applicationScope)
    val visualizerManager: AudioVisualizerManager = AudioVisualizerManager(applicationScope)
    val crossfadeCoordinator: CrossfadeCoordinator = CrossfadeCoordinator(applicationScope)
    val queueManager: QueueManager = QueueManager(
        mediaDao = database.mediaDao(),
        playlistDao = database.playlistDao(),
        preferences = preferences,
        scope = applicationScope
    )
    val audioCoordinator: AudioPlaybackCoordinator = AudioPlaybackCoordinator(
        mediaDao = database.mediaDao(),
        progressDao = database.progressDao(),
        preferences = preferences,
        scope = applicationScope
    )
    val videoCoordinator: VideoPlaybackCoordinator = VideoPlaybackCoordinator(
        context = application,
        progressDao = database.progressDao(),
        scope = applicationScope
    )
    val playbackController: SonoraPlaybackController = SonoraPlaybackController(
        context = application,
        queueManager = queueManager,
        audioCoordinator = audioCoordinator,
        videoCoordinator = videoCoordinator,
        scope = applicationScope
    )

    fun imageCacheDir(): File = File(application.cacheDir, "sonora_image_cache")

    suspend fun getArtworkCacheBytes(): Long = withContext(Dispatchers.IO) {
        val dir = imageCacheDir()
        if (!dir.exists()) 0L else dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearAllArtworkCaches() = withContext(Dispatchers.IO) {
        DynamicArtworkThemeExtractor.clearCache()
        runCatching { imageCacheDir().deleteRecursively() }
    }

    suspend fun clearAllLyricsMetadata() = withContext(Dispatchers.IO) {
        runCatching {
            database.openHelper.writableDatabase.execSQL("DELETE FROM lyrics")
        }
    }

    suspend fun collectDiagnostics(historyCount: Int): DeviceDiagnostics = withContext(Dispatchers.IO) {
        val fx = audioEffectsManager.state.value
        val codecs = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { !it.isEncoder }
        }.getOrDefault(emptyList())
        val audioTypes = codecs.flatMap { it.supportedTypes.toList() }
            .filter { it.startsWith("audio/") }
            .map { it.substringAfter('/').uppercase() }
            .distinct()
            .take(8)
        val videoTypes = codecs.flatMap { it.supportedTypes.toList() }
            .filter { it.startsWith("video/") }
            .map { it.substringAfter('/').uppercase() }
            .distinct()
            .take(6)

        val lyricsCount = runCatching {
            database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM lyrics").use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }.getOrDefault(0)

        DeviceDiagnostics(
            appVersion = BuildConfig.VERSION_NAME,
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            hasEqualizer = fx.supportsEqualizer,
            hasBassBoost = fx.supportsBassBoost,
            hasVirtualizer = fx.supportsVirtualizer,
            hasLoudnessEnhancer = fx.supportsLoudnessEnhancer,
            hasHardwareVisualizer = visualizerManager.hasNativeVisualizerSupport(),
            audioDecodersSummary = if (audioTypes.isEmpty()) "System default" else audioTypes.joinToString(", "),
            videoDecodersSummary = if (videoTypes.isEmpty()) "System default" else videoTypes.joinToString(", "),
            artworkCacheBytes = getArtworkCacheBytes(),
            lyricsCount = lyricsCount,
            historyCount = historyCount
        )
    }
}

class SonoraApplication : Application(), ImageLoaderFactory {
    lateinit var container: SonoraAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = SonoraAppContainer(this)
        container.playbackController.connect()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(cacheDir, "sonora_image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L) // 64 MB bounded offline cache
                    .build()
            }
            .allowRgb565(true)
            .respectCacheHeaders(false)
            .crossfade(false) // Composables control crossfade respecting reduced motion
            .build()
    }
}
