package com.example.sgumobile.ui.components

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
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CoralAccent
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.DarkBackground
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GoldAccent
import com.example.sgumobile.ui.theme.LocalChromeHazeState
import com.example.sgumobile.ui.theme.LocalHazeState
import com.example.sgumobile.ui.theme.LocalIsArabic
import com.example.sgumobile.ui.theme.NavyPrimary
import com.example.sgumobile.ui.theme.RoyalSecondary
import com.example.sgumobile.ui.theme.SkyIceBackground
import com.example.sgumobile.ui.theme.bi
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

/**
 * Shared silky-smooth Haze 2.1.0 GlassStyle factory across cards, buttons, and floating pills.
 * Explicitly clears Haze's default dark bezel edgeShadow and replaces heavy Circle refraction
 * with a gentle Squircle optical profile so rounded edges stay clean and bright.
 */
fun buildSmoothGlassStyle(
    shape: RoundedCornerShape,
    tint: Color,
    blurRadius: Dp = 22.dp,
    specularIntensity: Float = 0.28f,
    useClearPreset: Boolean = false
): GlassStyle {
    val base = if (useClearPreset) GlassStyle.clear else GlassStyle.regular
    return base.then {
        shape(shape)
        tint(tint)
        lightPosition(Alignment.TopStart)
        specularIntensity(specularIntensity)
        edgeShadow(Color.Transparent)
        edgeSoftness(0.5.dp)
        ambientResponse(0.10f)
        surfaceProfile(SurfaceProfile.Squircle)
        chromaticAberrationStrength(0f)
        contentNormalBlend(0.03f)
        specularExponent(18f)
        fresnelExponent(2.5f)
        optics {
            copy(
                blurRadius = OpticalSizeValue.Fixed(blurRadius),
                refractionStrength = if (useClearPreset) 0.42f else 0.34f,
                refractionDisplacement = 14.dp,
                refractionHeightFraction = 0.14f,
                refractionDetailIntensity = 0f,
                refractionProfile = RefractionProfile.Edge(10.dp),
                depth = OpticalSizeValue.Fixed(0.45f)
            )
        }
    }
}

/**
 * Draws a wide, soft inward-feathered frosted glow along all inner edges of [shape].
 * Clips strictly inside [shape] via [ClipOp.Intersect] so the outer half of the blurred
 * stroke is discarded, leaving a pillowy frosted edge depth.
 */
fun Modifier.innerFrostedGlow(
    shape: Shape,
    glowColor: Color,
    strokeWidth: Dp = 18.dp,
    blurRadius: Dp = 14.dp
): Modifier = this.drawWithContent {
    drawContent()
    if (size.width <= 0f || size.height <= 0f || glowColor.alpha <= 0f) return@drawWithContent
    val outline = shape.createOutline(size, layoutDirection, this)
    val basePath = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    clipPath(basePath, clipOp = ClipOp.Intersect) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                this.strokeWidth = strokeWidth.toPx()
                color = glowColor.toArgb()
                maskFilter = BlurMaskFilter(blurRadius.toPx().coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
            }
            drawContext.canvas.nativeCanvas.drawPath(basePath.asAndroidPath(), paint)
        } else {
            drawPath(
                path = basePath,
                color = glowColor.copy(alpha = glowColor.alpha * 0.35f),
                style = Stroke(width = (strokeWidth * 0.35f).toPx())
            )
        }
    }
}

/**
 * Draws an outward-only smooth Gaussian ambient shadow clipped strictly OUTSIDE [shape] via
 * [ClipOp.Difference] so zero muddy shadow bleeds inside translucent glass interiors and zero
 * stepped rings appear on rounded corners.
 */
