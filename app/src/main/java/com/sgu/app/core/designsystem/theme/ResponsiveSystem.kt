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
 * Material 3 adaptive window width breakpoints used to scale SGU Mobile cleanly
 * across compact phones, foldables, and tablets without altering the phone layout.
 */
@Immutable
data class ResponsiveMetrics(
    val contentMaxWidth: Dp,
    val authMaxWidth: Dp,
    val navBarMaxWidth: Dp,
)

/**
 * Pure, deterministic breakpoint computation across phone, foldable, and tablet widths.
 */
fun computeResponsiveMetrics(screenWidthDp: Int): ResponsiveMetrics {
    val safeW = screenWidthDp.coerceAtLeast(320)
    return when {
        safeW >= 840 -> ResponsiveMetrics(
            contentMaxWidth = 840.dp,
            authMaxWidth = 560.dp,
            navBarMaxWidth = 620.dp,
        )
        safeW >= 600 -> ResponsiveMetrics(
            contentMaxWidth = 680.dp,
            authMaxWidth = 520.dp,
            navBarMaxWidth = 560.dp,
        )
        else -> ResponsiveMetrics(
            contentMaxWidth = Dp.Unspecified,
            authMaxWidth = Dp.Unspecified,
            navBarMaxWidth = Dp.Unspecified,
        )
    }
}

val LocalResponsiveMetrics = staticCompositionLocalOf {
    computeResponsiveMetrics(screenWidthDp = 390)
}

@Composable
fun ProvideResponsiveMetrics(content: @Composable () -> Unit) {
    val config = LocalConfiguration.current
    val metrics = remember(config.screenWidthDp) {
        computeResponsiveMetrics(screenWidthDp = config.screenWidthDp)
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
