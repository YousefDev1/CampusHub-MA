package com.sgu.app.ui.components.cards

import com.sgu.app.ui.theme.CampusSpacing

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.NavyPrimary
import com.sgu.app.ui.theme.RoyalSecondary
import kotlin.math.max

enum class CampusCardVariant {
    Elevated,
    Outlined,
    Tonal
}

enum class SguMeshStyle {
    RoyalBlue,
    CoralGold,
    CyanOcean
}

/**
 * Draws SGU's multi-bloom translucent Aurora Mesh backdrop with luminous frosted edges
 * so the underlying background stays subtly visible while preserving crisp contrast under white text.
 */
fun Modifier.sguAuroraMesh(
    style: SguMeshStyle,
    cornerRadius: Dp = 24.dp,
    borderWidth: Dp = 1.dp
): Modifier {
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.18f),
            Color.Transparent
        )
    )
    return this
        .graphicsLayer {
            clip = true
            this.shape = shape
        }
        .drawBehind {
            val w = size.width
            val h = size.height
            // Translucent deep brand base (no saturated opaque blue wall)
            val baseBrush = when (style) {
                SguMeshStyle.RoyalBlue -> Brush.linearGradient(
                    colors = listOf(
                        NavyPrimary.copy(alpha = 0.72f),
                        RoyalSecondary.copy(alpha = 0.62f),
                        NavyPrimary.copy(alpha = 0.68f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                SguMeshStyle.CoralGold -> Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF9A3412).copy(alpha = 0.72f),
                        Color(0xFFEA580C).copy(alpha = 0.58f),
                        NavyPrimary.copy(alpha = 0.66f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(w, h)
                )
                SguMeshStyle.CyanOcean -> Brush.linearGradient(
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

            // Low-intensity multi-layer radial blooms so backdrop shines subtly through
            val topGlowColor = when (style) {
                SguMeshStyle.RoyalBlue -> CyanAccent.copy(alpha = 0.22f)
                SguMeshStyle.CoralGold -> Color(0xFFFBBF24).copy(alpha = 0.24f)
                SguMeshStyle.CyanOcean -> CyanAccent.copy(alpha = 0.26f)
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(topGlowColor, Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.16f),
                    radius = max(w, h) * 0.78f
                )
            )

            val edgeGlowColor = when (style) {
                SguMeshStyle.RoyalBlue -> RoyalSecondary.copy(alpha = 0.22f)
                SguMeshStyle.CoralGold -> Color(0xFFFB7185).copy(alpha = 0.24f)
                SguMeshStyle.CyanOcean -> Color(0xFF38BDF8).copy(alpha = 0.22f)
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(edgeGlowColor, Color.Transparent),
                    center = Offset(w * 0.88f, h * 0.86f),
                    radius = max(w, h) * 0.72f
                )
            )

            // Faint top-left inner frosted highlight fading smoothly
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    start = Offset.Zero,
                    end = Offset(w * 0.65f, h * 0.65f)
                )
            )
        }
        .innerFrostedGlow(
            shape = shape,
            glowColor = Color.White.copy(alpha = 0.65f),
            strokeWidth = 20.dp,
            blurRadius = 16.dp
        )
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

/**
 * Translucent frosted circular badge used inside mesh hero cards and KPI headers.
 */
@Composable
fun CampusFrostedCircleBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    tint: Color = Color.White,
    containerColor: Color = Color.White.copy(alpha = 0.22f),
    borderColor: Color = Color.White.copy(alpha = 0.45f),
    onClick: (() -> Unit)? = null
) {
    val border = BorderStroke(0.8.dp, borderColor)
    val badgeContent: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawCircle(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.White.copy(alpha = 0.26f), Color.Transparent),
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
            shape = CircleShape,
            color = containerColor,
            border = border,
            content = badgeContent
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = CircleShape,
            color = containerColor,
            border = border,
            content = badgeContent
        )
    }
}

@Composable
fun CampusCard(
    modifier: Modifier = Modifier,
    variant: CampusCardVariant = CampusCardVariant.Outlined,
    accentGlow: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val intensity = when (variant) {
        CampusCardVariant.Elevated -> GlassIntensity.Regular
        CampusCardVariant.Outlined -> GlassIntensity.UltraThin
        CampusCardVariant.Tonal -> GlassIntensity.Regular
    }
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        intensity = intensity,
        accentGlow = accentGlow,
        content = content
    )
}

@Composable
fun CampusSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    variant: CampusCardVariant = CampusCardVariant.Outlined,
    content: @Composable ColumnScope.() -> Unit
) {
    CampusCard(modifier = modifier, variant = variant) {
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
                SectionAccentBar(color = MaterialTheme.colorScheme.primary)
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
fun CampusMetricCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onClick: (() -> Unit)? = null
) {
    CampusCard(
        modifier = modifier,
        variant = CampusCardVariant.Elevated,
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
fun CampusStatTileCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    CampusCard(
        modifier = modifier,
        variant = CampusCardVariant.Elevated,
        onClick = onClick
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(CampusSpacing.xs))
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
fun CampusEntityCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    CampusCard(
        modifier = modifier,
        variant = CampusCardVariant.Outlined,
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
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}
