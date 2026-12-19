package com.spoolbook.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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

// The same palette and two-typeface system the web workshop uses: warm paper,
// deep ink, and a zesty lime signal. Display is Bricolage Grotesque; everything
// that carries instructions, figures and controls is Instrument Sans.
val BrandInk = Color(0xFF17231C)
val BrandInkSoft = Color(0xFF26372D)
val BrandLime = Color(0xFFD7FB4F)
val BrandCanvas = Color(0xFFF5F3EA)
val BrandSurface = Color(0xFFFCFBF6)
val BrandSage = Color(0xFFE8EFE4)
val BrandLine = Color(0xFFDCE1D5)
val BrandMuted = Color(0xFF5E6E63)
val BrandDanger = Color(0xFFB84436)
val BrandClay = Color(0xFF9A542A)

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resource: Int, weight: Int): Font = Font(
    resId = resource,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

private val DisplayFamily = FontFamily(
    variableFont(R.font.bricolage_grotesque, 600),
    variableFont(R.font.bricolage_grotesque, 700),
    variableFont(R.font.bricolage_grotesque, 800),
)

private val BodyFamily = FontFamily(
    variableFont(R.font.instrument_sans, 400),
    variableFont(R.font.instrument_sans, 500),
    variableFont(R.font.instrument_sans, 600),
    variableFont(R.font.instrument_sans, 700),
)

private val LightColors = lightColorScheme(
    primary = BrandInk,
    onPrimary = Color(0xFFF9FBF4),
    primaryContainer = BrandLime,
    onPrimaryContainer = BrandInk,
    secondary = Color(0xFF4F6B54),
    onSecondary = Color.White,
    secondaryContainer = BrandSage,
    onSecondaryContainer = BrandInk,
    tertiary = BrandClay,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFBE6D7),
    onTertiaryContainer = Color(0xFF693517),
    background = BrandCanvas,
    onBackground = BrandInk,
    surface = BrandSurface,
    onSurface = BrandInk,
    surfaceVariant = Color(0xFFE9EEE5),
    onSurfaceVariant = BrandMuted,
    outline = Color(0xFFC4CFC3),
    outlineVariant = BrandLine,
    error = BrandDanger,
    onError = Color.White,
    errorContainer = Color(0xFFFBE3DE),
    onErrorContainer = Color(0xFF762417),
    surfaceTint = BrandInk,
    inverseSurface = BrandInk,
    inverseOnSurface = Color(0xFFF3F6EF),
    inversePrimary = BrandLime,
    scrim = Color(0xFF0B120D),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2E8DF),
)

private val DarkColors = darkColorScheme(
    primary = BrandLime,
    onPrimary = BrandInk,
    primaryContainer = Color(0xFF36491F),
    onPrimaryContainer = Color(0xFFEAF9C4),
    secondary = Color(0xFFB5CEA9),
    onSecondary = Color(0xFF223522),
    secondaryContainer = Color(0xFF2D4032),
    onSecondaryContainer = Color(0xFFDDEBD5),
    tertiary = Color(0xFFF2B68D),
    onTertiary = Color(0xFF4B2610),
    tertiaryContainer = Color(0xFF5A341E),
    onTertiaryContainer = Color(0xFFFFDBC4),
    background = Color(0xFF0F1611),
    onBackground = Color(0xFFEDF2E8),
    surface = Color(0xFF151E18),
    onSurface = Color(0xFFEDF2E8),
    surfaceVariant = Color(0xFF232F27),
    onSurfaceVariant = Color(0xFFA8B8A9),
    outline = Color(0xFF536458),
    outlineVariant = Color(0xFF2D3B31),
    error = Color(0xFFFFB4A8),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF5C1B14),
    onErrorContainer = Color(0xFFFFDAD5),
    surfaceTint = BrandLime,
    inverseSurface = Color(0xFFEAF0E6),
    inverseOnSurface = Color(0xFF1A241D),
    inversePrimary = Color(0xFF344A2C),
    scrim = Color.Black,
    surfaceBright = Color(0xFF344038),
    surfaceDim = Color(0xFF0F1611),
)

private val AppTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 46.sp,
        lineHeight = 48.sp,
        letterSpacing = (-1.7).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 38.sp,
        lineHeight = 42.sp,
        letterSpacing = (-1.2).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 31.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.7).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = DisplayFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = BodyFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SpoolbookTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
