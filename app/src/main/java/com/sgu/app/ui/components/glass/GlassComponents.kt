package com.sgu.app.ui.components.glass

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CoralAccent
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.DarkBackground
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.GoldAccent
import com.sgu.app.ui.theme.LocalChromeHazeState
import com.sgu.app.ui.theme.LocalHazeState
import com.sgu.app.ui.theme.LocalIsArabic
import com.sgu.app.ui.theme.NavyPrimary
import com.sgu.app.ui.theme.RoyalSecondary
import com.sgu.app.ui.theme.SkyIceBackground
import com.sgu.app.ui.theme.bi
import androidx.compose.foundation.shape.RoundedCornerShape
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.SurfaceProfile
import kotlin.math.max

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    intensity: GlassIntensity = GlassIntensity.Regular,
    shape: Shape = GlassShapes.card,
    elevation: Dp = GlassElevation.card,
    accentGlow: Color? = null,
    hazeState: HazeState? = LocalHazeState.current,
    blurRadius: Dp? = null,
    tintOverride: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val glass = GlassTheme.colors
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val useRealGlass = false

    if (!useRealGlass) {
        val isUltraThin = intensity == GlassIntensity.UltraThin
        val solidColor = tintOverride ?: if (isDark) {
            when (intensity) {
                GlassIntensity.UltraThin -> Color(0xFF0E1422)
                GlassIntensity.Thick -> Color(0xFF111827)
                GlassIntensity.Hero -> Color(0xFF141D30)
                GlassIntensity.Regular -> Color(0xFF141C2E)
            }
        } else {
            if (isUltraThin) Color(0xFFF8FAFC) else Color.White
        }
        val crispBorderColor = if (isDark) {
            if (isUltraThin) Color(0xFF1E293B) else Color(0xFF24324A)
        } else {
            if (isUltraThin) Color(0xFFE5EAF2) else Color(0xFFE2E8F0)
        }
        val cardElevation = if (isUltraThin) 0.dp else elevation.coerceAtMost(2.dp)

        Box(
            modifier = modifier
                .outwardAmbientShadow(
                    shape = shape,
                    elevation = cardElevation,
                    color = if (isDark) Color(0x55000000) else Color(0x0D0F172A)
                )
                .clip(shape)
                .background(solidColor, shape)

                .border(BorderStroke(1.dp, crispBorderColor), shape),
            content = content
        )
        return
    }

    val fill = tintOverride ?: glass.fillFor(intensity)
    val fallbackFill = tintOverride ?: glass.fallbackFillFor(intensity)
    val effectiveBlur = blurRadius ?: when (intensity) {
        GlassIntensity.Hero -> 24.dp
        GlassIntensity.Thick -> 26.dp
        GlassIntensity.Regular,
        GlassIntensity.UltraThin -> 20.dp
    }
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.borderHighlight, glass.borderSubtle)
    )
    val isTranslucent = intensity != GlassIntensity.Thick

    val shadowModifier = if (isTranslucent) {
        Modifier.outwardAmbientShadow(shape = shape, elevation = elevation, color = glass.ambientShadowColor)
    } else {
        Modifier.shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = glass.ambientShadowColor,
            spotColor = glass.ambientShadowColor
        )
    }

    val blurOrFillModifier = if (hazeState != null) {
        val blurStyle = remember(fill, fallbackFill, effectiveBlur, shape) {
            HazeBlurStyle {
                blurRadius(effectiveBlur)
                noiseFactor(0.02f)
                colorEffects(listOf(HazeColorEffect.tint(fill)))
                fallbackColorEffect(HazeColorEffect.tint(fallbackFill))
                blurredEdgeTreatment(BlurredEdgeTreatment(shape))
            }
        }
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = blurStyle
        )
    } else {
        Modifier.background(fallbackFill, shape)
    }

    val surfaceGlowColor = if (intensity == GlassIntensity.Thick) {
        glass.innerGlowColor.copy(alpha = glass.innerGlowColor.alpha * 0.35f)
    } else {
        glass.innerGlowColor
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .clip(shape)
            .then(blurOrFillModifier)
            .drawBehind {
                // Full-bounds saturated brand mist + continuous diagonal sheen for signature glass cards
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(CyanAccent.copy(alpha = 0.085f), Color.Transparent),
                        center = Offset(size.width * 0.16f, size.height * 0.14f),
                        radius = max(size.width, size.height) * 0.90f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF60A5FA).copy(alpha = 0.065f), Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.85f),
                        radius = max(size.width, size.height) * 0.85f
                    )
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(glass.innerTopHighlight.copy(alpha = 0.18f), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
            }
            .then(
                if (accentGlow != null) {
                    Modifier.ambientGlow(color = accentGlow, radiusFraction = 0.85f, alpha = 0.10f)
                } else {
                    Modifier
                }
            )
            .innerFrostedGlow(
                shape = shape,
                glowColor = surfaceGlowColor,
                strokeWidth = 10.dp,
                blurRadius = 10.dp
            )
            .border(BorderStroke(1.dp, borderBrush), shape),
        content = content
    )
}

