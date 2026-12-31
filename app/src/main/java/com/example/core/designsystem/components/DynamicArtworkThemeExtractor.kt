package com.example.core.designsystem.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.core.designsystem.tokens.AmbientAmber
import com.example.core.designsystem.tokens.AmbientCyan
import com.example.core.designsystem.tokens.AmbientDeepBlue
import com.example.core.designsystem.tokens.AmbientMagenta
import com.example.core.designsystem.tokens.DarkBackground
import com.example.core.designsystem.tokens.DarkPrimary
import com.example.core.designsystem.tokens.LightBackground
import com.example.core.designsystem.tokens.LightPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Immutable
data class DynamicArtworkPalette(
    val dominant: Color = AmbientDeepBlue,
    val vibrant: Color = AmbientMagenta,
    val muted: Color = AmbientAmber,
    val darkVibrant: Color = AmbientCyan,
    val darkAccent: Color = DarkPrimary,
    val lightAccent: Color = LightPrimary,
    val playerSurface: Color = Color(0xFF171A24),
    val onPlayerPrimary: Color = Color(0xFFF6F3FF),
    val onPlayerSecondary: Color = Color(0xB3F6F3FF),
    val playerAccentPill: Color = Color(0xFFF0F6BD),
    val onPlayerAccentPill: Color = Color(0xFF1F2217),
    val sheetSurface: Color = Color(0xFF282B26),
    val sheetCardSurface: Color = Color(0xFF343731),
    val miniPlayerBg: Color = Color(0xFF1E222A),
    val onMiniPlayer: Color = Color(0xFFF6F3FF)
)

/**
 * Offline artwork theme extractor backed by AndroidX Palette, the shared bounded Coil ImageLoader,
 * an in-memory LRU cache keyed by mediaId/uri, and WCAG AA contrast clamping.
 * Supports both rich dark player surfaces (deep maroon/olive/slate) and soft pastel light surfaces.
 */
object DynamicArtworkThemeExtractor {

    private val cache = LruCache<String, DynamicArtworkPalette>(48)

    fun clearCache() {
        cache.evictAll()
    }

    suspend fun extract(
        context: Context,
        cacheKey: String,
        artworkUri: String?,
        fallbackRes: Int?
    ): DynamicArtworkPalette? {
        cache.get(cacheKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            val data: Any = artworkUri?.let(Uri::parse) ?: fallbackRes ?: return@withContext null
            val imageLoader = Coil.imageLoader(context.applicationContext)
            val request = ImageRequest.Builder(context.applicationContext)
                .data(data)
                .size(128)
                .allowHardware(false)
                .build()

            val result = runCatching { imageLoader.execute(request) }.getOrNull()
            val drawable = (result as? SuccessResult)?.drawable
            val bmp = (drawable as? BitmapDrawable)?.bitmap ?: return@withContext null
            val extracted = fromBitmap(bmp)
            cache.put(cacheKey, extracted)
            extracted
        }
    }

