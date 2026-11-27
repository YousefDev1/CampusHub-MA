package com.example.sgumobile.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalChromeHazeState
import com.example.sgumobile.ui.theme.LocalHazeState
import com.example.sgumobile.ui.theme.NavyPrimary
import com.example.sgumobile.ui.theme.RoyalSecondary
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.max

data class CampusNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val badgeCount: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = "Back",
    actions: @Composable RowScope.() -> Unit = {}
) {
    val haze = LocalChromeHazeState.current ?: LocalHazeState.current
    val glass = GlassTheme.colors
    val hazeModifier = if (haze != null) {
        val topBarBlurStyle = remember(glass.fillRegular, glass.fallbackFillThick) {
            HazeBlurStyle {
                blurRadius(24.dp)
                noiseFactor(0.02f)
                colorEffects(listOf(HazeColorEffect.tint(glass.fillRegular)))
                fallbackColorEffect(HazeColorEffect.tint(glass.fallbackFillThick))
            }
        }
        Modifier.hazeBlur(
            input = HazeInput.Sources(haze),
            style = topBarBlurStyle
        )
    } else {
        Modifier.background(glass.fallbackFillThick)
    }

    TopAppBar(
        modifier = modifier.then(hazeModifier),
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = backContentDescription
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

/**
 * Floating pill navigation bar shape with rounded corners and an optional C1-continuous
 * convex upward dome centered at [domeCenterX].
 */
private class ConvexDomePillBarShape(
    private val cornerRadiusPx: Float,
    private val domeCenterX: Float,
    private val domeHalfWidthPx: Float,
    private val domeRisePx: Float
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val w = size.width
        val h = size.height
        val r = cornerRadiusPx.coerceIn(0f, minOf(w * 0.5f, (h - domeRisePx).coerceAtLeast(0f) * 0.5f))
        val topY = domeRisePx.coerceIn(0f, h)

        val path = Path().apply {
            moveTo(0f, topY + r)

            if (domeRisePx > 0.5f && domeHalfWidthPx > 0f && w > 0f) {
                val rawLeft = domeCenterX - domeHalfWidthPx
                val rawRight = domeCenterX + domeHalfWidthPx

                if (rawLeft >= r) {
                    if (r > 0f) {
                        arcTo(
                            rect = Rect(0f, topY, 2f * r, topY + 2f * r),
                            startAngleDegrees = 180f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false
                        )
                    }
                    val actualLeft = (domeCenterX - rawLeft).coerceAtLeast(0f)
                    lineTo(rawLeft, topY)
                    cubicTo(
                        x1 = rawLeft + actualLeft * 0.34f,
                        y1 = topY,
                        x2 = domeCenterX - actualLeft * 0.58f,
                        y2 = 0f,
                        x3 = domeCenterX,
                        y3 = 0f
                    )
                } else {
                    cubicTo(
                        x1 = 0f,
                        y1 = topY + r * 0.18f,
                        x2 = domeCenterX * 0.42f,
                        y2 = 0f,
                        x3 = domeCenterX,
                        y3 = 0f
                    )
                }

                if (rawRight <= w - r) {
                    val actualRight = (rawRight - domeCenterX).coerceAtLeast(0f)
                    cubicTo(
                        x1 = domeCenterX + actualRight * 0.58f,
                        y1 = 0f,
                        x2 = rawRight - actualRight * 0.34f,
                        y2 = topY,
                        x3 = rawRight,
                        y3 = topY
                    )
                    lineTo(w - r, topY)
                    if (r > 0f) {
                        arcTo(
                            rect = Rect(w - 2f * r, topY, w, topY + 2f * r),
                            startAngleDegrees = 270f,
                            sweepAngleDegrees = 90f,
                            forceMoveTo = false
                        )
                    }
                } else {
                    cubicTo(
                        x1 = domeCenterX + (w - domeCenterX) * 0.58f,
                        y1 = 0f,
                        x2 = w,
                        y2 = topY + r * 0.18f,
                        x3 = w,
                        y3 = topY + r
                    )
                }
            } else {
                if (r > 0f) {
                    arcTo(
                        rect = Rect(0f, topY, 2f * r, topY + 2f * r),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false
                    )
                }
                lineTo(w - r, topY)
                if (r > 0f) {
                    arcTo(
                        rect = Rect(w - 2f * r, topY, w, topY + 2f * r),
                        startAngleDegrees = 270f,
                        sweepAngleDegrees = 90f,
                        forceMoveTo = false
                    )
                }
            }

            lineTo(w, h - r)
            if (r > 0f) {
                arcTo(
                    rect = Rect(w - 2f * r, h - 2f * r, w, h),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
            }
            lineTo(r, h)
            if (r > 0f) {
                arcTo(
                    rect = Rect(0f, h - 2f * r, 2f * r, h),
                    startAngleDegrees = 90f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
            }
            close()
        }
        return Outline.Generic(path)
    }
}

private fun tabCenterX(
    index: Int,
    totalWidthPx: Float,
    count: Int,
    horizontalPadPx: Float,
    isRtl: Boolean
): Float {
    if (totalWidthPx <= 0f || count <= 0) return 0f
    val usable = (totalWidthPx - 2f * horizontalPadPx).coerceAtLeast(1f)
    val slot = usable / count
    val visualIndex = if (isRtl) (count - 1 - index) else index
    return horizontalPadPx + (visualIndex + 0.5f) * slot
}

/**
 * Floating frosted-glass pill bottom navigation bar with a moving convex dome and glowing
 * active SGU brand orb that slides smoothly to the selected destination, synced with Light/Dark & RTL themes.
 */
@Composable
fun CampusNavigationBar(
    items: List<CampusNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val glass = GlassTheme.colors

    val barHeight = 68.dp
    val domeRise = 18.dp
    val totalHeight = barHeight + domeRise
    val orbSize = 48.dp
    val orbRadius = orbSize / 2f
    val cornerRadius = 20.dp
    val horizontalPad = 4.dp

    val horizontalPadPx = with(density) { horizontalPad.toPx() }
    val orbRadiusPx = with(density) { orbRadius.toPx() }
    val orbTopOffsetPx = with(density) { 7.dp.toPx() }
    val cornerRadiusPx = with(density) { cornerRadius.toPx() }
    val domeRisePx = with(density) { domeRise.toPx() }
    val domeHalfWidthPx = with(density) { 35.dp.toPx() }
    val orbShadowPx = with(density) { 10.dp.toPx() }

    val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)

    val activeLabelColor = Color(0xFF7DD3FC)
    val inactiveColor = Color.White.copy(alpha = 0.78f)

    val orbBrush = Brush.linearGradient(
        colors = listOf(Color(0xFF1D4ED8), Color(0xFF2563EB))
    )
    val orbGlowColor = CyanAccent.copy(alpha = 0.50f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val barWidthPx = constraints.maxWidth.toFloat()
        val targetCenterX = tabCenterX(safeSelected, barWidthPx, items.size, horizontalPadPx, isRtl)
        val animatedOrbCenterX = remember { Animatable(-1f) }

        LaunchedEffect(safeSelected, barWidthPx, items.size, isRtl) {
            if (barWidthPx <= 0f) return@LaunchedEffect
            val targetX = tabCenterX(safeSelected, barWidthPx, items.size, horizontalPadPx, isRtl)
            if (animatedOrbCenterX.value < 0f) {
                animatedOrbCenterX.snapTo(targetX)
            } else {
                animatedOrbCenterX.animateTo(
                    targetValue = targetX,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
        }

        val domeCenterX = if (animatedOrbCenterX.value >= 0f) animatedOrbCenterX.value else targetCenterX

        val barShape = remember(barWidthPx, domeCenterX, cornerRadiusPx, domeHalfWidthPx, domeRisePx) {
            ConvexDomePillBarShape(
                cornerRadiusPx = cornerRadiusPx,
                domeCenterX = domeCenterX,
                domeHalfWidthPx = domeHalfWidthPx,
                domeRisePx = domeRisePx
            )
        }

        val hazeState: HazeState? = LocalChromeHazeState.current ?: LocalHazeState.current
        // SGU Royal Navy & Ocean Cyan frosted glass matching GPA Hero Card
        val barFrostTint = if (isDark) glass.fillRegular else Color(0xD60C224E)
        val barContainerColor = if (isDark) glass.fallbackFillThick else Color(0xF00C224E)
        val barBlurModifier = if (hazeState != null) {
            val barBlurStyle = remember(barFrostTint, barContainerColor, barShape) {
                HazeBlurStyle {
                    blurRadius(22.dp)
                    noiseFactor(0.02f)
                    colorEffects(listOf(HazeColorEffect.tint(barFrostTint)))
                    fallbackColorEffect(HazeColorEffect.tint(barContainerColor))
                    blurredEdgeTreatment(BlurredEdgeTreatment(barShape))
                }
            }
            Modifier.hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = barBlurStyle
            )
        } else {
            Modifier.background(barContainerColor, barShape)
        }

        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.78f),
                CyanAccent.copy(alpha = 0.42f)
            )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(totalHeight)
        ) {
            // 1. Floating SGU Royal Navy & Cyan frosted pill bar matching Hero edge glass treatment
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(0f)
                    .clip(barShape)
                    .then(barBlurModifier)
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || h <= 0f) return@drawBehind
                        val r = max(w, h) * 0.72f
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF2563EB).copy(alpha = 0.52f), Color.Transparent),
                                center = Offset(w * 0.16f, h * 0.25f),
                                radius = r
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0xFF0284C7).copy(alpha = 0.44f), Color.Transparent),
                                center = Offset(w * 0.85f, h * 0.78f),
                                radius = r
                            )
                        )
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(CyanAccent.copy(alpha = 0.24f), Color.Transparent),
                                center = Offset(w * 0.88f, h * 0.16f),
                                radius = r * 0.75f
                            )
                        )
                        // Soft diagonal glass sheen matching GlassHeroBackdropCard
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                                start = Offset.Zero,
                                end = Offset(w, h)
                            )
                        )
                    }
                    .innerFrostedGlow(
                        shape = barShape,
                        glowColor = Color(0xB8E0F2FE),
                        strokeWidth = 18.dp,
                        blurRadius = 14.dp
                    )
                    .border(BorderStroke(1.dp, borderBrush), barShape)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barHeight)
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = horizontalPad),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == safeSelected
                        val iconAlpha by animateFloatAsState(
                            targetValue = if (isSelected) 0f else 1f,
                            animationSpec = tween(180),
                            label = "tabIconAlpha"
                        )
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) activeLabelColor else inactiveColor,
                            animationSpec = tween(220),
                            label = "tabLabelColor"
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = item.label
                                    role = Role.Tab
                                    selected = isSelected
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        if (index != safeSelected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onItemSelected(index)
                                        }
                                    }
                                )
                                .padding(bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .graphicsLayer {
                                        alpha = iconAlpha
                                        scaleX = 0.75f + 0.25f * iconAlpha
                                        scaleY = 0.75f + 0.25f * iconAlpha
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (item.badgeCount > 0) {
                                    BadgedBox(
                                        badge = {
                                            Badge(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ) {
                                                Text(
                                                    text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = inactiveColor,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint = inactiveColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = item.label,
                                fontSize = if (item.label.length > 10) 9.5.sp else 10.5.sp,
                                letterSpacing = (-0.2).sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = labelColor,
                                softWrap = false,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 2. Moving glowing SGU brand orb aligned to physical TopLeft (RTL/LTR invariant)
            if (barWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .align(AbsoluteAlignment.TopLeft)
                        .zIndex(2f)
                        .size(orbSize)
                        .graphicsLayer {
                            translationX = domeCenterX - orbRadiusPx
                            translationY = orbTopOffsetPx
                            shadowElevation = orbShadowPx
                            shape = CircleShape
                            clip = false
                            ambientShadowColor = orbGlowColor
                            spotShadowColor = orbGlowColor
                        }
                        .clip(CircleShape)
                        .background(brush = orbBrush, shape = CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Crossfade(
                        targetState = safeSelected,
                        animationSpec = tween(200),
                        label = "orbIconCrossfade"
                    ) { targetIdx ->
                        val activeItem = items[targetIdx]
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = activeItem.selectedIcon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(23.dp)
                            )
                            if (activeItem.badgeCount > 0) {
                                Badge(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 6.dp, y = (-4).dp),
                                    containerColor = MaterialTheme.colorScheme.error,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ) {
                                    Text(
                                        text = if (activeItem.badgeCount > 99) "99+" else activeItem.badgeCount.toString(),
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusTabBar(
    tabs: List<String>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    SecondaryTabRow(
        selectedTabIndex = selectedIndex,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        tabs.forEachIndexed { index, title ->
            Tab(
                selected = index == selectedIndex,
                onClick = { onTabSelected(index) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                text = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
fun CampusModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        title = title,
        content = content
    )
}
