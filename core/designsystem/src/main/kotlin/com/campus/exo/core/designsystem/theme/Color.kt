package com.campus.exo.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Campus Store editorial palette tokens derived from the Campus Store brand mark
 * (warm cream paper canvas, electric cobalt blue accent, crisp ink black, and clean white cards).
 */
object CampusPalette {
    // Brand logo anchors
    val LogoCreamBackground = Color(0xFFDAD3C9)
    val LogoCobaltBlue = Color(0xFF0038FF)

    // Light tokens
    val LightCanvasBackground = Color(0xFFEBE7DF)
    val LightCardSurface = Color(0xFFFFFFFF)
    val LightCardBorder = Color(0xFFE0DBD1)
    val LightChipSurface = Color(0xFFE8EEFF)
    val LightPrimaryPill = Color(0xFF111318)
    val LightOnPrimaryPill = Color(0xFFFFFFFF)
    val LightAccentCta = Color(0xFF0038FF)
    val LightOnAccentCta = Color(0xFFFFFFFF)
    val LightTextPrimary = Color(0xFF111318)
    val LightTextSecondary = Color(0xFF565B66)
    val LightMediaPlaceholder = Color(0xFFE2DFD7)
    val LightOverlayBadgeBackground = Color(0xE6111318)
    val LightOverlayBadgeContent = Color(0xFFFFFFFF)
    val LightError = Color(0xFFC93B3B)
    val LightSuccess = Color(0xFF1F7A4C)

    // Dark tokens
    val DarkCanvasBackground = Color(0xFF0E1118)
    val DarkCardSurface = Color(0xFF171B24)
    val DarkCardBorder = Color(0xFF262D3D)
    val DarkChipSurface = Color(0xFF1F273B)
    val DarkPrimaryPill = Color(0xFFF2F4F8)
    val DarkOnPrimaryPill = Color(0xFF111318)
    val DarkAccentCta = Color(0xFF3366FF)
    val DarkOnAccentCta = Color(0xFFFFFFFF)
    val DarkTextPrimary = Color(0xFFF4F6FA)
    val DarkTextSecondary = Color(0xFFA0AABF)
    val DarkMediaPlaceholder = Color(0xFF1E2433)
    val DarkOverlayBadgeBackground = Color(0xE60E1118)
    val DarkOverlayBadgeContent = Color(0xFFF4F6FA)
    val DarkError = Color(0xFFF27474)
    val DarkSuccess = Color(0xFF5FD194)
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
)

internal val LightCampusColors = CampusColorTokens(
    canvasBackground = CampusPalette.LightCanvasBackground,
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
