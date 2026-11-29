package com.sgu.app.ui.components.feedback

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.model.UiSimulationMode
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.LocalIsArabic
import com.sgu.app.ui.theme.bi

@Composable
private fun rememberShimmerBrush(): Brush {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val base = if (isDark) Color(0xFF1A2438) else Color(0xFFE2ECF8)
    val highlight = if (isDark) Color(0xFF283754) else Color(0xFFF4F8FE)
    val transition = rememberInfiniteTransition(label = "sguShimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sguShimmerShift"
    )
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(shift, 0f),
        end = Offset(shift + 320f, 180f)
    )
}

@Composable
private fun rememberStaticSkeletonBrush(): Brush {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val c = if (isDark) Color(0xFF1A2438) else Color(0xFFE2ECF8)
    return Brush.linearGradient(listOf(c, c))
}

@Composable
private fun CampusScreenSkeleton(
    animated: Boolean,
    modifier: Modifier = Modifier
) {
    val brush = if (animated) rememberShimmerBrush() else rememberStaticSkeletonBrush()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Top Header Skeleton (avatar + greeting/ID + action circle)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(brush = brush, shape = CircleShape)
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(14.dp)
                            .background(brush = brush, shape = RoundedCornerShape(6.dp))
                    )
                    Box(
                        modifier = Modifier
                            .width(84.dp)
                            .height(10.dp)
                            .background(brush = brush, shape = RoundedCornerShape(6.dp))
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(36.dp).background(brush = brush, shape = CircleShape))
                Box(modifier = Modifier.size(36.dp).background(brush = brush, shape = CircleShape))
            }
        }

        // 2. Hero Metric Card Skeleton (ring + big figure + progress bar)
        CampusCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                    Box(modifier = Modifier.width(96.dp).height(12.dp).background(brush = brush, shape = RoundedCornerShape(6.dp)))
                    Box(modifier = Modifier.width(130.dp).height(30.dp).background(brush = brush, shape = RoundedCornerShape(8.dp)))
                    Box(modifier = Modifier.width(105.dp).height(10.dp).background(brush = brush, shape = RoundedCornerShape(6.dp)))
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(brush = brush, shape = CircleShape)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(brush = brush, shape = RoundedCornerShape(999.dp))
            )
        }

        // 3. Quick Access 4-Icon Row Skeleton
        CampusCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                repeat(4) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.size(32.dp).background(brush = brush, shape = RoundedCornerShape(10.dp)))
                        Box(modifier = Modifier.width(42.dp).height(9.dp).background(brush = brush, shape = RoundedCornerShape(5.dp)))
                    }
                }
            }
        }

        // 4. Content / Schedule Cards Skeleton
        repeat(3) {
            CampusCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.width(58.dp).height(18.dp).background(brush = brush, shape = RoundedCornerShape(999.dp)))
                            Box(modifier = Modifier.width(46.dp).height(18.dp).background(brush = brush, shape = RoundedCornerShape(999.dp)))
                        }
                        Box(modifier = Modifier.fillMaxWidth(0.75f).height(14.dp).background(brush = brush, shape = RoundedCornerShape(6.dp)))
                        Box(modifier = Modifier.fillMaxWidth(0.48f).height(11.dp).background(brush = brush, shape = RoundedCornerShape(6.dp)))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Box(modifier = Modifier.width(44.dp).height(24.dp).background(brush = brush, shape = RoundedCornerShape(8.dp)))
                }
            }
        }
    }
}

@Composable
fun LoadingStateView(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") message: String = ""
) {
    CampusScreenSkeleton(animated = true, modifier = modifier)
}

@Composable
fun SkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 16.dp
) {
    Box(
        modifier = modifier
            .height(height)
            .background(
                brush = rememberShimmerBrush(),
                shape = MaterialTheme.shapes.small
            )
    )
}

