package com.sgu.app.features.auth

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.core.designsystem.components.feedback.SguBrandLogoMark
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.UserRole

/**
 * Authoritative Salheya University (SGU) institutional logo badge.
 */
@Composable
internal fun SguCrestLogo(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp,
) {
    SguBrandLogoMark(modifier = modifier, size = size)
}

/**
 * Frosted glass grouped settings container used across Profile, Settings, Privacy, and Preferences.
 */
@Composable
internal fun SguSettingsGroupCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    intensity: SguSurfaceTone = SguSurfaceTone.Regular,
    content: @Composable ColumnScope.() -> Unit,
) {
    SguSurface(
        modifier = modifier.fillMaxWidth(),
        tone = intensity,
        shape = SguSurfaceShapes.card,
        elevation = SguSurfaceElevation.subtle,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = SguSurfaceTheme.colors.textSecondary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                )
            }
            content()
        }
    }
}

/**
 * Compact instant bilingual (EN/AR) frosted quick control pill.
 * Enforces >= 48.dp touch target and high-contrast surface ink.
 */
@Composable
internal fun QuickUtilityControls(
    isArabic: Boolean,
    isDarkTheme: Boolean = false,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    @Suppress("UNUSED_EXPRESSION")
    isDarkTheme
    @Suppress("UNUSED_EXPRESSION")
    onToggleTheme
    val surfaceColors = SguSurfaceTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            onClick = onToggleLanguage,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            shape = RoundedCornerShape(50),
            color = surfaceColors.fillRegular,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = surfaceColors.iconAccent,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (isArabic) "EN" else "العربية",
                    style = MaterialTheme.typography.labelLarge,
                    color = surfaceColors.textPrimary,
                )
            }
        }
    }
}

/**
 * Semantic icon for each SGU [UserRole] (never color alone).
 */
internal fun roleIcon(role: UserRole): ImageVector = when (role) {
    UserRole.STUDENT -> Icons.Default.School
    UserRole.TEACHING_ASSISTANT -> Icons.AutoMirrored.Filled.MenuBook
    UserRole.ADMIN -> Icons.Default.AdminPanelSettings
    UserRole.STAFF_STUDENT_AFFAIRS -> Icons.Default.Groups
    UserRole.STAFF_ACADEMIC_AFFAIRS -> Icons.Default.Badge
    UserRole.STAFF_DEPT_HEAD -> Icons.Default.SupervisorAccount
    UserRole.STAFF_SUPPORT -> Icons.Default.SupportAgent
    UserRole.STAFF_FINANCE -> Icons.Default.Badge
    UserRole.STAFF_GENERAL -> Icons.Default.Groups
}

internal fun roleSummary(role: UserRole, isArabic: Boolean): String = when (role) {
    UserRole.STUDENT -> bi(
        "Courses, published grades, timetable, services & community",
        "المقررات، الدرجات المنشورة، الجدول، الخدمات والمجتمع",
        isArabic,
    )
    UserRole.TEACHING_ASSISTANT -> bi(
        "Mark attendance, grade assignments & draft course scores",
        "تسجيل الحضور وتقييم الواجبات وإدخال مسودات الدرجات",
        isArabic,
    )
    UserRole.ADMIN -> bi(
        "Full RBAC governance, users, faculties, analytics & audit logs",
        "إدارة الصلاحيات والمستخدمين والكليات والتحليلات وسجل التدقيق",
        isArabic,
    )
    UserRole.STAFF_STUDENT_AFFAIRS -> bi(
        "Review student certificates, service requests & campus events",
        "مراجعة شهادات الطلاب وطلبات الخدمات وفعاليات الحرم",
        isArabic,
    )
    UserRole.STAFF_ACADEMIC_AFFAIRS -> bi(
        "Publish approved grades, manage registration & transcripts",
        "نشر الدرجات المعتمدة وإدارة التسجيل وكشوف الدرجات",
        isArabic,
    )
    UserRole.STAFF_DEPT_HEAD -> bi(
        "Approve submitted course grades & oversee department faculty",
        "اعتماد الدرجات المرسلة والإشراف على مقررات القسم",
        isArabic,
    )
    UserRole.STAFF_SUPPORT -> bi(
        "View campus IT tickets, Wi-Fi & classroom AV incidents",
        "عرض تذاكر الدعم الفني ومشكلات الشبكة وتجهيزات القاعات",
        isArabic,
    )
    UserRole.STAFF_FINANCE -> bi(
        "View student fee assessments, billing balances & payment transactions",
        "عرض الرسوم الدراسية والأرصدة ومعاملات الدفع",
        isArabic,
    )
    UserRole.STAFF_GENERAL -> bi(
        "View campus announcements, events, directory & university communications",
        "عرض الإعلانات والفعاليات ودليل الأقسام والتواصل الجامعي",
        isArabic,
    )
}

