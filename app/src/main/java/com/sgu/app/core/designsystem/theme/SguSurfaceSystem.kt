package com.sgu.app.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class SguSurfaceTone {
    UltraThin,
    Regular,
    Thick,
    Hero
}

enum class SguBackdropVariant {
    Default,
    Dashboard,
    Profile,
    Auth,
    Subtle
}

@Immutable
data class SguSurfaceColors(
    val fillUltraThin: Color,
    val fillRegular: Color,
    val fillThick: Color,
    val fillHero: Color,
    val fallbackFillUltraThin: Color,
    val fallbackFillRegular: Color,
    val fallbackFillThick: Color,
    val fallbackFillHero: Color,
    val borderHighlight: Color,
    val borderSubtle: Color,
    val hairlineBorder: Color,
    val controlBorder: Color,
    val innerTopHighlight: Color,
    val innerGlowColor: Color,
    val innerGlowHeroColor: Color,
    val ambientShadowColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnGradient: Color,
    val iconAccent: Color,
    val readabilityScrim: Color,
    val inputFill: Color,
    val inputBorder: Color,
    val inputBorderFocused: Color
) {
    fun fillFor(tone: SguSurfaceTone): Color = when (tone) {
        SguSurfaceTone.UltraThin -> fillUltraThin
        SguSurfaceTone.Regular -> fillRegular
        SguSurfaceTone.Thick -> fillThick
        SguSurfaceTone.Hero -> fillHero
    }

    fun fallbackFillFor(tone: SguSurfaceTone): Color = when (tone) {
        SguSurfaceTone.UltraThin -> fallbackFillUltraThin
        SguSurfaceTone.Regular -> fallbackFillRegular
        SguSurfaceTone.Thick -> fallbackFillThick
        SguSurfaceTone.Hero -> fallbackFillHero
    }
}

val LightSguSurfaceColors = SguSurfaceColors(
    fillUltraThin = Color(0x80FFFFFF),
    fillRegular = Color(0xB8FFFFFF),
    fillThick = Color(0xF0FFFFFF),
    fillHero = Color(0xCCFFFFFF),
    fallbackFillUltraThin = Color(0xE6FFFFFF),
    fallbackFillRegular = Color(0xF0FFFFFF),
    fallbackFillThick = Color(0xF7FFFFFF),
    fallbackFillHero = Color(0xF2FFFFFF),
    borderHighlight = Color(0xF5FFFFFF),
    borderSubtle = Color(0x8093C5FD),
    hairlineBorder = Color(0x140F172A),
    controlBorder = Color(0x1A0F172A),
    innerTopHighlight = Color(0x4DFFFFFF),
    innerGlowColor = Color(0xCCFFFFFF),
    innerGlowHeroColor = Color(0xE6FFFFFF),
    ambientShadowColor = Color(0x1C2563EB),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF374151),
    textOnGradient = Color(0xFFFFFFFF),
    iconAccent = Color(0xFF2563EB),
    readabilityScrim = Color(0x8C0B1F44),
    inputFill = Color(0xC7FFFFFF),
    inputBorder = Color(0x1F0F172A),
    inputBorderFocused = Color(0xFF1E3A8A)
)

val DarkSguSurfaceColors = SguSurfaceColors(
    fillUltraThin = Color(0x730A1122),
    fillRegular = Color(0x990E1629),
    fillThick = Color(0xF20A1222),
    fillHero = Color(0x8C111E38),
    fallbackFillUltraThin = Color(0xD90A1122),
    fallbackFillRegular = Color(0xE80E1629),
    fallbackFillThick = Color(0xF50A1222),
    fallbackFillHero = Color(0xE8111E38),
    borderHighlight = Color(0x4D60A5FA),
    borderSubtle = Color(0x263B82F6),
    hairlineBorder = Color(0x1FF8FAFC),
    controlBorder = Color(0x24E2E8F0),
    innerTopHighlight = Color(0x1FFFFFFF),
    innerGlowColor = Color(0x2660A5FA),
    innerGlowHeroColor = Color(0x3860A5FA),
    ambientShadowColor = Color(0x80000000),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textOnGradient = Color(0xFFF8FAFC),
    iconAccent = Color(0xFF3B82F6),
    readabilityScrim = Color(0xB303060E),
    inputFill = Color(0xCC0D1526),
    inputBorder = Color(0x26CBD5E1),
    inputBorderFocused = Color(0xFF38BDF8)
)

val LocalSguSurfaceColors = staticCompositionLocalOf { LightSguSurfaceColors }
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

object SguSurfaceShapes {
    val card: RoundedCornerShape = RoundedCornerShape(0.dp)
    val hero: RoundedCornerShape = RoundedCornerShape(0.dp)
    val sheet: RoundedCornerShape = RoundedCornerShape(0.dp)
    val dialog: RoundedCornerShape = RoundedCornerShape(0.dp)
    val control: RoundedCornerShape = RoundedCornerShape(0.dp)
    val iconContainer: RoundedCornerShape = RoundedCornerShape(0.dp)
    val pill: RoundedCornerShape = RoundedCornerShape(0.dp)
}

object SguSurfaceElevation {
    val subtle: Dp = 4.dp
    val card: Dp = 10.dp
    val floating: Dp = 16.dp
    val modal: Dp = 24.dp
}

object SguSurfaceTypography {
    val heroNumber: TextStyle
        get() = SguTypography.displayMedium.copy(fontFeatureSettings = "tnum")

    val metricValue: TextStyle
        get() = SguTypography.headlineMedium.copy(fontFeatureSettings = "tnum")

    val badgeLabel: TextStyle
        get() = SguTypography.labelMedium.copy(fontFeatureSettings = "tnum")
}

object SguSurfaceTheme {
    val colors: SguSurfaceColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSguSurfaceColors.current

    val shapes: SguSurfaceShapes = SguSurfaceShapes
    val elevation: SguSurfaceElevation = SguSurfaceElevation
    val typography: SguSurfaceTypography = SguSurfaceTypography
}
