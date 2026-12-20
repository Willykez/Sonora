package com.example.core.designsystem.components

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import com.example.core.designsystem.tokens.AmbientAmber
import com.example.core.designsystem.tokens.AmbientCyan
import com.example.core.designsystem.tokens.AmbientDeepBlue
import com.example.core.designsystem.tokens.AmbientMagenta

@Immutable
data class AmbientPalette(
    val topLeft: Color = AmbientMagenta,
    val topRight: Color = AmbientAmber,
    val midRight: Color = AmbientCyan,
    val bottom: Color = AmbientDeepBlue,
    val accent: Color = Color(0xFFA78BFA),
    val lightAccent: Color = Color(0xFF7550D8)
)

@Composable
fun rememberAmbientPalette(
    context: Context,
    artworkUri: String?,
    fallbackRes: Int? = null,
    cacheKey: String = artworkUri ?: "res_${fallbackRes ?: 0}"
): AmbientPalette {
    var palette by remember(cacheKey) { mutableStateOf(AmbientPalette()) }

    LaunchedEffect(cacheKey, artworkUri, fallbackRes) {
        val extracted = DynamicArtworkThemeExtractor.extract(
            context = context,
            cacheKey = cacheKey,
            artworkUri = artworkUri,
            fallbackRes = fallbackRes
        )
        if (extracted != null) {
            palette = AmbientPalette(
                topLeft = extracted.vibrant,
                topRight = extracted.muted,
                midRight = extracted.darkVibrant,
                bottom = extracted.dominant,
                accent = extracted.darkAccent,
                lightAccent = extracted.lightAccent
            )
        }
    }
    return palette
}
