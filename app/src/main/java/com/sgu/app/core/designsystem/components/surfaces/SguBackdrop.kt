package com.sgu.app.core.designsystem.components.surfaces

import android.graphics.BlurMaskFilter
import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.theme.DarkBackground
import com.sgu.app.core.designsystem.theme.SguBackdropVariant
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation

/**
 * Draws an outward-only ambient shadow clipped strictly outside [shape] via [ClipOp.Difference].
 */
fun Modifier.outwardAmbientShadow(
    shape: Shape,
    elevation: Dp = SguSurfaceElevation.card,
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
@Composable
fun SguScreenBackdrop(
    modifier: Modifier = Modifier,
    variant: SguBackdropVariant = SguBackdropVariant.Default,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    val baseBg = if (isDark) Color(0xFF0A0F1C) else Color(0xFFF5F7FA)

    Box(modifier = modifier.background(baseBg)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    if (!isDark) return@drawBehind
                    val w = size.width
                    val h = size.height
                    if (w <= 0f || h <= 0f) return@drawBehind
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
        content()
    }
}
