package com.spoolbook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spoolbook.app.R

// A light, quiet workbench: cool neutral surfaces, graphite text, and one
// cobalt action colour. Instrument Sans carries headings and body copy.
val BrandCanvas = Color(0xFFF5F6F8)
val BrandSurface = Color(0xFFFFFFFF)
val BrandSurfaceSubtle = Color(0xFFF1F3F6)
val BrandInk = Color(0xFF17202A)
val BrandInkSoft = Color(0xFF354153)
val BrandAccent = Color(0xFF2556D8)
val BrandAccentSoft = Color(0xFFEDF2FF)
val BrandLine = Color(0xFFE2E6ED)
val BrandLineStrong = Color(0xFFCBD3DF)
val BrandMuted = Color(0xFF58657A)
val BrandSuccess = Color(0xFF167247)
val BrandWarning = Color(0xFF965206)
val BrandDanger = Color(0xFFB62D29)

@OptIn(ExperimentalTextApi::class)
private fun variableFont(
    resource: Int,
    weight: Int,
): Font =
    Font(
        resId = resource,
        weight = FontWeight(weight),
        variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
    )

private val BodyFamily =
    FontFamily(
        variableFont(R.font.instrument_sans, 400),
        variableFont(R.font.instrument_sans, 500),
        variableFont(R.font.instrument_sans, 600),
        variableFont(R.font.instrument_sans, 700),
    )

private val LightColors =
    lightColorScheme(
        primary = BrandAccent,
        onPrimary = Color.White,
        primaryContainer = BrandAccentSoft,
        onPrimaryContainer = Color(0xFF173780),
        secondary = BrandSuccess,
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE9F6EF),
        onSecondaryContainer = Color(0xFF0D4A2D),
        tertiary = BrandWarning,
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFF5E5),
        onTertiaryContainer = Color(0xFF603405),
        background = BrandCanvas,
        onBackground = BrandInk,
        surface = BrandSurface,
        onSurface = BrandInk,
        surfaceVariant = BrandSurfaceSubtle,
        onSurfaceVariant = BrandMuted,
        outline = Color(0xFF919EB0),
        outlineVariant = BrandLine,
        error = BrandDanger,
        onError = Color.White,
        errorContainer = Color(0xFFFFF0EF),
        onErrorContainer = Color(0xFF7D201D),
        surfaceTint = Color.Transparent,
        inverseSurface = BrandInk,
        inverseOnSurface = BrandCanvas,
        inversePrimary = Color(0xFFAEC4FF),
        scrim = Color(0xFF0B111B),
        surfaceBright = Color.White,
        surfaceDim = Color(0xFFE8EBF0),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF91AEFF),
        onPrimary = Color(0xFF0B245B),
        primaryContainer = Color(0xFF19366E),
        onPrimaryContainer = Color(0xFFDCE6FF),
        secondary = Color(0xFF6ADDBB),
        onSecondary = Color(0xFF053324),
        secondaryContainer = Color(0xFF113A31),
        onSecondaryContainer = Color(0xFFC4F5E4),
        tertiary = Color(0xFFF1B675),
        onTertiary = Color(0xFF4E2A04),
        tertiaryContainer = Color(0xFF533812),
        onTertiaryContainer = Color(0xFFFFE0B8),
        background = Color(0xFF0A1320),
        onBackground = Color(0xFFEDF2F8),
        surface = Color(0xFF111E2F),
        onSurface = Color(0xFFEDF2F8),
        surfaceVariant = Color(0xFF182940),
        onSurfaceVariant = Color(0xFFA6B8CE),
        outline = Color(0xFF7D93AC),
        outlineVariant = Color(0xFF263B54),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF5C1B14),
        onErrorContainer = Color(0xFFFFDAD5),
        surfaceTint = Color.Transparent,
        inverseSurface = Color(0xFFEAF0F6),
        inverseOnSurface = Color(0xFF152030),
        inversePrimary = BrandAccent,
        scrim = Color.Black,
        surfaceBright = Color(0xFF21344D),
        surfaceDim = Color(0xFF0A1320),
    )

private val AppTypography =
    Typography(
        displayLarge =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 46.sp,
                lineHeight = 50.sp,
                letterSpacing = (-1.6).sp,
            ),
        displayMedium =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 38.sp,
                lineHeight = 42.sp,
                letterSpacing = (-1.2).sp,
            ),
        headlineLarge =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 31.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.8).sp,
            ),
        headlineMedium =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 25.sp,
                lineHeight = 31.sp,
                letterSpacing = (-0.55).sp,
            ),
        headlineSmall =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 21.sp,
                lineHeight = 27.sp,
                letterSpacing = (-0.35).sp,
            ),
        titleLarge =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.25).sp,
            ),
        titleMedium =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                lineHeight = 22.sp,
                letterSpacing = (-0.1).sp,
            ),
        titleSmall =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodyLarge =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 16.sp,
                lineHeight = 23.sp,
            ),
        bodyMedium =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        bodySmall =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
        labelLarge =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            ),
        labelMedium =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            ),
        labelSmall =
            TextStyle(
                fontFamily = BodyFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            ),
    )

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(20.dp),
    )

/** The effective app appearance, including an explicit override of the system mode. */
val LocalSpoolbookDarkTheme = compositionLocalOf { false }

@Composable
fun SpoolbookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    CompositionLocalProvider(LocalSpoolbookDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
        ) {
            CompositionLocalProvider(
                LocalContentColor provides colorScheme.onBackground,
                content = content,
            )
        }
    }
}