/**
 * Distinct accessible role badge pairing an icon with the localized role label.
 */
@Composable
internal fun RoleBadgePill(
    role: UserRole,
    modifier: Modifier = Modifier,
) {
    val isArabic = SguTheme.isArabic
    val extended = SguTheme.extendedColors
    val (container, content) = when (role) {
        UserRole.STUDENT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        UserRole.TEACHING_ASSISTANT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        UserRole.ADMIN -> extended.warningContainer to extended.onWarningContainer
        UserRole.STAFF_STUDENT_AFFAIRS,
        UserRole.STAFF_ACADEMIC_AFFAIRS,
        UserRole.STAFF_DEPT_HEAD -> extended.infoContainer to extended.onInfoContainer
        UserRole.STAFF_SUPPORT,
        UserRole.STAFF_FINANCE,
        UserRole.STAFF_GENERAL -> extended.successContainer to extended.onSuccessContainer
    }

    Surface(
        modifier = modifier,
        shape = SguSurfaceShapes.pill,
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = roleIcon(role),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = role.displayName(isArabic),
                style = MaterialTheme.typography.labelMedium,
                color = content,
            )
        }
    }
}

/**
 * Accessible clickable settings navigation row (>= 56.dp height, RTL auto-mirrored chevron, WCAG AA ink).
 */
