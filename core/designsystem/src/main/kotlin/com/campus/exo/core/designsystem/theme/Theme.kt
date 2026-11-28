package com.campus.exo.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LocalCampusColors = staticCompositionLocalOf { LightCampusColors }

/**
 * Accessor for active Light or Dark [CampusColorTokens] inside [CampusTheme].
 */
object CampusColors {
    val canvasBackground: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.canvasBackground

    val tonalControlSurface: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.tonalControlSurface

    val glassSurface: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.glassSurface

    val cardSurface: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.cardSurface

    val cardBorder: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.cardBorder

    val chipSurface: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.chipSurface

    val primaryPill: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.primaryPill

    val onPrimaryPill: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.onPrimaryPill

    val accentCta: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.accentCta

    val onAccentCta: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.onAccentCta

    val textPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.textPrimary

    val textSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.textSecondary

    val mediaPlaceholder: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.mediaPlaceholder

    val overlayBadgeBackground: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.overlayBadgeBackground

    val overlayBadgeContent: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.overlayBadgeContent

    val error: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.error

    val success: Color
        @Composable @ReadOnlyComposable get() = LocalCampusColors.current.success
}

/**
 * Root editorial theme providing [CampusColors], [CampusTypography], and aligned Material 3 color schemes.
 */
@Composable
fun CampusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val tokens = if (darkTheme) DarkCampusColors else LightCampusColors
    val materialColorScheme = if (darkTheme) {
        darkColorScheme(
            primary = tokens.primaryPill,
            onPrimary = tokens.onPrimaryPill,
            secondary = tokens.accentCta,
            onSecondary = tokens.onAccentCta,
            background = tokens.canvasBackground,
            onBackground = tokens.textPrimary,
            surface = tokens.cardSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.chipSurface,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.cardBorder,
            error = tokens.error,
        )
    } else {
        lightColorScheme(
            primary = tokens.primaryPill,
            onPrimary = tokens.onPrimaryPill,
            secondary = tokens.accentCta,
            onSecondary = tokens.onAccentCta,
            background = tokens.canvasBackground,
            onBackground = tokens.textPrimary,
            surface = tokens.cardSurface,
            onSurface = tokens.textPrimary,
            surfaceVariant = tokens.chipSurface,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.cardBorder,
            error = tokens.error,
        )
    }

    CompositionLocalProvider(LocalCampusColors provides tokens) {
        MaterialTheme(
            colorScheme = materialColorScheme,
            typography = CampusTypography.materialTypography,
            content = content,
        )
    }
}
