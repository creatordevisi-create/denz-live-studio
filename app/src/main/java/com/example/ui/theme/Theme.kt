package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val StudioDarkColorScheme = darkColorScheme(
    primary = TikTokRose,
    onPrimary = Color.White,
    primaryContainer = TikTokRoseDark,
    onPrimaryContainer = Color.White,
    secondary = TikTokCyan,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioSurfaceElevated,
    onSecondaryContainer = TikTokCyan,
    tertiary = GiftGold,
    onTertiary = StudioObsidian,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioCharcoal,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioOutline,
    error = LiveRed,
    onError = Color.White
)

@Composable
fun DenzLiveStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = Typography,
        content = content
    )
}
