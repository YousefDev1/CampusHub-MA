package com.sgu.app.ui.components.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.ui.components.feedback.SguSectionAccentBar
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.NavyPrimary
import com.sgu.app.ui.theme.RoyalSecondary
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.SguSurfaceTone
import kotlin.math.max

enum class SguCardVariant {
    Elevated,
    Outlined,
    Tonal
}

enum class SguBannerStyle {
    RoyalBlue,
    CoralGold,
    CyanOcean
}

@Suppress("UNUSED_PARAMETER")
fun Modifier.sguBannerMesh(
    style: SguBannerStyle,
    cornerRadius: Dp = 0.dp,
    borderWidth: Dp = 0.dp
): Modifier {
    val shape: Shape = RectangleShape
    return this
        .graphicsLayer {
            clip = true
            this.shape = shape
        }
        .drawBehind {
            val w = size.width
            val h = size.height
            val baseBrush = when (style) {
                SguBannerStyle.RoyalBlue -> Brush.linearGradient(
                    colors = listOf(
                        NavyPrimary.copy(alpha = 0.72f),
                        RoyalSecondary.copy(alpha = 0.62f),
                        NavyPrimary.copy(alpha = 0.68f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                SguBannerStyle.CoralGold -> Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF9A3412).copy(alpha = 0.72f),
                        Color(0xFFEA580C).copy(alpha = 0.58f),
                        NavyPrimary.copy(alpha = 0.66f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                SguBannerStyle.CyanOcean -> Brush.linearGradient(
                    colors = listOf(
                        NavyPrimary.copy(alpha = 0.72f),
                        Color(0xFF0369A1).copy(alpha = 0.60f),
                        RoyalSecondary.copy(alpha = 0.64f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
            }
            drawRect(brush = baseBrush)

            val topGlowColor = when (style) {
                SguBannerStyle.RoyalBlue -> CyanAccent.copy(alpha = 0.22f)
                SguBannerStyle.CoralGold -> Color(0xFFFBBF24).copy(alpha = 0.24f)
                SguBannerStyle.CyanOcean -> CyanAccent.copy(alpha = 0.26f)
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(topGlowColor, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.16f),
                    radius = max(w, h) * 0.78f
                )
            )

            val edgeGlowColor = when (style) {
                SguBannerStyle.RoyalBlue -> RoyalSecondary.copy(alpha = 0.22f)
                SguBannerStyle.CoralGold -> Color(0xFFFB7185).copy(alpha = 0.24f)
                SguBannerStyle.CyanOcean -> Color(0xFF38BDF8).copy(alpha = 0.22f)
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(edgeGlowColor, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.86f),
                    radius = max(w, h) * 0.72f
                )
            )

            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    start = Offset.Zero,
                    end = Offset(w * 0.65f, h * 0.65f)
                )
            )
        }
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun SguIconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.22f),
    borderColor: Color = Color.Transparent,
    onClick: (() -> Unit)? = null
) {
    val badgeContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                            start = Offset.Zero,
                            end = Offset(this.size.width, this.size.height)
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.size(size),
            shape = RectangleShape,
            color = containerColor,
            content = badgeContent
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = RectangleShape,
            color = containerColor,
            content = badgeContent
        )
    }
}

/**
 * Reusable section title bar with SGU accent indicator and optional action button.
 */
@Composable
fun SguSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String = "",
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SguSectionAccentBar(color = MaterialTheme.colorScheme.primary)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary
            )
        }
        if (actionLabel.isNotBlank() && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Reusable featured destination row card with start accent bar, monochrome icon, title/subtitle,
 * optional badge count, and trailing chevron.
 */
@Composable
fun SguFeatureRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Hero,
        shape = SguSurfaceShapes.card,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(40.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier.size(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = surfaceColors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = surfaceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (badgeCount > 0) {
                Surface(
                    shape = RectangleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = surfaceColors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SguSurfaceCard(
    modifier: Modifier = Modifier,
    variant: SguCardVariant = SguCardVariant.Outlined,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tone = when (variant) {
        SguCardVariant.Elevated -> SguSurfaceTone.Regular
        SguCardVariant.Outlined -> SguSurfaceTone.UltraThin
        SguCardVariant.Tonal -> SguSurfaceTone.Regular
    }
    SguCard(
        modifier = modifier,
        onClick = onClick,
        tone = tone,
        accentGlow = accentGlow,
        content = content
    )
}

@Composable
fun SguSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    variant: SguCardVariant = SguCardVariant.Outlined,
    content: @Composable ColumnScope.() -> Unit
) {
    SguSurfaceCard(modifier = modifier, variant = variant) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SguSectionAccentBar(color = MaterialTheme.colorScheme.primary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

@Composable
fun SguMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    SguSurfaceCard(
        modifier = modifier,
        variant = SguCardVariant.Elevated,
        accentGlow = accentColor,
        onClick = onClick
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = accentColor
        )
        if (!supportingText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Reusable KPI stat tile card (icon + numeric value + label) used across role dashboards.
 */
@Composable
fun SguStatTileCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    SguSurfaceCard(
        modifier = modifier,
        variant = SguCardVariant.Elevated,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(SguSpacing.xs))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Reusable entity row card with title, subtitle, optional trailing slot, and action row.
 */
@Composable
fun SguEntityCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    SguSurfaceCard(
        modifier = modifier,
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing?.invoke()
        }
        if (actions != null) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}
