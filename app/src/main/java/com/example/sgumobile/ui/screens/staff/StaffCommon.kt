package com.example.sgumobile.ui.screens.staff

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.RequestStatus
import com.example.sgumobile.model.TicketPriority
import com.example.sgumobile.model.TicketStatus
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.homeRouteForRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFrostedCircleBadge
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.PermissionDeniedView
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.OnCyanBrand
import com.example.sgumobile.ui.theme.bi

/**
 * Strict RBAC guard for personalized Staff Operational Desks.
 */
@Composable
fun StaffRoleGuard(
    allowedRole: UserRole,
    title: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    subtitle: String? = null,
    showBack: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (Modifier) -> Unit
) {
    val currentRole = uiState.currentUser.role
    val isAllowed = currentRole == allowedRole || currentRole == UserRole.ADMIN

    GradientBackground(
        modifier = Modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Dashboard
    ) {
        Scaffold(
            topBar = {
                CampusTopBar(
                    title = title,
                    subtitle = subtitle,
                    onBack = if (showBack) {
                        { appState.navigateBack() }
                    } else null,
                    backContentDescription = bi("Navigate back", "رجوع"),
                    actions = actions
                )
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            if (!isAllowed) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(CampusSpacing.screenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionDeniedView(
                        title = bi("Staff desk restricted", "الوصول مقيد لمكتب الموظفين"),
                        description = bi(
                            "This operational desk is assigned to ${allowedRole.displayNameEn}. Your current role is ${currentRole.displayNameEn}.",
                            "هذا المكتب التشغيلي مخصص لدور ${allowedRole.displayNameAr}. دورك الحالي هو ${currentRole.displayNameAr}."
                        ),
                        actionLabel = bi("Return to dashboard", "العودة للوحة الرئيسية"),
                        onAction = {
                            appState.selectBottomTab(homeRouteForRole(currentRole))
                        }
                    )
                }
            } else {
                content(
                    Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }
}

@Composable
fun StaffBannerStrip(
    uiState: CampusUiState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val message = bi(
        uiState.lastBannerMessageEn.orEmpty(),
        uiState.lastBannerMessageAr.orEmpty()
    )
    if (message.isBlank()) return
    val extended = CampusTheme.extendedColors
    val glassColors = GlassTheme.colors
    val isError = uiState.isBannerError
    val accent = if (isError) MaterialTheme.colorScheme.error else extended.success
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Thick,
        shape = MaterialTheme.shapes.medium,
        elevation = GlassElevation.card,
        accentGlow = accent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (isError) Icons.Filled.Error else Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = glassColors.textPrimary
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = bi("Dismiss notification", "إغلاق الإشعار"),
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun StaffSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Surface(
                onClick = onAction,
                shape = MaterialTheme.shapes.small,
                color = Color.Transparent,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StaffKpiTile(
    label: String,
    value: String,
    supporting: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val glassColors = GlassTheme.colors
    GlassCard(
        modifier = modifier,
        intensity = GlassIntensity.Regular,
        accentGlow = accentColor,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = glassColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Surface(
                modifier = Modifier.size(32.dp),
                shape = CircleShape,
                color = glassColors.fillHero,
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = CampusTextStyles.tabularDisplay,
            color = accentColor
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = supporting,
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RequestStatusPill(
    status: RequestStatus,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon) = when (status) {
        RequestStatus.PENDING -> Triple(extended.warningContainer, extended.onWarningContainer, Icons.Filled.HourglassTop)
        RequestStatus.IN_REVIEW -> Triple(extended.infoContainer, extended.onInfoContainer, Icons.Filled.Sync)
        RequestStatus.INFO_REQUESTED -> Triple(extended.warningContainer, extended.onWarningContainer, Icons.AutoMirrored.Filled.HelpOutline)
        RequestStatus.APPROVED -> Triple(extended.successContainer, extended.onSuccessContainer, Icons.Filled.CheckCircle)
        RequestStatus.COMPLETED -> Triple(scheme.primaryContainer, scheme.onPrimaryContainer, Icons.Filled.DoneAll)
        RequestStatus.REJECTED -> Triple(scheme.errorContainer, scheme.onErrorContainer, Icons.Filled.Cancel)
    }

    StaffBadgePill(
        label = bi(status.labelEn, status.labelAr),
        icon = icon,
        containerColor = container,
        contentColor = content,
        modifier = modifier
    )
}

@Composable
fun TicketStatusPill(
    status: TicketStatus,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon) = when (status) {
        TicketStatus.OPEN -> Triple(extended.warningContainer, extended.onWarningContainer, Icons.Filled.Schedule)
        TicketStatus.IN_PROGRESS -> Triple(extended.infoContainer, extended.onInfoContainer, Icons.Filled.Sync)
        TicketStatus.RESOLVED -> Triple(extended.successContainer, extended.onSuccessContainer, Icons.Filled.CheckCircle)
        TicketStatus.CLOSED -> Triple(extended.neutralContainer, extended.onNeutralContainer, Icons.Filled.Lock)
    }
    StaffBadgePill(
        label = bi(status.labelEn, status.labelAr),
        icon = icon,
        containerColor = container,
        contentColor = content,
        modifier = modifier
    )
}

@Composable
fun TicketPriorityPill(
    priority: TicketPriority,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon) = when (priority) {
        TicketPriority.URGENT -> Triple(scheme.errorContainer, scheme.onErrorContainer, Icons.Filled.PriorityHigh)
        TicketPriority.HIGH -> Triple(extended.warningContainer, extended.onWarningContainer, Icons.Filled.Warning)
        TicketPriority.MEDIUM -> Triple(extended.infoContainer, extended.onInfoContainer, Icons.Filled.Info)
        TicketPriority.LOW -> Triple(extended.neutralContainer, extended.onNeutralContainer, Icons.Filled.Error)
    }
    StaffBadgePill(
        label = bi(priority.labelEn, priority.labelAr),
        icon = icon,
        containerColor = container,
        contentColor = content,
        modifier = modifier
    )
}

@Composable
private fun StaffBadgePill(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor
            )
        }
    }
}

@Composable
fun StaffHeroPulseCard(
    badgeText: String,
    title: String,
    subtitle: String,
    timeWindow: String,
    modifier: Modifier = Modifier,
    meshStyle: SguMeshStyle = SguMeshStyle.RoyalBlue,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "staffPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "staffPulseDot"
    )
    GlassHeroBackdropCard(
        modifier = modifier.fillMaxWidth(),
        meshStyle = meshStyle
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                CampusFrostedCircleBadge(
                    icon = Icons.Filled.Schedule,
                    size = 38.dp,
                    iconSize = 20.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x9908142E),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        shadowElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(pulseAlpha)
                                    .background(CyanAccent, CircleShape)
                            )
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = timeWindow,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFE0F2FE)
                    )
                }
            }
            if (onAction != null) {
                CampusFrostedCircleBadge(
                    icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    size = 36.dp,
                    iconSize = 20.dp,
                    onClick = onAction
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFE0F2FE)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                onClick = onAction,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = CyanAccent,
                contentColor = OnCyanBrand,
                shadowElevation = 0.dp
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