@Composable
internal fun SguSettingsRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    iconTint: Color = SguSurfaceTheme.colors.iconAccent,
    iconContainerColor: Color = SguSurfaceTheme.colors.iconAccent.copy(alpha = 0.10f),
    showChevron: Boolean = true,
) {
    val surfaceColors = SguSurfaceTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = SguSurfaceShapes.iconContainer,
            color = iconContainerColor,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = surfaceColors.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary,
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = surfaceColors.textSecondary,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = surfaceColors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Accessible toggle setting row with whole-row Switch semantics (>= 56.dp height, WCAG AA ink).
 */
@Composable
internal fun SguSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val surfaceColors = SguSurfaceTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = SguSurfaceShapes.iconContainer,
                color = surfaceColors.iconAccent.copy(alpha = 0.10f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) surfaceColors.textPrimary else surfaceColors.textSecondary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary,
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

internal enum class PasswordStrengthLevel {
    EMPTY,
    WEAK,
    FAIR,
    GOOD,
    STRONG,
}

internal fun evaluatePasswordStrength(password: String): PasswordStrengthLevel {
    if (password.isEmpty()) return PasswordStrengthLevel.EMPTY
    var score = 0
    if (password.length >= 6) score++
    if (password.length >= 8) score++
    if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++
    return when {
        score <= 1 -> PasswordStrengthLevel.WEAK
        score == 2 -> PasswordStrengthLevel.FAIR
        score == 3 || score == 4 -> PasswordStrengthLevel.GOOD
        else -> PasswordStrengthLevel.STRONG
    }
}

/**
 * Password strength visual indicator combining bar + icon + descriptive text (never color alone).
 */
@Composable
internal fun PasswordStrengthMeter(
    password: String,
    modifier: Modifier = Modifier,
) {
    val level = evaluatePasswordStrength(password)
    if (level == PasswordStrengthLevel.EMPTY) return

    val extended = SguTheme.extendedColors
    val (progress, color, icon, label) = when (level) {
        PasswordStrengthLevel.WEAK -> Quad(
            0.25f,
            MaterialTheme.colorScheme.error,
            Icons.Default.ErrorOutline,
            bi("Weak — add more characters and numbers", "ضعيفة — أضف المزيد من الأحرف والأرقام"),
        )
        PasswordStrengthLevel.FAIR -> Quad(
            0.50f,
            extended.warning,
            Icons.Default.WarningAmber,
            bi("Fair — add an uppercase letter or symbol", "متوسطة — أضف حرفاً كبيراً أو رمزاً"),
        )
        PasswordStrengthLevel.GOOD -> Quad(
            0.78f,
            extended.info,
            Icons.Default.GppGood,
            bi("Good password strength", "قوة كلمة مرور جيدة"),
        )
        PasswordStrengthLevel.STRONG -> Quad(
            1.0f,
            extended.success,
            Icons.Default.CheckCircle,
            bi("Strong password", "كلمة مرور قوية"),
        )
        PasswordStrengthLevel.EMPTY -> Quad(0f, Color.Transparent, Icons.Default.Info, "")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = color,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Bilingual inline feedback banner for errors, info, or confirmation (avoids intrusive alerts).
 */
@Composable
internal fun InlineFeedbackBanner(
    message: String,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = SguTheme.extendedColors
    val (container, content, icon) = when {
        isError -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.ErrorOutline,
        )
        isSuccess -> Triple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Default.CheckCircle,
        )
        else -> Triple(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.Default.Info,
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SguSurfaceShapes.control,
        color = container,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = content,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun OverlappingHeroLayout(
    overlap: Dp,
    content: @Composable () -> Unit,
) {
    Layout(content = content) { measurables, constraints ->
        val overlapPx = overlap.roundToPx()
        val heroPlaceable = measurables[0].measure(constraints)
        val bodyPlaceable = measurables[1].measure(constraints)
        val totalHeight = (heroPlaceable.height + bodyPlaceable.height - overlapPx)
            .coerceAtLeast(heroPlaceable.height)
        layout(constraints.maxWidth, totalHeight) {
            heroPlaceable.placeRelative(0, 0)
            bodyPlaceable.placeRelative(0, heroPlaceable.height - overlapPx)
        }
    }
}

@Composable
internal fun TopBarTextAction(
    onClick: () -> Unit,
    icon: ImageVector?,
    label: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.52f else 1f,
        animationSpec = tween(120),
        label = "topBarTextAlpha",
    )

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(50))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .graphicsLayer { this.alpha = alpha }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFCBD5E1),
                modifier = Modifier.size(17.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (icon == null) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.5.sp,
            ),
            color = Color(0xFFF1F5F9),
            maxLines = 1,
        )
    }
}

@Composable
internal fun TopBarIconAction(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.52f else 1f,
        animationSpec = tween(120),
        label = "topBarIconAlpha",
    )

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color(0xFFE2E8F0),
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
internal fun LoginCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    isDark: Boolean,
    leadingIcon: ImageVector,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    LaunchedEffect(isFocused) {
        onFocusChanged?.invoke(isFocused)
    }

    val focusBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val fillColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            isFocused && isDark -> Color(0xFF1D2B48)
            isFocused -> Color(0xFFE7EFFA)
            isDark -> Color(0xFF162033)
            else -> Color(0xFFF1F5FA)
        },
        animationSpec = tween(180),
        label = "fieldFill",
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> focusBlue
            else -> surfaceColors.textSecondary
        },
        animationSpec = tween(180),
        label = "fieldIconTint",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RectangleShape,
        color = fillColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    interactionSource = interactionSource,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = surfaceColors.textPrimary,
                    ),
                    cursorBrush = SolidColor(focusBlue),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}