fun Modifier.outwardAmbientShadow(
    shape: Shape,
    elevation: Dp = GlassElevation.card,
    color: Color = Color(0x102563EB)
): Modifier = this.drawBehind {
    val maxSpread = elevation.toPx()
    if (maxSpread <= 0f || size.width <= 0f || size.height <= 0f) return@drawBehind
    val outline = shape.createOutline(size, layoutDirection, this)
    val basePath = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    clipPath(basePath, clipOp = ClipOp.Difference) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val yOffset = maxSpread * 0.24f
            val shadowPath = Path().apply {
                when (outline) {
                    is Outline.Rounded -> {
                        val rr = outline.roundRect
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = yOffset,
                                right = size.width,
                                bottom = size.height + yOffset,
                                topLeftCornerRadius = rr.topLeftCornerRadius,
                                topRightCornerRadius = rr.topRightCornerRadius,
                                bottomRightCornerRadius = rr.bottomRightCornerRadius,
                                bottomLeftCornerRadius = rr.bottomLeftCornerRadius
                            )
                        )
                    }
                    else -> addPath(basePath)
                }
            }
            val blurPx = (maxSpread * 1.35f).coerceAtLeast(1f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color.toArgb()
                maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
            }
            drawContext.canvas.nativeCanvas.drawPath(shadowPath.asAndroidPath(), paint)
        } else {
            val fallbackColor = color.copy(alpha = color.alpha * 0.28f)
            drawRect(
                color = fallbackColor,
                topLeft = Offset(-maxSpread * 0.4f, -maxSpread * 0.1f),
                size = Size(size.width + maxSpread * 0.8f, size.height + maxSpread * 0.8f)
            )
        }
    }
}

fun Modifier.ambientGlow(
    color: Color,
    radiusFraction: Float = 0.7f,
    alpha: Float = 0.22f
): Modifier = this.drawBehind {
    val radius = size.maxDimension * radiusFraction
    if (radius > 0f) {
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.35f),
                radius = radius
            )
        )
    }
}

@Composable
fun AmbientGlow(
    color: Color,
    modifier: Modifier = Modifier,
    radiusFraction: Float = 0.75f,
    alpha: Float = 0.2f
) {
    Box(modifier = modifier.ambientGlow(color = color, radiusFraction = radiusFraction, alpha = alpha))
}