@Composable
fun SkeletonCardList(
    count: Int = 3,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            CampusCard(modifier = Modifier.fillMaxWidth()) {
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.6f), height = 18.dp)
                Spacer(modifier = Modifier.height(10.dp))
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.95f), height = 14.dp)
                Spacer(modifier = Modifier.height(6.dp))
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.45f), height = 14.dp)
            }
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.tertiary
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(modifier = Modifier.size(64.dp)) {
            drawCircle(
                color = primary.copy(alpha = 0.1f),
                radius = size.minDimension / 2f
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(size.width * 0.28f, size.height * 0.25f),
                size = Size(size.width * 0.44f, size.height * 0.5f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawLine(
                color = secondary,
                start = Offset(size.width * 0.36f, size.height * 0.42f),
                end = Offset(size.width * 0.64f, size.height * 0.42f),
                strokeWidth = 2.5.dp.toPx()
            )
            drawLine(
                color = primary.copy(alpha = 0.5f),
                start = Offset(size.width * 0.36f, size.height * 0.55f),
                end = Offset(size.width * 0.56f, size.height * 0.55f),
                strokeWidth = 2.dp.toPx()
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            CampusPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun ErrorStateView(
    title: String = bi("Something went wrong", "حدث خطأ ما", LocalIsArabic.current),
    description: String = bi("Unable to complete your request. Please try again.", "تعذر إكمال الطلب. يرجى المحاولة مرة أخرى.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    retryLabel: String = bi("Retry", "إعادة المحاولة", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null
) {
    StateMessageLayout(
        icon = Icons.Default.Warning,
        iconTint = MaterialTheme.colorScheme.error,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        title = title,
        description = description,
        actionLabel = if (onRetry != null) retryLabel else null,
        onAction = onRetry,
        modifier = modifier
    )
}

@Composable
fun OfflineStateView(
    title: String = bi("No internet connection", "لا يوجد اتصال بالإنترنت", LocalIsArabic.current),
    description: String = bi("Check your connection and try again.", "تحقق من اتصال الإنترنت وحاول مرة أخرى.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    retryLabel: String = bi("Retry", "إعادة المحاولة", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WifiOff,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.alpha(0.85f)
                    )
                }
                if (onRetry != null) {
                    TextButton(onClick = onRetry) {
                        Text(
                            text = retryLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
        CampusScreenSkeleton(animated = false)
    }
}

@Composable
fun SuccessStateView(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val extended = CampusTheme.extendedColors
    StateMessageLayout(
        icon = Icons.Default.Check,
        iconTint = extended.success,
        iconContainerColor = extended.successContainer,
        title = title,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        modifier = modifier
    )
}

@Composable
fun PermissionDeniedView(
    title: String = bi("Access restricted", "الوصول مقيد", LocalIsArabic.current),
    description: String = bi("You don't have permission to view this content.", "ليس لديك صلاحية لعرض هذا المحتوى.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    StateMessageLayout(
        icon = Icons.Default.Lock,
        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
        iconContainerColor = MaterialTheme.colorScheme.surfaceVariant,
        title = title,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        modifier = modifier
    )
}

@Composable
fun CampusConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = bi("Cancel", "إلغاء", LocalIsArabic.current),
    isDestructive: Boolean = false
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        title = title,
        message = message,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        dismissLabel = dismissLabel,
        isDestructive = isDestructive
    )
}

@Composable
private fun StateMessageLayout(
    icon: ImageVector,
    iconTint: Color,
    iconContainerColor: Color,
    title: String,
    description: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = iconContainerColor
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            CampusPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun SearchNoResultsView(
    query: String,
    modifier: Modifier = Modifier,
    onClearSearch: (() -> Unit)? = null
) {
    val isArabic = LocalIsArabic.current
    val title = if (query.isBlank()) {
        bi("No results found", "لم يتم العثور على نتائج", isArabic)
    } else {
        bi("No results for \"$query\"", "لا توجد نتائج لـ \"$query\"", isArabic)
    }
    EmptyStateView(
        title = title,
        description = bi("Try a different keyword or clear your filters.", "جرّب كلمة بحث أخرى أو امسح عوامل التصفية.", isArabic),
        actionLabel = if (onClearSearch != null) bi("Clear search", "مسح البحث", isArabic) else null,
        onAction = onClearSearch,
        modifier = modifier
    )
}

@Composable
fun OfflineBanner(
    message: String = bi("You're offline. Showing cached data.", "أنت غير متصل. يتم عرض البيانات المحفوظة.", LocalIsArabic.current),
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.warningContainer,
        contentColor = extended.onWarningContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                tint = extended.warning,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun SuccessBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = extended.successContainer,
        contentColor = extended.onSuccessContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = extended.success,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
fun ErrorBanner(
    message: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

private val LocalPullToRefreshActive = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampusPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalPullToRefreshActive.current) {
        Box(modifier = modifier) {
            content()
        }
        return
    }
    val pullState = rememberPullToRefreshState()
    CompositionLocalProvider(LocalPullToRefreshActive provides true) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = modifier,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                )
            }
        ) {
            content()
        }
    }
}

@Composable
fun CampusStateScaffold(
    isLoading: Boolean,
    isOffline: Boolean,
    errorMessage: String?,
    isEmpty: Boolean,
    modifier: Modifier = Modifier,
    emptyTitle: String = bi("Nothing here yet", "لا يوجد شيء هنا بعد", LocalIsArabic.current),
    emptyDescription: String = bi("Items will appear here once synced from the server.", "ستظهر العناصر هنا بمجرد المزامنة مع الخادم.", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        when {
            isLoading -> Column(modifier = Modifier.fillMaxWidth()) {
                LoadingStateView(modifier = Modifier.padding(top = 8.dp))
                SkeletonCardList(count = 2, modifier = Modifier.padding(horizontal = 16.dp))
            }
            isOffline -> OfflineStateView(
                description = errorMessage ?: bi("Check your internet connection and try again.", "تحقق من اتصالك بالإنترنت وحاول مرة أخرى.", LocalIsArabic.current),
                onRetry = onRetry
            )
            !errorMessage.isNullOrBlank() -> ErrorStateView(
                description = errorMessage,
                onRetry = onRetry
            )
            isEmpty -> EmptyStateView(title = emptyTitle, description = emptyDescription, actionLabel = if (onRetry != null) bi("Refresh", "تحديث", LocalIsArabic.current) else null, onAction = onRetry)
            else -> content()
        }
    }
}

@Composable
fun CampusStateScaffold(
    simulationMode: UiSimulationMode,
    modifier: Modifier = Modifier,
    emptyTitle: String = bi("Nothing here yet", "لا يوجد شيء هنا بعد", LocalIsArabic.current),
    emptyDescription: String = bi("Items will appear here once available.", "ستظهر العناصر هنا بمجرد توفرها.", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        when (simulationMode) {
            UiSimulationMode.NORMAL -> content()
            UiSimulationMode.LOADING -> Column(modifier = Modifier.fillMaxWidth()) {
                LoadingStateView(modifier = Modifier.padding(top = 8.dp))
                SkeletonCardList(count = 2, modifier = Modifier.padding(horizontal = 16.dp))
            }
            UiSimulationMode.EMPTY -> EmptyStateView(title = emptyTitle, description = emptyDescription)
            UiSimulationMode.ERROR -> ErrorStateView(onRetry = onRetry)
            UiSimulationMode.OFFLINE -> OfflineStateView(onRetry = onRetry)
        }
    }
}
