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
                        if (isDark) {
                            // Clean, eye-comfortable deep obsidian vertical canvas (zero muddy galaxy blobs)
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0A0F1C),
                                        Color(0xFF070B14),
                                        Color(0xFF060911)
                                    )
                                )
                            )
                            return@drawBehind
                        }

                        val electricBlue = if (isDark) Color(0xFF3B82F6) else Color(0xFF60A5FA)
                        val royalBlue = if (isDark) Color(0xFF2563EB) else Color(0xFF93C5FD)

                        when (variant) {
                            GlassBackdropVariant.Dashboard -> {
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            (if (isDark) Color(0xFF3B82F6) else Color(0xFF93C5FD)).copy(alpha = if (isDark) 0.22f else 0.38f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.15f, h * 0.10f),
                                        radius = w * 0.90f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            CyanAccent.copy(alpha = if (isDark) 0.14f else 0.22f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.88f, h * 0.26f),
                                        radius = w * 0.82f
                                    )
                                )
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            (if (isDark) Color(0xFF2563EB) else Color(0xFFBFDBFE)).copy(alpha = if (isDark) 0.16f else 0.28f),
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
