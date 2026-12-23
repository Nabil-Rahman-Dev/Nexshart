package com.nabil.nexshart.core.designsystem

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

data class NexGlassColors(
    val isDark: Boolean,
    val background: Color,
    val glassFill: Color,
    val glassFillElevated: Color,
    val glassBorder: Color,
    val glassBorderHighlight: Color,
    val accentPrimary: Color,
    val accentSecondary: Color,
    val accentTertiary: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textMuted: Color
)

val LocalNexGlassColors = staticCompositionLocalOf {
    NexGlassColors(
        isDark = true,
        background = ObsidianBlack,
        glassFill = Color(0xCC101524),
        glassFillElevated = Color(0xE0161D30),
        glassBorder = ObsidianStroke,
        glassBorderHighlight = ObsidianStrokeStrong,
        accentPrimary = ElectricBlue,
        accentSecondary = ElectricViolet,
        accentTertiary = HyperCyan,
        success = StatusEmerald,
        warning = StatusAmber,
        danger = StatusCoral,
        textMuted = DarkTextTertiary
    )
}

val NexShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NexShaRTTheme(
    themeMode: String = "dark",
    accentPresetId: String = "electric_blue",
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val accent = AccentPreset.fromId(accentPresetId)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accent.primary,
            onPrimary = Color(0xFF020612),
            primaryContainer = accent.primary.copy(alpha = 0.22f),
            onPrimaryContainer = accent.tertiary,
            secondary = accent.secondary,
            onSecondary = Color.White,
            secondaryContainer = accent.secondary.copy(alpha = 0.22f),
            onSecondaryContainer = Color(0xFFE6DCFF),
            tertiary = accent.tertiary,
            onTertiary = Color(0xFF020612),
            background = ObsidianBlack,
            onBackground = DarkTextPrimary,
            surface = ObsidianSurface,
            onSurface = DarkTextPrimary,
            surfaceVariant = ObsidianCard,
            onSurfaceVariant = DarkTextSecondary,
            outline = ObsidianStroke,
            outlineVariant = Color(0x18FFFFFF),
            error = StatusCoral,
            onError = Color.White,
            errorContainer = StatusCoral.copy(alpha = 0.18f),
            onErrorContainer = Color(0xFFFFB4C2)
        )
    } else {
        lightColorScheme(
            primary = accent.primary,
            onPrimary = Color.White,
            primaryContainer = accent.primary.copy(alpha = 0.14f),
            onPrimaryContainer = accent.primary,
            secondary = accent.secondary,
            onSecondary = Color.White,
            secondaryContainer = accent.secondary.copy(alpha = 0.14f),
            onSecondaryContainer = accent.secondary,
            tertiary = Color(0xFF0284C7),
            onTertiary = Color.White,
            background = FrostBackground,
            onBackground = LightTextPrimary,
            surface = FrostSurface,
            onSurface = LightTextPrimary,
            surfaceVariant = FrostCard,
            onSurfaceVariant = LightTextSecondary,
            outline = FrostStroke,
            outlineVariant = Color(0x140A1429),
            error = Color(0xFFDC2626),
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }

    val glassColors = if (isDark) {
        NexGlassColors(
            isDark = true,
            background = ObsidianBlack,
            glassFill = Color(0xBF101524),
            glassFillElevated = Color(0xD9161D30),
            glassBorder = ObsidianStroke,
            glassBorderHighlight = ObsidianStrokeStrong,
            accentPrimary = accent.primary,
            accentSecondary = accent.secondary,
            accentTertiary = accent.tertiary,
            success = StatusEmerald,
            warning = StatusAmber,
            danger = StatusCoral,
            textMuted = DarkTextTertiary
        )
    } else {
        NexGlassColors(
            isDark = false,
            background = FrostBackground,
            glassFill = Color(0xD9FFFFFF),
            glassFillElevated = Color(0xF0FFFFFF),
            glassBorder = FrostStroke,
            glassBorderHighlight = accent.primary.copy(alpha = 0.35f),
            accentPrimary = accent.primary,
            accentSecondary = accent.secondary,
            accentTertiary = Color(0xFF0284C7),
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            danger = Color(0xFFDC2626),
            textMuted = LightTextTertiary
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalNexGlassColors provides glassColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexShaRTTypography,
            shapes = NexShapes,
            content = content
        )
    }
}
