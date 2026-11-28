package com.sgu.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

enum class GlassIntensity {
    UltraThin,
    Regular,
    Thick,
    Hero
}

enum class GlassBackdropVariant {
    Default,
    Dashboard,
    Profile,
    Auth,
    Subtle
}

@Immutable
data class GlassColors(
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
    val innerTopHighlight: Color,
    val innerGlowColor: Color,
    val innerGlowHeroColor: Color,
    val ambientShadowColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textOnGradient: Color,
    val readabilityScrim: Color,
    val inputFill: Color,
    val inputBorder: Color,
    val inputBorderFocused: Color
) {
    fun fillFor(intensity: GlassIntensity): Color = when (intensity) {
        GlassIntensity.UltraThin -> fillUltraThin
        GlassIntensity.Regular -> fillRegular
        GlassIntensity.Thick -> fillThick
        GlassIntensity.Hero -> fillHero
    }

    fun fallbackFillFor(intensity: GlassIntensity): Color = when (intensity) {
        GlassIntensity.UltraThin -> fallbackFillUltraThin
        GlassIntensity.Regular -> fallbackFillRegular
        GlassIntensity.Thick -> fallbackFillThick
        GlassIntensity.Hero -> fallbackFillHero
    }
}

val LightGlassColors = GlassColors(
    fillUltraThin = Color(0x80FFFFFF),        // 50% crisp white frost over #D2ECFF
    fillRegular = Color(0xB8FFFFFF),          // 72% luminous frosted white chrome & controls
    fillThick = Color(0xF0FFFFFF),            // 94% elevated sheets/dialogs
    fillHero = Color(0xCCFFFFFF),             // 80% frosted crystal hero card mist
    fallbackFillUltraThin = Color(0xE6FFFFFF),
    fallbackFillRegular = Color(0xF0FFFFFF),
    fallbackFillThick = Color(0xF7FFFFFF),
    fallbackFillHero = Color(0xF2FFFFFF),
    borderHighlight = Color(0xF5FFFFFF),      // 96% crisp specular rim
    borderSubtle = Color(0x8093C5FD),         // 50% sky-blue specular edge
    innerTopHighlight = Color(0x4DFFFFFF),    // 30% soft inner specular veil
    innerGlowColor = Color(0xCCFFFFFF),       // 80% soft white inward frosted glow
    innerGlowHeroColor = Color(0xE6FFFFFF),   // 90% luminous white hero inward glow
    ambientShadowColor = Color(0x1C2563EB),   // 11% sapphire ambient glow on white
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF374151),
    textOnGradient = Color(0xFFFFFFFF),
    readabilityScrim = Color(0x8C0B1F44),
    inputFill = Color(0xC7FFFFFF),
    inputBorder = Color(0xFF64748B),
    inputBorderFocused = Color(0xFF1E3A8A)
)

val DarkGlassColors = GlassColors(
    fillUltraThin = Color(0x730A1122),        // 45% deep obsidian glass
    fillRegular = Color(0x990E1629),          // 60% rich dark midnight glass
    fillThick = Color(0xF20A1222),            // 95% deep dark sheets/dialogs
    fillHero = Color(0x8C111E38),             // 55% luminous midnight hero glass
    fallbackFillUltraThin = Color(0xD90A1122),
    fallbackFillRegular = Color(0xE80E1629),
    fallbackFillThick = Color(0xF50A1222),
    fallbackFillHero = Color(0xE8111E38),
    borderHighlight = Color(0x4D60A5FA),      // 30% crisp electric-blue rim
    borderSubtle = Color(0x263B82F6),         // 15% subtle sapphire rim
    innerTopHighlight = Color(0x1FFFFFFF),    // 12% crisp top specular veil
    innerGlowColor = Color(0x2660A5FA),       // 15% subtle ice-blue inward glow
    innerGlowHeroColor = Color(0x3860A5FA),   // 22% refined hero inward glow
    ambientShadowColor = Color(0x80000000),   // 50% deep black outward shadow
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFCBD5E1),
    textOnGradient = Color(0xFFF8FAFC),
    readabilityScrim = Color(0xB303060E),
    inputFill = Color(0xCC0D1526),
    inputBorder = Color(0xFF94A3B8),
    inputBorderFocused = Color(0xFF38BDF8)
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalChromeHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalBottomBarHeight = staticCompositionLocalOf { 0.dp }

object GlassShapes {
    val card: RoundedCornerShape = RoundedCornerShape(26.dp)
    val hero: RoundedCornerShape = RoundedCornerShape(30.dp)
    val sheet: RoundedCornerShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val dialog: RoundedCornerShape = RoundedCornerShape(28.dp)
    val control: RoundedCornerShape = RoundedCornerShape(16.dp)
    val iconContainer: RoundedCornerShape = RoundedCornerShape(14.dp)
    val pill: RoundedCornerShape = RoundedCornerShape(percent = 50)
}

object GlassElevation {
    val subtle: Dp = 4.dp
    val card: Dp = 10.dp
    val floating: Dp = 16.dp
    val modal: Dp = 24.dp
}

object GlassTypography {
    val heroNumber: TextStyle
        get() = CampusTypography.displayMedium.copy(fontFeatureSettings = "tnum")

    val metricValue: TextStyle
        get() = CampusTypography.headlineMedium.copy(fontFeatureSettings = "tnum")

    val badgeLabel: TextStyle
        get() = CampusTypography.labelMedium.copy(fontFeatureSettings = "tnum")
}

object GlassTheme {
    val colors: GlassColors
        @Composable
        @ReadOnlyComposable
        get() = LocalGlassColors.current

    val shapes: GlassShapes = GlassShapes
    val elevation: GlassElevation = GlassElevation
    val typography: GlassTypography = GlassTypography
}
