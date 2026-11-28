package com.campus.exo.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Raw editorial palette constants for Light and Dark modes.
 */
object CampusPalette {
    // Brand logo anchors
    val LogoCreamBackground = Color(0xFFDAD3C9)
    val LogoCobaltBlue = Color(0xFF0038FF)

    // Light tokens (matched to reference slate #C9D2E3 + pure white + butter yellow #F6DA8B)
    val LightCanvasBackground = Color(0xFFC9D2E3)
    val LightTonalControlSurface = Color(0xFFBAC3D6)
    val LightCardSurface = Color(0xFFFFFFFF)
    val LightCardBorder = Color(0xFFE6EAF2)
    val LightChipSurface = Color(0xFFF2F3F8)
    val LightPrimaryPill = Color(0xFF111318)
    val LightOnPrimaryPill = Color(0xFFFFFFFF)
    val LightAccentCta = Color(0xFFF6DA8B)
    val LightOnAccentCta = Color(0xFF111318)
    val LightTextPrimary = Color(0xFF111318)
    val LightTextSecondary = Color(0xFF5E6472)
    val LightMediaPlaceholder = Color(0xFFE4E9F2)
    val LightOverlayBadgeBackground = Color(0xD9111318)
    val LightOverlayBadgeContent = Color(0xFFFFFFFF)
    val LightError = Color(0xFFC93B3B)
    val LightSuccess = Color(0xFF1F7A4C)
    val LightGlassSurface = Color(0x8FFFFFFF)

    // Dark tokens
    val DarkCanvasBackground = Color(0xFF11141C)
    val DarkTonalControlSurface = Color(0xFF212838)
    val DarkCardSurface = Color(0xFF1B202C)
    val DarkCardBorder = Color(0xFF2A3142)
    val DarkChipSurface = Color(0xFF252B3B)
    val DarkPrimaryPill = Color(0xFFF2F4F8)
    val DarkOnPrimaryPill = Color(0xFF111318)
    val DarkAccentCta = Color(0xFFE8C975)
    val DarkOnAccentCta = Color(0xFF111318)
    val DarkTextPrimary = Color(0xFFF2F4F8)
    val DarkTextSecondary = Color(0xFF9AA3B5)
    val DarkMediaPlaceholder = Color(0xFF252B3B)
    val DarkOverlayBadgeBackground = Color(0xD911141C)
    val DarkOverlayBadgeContent = Color(0xFFF2F4F8)
    val DarkError = Color(0xFFF27474)
    val DarkSuccess = Color(0xFF5FD194)
    val DarkGlassSurface = Color(0x8F1B202C)
}

/**
 * Semantic color tokens provided via [CampusTheme] and read via [CampusColors].
 */
@Immutable
data class CampusColorTokens(
    val canvasBackground: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val chipSurface: Color,
    val primaryPill: Color,
    val onPrimaryPill: Color,
    val accentCta: Color,
    val onAccentCta: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val mediaPlaceholder: Color,
    val overlayBadgeBackground: Color,
    val overlayBadgeContent: Color,
    val error: Color,
    val success: Color,
    val tonalControlSurface: Color = CampusPalette.LightTonalControlSurface,
    val glassSurface: Color = CampusPalette.LightGlassSurface,
)

internal val LightCampusColors = CampusColorTokens(
    canvasBackground = CampusPalette.LightCanvasBackground,
    tonalControlSurface = CampusPalette.LightTonalControlSurface,
    glassSurface = CampusPalette.LightGlassSurface,
    cardSurface = CampusPalette.LightCardSurface,
    cardBorder = CampusPalette.LightCardBorder,
    chipSurface = CampusPalette.LightChipSurface,
    primaryPill = CampusPalette.LightPrimaryPill,
    onPrimaryPill = CampusPalette.LightOnPrimaryPill,
    accentCta = CampusPalette.LightAccentCta,
    onAccentCta = CampusPalette.LightOnAccentCta,
    textPrimary = CampusPalette.LightTextPrimary,
    textSecondary = CampusPalette.LightTextSecondary,
    mediaPlaceholder = CampusPalette.LightMediaPlaceholder,
    overlayBadgeBackground = CampusPalette.LightOverlayBadgeBackground,
    overlayBadgeContent = CampusPalette.LightOverlayBadgeContent,
    error = CampusPalette.LightError,
    success = CampusPalette.LightSuccess,
)

internal val DarkCampusColors = CampusColorTokens(
    canvasBackground = CampusPalette.DarkCanvasBackground,
    tonalControlSurface = CampusPalette.DarkTonalControlSurface,
    glassSurface = CampusPalette.DarkGlassSurface,
    cardSurface = CampusPalette.DarkCardSurface,
    cardBorder = CampusPalette.DarkCardBorder,
    chipSurface = CampusPalette.DarkChipSurface,
    primaryPill = CampusPalette.DarkPrimaryPill,
    onPrimaryPill = CampusPalette.DarkOnPrimaryPill,
    accentCta = CampusPalette.DarkAccentCta,
    onAccentCta = CampusPalette.DarkOnAccentCta,
    textPrimary = CampusPalette.DarkTextPrimary,
    textSecondary = CampusPalette.DarkTextSecondary,
    mediaPlaceholder = CampusPalette.DarkMediaPlaceholder,
    overlayBadgeBackground = CampusPalette.DarkOverlayBadgeBackground,
    overlayBadgeContent = CampusPalette.DarkOverlayBadgeContent,
    error = CampusPalette.DarkError,
    success = CampusPalette.DarkSuccess,
)
