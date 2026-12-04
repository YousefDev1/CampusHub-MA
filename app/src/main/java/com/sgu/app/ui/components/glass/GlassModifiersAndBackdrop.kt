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
import androidx.compose.ui.draw.drawWithCache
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
import com.sgu.app.ui.theme.LocalChromeAny
import com.sgu.app.ui.theme.LocalAny
import com.sgu.app.ui.theme.LocalIsArabic
import com.sgu.app.ui.theme.NavyPrimary
import com.sgu.app.ui.theme.RoyalSecondary
import com.sgu.app.ui.theme.SkyIceBackground
import com.sgu.app.ui.theme.bi
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.math.max

fun Modifier.innerFrostedGlow(
    shape: Shape,
    glowColor: Color,
    strokeWidth: Dp = 18.dp,
    blurRadius: Dp = 14.dp
): Modifier = this.drawWithCache {
    if (size.width <= 0f || size.height <= 0f || glowColor.alpha <= 0f) {
        return@drawWithCache onDrawWithContent { drawContent() }
    }
    val outline = shape.createOutline(size, layoutDirection, this)
    val basePath = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val strokePx = strokeWidth.toPx()
    val androidPaint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            this.strokeWidth = strokePx
            color = glowColor.toArgb()
            maskFilter = BlurMaskFilter(blurRadius.toPx().coerceAtLeast(1f), BlurMaskFilter.Blur.NORMAL)
        }
    } else {
        null
    }
    val androidPath = if (androidPaint != null) basePath.asAndroidPath() else null
    val fallbackColor = glowColor.copy(alpha = glowColor.alpha * 0.35f)
    val fallbackStroke = Stroke(width = strokePx * 0.35f)

    onDrawWithContent {
        drawContent()
        clipPath(basePath, clipOp = ClipOp.Intersect) {
            if (androidPaint != null && androidPath != null) {
                drawContext.canvas.nativeCanvas.drawPath(androidPath, androidPaint)
            } else {
                drawPath(
                    path = basePath,
                    color = fallbackColor,
                    style = fallbackStroke
                )
            }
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
): Modifier = this.drawWithCache {
    val maxSpread = elevation.toPx()
    if (maxSpread <= 0f || size.width <= 0f || size.height <= 0f) {
        return@drawWithCache onDrawBehind { }
    }
    val outline = shape.createOutline(size, layoutDirection, this)
    val basePath = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val androidPaint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val blurPx = (maxSpread * 1.35f).coerceAtLeast(1f)
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
    } else {
        null
    }
    val androidShadowPath = if (androidPaint != null) {
        val yOffset = maxSpread * 0.24f
        Path().apply {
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
        }.asAndroidPath()
    } else {
        null
    }
    val fallbackColor = color.copy(alpha = color.alpha * 0.28f)
    val fallbackTopLeft = Offset(-maxSpread * 0.4f, -maxSpread * 0.1f)
    val fallbackSize = Size(size.width + maxSpread * 0.8f, size.height + maxSpread * 0.8f)

    onDrawBehind {
        clipPath(basePath, clipOp = ClipOp.Difference) {
            if (androidPaint != null && androidShadowPath != null) {
                drawContext.canvas.nativeCanvas.drawPath(androidShadowPath, androidPaint)
            } else {
                drawRect(
                    color = fallbackColor,
                    topLeft = fallbackTopLeft,
                    size = fallbackSize
                )
            }
        }
    }
}

@Suppress("UNUSED_PARAMETER")
fun Modifier.ambientGlow(
    color: Color,
    radiusFraction: Float = 0.7f,
    alpha: Float = 0.22f
): Modifier = this


@Composable
@Suppress("UNUSED_PARAMETER")
fun GradientBackground(
    modifier: Modifier = Modifier,
    variant: GlassBackdropVariant = GlassBackdropVariant.Default,
    provideHaze: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val baseBg = if (isDark) Color(0xFF0A0F1C) else Color(0xFFF5F7FA)
    val backdropHaze = remember { Any() }
    val chromeHaze = LocalChromeAny.current
    val effectiveLocalHaze = if (provideHaze) backdropHaze else LocalAny.current

    CompositionLocalProvider(LocalAny provides effectiveLocalHaze) {
        Box(modifier = modifier.background(baseBg)) {
            // Sibling ambient orb backdrop (Layer 1) — never parent of hazeEffect children
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (provideHaze) Modifier else Modifier)
                    .then(if (chromeHaze != null) Modifier else Modifier)
                    .drawBehind {
                        if (!isDark) return@drawBehind
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@drawBehind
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
                    }
            )
            // Foreground sibling content
            content()
        }
    }
}