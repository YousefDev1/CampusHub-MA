package com.sgu.app.ui.components.navigation

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*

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
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalChromeHazeState
import com.sgu.app.ui.theme.LocalHazeState
import com.sgu.app.ui.theme.NavyPrimary
import com.sgu.app.ui.theme.RoyalSecondary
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

    val haptic = LocalHapticFeedback.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)

    val dockShape = RoundedCornerShape(26.dp)
    val dockContainer = if (isDark) Color(0xF5111827) else Color(0xFAFFFFFF)
    val dockBorder = if (isDark) Color(0xFF24324A) else Color(0xFFCDE1F5)
    val activePillBg = Color(0xFF2563EB)
    val activeIconColor = Color.White
    val activeLabelColor = if (isDark) Color(0xFF93C5FD) else Color(0xFF1D4ED8)
    val inactiveColor = if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)

    // Smooth spring-driven sliding index for fluid pill glide across tabs
    val animatedIndex by animateFloatAsState(
        targetValue = safeSelected.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.76f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "navSlidingPillIndex"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .outwardAmbientShadow(
                    shape = dockShape,
                    elevation = 14.dp,
                    color = if (isDark) Color(0x88000000) else Color(0x1F1E3A8A)
                )
                .clip(dockShape)
                .background(dockContainer, dockShape)
                .border(BorderStroke(1.dp, dockBorder), dockShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val count = items.size
            val slotWidth = maxWidth / count
            val pillWidth = (slotWidth - 12.dp).coerceIn(44.dp, 60.dp)
            val pillOffsetX = slotWidth * animatedIndex + (slotWidth - pillWidth) / 2f

            // Sliding active pill backdrop (Alignment.TopStart + Modifier.offset mirror cleanly in RTL)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = pillOffsetX, y = 4.dp)
                    .width(pillWidth)
                    .height(31.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(activePillBg)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == safeSelected
                    val iconColor by animateColorAsState(
                        targetValue = if (isSelected) activeIconColor else inactiveColor,
                        animationSpec = tween(160),
                        label = "navIconColor"
                    )
                    val labelColor by animateColorAsState(
                        targetValue = if (isSelected) activeLabelColor else inactiveColor,
                        animationSpec = tween(160),
                        label = "navLabelColor"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.08f else 1f,
                        animationSpec = spring(
                            dampingRatio = 0.7f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "navIconScale"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Tab
                            ) {
                                if (!isSelected) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onItemSelected(index)
                            }
                            .semantics {
                                selected = isSelected
                                role = Role.Tab
                                contentDescription = item.label
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .height(31.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.badgeCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = Color.White
                                        ) {
                                            Text(
                                                text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp)
                                            )
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.icon,
                                        contentDescription = null,
                                        tint = iconColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (isSelected) item.selectedIcon else item.icon,
                                    contentDescription = null,
                                    tint = iconColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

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
