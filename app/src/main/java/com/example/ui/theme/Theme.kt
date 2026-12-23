package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

val NexoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

data class NexoThemeExtras(
    val accent: AccentTheme = AccentTheme.CYAN,
    val bubbleStyle: BubbleStyle = BubbleStyle.MODERN,
    val wallpaper: ChatWallpaper = ChatWallpaper.OBSIDIAN,
    val fontScale: Float = 1.0f
)

val LocalNexoExtras = staticCompositionLocalOf { NexoThemeExtras() }

@Composable
fun NexoTheme(
    accentTheme: AccentTheme = AccentTheme.CYAN,
    bubbleStyle: BubbleStyle = BubbleStyle.MODERN,
    wallpaper: ChatWallpaper = ChatWallpaper.OBSIDIAN,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentTheme.primary,
        onPrimary = accentTheme.onPrimary,
        primaryContainer = accentTheme.primaryContainer,
        onPrimaryContainer = accentTheme.onPrimaryContainer,
        secondary = accentTheme.secondary,
        onSecondary = ObsidianBg,
        secondaryContainer = ObsidianSurfaceHigh,
        onSecondaryContainer = ObsidianTextPrimary,
        tertiary = CheckReadBlue,
        onTertiary = ObsidianBg,
        background = ObsidianBg,
        onBackground = ObsidianTextPrimary,
        surface = ObsidianSurface,
        onSurface = ObsidianTextPrimary,
        surfaceVariant = ObsidianSurfaceElevated,
        onSurfaceVariant = ObsidianTextSecondary,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceElevated,
        surfaceContainerHigh = ObsidianSurfaceHigh,
        surfaceContainerHighest = Color(0xFF263556),
        outline = ObsidianBorder,
        outlineVariant = ObsidianBorder.copy(alpha = 0.6f),
        error = DangerRed,
        onError = ObsidianTextPrimary
    )

    CompositionLocalProvider(
        LocalNexoExtras provides NexoThemeExtras(
            accent = accentTheme,
            bubbleStyle = bubbleStyle,
            wallpaper = wallpaper,
            fontScale = fontScale
        )
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NexoTypography,
            shapes = NexoShapes,
            content = content
        )
    }
}

private fun Color(value: Long): androidx.compose.ui.graphics.Color =
    androidx.compose.ui.graphics.Color(value)
