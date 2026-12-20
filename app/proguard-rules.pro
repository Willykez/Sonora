# SONORA Release ProGuard / R8 Rules
# Note: isMinifyEnabled defaults to false in app/build.gradle.kts to guarantee
# smooth reflection compatibility across Media3 & AndroidX; these rules ensure
# release builds stay safe if R8 shrinking/obfuscation is enabled later.

# Preserve readable stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin Metadata & Enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Room Database Entities, DAOs, and Generated Implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class **_Impl { *; }
-dontwarn androidx.room.paging.**

# AndroidX Media3 (ExoPlayer, MediaSession, Notifications)
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Coil Image Loading
-keep class coil.** { *; }
-dontwarn coil.**

# DataStore & Coroutines
-keep class androidx.datastore.** { *; }
-dontwarn kotlinx.coroutines.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# AndroidX Palette & WorkManager
-keep class androidx.palette.** { *; }
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-dontwarn androidx.work.**

# SONORA Domain Models & Playback Service
-keep class com.example.core.domain.model.** { *; }
-keep class com.example.playback.service.SonoraPlaybackService { *; }
