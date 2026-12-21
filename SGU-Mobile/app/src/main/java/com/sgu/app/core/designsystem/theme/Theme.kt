package com.sgu.app.core.designsystem.theme

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.*

@Immutable
data class SguExtendedColors(
    val success: Color = SuccessLight,
    val onSuccess: Color = OnSuccessLight,
    val successContainer: Color = SuccessContainerLight,
    val onSuccessContainer: Color = OnSuccessContainerLight,
    val warning: Color = WarningLight,
    val onWarning: Color = OnWarningLight,
    val warningContainer: Color = WarningContainerLight,
    val onWarningContainer: Color = OnWarningContainerLight,
    val info: Color = InfoLight,
    val onInfo: Color = OnInfoLight,
    val infoContainer: Color = InfoContainerLight,
    val onInfoContainer: Color = OnInfoContainerLight,
    val neutral: Color = NeutralLight,
    val onNeutral: Color = OnNeutralLight,
    val neutralContainer: Color = NeutralContainerLight,
    val onNeutralContainer: Color = OnNeutralContainerLight,
    val cyanAccent: Color = CyanAccentLight,
    val onCyanAccent: Color = OnCyanAccentReadableLight,
    val coral: Color = CoralAccent,
    val gold: Color = GoldAccent,
    val lightGold: Color = LightGold,
)

val LightExtendedColors = SguExtendedColors()
val LocalSguExtendedColors = staticCompositionLocalOf { LightExtendedColors }
val LocalIsArabic = staticCompositionLocalOf { false }

object SguGradients {
    val primary = Brush.linearGradient(listOf(Color(0xFF1E3A8A), Color(0xFF2563EB), Color(0xFF3B82F6)))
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
    onErrorContainer = OnErrorContainerLight,
)

@Composable
@ReadOnlyComposable
fun bi(en: String, ar: String): String = if (LocalIsArabic.current) ar else en

fun bi(en: String, ar: String, isArabic: Boolean): String = if (isArabic) ar else en

object SguTheme {
    val extendedColors: SguExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSguExtendedColors.current

    val spacing: SguSpacingTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSguSpacing.current

    val isArabic: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalIsArabic.current
}

/**
 * Light-only Material 3 theme for Campus Hub with Arabic (RTL) / English (LTR) support.
 */
@Composable
fun SguTheme(
    isArabic: Boolean = false,
    layoutDirection: LayoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalSguExtendedColors provides LightExtendedColors,
        LocalSguSurfaceColors provides LightSguSurfaceColors,
        LocalSguSpacing provides SguSpacing,
        LocalIsArabic provides isArabic,
        LocalLayoutDirection provides layoutDirection,
    ) {
        MaterialTheme(
            colorScheme = LightColorScheme,
            typography = SguTypography,
            shapes = SguShapes,
            content = content,
        )
    }
}

// ── Responsive Layout Helpers ───────────────────────────────────────────────
@Immutable
data class ResponsiveMetrics(
    val contentMaxWidth: Dp,
    val authMaxWidth: Dp,
    val navBarMaxWidth: Dp,
)

fun computeResponsiveMetrics(screenWidthDp: Int): ResponsiveMetrics {
    val safeW = screenWidthDp.coerceAtLeast(320)
    return when {
        safeW >= 840 -> ResponsiveMetrics(840.dp, 560.dp, 620.dp)
        safeW >= 600 -> ResponsiveMetrics(680.dp, 520.dp, 560.dp)
        else -> ResponsiveMetrics(Dp.Unspecified, Dp.Unspecified, Dp.Unspecified)
    }
}

val LocalResponsiveMetrics = staticCompositionLocalOf { computeResponsiveMetrics(390) }

@Composable
fun ProvideResponsiveMetrics(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val metrics = remember(config.screenWidthDp) { computeResponsiveMetrics(config.screenWidthDp) }
    CompositionLocalProvider(LocalResponsiveMetrics provides metrics) {
        content()
    }
}

fun Modifier.responsiveContainerWidth(metrics: ResponsiveMetrics, isAuth: Boolean = false): Modifier {
    val maxW = if (isAuth) metrics.authMaxWidth else metrics.contentMaxWidth
    return if (maxW == Dp.Unspecified) fillMaxWidth() else widthIn(max = maxW).fillMaxWidth()
}

fun Modifier.responsiveNavBarWidth(metrics: ResponsiveMetrics): Modifier {
    val maxW = metrics.navBarMaxWidth
    return if (maxW == Dp.Unspecified) fillMaxWidth() else widthIn(max = maxW).fillMaxWidth()
}
