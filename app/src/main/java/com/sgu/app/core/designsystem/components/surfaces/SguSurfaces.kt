package com.sgu.app.core.designsystem.components.surfaces

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.theme.DarkBackground
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone

@Suppress("UNUSED_PARAMETER")
@Composable
fun SguSurface(
    modifier: Modifier = Modifier,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    shape: Shape = SguSurfaceShapes.card,
    elevation: Dp = SguSurfaceElevation.card,
    accentGlow: Color? = null,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val isSubtle = tone == SguSurfaceTone.UltraThin
    val solidColor = tintOverride ?: if (isDark) {
        when (tone) {
            SguSurfaceTone.UltraThin -> Color(0xFF111A2C)
            SguSurfaceTone.Thick -> Color(0xFF111827)
            SguSurfaceTone.Hero -> Color(0xFF141D30)
            SguSurfaceTone.Regular -> Color(0xFF141C2E)
        }
    } else {
        Color.White
    }
    val cardElevation = if (isSubtle) 1.dp else elevation.coerceAtMost(2.dp)

    Box(
        modifier = modifier
            .outwardAmbientShadow(
                shape = shape,
                elevation = cardElevation,
                color = if (isDark) Color(0x55000000) else Color(0x0D0F172A)
            )
            .clip(shape)
            .background(solidColor, shape)
            .border(0.5.dp, surfaceColors.hairlineBorder, shape),
        content = content
    )
}

/**
 * Highlight banner card with subtle brand gradients for auth/detail hero sections.
 */
@Composable
fun SguBannerCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    bannerStyle: SguBannerStyle = SguBannerStyle.RoyalBlue,
    shape: Shape = SguSurfaceShapes.hero,
    useLightPastel: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val pastelMode = useLightPastel && !isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        label = "sguBannerScale"
    )

    val bgBrush = when {
        isDark -> Brush.linearGradient(
            colors = when (bannerStyle) {
                SguBannerStyle.RoyalBlue -> listOf(Color(0xFF132242), Color(0xFF1A2F5A))
                SguBannerStyle.CoralGold -> listOf(Color(0xFF2B1A1F), Color(0xFF3A2322))
                SguBannerStyle.CyanOcean -> listOf(Color(0xFF102A3D), Color(0xFF163A54))
            }
        )
        pastelMode -> Brush.linearGradient(
            colors = when (bannerStyle) {
                SguBannerStyle.RoyalBlue -> listOf(Color(0xFFEEF4FF), Color(0xFFE6EEFC))
                SguBannerStyle.CoralGold -> listOf(Color(0xFFFFF4EC), Color(0xFFFEF0E4))
                SguBannerStyle.CyanOcean -> listOf(Color(0xFFECFAFE), Color(0xFFE2F5FC))
            }
        )
        else -> Brush.linearGradient(
            colors = when (bannerStyle) {
                SguBannerStyle.RoyalBlue -> listOf(Color(0xFF0F275E), Color(0xFF1B3F8B))
                SguBannerStyle.CoralGold -> listOf(Color(0xFF7C2D12), Color(0xFF9A3412))
                SguBannerStyle.CyanOcean -> listOf(Color(0xFF0C4A6E), Color(0xFF0369A1))
            }
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgBrush, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun SguCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    shape: Shape = SguSurfaceShapes.card,
    accentGlow: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        label = "sguCardScale"
    )

    val cardModifier = modifier.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = cardModifier,
            shape = shape,
            color = Color.Transparent,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp,
            interactionSource = interactionSource
        ) {
            SguSurface(
                tone = tone,
                shape = shape,
                accentGlow = accentGlow
            ) {
                Column(modifier = Modifier.padding(contentPadding), content = content)
            }
        }
    } else {
        SguSurface(
            modifier = cardModifier,
            tone = tone,
            shape = shape,
            accentGlow = accentGlow
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun SguSectionContainer(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    content: @Composable ColumnScope.() -> Unit
) {
    SguCard(modifier = modifier.fillMaxWidth(), tone = tone) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = SguSurfaceTheme.colors.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = SguSurfaceTheme.colors.textSecondary
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}
