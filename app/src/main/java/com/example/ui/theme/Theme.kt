package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

val LocalVdjPalette = staticCompositionLocalOf { ClubDarkPalette }

@Composable
fun VdjMobileTheme(
    nightMode: Boolean = false,
    highContrastMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = when {
        highContrastMode -> HighContrastPalette
        nightMode -> NightClubPalette
        else -> ClubDarkPalette
    }

    val colorScheme = darkColorScheme(
        primary = palette.deckA,
        secondary = palette.deckB,
        tertiary = palette.fxPurple,
        background = palette.background,
        surface = palette.surface,
        surfaceVariant = palette.surfaceElevated,
        onBackground = palette.textPrimary,
        onSurface = palette.textPrimary,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.border,
        error = palette.cueRed
    )

    CompositionLocalProvider(LocalVdjPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VdjTypography,
            content = content
        )
    }
}