    fun fromBitmap(bitmap: Bitmap): DynamicArtworkPalette {
        val p = Palette.from(bitmap).maximumColorCount(16).generate()
        val dominant = p.dominantSwatch?.rgb?.let(::Color) ?: AmbientDeepBlue
        val vibrant = p.vibrantSwatch?.rgb?.let(::Color) ?: AmbientMagenta
        val muted = p.mutedSwatch?.rgb?.let(::Color) ?: AmbientAmber
        val darkVibrant = p.darkVibrantSwatch?.rgb?.let(::Color) ?: AmbientCyan
        val rawAccent = p.lightVibrantSwatch?.rgb?.let(::Color)
            ?: p.vibrantSwatch?.rgb?.let(::Color)
            ?: DarkPrimary

        val darkAccent = ensureContrast(
            foreground = rawAccent,
            background = DarkBackground,
            minRatio = 4.5,
            lighten = true
        )
        val lightAccent = ensureContrast(
            foreground = p.darkVibrantSwatch?.rgb?.let(::Color) ?: rawAccent,
            background = LightBackground,
            minRatio = 4.5,
            lighten = false
        )

        // Choose full-bleed player background from artwork's natural brightness & hue
        val seedColor = p.dominantSwatch?.rgb?.let(::Color)
            ?: p.mutedSwatch?.rgb?.let(::Color)
            ?: p.darkMutedSwatch?.rgb?.let(::Color)
            ?: AmbientDeepBlue
        val seedHsl = FloatArray(3)
        ColorUtils.colorToHSL(seedColor.toArgb(), seedHsl)
        val isPastelLight = seedHsl[2] > 0.62f && seedHsl[1] < 0.48f

        val playerSurface = if (isPastelLight) {
            val lightHsl = floatArrayOf(seedHsl[0], seedHsl[1].coerceIn(0.14f, 0.28f), seedHsl[2].coerceIn(0.76f, 0.85f))
            Color(ColorUtils.HSLToColor(lightHsl))
        } else {
            val darkHsl = floatArrayOf(seedHsl[0], seedHsl[1].coerceIn(0.14f, 0.56f), seedHsl[2].coerceIn(0.13f, 0.24f))
            Color(ColorUtils.HSLToColor(darkHsl))
        }

        val isLightSurface = playerSurface.luminance() > 0.48f
        val onPlayerPrimary = if (isLightSurface) {
            Color(0xFF281F1B)
        } else {
            Color(0xFFF6F2F0)
        }
        val onPlayerSecondary = onPlayerPrimary.copy(alpha = if (isLightSurface) 0.64f else 0.68f)

        // Soft tinted active pill (cream/pastel harmony matching Lark Player sheets)
        val pillHue = if (seedHsl[1] < 0.12f) 68f else seedHsl[0]
        val playerAccentPill = Color(
            ColorUtils.HSLToColor(
                floatArrayOf(
                    pillHue,
                    if (isLightSurface) 0.24f else 0.64f,
                    if (isLightSurface) 0.24f else 0.87f
                )
            )
        )
        val onPlayerAccentPill = if (playerAccentPill.luminance() > 0.48f) {
            Color(0xFF1F2217)
        } else {
            Color(0xFFF6F3FF)
        }

        // Harmonized dark overlay sheet tinted subtly with the artwork hue
        val sheetSurface = Color(
            ColorUtils.HSLToColor(floatArrayOf(seedHsl[0], seedHsl[1].coerceAtMost(0.14f), 0.18f))
        )
        val sheetCardSurface = Color(
            ColorUtils.HSLToColor(floatArrayOf(seedHsl[0], seedHsl[1].coerceAtMost(0.14f), 0.23f))
        )

        // Mini-player stays rich & dark-tinted for crisp readability over library lists
        val miniPlayerBg = Color(
            ColorUtils.HSLToColor(floatArrayOf(seedHsl[0], seedHsl[1].coerceIn(0.18f, 0.42f), 0.22f))
        )
        val onMiniPlayer = ensureContrast(Color(0xFFF7F4FF), miniPlayerBg, minRatio = 7.0, lighten = true)

        return DynamicArtworkPalette(
            dominant = dominant,
            vibrant = vibrant,
            muted = muted,
            darkVibrant = darkVibrant,
            darkAccent = darkAccent,
            lightAccent = lightAccent,
            playerSurface = playerSurface,
            onPlayerPrimary = onPlayerPrimary,
            onPlayerSecondary = onPlayerSecondary,
            playerAccentPill = playerAccentPill,
            onPlayerAccentPill = onPlayerAccentPill,
            sheetSurface = sheetSurface,
            sheetCardSurface = sheetCardSurface,
            miniPlayerBg = miniPlayerBg,
            onMiniPlayer = onMiniPlayer
        )
    }

    /**
     * Adjusts foreground luminance in HSL space until WCAG contrast against background >= minRatio.
     */
    fun ensureContrast(
        foreground: Color,
        background: Color,
        minRatio: Double = 4.5,
        lighten: Boolean = background.luminance() < 0.5f
    ): Color {
        var argb = foreground.toArgb()
        val bgArgb = background.toArgb()
        if (ColorUtils.calculateContrast(argb, bgArgb) >= minRatio) {
            return foreground
        }
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        hsl[1] = hsl[1].coerceAtLeast(0.32f)
        repeat(18) {
            hsl[2] = if (lighten) (hsl[2] + 0.04f).coerceAtMost(0.92f) else (hsl[2] - 0.04f).coerceAtLeast(0.16f)
            argb = ColorUtils.HSLToColor(hsl)
            if (ColorUtils.calculateContrast(argb, bgArgb) >= minRatio) {
                return Color(argb)
            }
        }
        return if (lighten) Color(0xFFD6C8FF) else Color(0xFF4C2FA3)
    }
}
