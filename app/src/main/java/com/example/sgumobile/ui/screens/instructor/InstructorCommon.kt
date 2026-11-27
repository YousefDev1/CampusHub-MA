package com.example.sgumobile.ui.screens.instructor

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ScheduleSend
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.ui.unit.sp
import com.example.sgumobile.model.AssignmentStatus
import com.example.sgumobile.model.AttendanceStatus
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.navigation.CampusRoute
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
 * Distinct 4-state Grade Workflow badge combining unique icon + color + bilingual text
 * so status is never conveyed by color alone (Apple HIG Accessibility & Feedback).
 */
@Composable
fun WorkflowGradeBadge(
    status: GradeStatus,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon, label) = when (status) {
        GradeStatus.DRAFT -> Quadruple(
            extended.neutralContainer,
            extended.onNeutralContainer,
            Icons.Filled.EditNote,
            bi("Draft", "مسودة")
        )
        GradeStatus.SUBMITTED -> Quadruple(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.AutoMirrored.Filled.ScheduleSend,
            bi("Submitted", "مُرسل للاعتماد")
        )
        GradeStatus.APPROVED -> Quadruple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Filled.Verified,
            bi("Approved", "مُعتمد")
        )
        GradeStatus.PUBLISHED -> Quadruple(
            scheme.primaryContainer,
            scheme.onPrimaryContainer,
            Icons.Filled.Public,
            bi("Published", "منشور رسمياً")
        )
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        color = container,
        border = BorderStroke(1.dp, content.copy(alpha = 0.36f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * 4-stage Grade Publication Status summary bar visually distinguishing Draft, Submitted, Approved, Published.
 */
@Composable
fun GradeWorkflowPipelineStrip(
    draftCount: Int,
    submittedCount: Int,
    approvedCount: Int,
    publishedCount: Int,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val glassColors = GlassTheme.colors
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        accentGlow = scheme.primary
    ) {
        Text(
            text = bi("Grade publication lifecycle", "دورة اعتماد ونشر الدرجات"),
            style = MaterialTheme.typography.titleSmall,
            color = glassColors.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = bi(
                "Draft → Submitted (Dept Head) → Approved (Academic Affairs) → Published",
                "مسودة ← مُرسل (رئيس القسم) ← مُعتمد (الشؤون الأكاديمية) ← منشور"
            ),
            style = MaterialTheme.typography.bodySmall,
            color = glassColors.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PipelineStageTile(
                label = bi("Draft", "مسودة"),
                count = draftCount,
                icon = Icons.Filled.EditNote,
                containerColor = extended.neutralContainer,
                contentColor = extended.onNeutralContainer,
                modifier = Modifier.weight(1f)
            )
            PipelineStageTile(
                label = bi("Submitted", "مُرسل"),
                count = submittedCount,
                icon = Icons.AutoMirrored.Filled.ScheduleSend,
                containerColor = extended.infoContainer,
                contentColor = extended.onInfoContainer,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PipelineStageTile(
                label = bi("Approved", "مُعتمد"),
                count = approvedCount,
                icon = Icons.Filled.Verified,
                containerColor = extended.successContainer,
                contentColor = extended.onSuccessContainer,
                modifier = Modifier.weight(1f)
            )
            PipelineStageTile(
                label = bi("Published", "منشور"),
                count = publishedCount,
                icon = Icons.Filled.Public,
                containerColor = scheme.primaryContainer,
                contentColor = scheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PipelineStageTile(
    label: String,
    count: Int,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = count.toString(),
                style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                color = contentColor
            )
        }
    }
}

@Composable
fun AttendanceStatusPill(
    status: AttendanceStatus,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon, label) = when (status) {
        AttendanceStatus.PRESENT -> Quadruple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Filled.CheckCircle,
            bi("Present", "حاضر")
        )
        AttendanceStatus.ABSENT -> Quadruple(
            scheme.errorContainer,
            scheme.onErrorContainer,
            Icons.Filled.Cancel,
            bi("Absent", "غائب")
        )
        AttendanceStatus.EXCUSED -> Quadruple(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.Filled.EventAvailable,
            bi("Excused", "بعذر")
        )
        AttendanceStatus.LATE -> Quadruple(
            extended.warningContainer,
            extended.onWarningContainer,
            Icons.Filled.Schedule,
            bi("Late", "متأخر")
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
            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
fun AssignmentStatusPill(
    status: AssignmentStatus,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon, label) = when (status) {
        AssignmentStatus.PENDING -> Quadruple(
            extended.neutralContainer,
            extended.onNeutralContainer,
            Icons.Filled.Schedule,
            bi("Pending", "قيد الانتظار")
        )
        AssignmentStatus.SUBMITTED -> Quadruple(
            extended.warningContainer,
            extended.onWarningContainer,
            Icons.AutoMirrored.Filled.ScheduleSend,
            bi("Needs review", "بانتظار التقييم")
        )
        AssignmentStatus.GRADED -> Quadruple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Filled.CheckCircle,
            bi("Graded", "تم التقييم")
        )
        AssignmentStatus.LATE -> Quadruple(
            scheme.errorContainer,
            scheme.onErrorContainer,
            Icons.Filled.Cancel,
            bi("Late", "متأخر")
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
            horizontalArrangement = Arrangement.spacedBy(5.dp)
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
fun InlineBannerFeedback(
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
                    imageVector = if (isError) Icons.Filled.Cancel else Icons.Filled.CheckCircle,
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
fun InstructorSectionHeader(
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
fun InstructorRoleGuard(
    isAllowed: Boolean,
    title: String,
    appState: CampusAppState,
    uiState: CampusUiState,
    subtitle: String? = null,
    showBack: Boolean = true,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit
) {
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
                Box(modifier = Modifier.padding(bottom = LocalBottomBarHeight.current)) {
                    floatingActionButton()
                }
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
                        title = bi("Access restricted", "الوصول مقيد"),
                        description = bi(
                            "Your current role (${uiState.currentUser.role.displayNameEn}) does not have permission to open this workspace.",
                            "دورك الحالي (${uiState.currentUser.role.displayNameAr}) لا يمتلك صلاحية فتح هذه الشاشة."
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
fun InstructorHeroPulseCard(
    badgeText: String,
    title: String,
    subtitle: String,
    timeWindow: String,
    modifier: Modifier = Modifier,
    meshStyle: SguMeshStyle = SguMeshStyle.RoyalBlue,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val transition = rememberInfiniteTransition(label = "instructorPulse")
    val pulseAlpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "instructorPulseDot"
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

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
