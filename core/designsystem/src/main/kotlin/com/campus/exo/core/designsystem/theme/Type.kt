package com.campus.exo.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Editorial typography tokens pairing clean sans-serif hierarchy with italic serif accents.
 */
object CampusTypography {
    val displayGreeting = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp,
    )

    val displayGreetingAccent = TextStyle(
        fontFamily = FontFamily.Serif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        fontSize = 26.sp,
        lineHeight = 31.sp,
    )

    val cardTitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    )

    val cardPrice = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp,
    )

    val subtitle = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )

    val chipLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )

    val pillLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )

    val badgeLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    )

    val navLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    )

    val materialTypography = Typography(
        headlineMedium = displayGreeting,
        titleLarge = cardTitle,
        titleMedium = cardPrice,
        bodyMedium = subtitle,
        bodySmall = chipLabel,
        labelLarge = pillLabel,
        labelMedium = badgeLabel,
        labelSmall = navLabel,
    )

    /**
     * Builds an editorial greeting string such as `"Hey *Ratul*, Welcome here"`,
     * rendering [highlight] in italic serif while keeping surrounding text sans-serif.
     */
    fun greetingAnnotatedString(
        prefix: String = "Hey ",
        highlight: String,
        suffix: String = ", Welcome here",
    ): AnnotatedString = buildAnnotatedString {
        append(prefix)
        withStyle(
            SpanStyle(
                fontFamily = displayGreetingAccent.fontFamily,
                fontStyle = displayGreetingAccent.fontStyle,
                fontWeight = displayGreetingAccent.fontWeight,
                fontSize = displayGreetingAccent.fontSize,
            )
        ) {
            append(highlight)
        }
        append(suffix)
    }
}
