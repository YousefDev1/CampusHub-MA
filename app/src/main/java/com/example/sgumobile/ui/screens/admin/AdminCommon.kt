package com.example.sgumobile.ui.screens.admin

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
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
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.OnCyanBrand
import com.example.sgumobile.ui.theme.bi

/**
 * Strict Admin RBAC guard wrapper for all Module N / P administration screens.
 * Renders [PermissionDeniedView] whenever a non-Admin role attempts to render the screen.
 */
@Composable
fun AdminRoleGuard(
    title: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    subtitle: String? = null,
    showBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit
) {
    val isAdmin = uiState.currentUser.role == UserRole.ADMIN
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
            floatingActionButton = {
                if (isAdmin) {
                    Box(modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)) {
                        floatingActionButton()
                    }
                }
            },
            containerColor = Color.Transparent
        ) { innerPadding ->
            if (!isAdmin) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(CampusSpacing.screenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    PermissionDeniedView(
                        title = bi("Administrator access required", "مطلوب صلاحية مدير النظام"),
                        description = bi(
                            "System administration tools are restricted to System Admin accounts. Your current role is ${uiState.currentUser.role.displayNameEn}.",
                            "أدوات إدارة النظام مقتصرة على حسابات مدير النظام فقط. دورك الحالي هو ${uiState.currentUser.role.displayNameAr}."
                        ),
                        actionLabel = bi("Return to dashboard", "العودة للوحة الرئيسية"),
                        onAction = {
                            appState.selectBottomTab(homeRouteForRole(uiState.currentUser.role))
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
fun AdminBannerStrip(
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
                    contentDescription = bi("Dismiss banner", "إغلاق الإشعار"),
                    tint = glassColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AdminSectionHeader(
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
fun AdminKpiTile(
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
fun UserAccountStatusBadge(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val container = if (isActive) extended.successContainer else scheme.errorContainer
    val content = if (isActive) extended.onSuccessContainer else scheme.onErrorContainer
    val icon = if (isActive) Icons.Filled.CheckCircle else Icons.Filled.Block
    val text = if (isActive) bi("Active", "نشط") else bi("Suspended", "موقوف")

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = content
            )
        }
    }
}

@Composable
fun AuditSeverityBadge(
    severity: String,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val normalized = severity.uppercase()
    val (container, content, icon, label) = when (normalized) {
        "WARN", "WARNING" -> Quad(
            extended.warningContainer,
            extended.onWarningContainer,
            Icons.Filled.Warning,
            bi("Warning", "تحذير")
        )
        "ERROR", "CRITICAL" -> Quad(
            scheme.errorContainer,
            scheme.onErrorContainer,
            Icons.Filled.Error,
            bi("Critical", "حرج")
        )
        else -> Quad(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.Filled.Info,
            bi("Info", "معلومة")
        )
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = content
            )
        }
    }
}

@Composable
fun AdminHeroPulseCard(
    badgeText: String,
    title: String,
    subtitle: String,
    timeWindow: String,
    modifier: Modifier = Modifier,
    meshStyle: SguMeshStyle = SguMeshStyle.RoyalBlue,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "adminPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "adminPulseDot"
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

private data class Quad<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