@Composable
fun GradientBackground(
    modifier: Modifier = Modifier,
    variant: GlassBackdropVariant = GlassBackdropVariant.Default,
    provideHaze: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val useSolidPostLoginBg = !isDark && variant != GlassBackdropVariant.Auth
    val baseBg = if (useSolidPostLoginBg) SkyIceBackground else MaterialTheme.colorScheme.background
    val backdropHaze = rememberHazeState()
    val chromeHaze = LocalChromeHazeState.current
    val effectiveLocalHaze = if (provideHaze) backdropHaze else LocalHazeState.current

    CompositionLocalProvider(LocalHazeState provides effectiveLocalHaze) {
        Box(modifier = modifier.background(baseBg)) {
            // Sibling ambient orb backdrop (Layer 1) — never parent of hazeEffect children
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (provideHaze) Modifier.hazeSource(state = backdropHaze, zIndex = 0f) else Modifier)
                    .then(if (chromeHaze != null) Modifier.hazeSource(state = chromeHaze, zIndex = 0f) else Modifier)
                    .drawBehind {
                        if (useSolidPostLoginBg) return@drawBehind
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@drawBehind

                        val electricBlue = if (isDark) Color(0xFF3B82F6) else Color(0xFF60A5FA)
                        val royalBlue = if (isDark) Color(0xFF2563EB) else Color(0xFF93C5FD)

                        when (variant) {
                            GlassBackdropVariant.Dashboard -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            (if (isDark) Color(0xFF3B82F6) else Color(0xFF93C5FD)).copy(alpha = if (isDark) 0.44f else 0.38f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.15f, h * 0.10f),
                                        radius = w * 0.90f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.26f else 0.22f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.88f, h * 0.26f),
                                        radius = w * 0.82f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            (if (isDark) Color(0xFF2563EB) else Color(0xFFBFDBFE)).copy(alpha = if (isDark) 0.32f else 0.28f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.25f, h * 0.58f),
                                        radius = w * 0.85f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            GoldAccent.copy(alpha = if (isDark) 0.12f else 0.18f),
                                            CoralAccent.copy(alpha = if (isDark) 0.08f else 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.82f, h * 0.80f),
                                        radius = w * 0.80f
                                    )
                                )
                            }
                            GlassBackdropVariant.Profile -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CoralAccent.copy(alpha = if (isDark) 0.14f else 0.16f),
                                            GoldAccent.copy(alpha = if (isDark) 0.10f else 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.88f, h * 0.12f),
                                        radius = w * 0.78f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            electricBlue.copy(alpha = if (isDark) 0.36f else 0.22f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.16f, h * 0.20f),
                                        radius = w * 0.88f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.22f else 0.16f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.45f, h * 0.82f),
                                        radius = w * 0.85f
                                    )
                                )
                            }
                            GlassBackdropVariant.Auth -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            royalBlue.copy(alpha = if (isDark) 0.42f else 0.20f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.18f, h * 0.14f),
                                        radius = w * 0.92f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.26f else 0.18f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.86f, h * 0.38f),
                                        radius = w * 0.85f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            GoldAccent.copy(alpha = 0.12f),
                                            CoralAccent.copy(alpha = 0.09f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.50f, h * 0.86f),
                                        radius = w * 0.85f
                                    )
                                )
                            }
                            GlassBackdropVariant.Subtle -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            electricBlue.copy(alpha = if (isDark) 0.22f else 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.22f, h * 0.12f),
                                        radius = w * 0.88f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.14f else 0.12f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.84f, h * 0.65f),
                                        radius = w * 0.78f
                                    )
                                )
                            }
                            GlassBackdropVariant.Default -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            electricBlue.copy(alpha = if (isDark) 0.36f else 0.18f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.18f, h * 0.10f),
                                        radius = w * 0.90f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.22f else 0.15f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.85f, h * 0.36f),
                                        radius = w * 0.82f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            royalBlue.copy(alpha = if (isDark) 0.26f else 0.14f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.48f, h * 0.82f),
                                        radius = w * 0.85f
                                    )
                                )
                            }
                        }
                    }
            )
            // Foreground sibling content
            content()
        }
    }
}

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
    val useRealGlass = intensity == GlassIntensity.Hero || intensity == GlassIntensity.Thick

    if (!useRealGlass) {
        val isUltraThin = intensity == GlassIntensity.UltraThin
        val solidColor = tintOverride ?: if (isUltraThin) Color(0xFFF8FAFC) else Color.White
        val crispBorderColor = if (isUltraThin) Color(0xFFD6E6F6) else Color(0xFFCDE1F5)
        val cardElevation = if (isUltraThin) 1.dp else elevation.coerceAtMost(6.dp)

        Box(
            modifier = modifier
                .outwardAmbientShadow(
                    shape = shape,
                    elevation = cardElevation,
                    color = Color(0x0D0F172A)
                )
                .clip(shape)
                .background(solidColor, shape)
                .then(
                    if (accentGlow != null) {
                        Modifier.ambientGlow(color = accentGlow, radiusFraction = 0.75f, alpha = 0.045f)
                    } else {
                        Modifier
                    }
                )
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
    val glass = GlassTheme.colors
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val pastelMode = useLightPastel && !isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        label = "glassHeroScale"
    )

    val rimBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (pastelMode) 0.95f else 0.78f),
            Color.White.copy(alpha = if (pastelMode) 0.42f else 0.22f)
        )
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .outwardAmbientShadow(
                shape = shape,
                elevation = GlassElevation.floating,
                color = glass.ambientShadowColor
            )
            .clip(shape)
            .drawBehind {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@drawBehind
                val generousRadius = max(w, h) * 0.85f

                if (pastelMode) {
                    val pastelBase = when (meshStyle) {
                        SguMeshStyle.RoyalBlue -> Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFEEF4FF),
                                Color(0xFFFDF8F3),
                                Color(0xFFFDE8D4)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                        SguMeshStyle.CoralGold -> Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFFFF5EB),
                                Color(0xFFFEF3C7),
                                Color(0xFFE0F2FE)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                        SguMeshStyle.CyanOcean -> Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFE6F4FE),
                                Color(0xFFF8FAFF),
                                Color(0xFFDBEAFE)
                            ),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    }
                    drawRect(brush = pastelBase)

                    when (meshStyle) {
                        SguMeshStyle.RoyalBlue -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF7BA3F0).copy(alpha = 0.38f), Color.Transparent),
                                    center = Offset(w * 0.14f, h * 0.18f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFB5D4FA).copy(alpha = 0.65f), Color.Transparent),
                                    center = Offset(w * 0.86f, h * 0.22f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        CoralAccent.copy(alpha = 0.20f),
                                        GoldAccent.copy(alpha = 0.22f),
                                        Color.Transparent
                                    ),
                                    center = Offset(w * 0.68f, h * 0.82f),
                                    radius = generousRadius
                                )
                            )
                        }
                        SguMeshStyle.CoralGold -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFF43F5E).copy(alpha = 0.18f), Color.Transparent),
                                    center = Offset(w * 0.18f, h * 0.20f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFFDBA74).copy(alpha = 0.42f), Color.Transparent),
                                    center = Offset(w * 0.80f, h * 0.24f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFB5D4FA).copy(alpha = 0.44f), Color.Transparent),
                                    center = Offset(w * 0.78f, h * 0.86f),
                                    radius = generousRadius
                                )
                            )
                        }
                        SguMeshStyle.CyanOcean -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.28f), Color.Transparent),
                                    center = Offset(w * 0.16f, h * 0.18f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFBAE6FD).copy(alpha = 0.62f), Color.Transparent),
                                    center = Offset(w * 0.84f, h * 0.78f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(GoldAccent.copy(alpha = 0.20f), Color.Transparent),
                                    center = Offset(w * 0.82f, h * 0.16f),
                                    radius = generousRadius
                                )
                            )
                        }
                    }
                } else {
                    val base = when (meshStyle) {
                        SguMeshStyle.RoyalBlue -> Brush.linearGradient(
                            colors = listOf(Color(0xFF0A193D), Color(0xFF142E6B), Color(0xFF1E3A8A)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                        SguMeshStyle.CoralGold -> Brush.linearGradient(
                            colors = listOf(Color(0xFF450A1F), Color(0xFF7C2D12), Color(0xFF1E293B)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                        SguMeshStyle.CyanOcean -> Brush.linearGradient(
                            colors = listOf(Color(0xFF062540), Color(0xFF0C4A6E), Color(0xFF1E3A8A)),
                            start = Offset.Zero,
                            end = Offset(w, h)
                        )
                    }
                    drawRect(brush = base)

                    when (meshStyle) {
                        SguMeshStyle.RoyalBlue -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF2563EB).copy(alpha = 0.72f), Color.Transparent),
                                    center = Offset(w * 0.16f, h * 0.22f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF0284C7).copy(alpha = 0.54f), Color.Transparent),
                                    center = Offset(w * 0.84f, h * 0.78f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.36f), Color.Transparent),
                                    center = Offset(w * 0.88f, h * 0.14f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(GoldAccent.copy(alpha = 0.18f), Color.Transparent),
                                    center = Offset(w * 0.08f, h * 0.90f),
                                    radius = generousRadius * 0.65f
                                )
                            )
                        }
                        SguMeshStyle.CoralGold -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFE11D48).copy(alpha = 0.65f), Color.Transparent),
                                    center = Offset(w * 0.16f, h * 0.20f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFEA580C).copy(alpha = 0.62f), Color.Transparent),
                                    center = Offset(w * 0.78f, h * 0.78f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFFF59E0B).copy(alpha = 0.36f), Color.Transparent),
                                    center = Offset(w * 0.86f, h * 0.18f),
                                    radius = generousRadius
                                )
                            )
                        }
                        SguMeshStyle.CyanOcean -> {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF0284C7).copy(alpha = 0.70f), Color.Transparent),
                                    center = Offset(w * 0.18f, h * 0.24f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF06B6D4).copy(alpha = 0.52f), Color.Transparent),
                                    center = Offset(w * 0.82f, h * 0.76f),
                                    radius = generousRadius
                                )
                            )
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(Color(0xFF38BDF8).copy(alpha = 0.36f), Color.Transparent),
                                    center = Offset(w * 0.88f, h * 0.16f),
                                    radius = generousRadius
                                )
                            )
                        }
                    }
                }

                // Subtle translucent veil + soft diagonal sheen
                drawRect(color = Color.White.copy(alpha = if (pastelMode) 0.14f else 0.04f))
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (pastelMode) 0.18f else 0.09f),
                            Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
            }
            .innerFrostedGlow(
                shape = shape,
                glowColor = glass.innerGlowHeroColor,
                strokeWidth = 18.dp,
                blurRadius = 14.dp
            )
            .border(BorderStroke(1.dp, rimBrush), shape)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val glass = GlassTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = GlassShapes.sheet,
        containerColor = glass.fallbackFillThick,
        contentColor = glass.textPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp),
                    shape = GlassShapes.pill,
                    color = MaterialTheme.colorScheme.outline
                ) {}
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            content()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = bi("Cancel", "إلغاء", LocalIsArabic.current),
    icon: ImageVector? = null,
    isDestructive: Boolean = false
) {
    val glass = GlassTheme.colors
    Dialog(onDismissRequest = onDismissRequest) {
        GlassSurface(
            modifier = modifier.fillMaxWidth(),
            intensity = GlassIntensity.Thick,
            shape = GlassShapes.dialog,
            elevation = GlassElevation.modal
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                if (icon != null) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = if (isDestructive) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isDestructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = glass.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTextButton(text = dismissLabel, onClick = onDismissRequest)
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isDestructive) {
                        CampusDestructiveButton(text = confirmLabel, onClick = onConfirm)
                    } else {
                        CampusPrimaryButton(text = confirmLabel, onClick = onConfirm)
                    }
                }
            }
        }
    }
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = true,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !loading && isPressed) 0.98f else 1f,
        label = "glassButtonScale"
    )
    val glass = GlassTheme.colors
    val hazeState = LocalHazeState.current
    val contentAlpha = if (enabled) 1f else 0.48f

    Surface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .outwardAmbientShadow(
                shape = GlassShapes.control,
                elevation = GlassElevation.subtle,
                color = glass.ambientShadowColor
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            },
        enabled = enabled && !loading,
        shape = GlassShapes.control,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(GlassShapes.control)
                .then(
                    if (prominent) {
                        Modifier
                            .background(CampusGradients.primary, GlassShapes.control)
                            .border(
                                BorderStroke(0.8.dp, glass.borderHighlight),
                                GlassShapes.control
                            )
                    } else {
                        Modifier
                            .background(Color.White, GlassShapes.control)
                            .border(
                                BorderStroke(1.dp, Color(0xFFD8E1EE)),
                                GlassShapes.control
                            )
                    }
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val labelColor = if (prominent) Color.White else glass.textPrimary
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = labelColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = labelColor
                )
            }
        }
    }
}

