package com.example.core.designsystem.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.designsystem.tokens.*

enum class SonoraThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Light")
}

@Immutable
data class SonoraExtendedColors(
    val background: Color,
    val surface: Color,
    val elevated: Color,
    val surfaceHighest: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentBlue: Color,
    val error: Color,
    val success: Color,
    val outline: Color,
    val badgeGold: Color,
    val badgeGoldBg: Color,
    val glass: Color,
    val glassElevated: Color,
    val playButtonContainer: Color,
    val playButtonContent: Color,
    val isDark: Boolean
)

val LocalSonoraColors = staticCompositionLocalOf {
    SonoraExtendedColors(
        background = DarkBackground,
        surface = DarkSurface,
        elevated = DarkElevated,
        surfaceHighest = DarkSurfaceHighest,
        textPrimary = DarkTextPrimary,
        textSecondary = DarkTextSecondary,
        textMuted = DarkTextMuted,
        accent = DarkPrimary,
        accentBlue = DarkAccentBlue,
        error = DarkError,
        success = DarkSuccess,
        outline = DarkOutline,
        badgeGold = DarkBadgeGold,
        badgeGoldBg = DarkBadgeGoldBg,
        glass = DarkGlass,
        glassElevated = DarkGlassElevated,
        playButtonContainer = Color(0xFFDCD3FF),
        playButtonContent = Color(0xFF140D2B),
        isDark = true
    )
}

object SonoraTheme {
    val colors: SonoraExtendedColors
        @Composable get() = LocalSonoraColors.current
}

private val SonoraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SonoraTheme(
    themeMode: SonoraThemeMode = SonoraThemeMode.DARK,
    dynamicAccent: Color? = null,
    accentPresetHex: Long? = null,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        SonoraThemeMode.SYSTEM -> isSystemInDarkTheme()
        SonoraThemeMode.DARK, SonoraThemeMode.AMOLED -> true
        SonoraThemeMode.LIGHT -> false
    }
    val useAmoled = themeMode == SonoraThemeMode.AMOLED

    val targetPrimary = dynamicAccent
        ?: accentPresetHex?.let(::Color)
        ?: if (useDark) DarkPrimary else LightPrimary

    val primary = if (reducedMotion) {
        targetPrimary
    } else {
        androidx.compose.animation.animateColorAsState(
            targetValue = targetPrimary,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 360),
            label = "sonora_primary_accent"
        ).value
    }

    val extendedColors = if (useDark) {
        SonoraExtendedColors(
            background = if (useAmoled) AmoledBackground else DarkBackground,
            surface = if (useAmoled) AmoledSurface else DarkSurface,
            elevated = if (useAmoled) AmoledElevated else DarkElevated,
            surfaceHighest = DarkSurfaceHighest,
            textPrimary = DarkTextPrimary,
            textSecondary = DarkTextSecondary,
            textMuted = DarkTextMuted,
            accent = primary,
            accentBlue = DarkAccentBlue,
            error = DarkError,
            success = DarkSuccess,
            outline = if (useAmoled) AmoledOutline else DarkOutline,
            badgeGold = DarkBadgeGold,
            badgeGoldBg = DarkBadgeGoldBg,
            glass = DarkGlass,
            glassElevated = DarkGlassElevated,
            playButtonContainer = Color(0xFFDDD5FF),
            playButtonContent = Color(0xFF120B26),
            isDark = true
        )
    } else {
        SonoraExtendedColors(
            background = LightBackground,
            surface = LightSurface,
            elevated = LightElevated,
            surfaceHighest = LightSurfaceHighest,
            textPrimary = LightTextPrimary,
            textSecondary = LightTextSecondary,
            textMuted = LightTextMuted,
            accent = primary,
            accentBlue = LightAccentBlue,
            error = LightError,
            success = LightSuccess,
            outline = LightOutline,
            badgeGold = LightBadgeGold,
            badgeGoldBg = LightBadgeGoldBg,
            glass = LightGlass,
            glassElevated = LightGlassElevated,
            playButtonContainer = primary,
            playButtonContent = Color.White,
            isDark = false
        )
    }

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = DarkOnPrimary,
            primaryContainer = DarkPrimaryContainer,
            onPrimaryContainer = DarkOnPrimaryContainer,
            secondary = DarkAccentBlue,
            background = extendedColors.background,
            onBackground = extendedColors.textPrimary,
            surface = extendedColors.surface,
            onSurface = extendedColors.textPrimary,
            surfaceVariant = extendedColors.elevated,
            onSurfaceVariant = extendedColors.textSecondary,
            outline = extendedColors.outline,
            error = extendedColors.error,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = LightOnPrimary,
            primaryContainer = LightPrimaryContainer,
            onPrimaryContainer = LightOnPrimaryContainer,
            secondary = LightAccentBlue,
            background = extendedColors.background,
            onBackground = extendedColors.textPrimary,
            surface = extendedColors.surface,
            onSurface = extendedColors.textPrimary,
            surfaceVariant = extendedColors.elevated,
            onSurfaceVariant = extendedColors.textSecondary,
            outline = extendedColors.outline,
            error = extendedColors.error,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalSonoraColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SonoraTypography,
            shapes = SonoraShapes,
            content = content
        )
    }
}
