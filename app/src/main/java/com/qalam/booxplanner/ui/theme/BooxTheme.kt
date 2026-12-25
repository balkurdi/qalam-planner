package com.qalam.booxplanner.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * High-contrast, pure-white (#FFFFFF) Kaleido 3 E-Ink palette for BOOX Note Air 6C.
 * Zero shadows, crisp borders, and saturated-but-readable color accents.
 */
object BooxColors {
    val PaperWhite = Color(0xFFFFFFFF)
    val InkBlack = Color(0xFF111111)
    val SlateDark = Color(0xFF2D3A46)
    val SlateBorder = Color(0xFF5C6B7A)
    val BorderStrong = Color(0xFF1A222B)
    val SubtleTint = Color(0xFFF2F5F8)       // Crisp very light slate tint for active chip / header
    val WeekendTint = Color(0xFFEAF0F6)      // Clear Fri-Sat Jordan weekend shading on E-Ink

    // Kaleido 3 crisp accents
    val Navy = Color(0xFF1B365D)
    val Crimson = Color(0xFFB71C1C)
    val Forest = Color(0xFF1B5E20)
    val Amber = Color(0xFF9A5000)
    val Purple = Color(0xFF4A148C)
    val Teal = Color(0xFF005B63)

    // Holiday badge fills (soft high-contrast fills with dark borders & text)
    val NationalHolidayBg = Color(0xFFFCEAEA)
    val NationalHolidayFg = Color(0xFF9B1515)
    val ReligiousHolidayBg = Color(0xFFE8F5E9)
    val ReligiousHolidayFg = Color(0xFF145219)

    // 6 Ink Colors for Pen & Qalam (Pure 0xFF000000 Black avoids Kaleido 3 green subpixel fringing!)
    val InkPalette: List<Pair<String, Int>> = listOf(
        "Black" to 0xFF000000.toInt(),
        "Navy" to 0xFF1B365D.toInt(),
        "Crimson" to 0xFFB71C1C.toInt(),
        "Forest" to 0xFF1B5E20.toInt(),
        "Purple" to 0xFF4A148C.toInt(),
        "Sepia" to 0xFF5D3A1A.toInt()
    )

    // 4 Kaleido 3 Highlighter Colors
    val HighlighterPalette: List<Pair<String, Int>> = listOf(
        "Yellow" to 0xFFFFEE58.toInt(),
        "Mint" to 0xFF80CBC4.toInt(),
        "Pink" to 0xFFF48FB1.toInt(),
        "Sky" to 0xFF81D4FA.toInt()
    )
}

private val BooxLightScheme = lightColorScheme(
    primary = BooxColors.InkBlack,
    onPrimary = BooxColors.PaperWhite,
    primaryContainer = BooxColors.SubtleTint,
    onPrimaryContainer = BooxColors.InkBlack,
    secondary = BooxColors.Navy,
    onSecondary = BooxColors.PaperWhite,
    secondaryContainer = BooxColors.WeekendTint,
    onSecondaryContainer = BooxColors.InkBlack,
    tertiary = BooxColors.Crimson,
    onTertiary = BooxColors.PaperWhite,
    background = BooxColors.PaperWhite,
    onBackground = BooxColors.InkBlack,
    surface = BooxColors.PaperWhite,
    onSurface = BooxColors.InkBlack,
    surfaceVariant = BooxColors.SubtleTint,
    onSurfaceVariant = BooxColors.SlateDark,
    outline = BooxColors.SlateBorder,
    outlineVariant = BooxColors.SlateBorder,
    error = BooxColors.Crimson,
    onError = BooxColors.PaperWhite
)

private val BooxTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = BooxColors.InkBlack,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = BooxColors.InkBlack,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = BooxColors.InkBlack,
        lineHeight = 19.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        color = BooxColors.InkBlack,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Normal,
        color = BooxColors.SlateDark,
        lineHeight = 16.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = BooxColors.InkBlack
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        color = BooxColors.SlateDark
    )
)

@Composable
fun BooxPlannerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BooxLightScheme,
        typography = BooxTypography,
        content = content
    )
}
