package com.example.sgumobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Immutable
data class CampusExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val onInfo: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val neutral: Color,
    val onNeutral: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
    val cyanAccent: Color,
    val onCyanAccent: Color,
    // New accent tokens
    val coral: Color,
    val gold: Color,
    val lightGold: Color
)

val LightExtendedColors = CampusExtendedColors(
    success = SuccessLight,
    onSuccess = OnSuccessLight,
    successContainer = SuccessContainerLight,
    onSuccessContainer = OnSuccessContainerLight,
    warning = WarningLight,
    onWarning = OnWarningLight,
    warningContainer = WarningContainerLight,
    onWarningContainer = OnWarningContainerLight,
    info = InfoLight,
    onInfo = OnInfoLight,
    infoContainer = InfoContainerLight,
    onInfoContainer = OnInfoContainerLight,
    neutral = NeutralLight,
    onNeutral = OnNeutralLight,
    neutralContainer = NeutralContainerLight,
    onNeutralContainer = OnNeutralContainerLight,
    cyanAccent = CyanAccentLight,
    onCyanAccent = OnCyanAccentReadableLight,
    coral = CoralAccent,
    gold = GoldAccent,
    lightGold = LightGold
)

val DarkExtendedColors = CampusExtendedColors(
    success = SuccessDark,
    onSuccess = OnSuccessDark,
    successContainer = SuccessContainerDark,
    onSuccessContainer = OnSuccessContainerDark,
    warning = WarningDark,
    onWarning = OnWarningDark,
    warningContainer = WarningContainerDark,
    onWarningContainer = OnWarningContainerDark,
    info = InfoDark,
    onInfo = OnInfoDark,
    infoContainer = InfoContainerDark,
    onInfoContainer = OnInfoContainerDark,
    neutral = NeutralDark,
    onNeutral = OnNeutralDark,
    neutralContainer = NeutralContainerDark,
    onNeutralContainer = OnNeutralContainerDark,
    cyanAccent = CyanAccentDark,
    onCyanAccent = OnCyanAccentDark,
    coral = CoralAccent,
    gold = GoldAccent,
    lightGold = LightGold
)

val LocalCampusExtendedColors = staticCompositionLocalOf { LightExtendedColors }
val LocalIsArabic = staticCompositionLocalOf { false }

// ── Brand Gradient Brushes ───────────────────────────────────────────────────
object CampusGradients {
    /** Primary: Royal Blue → Electric Blue */
    val primary = Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF3B82F6)))

    /** Ocean: Cyan → Sky Blue */
    val ocean = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF06B6D4), Color(0xFF38BDF8)))

    /** Gold: Gold → Amber */
    val gold = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFFBBF24)))

    /** Coral Gold: Rich Coral → Warm Amber */
    val coralGold = Brush.linearGradient(listOf(Color(0xFFEA580C), Color(0xFFF97316), Color(0xFFFBBF24)))

    /** Royal Night: Deep Navy → Royal Blue → Electric Blue (Academic Pulse Hero) */
    val royalNight = Brush.linearGradient(listOf(Color(0xFF0B1F44), Color(0xFF1E3A8A), Color(0xFF2563EB)))

    /** Academic: Royal Blue → Cyan */
    val academic = Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF06B6D4)))
}

val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = OnNavyPrimaryLight,
    primaryContainer = NavyPrimaryContainerLight,
    onPrimaryContainer = OnNavyPrimaryContainerLight,
    secondary = RoyalSecondary,
    onSecondary = OnRoyalSecondaryLight,
    secondaryContainer = RoyalSecondaryContainerLight,
    onSecondaryContainer = OnRoyalSecondaryContainerLight,
    tertiary = CyanAccentLight,
    onTertiary = OnCyanAccentReadableLight,
    tertiaryContainer = CyanAccentContainerLight,
    onTertiaryContainer = OnCyanAccentContainerLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurfaceContainerLowest,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight
)

val DarkColorScheme = darkColorScheme(
    primary = NavyPrimaryDark,
    onPrimary = OnNavyPrimaryDark,
    primaryContainer = NavyPrimaryContainerDark,
    onPrimaryContainer = OnNavyPrimaryContainerDark,
    secondary = RoyalSecondaryDark,
    onSecondary = OnRoyalSecondaryDark,
    secondaryContainer = RoyalSecondaryContainerDark,
    onSecondaryContainer = OnRoyalSecondaryContainerDark,
    tertiary = CyanAccentDark,
    onTertiary = OnCyanAccentDark,
    tertiaryContainer = CyanAccentContainerDark,
    onTertiaryContainer = OnCyanAccentContainerDark,
    background = DarkBackground,
    onBackground = DarkOnBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkSurfaceContainerLowest,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark
)

/**
 * Bilingual string helper reading [LocalIsArabic] from the current Composition.
 */
@Composable
@ReadOnlyComposable
fun bi(en: String, ar: String): String = if (LocalIsArabic.current) ar else en

/**
 * Pure bilingual string helper for non-Composable code (ViewModels, tests, repositories).
 */
fun bi(en: String, ar: String, isArabic: Boolean): String = if (isArabic) ar else en

object CampusTheme {
    val extendedColors: CampusExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCampusExtendedColors.current

    val spacing: CampusSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalCampusSpacing.current

    val isArabic: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsArabic.current
}

/**
 * Material Design 3 theme for SGU.
 * Supports Light & Dark themes and automatic Arabic (RTL) / English (LTR) directionality.
 */
@Composable
fun CampusTheme(
    darkTheme: Boolean = false,
    isArabic: Boolean = false,
    layoutDirection: LayoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
    content: @Composable () -> Unit
) {
    // Light Mode only across SGU Mobile
    @Suppress("UNUSED_VARIABLE")
    val ignoredDark = darkTheme
    val colorScheme = LightColorScheme
    val extendedColors = LightExtendedColors
    val glassColors = LightGlassColors

    CompositionLocalProvider(
        LocalCampusExtendedColors provides extendedColors,
        LocalGlassColors provides glassColors,
        LocalCampusSpacing provides CampusSpacing,
        LocalIsArabic provides isArabic,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CampusTypography,
            shapes = CampusShapes,
            content = content
        )
    }
}