/**
 * Hero frosted glass card with lush overlapping multi-point radial mesh gradients,
 * a subtle translucent veil, wide feathered inward frosted glow, and crisp 1dp specular rim.
 * Set [useLightPastel] on Light Mode hero strips for airy pastel cloud + warm gold/coral + blue
 * aurora diffusion with dark sapphire typography.
 */
@Composable
fun GlassHeroBackdropCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    meshStyle: SguMeshStyle = SguMeshStyle.RoyalBlue,
    shape: Shape = GlassShapes.hero,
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
        label = "glassHeroScale"
    )

    val bgBrush = when {
        isDark -> Brush.linearGradient(
            colors = when (meshStyle) {
                SguMeshStyle.RoyalBlue -> listOf(Color(0xFF132242), Color(0xFF1A2F5A))
                SguMeshStyle.CoralGold -> listOf(Color(0xFF2B1A1F), Color(0xFF3A2322))
                SguMeshStyle.CyanOcean -> listOf(Color(0xFF102A3D), Color(0xFF163A54))
            }
        )
        pastelMode -> Brush.linearGradient(
            colors = when (meshStyle) {
                SguMeshStyle.RoyalBlue -> listOf(Color(0xFFEEF4FF), Color(0xFFE6EEFC))
                SguMeshStyle.CoralGold -> listOf(Color(0xFFFFF4EC), Color(0xFFFEF0E4))
                SguMeshStyle.CyanOcean -> listOf(Color(0xFFECFAFE), Color(0xFFE2F5FC))
            }
        )
        else -> Brush.linearGradient(
            colors = when (meshStyle) {
                SguMeshStyle.RoyalBlue -> listOf(Color(0xFF0F275E), Color(0xFF1B3F8B))
                SguMeshStyle.CoralGold -> listOf(Color(0xFF7C2D12), Color(0xFF9A3412))
                SguMeshStyle.CyanOcean -> listOf(Color(0xFF0C4A6E), Color(0xFF0369A1))
            }
        )
    }

    val borderStroke = when {
        isDark -> BorderStroke(1.dp, Color(0xFF263859))
        pastelMode -> BorderStroke(1.dp, Color(0xFFD6E2F5))
        else -> null
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgBrush, shape)
            .then(if (borderStroke != null) Modifier.border(borderStroke, shape) else Modifier)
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
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    intensity: GlassIntensity = GlassIntensity.Regular,
    shape: Shape = GlassShapes.card,
    accentGlow: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        label = "glassCardScale"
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
            GlassSurface(
                intensity = intensity,
                shape = shape,
                accentGlow = accentGlow
            ) {
                Column(modifier = Modifier.padding(contentPadding), content = content)
            }
        }
    } else {
        GlassSurface(
            modifier = cardModifier,
            intensity = intensity,
            shape = shape,
            accentGlow = accentGlow
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun GlassContainer(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    intensity: GlassIntensity = GlassIntensity.Regular,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassCard(modifier = modifier.fillMaxWidth(), intensity = intensity) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GlassTheme.colors.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassTheme.colors.textSecondary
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
