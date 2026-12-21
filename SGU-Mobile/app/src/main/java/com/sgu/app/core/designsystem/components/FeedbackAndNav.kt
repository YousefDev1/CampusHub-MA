package com.sgu.app.core.designsystem.components

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.GradeStatus

// ── Badges & Tags ───────────────────────────────────────────────────────────
enum class SguStatus(val defaultLabel: String) {
    Draft("Draft"), Submitted("Submitted"), Pending("Pending"),
    Approved("Approved"), Published("Published"), Rejected("Rejected"),
}

@Composable
fun StatusBadge(
    status: SguStatus,
    modifier: Modifier = Modifier,
    label: String = status.defaultLabel,
    showIcon: Boolean = true,
) {
    val extended = SguTheme.extendedColors
    val (bg, fg, icon) = when (status) {
        SguStatus.Draft -> Triple(extended.neutralContainer, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Default.Edit)
        SguStatus.Pending -> Triple(extended.warningContainer, extended.onWarningContainer, Icons.Default.Schedule)
        SguStatus.Submitted, SguStatus.Approved -> Triple(extended.successContainer, extended.onSuccessContainer, Icons.Default.Check)
        SguStatus.Published -> Triple(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer, Icons.Default.Done)
        SguStatus.Rejected -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, Icons.Default.Close)
    }
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = bg) {
        Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (showIcon) Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = fg, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
fun SguTagChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
) {
    if (text.isBlank()) return
    Surface(modifier = modifier, shape = RoundedCornerShape(6.dp), color = containerColor) {
        Text(
            text = text.trim(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun GradeStatusBadge(
    status: GradeStatus,
    modifier: Modifier = Modifier,
    isArabic: Boolean = LocalIsArabic.current,
) {
    val (mappedStatus, label) = when (status) {
        GradeStatus.DRAFT -> SguStatus.Draft to bi("Draft", "مسودة", isArabic)
        GradeStatus.SUBMITTED -> SguStatus.Submitted to bi("Submitted", "مُقدّم", isArabic)
        GradeStatus.APPROVED -> SguStatus.Approved to bi("Approved", "معتمد", isArabic)
        GradeStatus.PUBLISHED -> SguStatus.Published to bi("Published", "منشور", isArabic)
    }
    StatusBadge(status = mappedStatus, label = label, modifier = modifier)
}

// ── Pagination & States (Zero Loaders / Skeletons Inside App) ───────────────
@Composable
fun PaginationFooter(
    shownCount: Int,
    totalCount: Int,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    isLoadingMore: Boolean = false,
) {
    if (totalCount <= 0) return
    Column(
        modifier = modifier.padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = bi("Showing $shownCount of $totalCount", "عرض $shownCount من أصل $totalCount"),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasMore) {
            SguOutlinedButton(
                text = bi("Load more", "عرض المزيد"),
                onClick = onLoadMore,
                enabled = !isLoadingMore,
            )
        }
    }
}

@Composable
fun EmptyStateView(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    StateMessageLayout(title = title, description = description, actionLabel = actionLabel, onAction = onAction, modifier = modifier, icon = icon)
}

@Composable
fun ErrorStateView(
    title: String = bi("Something went wrong", "حدث خطأ ما", LocalIsArabic.current),
    description: String = bi("Unable to complete your request.", "تعذر إكمال الطلب.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    retryLabel: String = bi("Retry", "إعادة المحاولة", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null,
) {
    StateMessageLayout(
        icon = Icons.Default.Warning,
        iconTint = MaterialTheme.colorScheme.error,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        title = title,
        description = description,
        actionLabel = if (onRetry != null) retryLabel else null,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
fun OfflineStateView(
    title: String = bi("No internet connection", "لا يوجد اتصال بالإنترنت", LocalIsArabic.current),
    description: String = bi("Check your connection and try again.", "تحقق من اتصال الإنترنت وحاول مرة أخرى.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    retryLabel: String = bi("Retry", "إعادة المحاولة", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null,
) {
    StateMessageLayout(
        icon = Icons.Default.WifiOff,
        iconTint = MaterialTheme.colorScheme.error,
        iconContainerColor = MaterialTheme.colorScheme.errorContainer,
        title = title,
        description = description,
        actionLabel = if (onRetry != null) retryLabel else null,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
fun PermissionDeniedView(
    title: String = bi("Access restricted", "الوصول مقيد", LocalIsArabic.current),
    description: String = bi("You don't have permission to view this content.", "ليس لديك صلاحية لعرض هذا المحتوى.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    StateMessageLayout(
        icon = Icons.Default.Lock,
        title = title,
        description = description,
        actionLabel = actionLabel,
        onAction = onAction,
        modifier = modifier,
    )
}

@Composable
fun SguConfirmationDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = bi("Cancel", "إلغاء", LocalIsArabic.current),
    isDestructive: Boolean = false,
) {
    val surfaceColors = SguSurfaceTheme.colors
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            shadowElevation = 8.dp,
            border = BorderStroke(0.5.dp, surfaceColors.hairlineBorder),
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(22.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = surfaceColors.textPrimary)
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = message, style = MaterialTheme.typography.bodyMedium, color = surfaceColors.textSecondary)
                Spacer(modifier = Modifier.height(18.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    SguTextButton(text = dismissLabel, onClick = onDismiss)
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isDestructive) SguDestructiveButton(text = confirmLabel, onClick = onConfirm)
                    else SguPrimaryButton(text = confirmLabel, onClick = onConfirm)
                }
            }
        }
    }
}

@Composable
private fun StateMessageLayout(
    title: String,
    description: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconContainerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Surface(modifier = Modifier.size(52.dp), shape = RoundedCornerShape(12.dp), color = iconContainerColor) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(26.dp))
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            SguPrimaryButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun OfflineBanner(
    message: String = bi("You're offline. Showing cached data.", "أنت غير متصل. يتم عرض البيانات المحفوظة.", LocalIsArabic.current),
    modifier: Modifier = Modifier,
) {
    val extended = SguTheme.extendedColors
    Surface(modifier = modifier.fillMaxWidth(), color = extended.warningContainer, contentColor = extended.onWarningContainer, shape = RoundedCornerShape(10.dp)) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Refresh, contentDescription = null, tint = extended.warning, modifier = Modifier.size(18.dp))
            Text(text = message, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun ErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer, shape = RoundedCornerShape(10.dp)) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text(text = message, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private val LocalPullToRefreshActive = compositionLocalOf { false }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SguPullToRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (LocalPullToRefreshActive.current) {
        Box(modifier = modifier) { content() }
        return
    }
    val pullState = rememberPullToRefreshState()
    CompositionLocalProvider(LocalPullToRefreshActive provides true) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            state = pullState,
            modifier = modifier,
            indicator = {},
        ) {
            content()
        }
    }
}

@Composable
fun SguStateScaffold(
    isLoading: Boolean,
    isOffline: Boolean,
    errorMessage: String?,
    isEmpty: Boolean,
    modifier: Modifier = Modifier,
    emptyTitle: String = bi("Nothing here yet", "لا يوجد شيء هنا بعد", LocalIsArabic.current),
    emptyDescription: String = bi("Items will appear here once synced from the server.", "ستظهر العناصر هنا بمجرد المزامنة.", LocalIsArabic.current),
    onRetry: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Box(modifier = modifier) {
        when {
            isOffline -> OfflineStateView(
                description = errorMessage ?: bi("Check your connection and try again.", "تحقق من اتصالك بالإنترنت.", LocalIsArabic.current),
                onRetry = onRetry,
            )
            !errorMessage.isNullOrBlank() && !isLoading -> ErrorStateView(description = errorMessage, onRetry = onRetry)
            isEmpty && !isLoading -> EmptyStateView(
                title = emptyTitle,
                description = emptyDescription,
                actionLabel = if (onRetry != null) bi("Refresh", "تحديث", LocalIsArabic.current) else null,
                onAction = onRetry,
            )
            else -> content()
        }
    }
}

// ── Top Bar & Navigation Bar ────────────────────────────────────────────────
data class SguNavItem(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val badgeCount: Int = 0,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SguTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backContentDescription: String = bi("Back", "رجوع"),
    actions: @Composable RowScope.() -> Unit = {},
) {
    val surface = SguSurfaceTheme.colors
    TopAppBar(
        modifier = modifier.background(surface.fallbackFillThick),
        title = {
            Column {
                Text(text = title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = backContentDescription, tint = surface.iconAccent)
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, titleContentColor = MaterialTheme.colorScheme.onSurface),
    )
}

@Composable
fun SguNavigationBar(
    items: List<SguNavItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pagerOffset: Float? = null,
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val safeSelected = selectedIndex.coerceIn(0, items.lastIndex)
    val effectiveIndex = pagerOffset?.coerceIn(0f, items.lastIndex.toFloat()) ?: safeSelected.toFloat()

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFAFFFFFF))
                .border(0.5.dp, Color(0x180F172A), RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            val slotWidth = maxWidth / items.size
            val pillWidth = (slotWidth - 12.dp).coerceIn(44.dp, 60.dp)
            val pillOffsetX = slotWidth * effectiveIndex + (slotWidth - pillWidth) / 2f

            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset(x = pillOffsetX, y = 4.dp)
                    .width(pillWidth)
                    .height(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2563EB)),
            )

            Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { index, item ->
                    val isSelected = index == safeSelected
                    val iconTint = if (isSelected) Color.White else Color(0xFF64748B)
                    val labelTint = if (isSelected) Color(0xFF1D4ED8) else Color(0xFF64748B)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RectangleShape)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Tab) {
                                if (!isSelected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onItemSelected(index)
                            }
                            .semantics { selected = isSelected; role = Role.Tab; contentDescription = item.label },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(modifier = Modifier.height(30.dp), contentAlignment = Alignment.Center) {
                            if (item.badgeCount > 0) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = MaterialTheme.colorScheme.error, contentColor = Color.White) {
                                            Text(if (item.badgeCount > 99) "99+" else item.badgeCount.toString(), style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                                        }
                                    },
                                ) {
                                    Icon(imageVector = if (isSelected) item.selectedIcon else item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
                                }
                            } else {
                                Icon(imageVector = if (isSelected) item.selectedIcon else item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium),
                            color = labelTint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
