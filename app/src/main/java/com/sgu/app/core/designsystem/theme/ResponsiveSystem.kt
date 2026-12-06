package com.sgu.app.core.designsystem.theme

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 adaptive window width classes used to scale SGU Mobile cleanly
 * across compact phones, foldables, and tablets without altering the phone layout.
 */
enum class WindowWidthClass {
    /** Phones in portrait (< 600dp). Keeps 100% native full-bleed phone geometry. */
    COMPACT,

    /** Small tablets, foldables unfolded, large phones in landscape (600dp..839dp). */
    MEDIUM,

    /** Large tablets and desktop/landscape tablet windows (>= 840dp). */
    EXPANDED,
}

@Immutable
data class ResponsiveMetrics(
    val widthClass: WindowWidthClass,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val contentMaxWidth: Dp,
    val authMaxWidth: Dp,
    val navBarMaxWidth: Dp,
    val horizontalPadding: Dp,
    val gridColumns: Int,
    val isTablet: Boolean,
    val isLandscape: Boolean,
)

/**
 * Pure, deterministic breakpoint computation (unit-tested across phone, foldable, and tablet sizes).
 */
fun computeResponsiveMetrics(screenWidthDp: Int, screenHeightDp: Int): ResponsiveMetrics {
    val safeW = screenWidthDp.coerceAtLeast(320)
    val safeH = screenHeightDp.coerceAtLeast(480)
    val isLandscape = safeW > safeH
    val widthClass = when {
        safeW >= 840 -> WindowWidthClass.EXPANDED
        safeW >= 600 -> WindowWidthClass.MEDIUM
        else -> WindowWidthClass.COMPACT
    }
    return when (widthClass) {
        WindowWidthClass.COMPACT -> ResponsiveMetrics(
            widthClass = widthClass,
            screenWidthDp = safeW,
            screenHeightDp = safeH,
            contentMaxWidth = Dp.Unspecified,
            authMaxWidth = Dp.Unspecified,
            navBarMaxWidth = Dp.Unspecified,
            horizontalPadding = 16.dp,
            gridColumns = 2,
            isTablet = false,
            isLandscape = isLandscape,
        )
        WindowWidthClass.MEDIUM -> ResponsiveMetrics(
            widthClass = widthClass,
            screenWidthDp = safeW,
            screenHeightDp = safeH,
            contentMaxWidth = 680.dp,
            authMaxWidth = 520.dp,
            navBarMaxWidth = 560.dp,
            horizontalPadding = 24.dp,
            gridColumns = 3,
            isTablet = true,
            isLandscape = isLandscape,
        )
        WindowWidthClass.EXPANDED -> ResponsiveMetrics(
            widthClass = widthClass,
            screenWidthDp = safeW,
            screenHeightDp = safeH,
            contentMaxWidth = 840.dp,
            authMaxWidth = 560.dp,
            navBarMaxWidth = 620.dp,
            horizontalPadding = 32.dp,
            gridColumns = 4,
            isTablet = true,
            isLandscape = isLandscape,
        )
    }
}

val LocalResponsiveMetrics = staticCompositionLocalOf {
    computeResponsiveMetrics(screenWidthDp = 390, screenHeightDp = 844)
}

@Composable
fun ProvideResponsiveMetrics(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val metrics = remember(config.screenWidthDp, config.screenHeightDp) {
        computeResponsiveMetrics(
            screenWidthDp = config.screenWidthDp,
            screenHeightDp = config.screenHeightDp,
        )
    }
    CompositionLocalProvider(LocalResponsiveMetrics provides metrics) {
        content()
    }
}

/**
 * Applies adaptive maximum width on Medium/Expanded tablet windows while preserving
 * exact 100% full-width behavior on Compact phones.
 */
fun Modifier.responsiveContainerWidth(
    metrics: ResponsiveMetrics,
    isAuth: Boolean = false,
): Modifier {
    val maxW = if (isAuth) metrics.authMaxWidth else metrics.contentMaxWidth
    return if (maxW == Dp.Unspecified) {
        this.fillMaxWidth()
    } else {
        this.widthIn(max = maxW).fillMaxWidth()
    }
}

fun Modifier.responsiveNavBarWidth(metrics: ResponsiveMetrics): Modifier {
    val maxW = metrics.navBarMaxWidth
    return if (maxW == Dp.Unspecified) {
        this.fillMaxWidth()
    } else {
        this.widthIn(max = maxW).fillMaxWidth()
    }
}