@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = GlassTheme.colors.textPrimary,
    badgeCount: Int = 0
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.94f else 1f,
        label = "glassIconButtonScale"
    )
    val glass = GlassTheme.colors
    val hazeState = LocalHazeState.current
    val iconBlurStyle = remember(glass.fillRegular, glass.fallbackFillRegular) {
        HazeBlurStyle {
            blurRadius(18.dp)
            noiseFactor(0.02f)
            colorEffects(listOf(HazeColorEffect.tint(glass.fillRegular)))
            fallbackColorEffect(HazeColorEffect.tint(glass.fallbackFillRegular))
            blurredEdgeTreatment(BlurredEdgeTreatment(CircleShape))
        }
    }
    val iconBlurModifier = if (hazeState != null) {
        Modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = iconBlurStyle
        )
    } else {
        Modifier.background(glass.fallbackFillRegular, CircleShape)
    }

    IconButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .outwardAmbientShadow(
                    shape = CircleShape,
                    elevation = GlassElevation.subtle,
                    color = glass.ambientShadowColor
                )
                .clip(CircleShape)
                .then(iconBlurModifier)
                .innerFrostedGlow(
                    shape = CircleShape,
                    glowColor = glass.innerGlowColor,
                    strokeWidth = 10.dp,
                    blurRadius = 8.dp
                )
                .border(BorderStroke(1.dp, glass.borderHighlight), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = tint
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint
                )
            }
        }
    }
}

@Composable
fun GlassNavigationBar(
    items: List<CampusNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    CampusNavigationBar(
        items = items,
        selectedIndex = selectedIndex,
        onItemSelected = onItemSelected,
        modifier = modifier
    )
}
