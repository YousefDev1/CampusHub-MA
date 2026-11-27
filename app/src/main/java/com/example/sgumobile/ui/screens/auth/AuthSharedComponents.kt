package com.example.sgumobile.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.ui.components.CampusBrandLogoMark
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

/**
 * Authoritative Salheya University (SGU) institutional logo badge.
 */
@Composable
internal fun CampusCrestLogo(
    modifier: Modifier = Modifier,
    size: Dp = 76.dp
) {
    CampusBrandLogoMark(modifier = modifier, size = size)
}

/**
 * Frosted glass grouped settings container used across Profile, Settings, Privacy, and Preferences.
 */
@Composable
internal fun GlassSettingsGroupCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    intensity: GlassIntensity = GlassIntensity.Regular,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier.fillMaxWidth(),
        intensity = intensity,
        shape = GlassShapes.card,
        elevation = GlassElevation.subtle
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = GlassTheme.colors.textSecondary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)
                )
            }
            content()
        }
    }
}

/**
 * Compact instant bilingual (EN/AR) and appearance (Light/Dark) frosted quick controls.
 * All interactive elements enforce >= 48.dp touch targets and high-contrast glass ink.
 */
@Composable
internal fun QuickUtilityControls(
    isArabic: Boolean,
    isDarkTheme: Boolean = false,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    @Suppress("UNUSED_EXPRESSION")
    isDarkTheme
    @Suppress("UNUSED_EXPRESSION")
    onToggleTheme
    val glass = GlassTheme.colors
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onToggleLanguage,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            shape = GlassShapes.control,
            color = glass.fillRegular,
            border = BorderStroke(1.dp, glass.borderHighlight)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (isArabic) "EN" else "العربية",
                    style = MaterialTheme.typography.labelLarge,
                    color = glass.textPrimary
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
}

internal fun roleSummary(role: UserRole, isArabic: Boolean): String = when (role) {
    UserRole.STUDENT -> bi(
        "Courses, published grades, timetable, services & community",
        "المقررات، الدرجات المنشورة، الجدول، الخدمات والمجتمع",
        isArabic
    )
    UserRole.TEACHING_ASSISTANT -> bi(
        "Mark attendance, grade assignments & draft course scores",
        "تسجيل الحضور وتقييم الواجبات وإدخال مسودات الدرجات",
        isArabic
    )
    UserRole.ADMIN -> bi(
        "Full RBAC governance, users, faculties, analytics & audit logs",
        "إدارة الصلاحيات والمستخدمين والكليات والتحليلات وسجل التدقيق",
        isArabic
    )
    UserRole.STAFF_STUDENT_AFFAIRS -> bi(
        "Review student certificates, service requests & campus events",
        "مراجعة شهادات الطلاب وطلبات الخدمات وفعاليات الحرم",
        isArabic
    )
    UserRole.STAFF_ACADEMIC_AFFAIRS -> bi(
        "Publish approved grades, manage registration & transcripts",
        "نشر الدرجات المعتمدة وإدارة التسجيل وكشوف الدرجات",
        isArabic
    )
    UserRole.STAFF_DEPT_HEAD -> bi(
        "Approve submitted course grades & oversee department faculty",
        "اعتماد الدرجات المرسلة والإشراف على مقررات القسم",
        isArabic
    )
    UserRole.STAFF_SUPPORT -> bi(
        "Resolve campus IT tickets, Wi-Fi & classroom AV incidents",
        "حل تذاكر الدعم الفني ومشكلات الشبكة وتجهيزات القاعات",
        isArabic
    )
}

/**
 * Distinct accessible role badge pairing an icon with the localized role label.
 */
@Composable
internal fun RoleBadgePill(
    role: UserRole,
    modifier: Modifier = Modifier
) {
    val isArabic = CampusTheme.isArabic
    val extended = CampusTheme.extendedColors
    val (container, content) = when (role) {
        UserRole.STUDENT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        UserRole.TEACHING_ASSISTANT -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        UserRole.ADMIN -> extended.warningContainer to extended.onWarningContainer
        UserRole.STAFF_STUDENT_AFFAIRS,
        UserRole.STAFF_ACADEMIC_AFFAIRS,
        UserRole.STAFF_DEPT_HEAD -> extended.infoContainer to extended.onInfoContainer
        UserRole.STAFF_SUPPORT -> extended.successContainer to extended.onSuccessContainer
    }

    Surface(
        modifier = modifier,
        shape = GlassShapes.pill,
        color = container
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = roleIcon(role),
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = role.displayName(isArabic),
                style = MaterialTheme.typography.labelMedium,
                color = content
            )
        }
    }
}

/**
 * Accessible clickable settings navigation row (>= 56.dp height, RTL auto-mirrored chevron, WCAG AA ink).
 */
@Composable
internal fun CampusSettingsRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingText: String? = null,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    iconContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    showChevron: Boolean = true
) {
    val glass = GlassTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(40.dp),
            shape = GlassShapes.iconContainer,
            color = iconContainerColor
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = glass.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }
        if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = glass.textSecondary
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Accessible toggle setting row with whole-row Switch semantics (>= 56.dp height, WCAG AA ink).
 */
@Composable
internal fun CampusSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val glass = GlassTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = GlassShapes.iconContainer,
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (enabled) glass.textPrimary else glass.textSecondary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

internal enum class PasswordStrengthLevel {
    EMPTY,
    WEAK,
    FAIR,
    GOOD,
    STRONG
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
    modifier: Modifier = Modifier
) {
    val level = evaluatePasswordStrength(password)
    if (level == PasswordStrengthLevel.EMPTY) return

    val extended = CampusTheme.extendedColors
    val (progress, color, icon, label) = when (level) {
        PasswordStrengthLevel.WEAK -> Quad(
            0.25f,
            MaterialTheme.colorScheme.error,
            Icons.Default.ErrorOutline,
            bi("Weak — add more characters and numbers", "ضعيفة — أضف المزيد من الأحرف والأرقام")
        )
        PasswordStrengthLevel.FAIR -> Quad(
            0.50f,
            extended.warning,
            Icons.Default.WarningAmber,
            bi("Fair — add an uppercase letter or symbol", "متوسطة — أضف حرفاً كبيراً أو رمزاً")
        )
        PasswordStrengthLevel.GOOD -> Quad(
            0.78f,
            extended.info,
            Icons.Default.GppGood,
            bi("Good password strength", "قوة كلمة مرور جيدة")
        )
        PasswordStrengthLevel.STRONG -> Quad(
            1.0f,
            extended.success,
            Icons.Default.CheckCircle,
            bi("Strong password", "كلمة مرور قوية")
        )
        PasswordStrengthLevel.EMPTY -> Quad(0f, Color.Transparent, Icons.Default.Info, "")
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = color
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
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val (container, content, icon) = when {
        isError -> Triple(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Default.ErrorOutline
        )
        isSuccess -> Triple(
            extended.successContainer,
            extended.onSuccessContainer,
            Icons.Default.CheckCircle
        )
        else -> Triple(
            extended.infoContainer,
            extended.onInfoContainer,
            Icons.Default.Info
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = GlassShapes.control,
        color = container,
        border = BorderStroke(1.dp, content.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = content,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Bilingual wrapper supporting [UiSimulationMode] with a guaranteed reset CTA so reviewers
 * can inspect Loading, Empty, Error, and Offline states and return to Normal immediately.
 */
@Composable
internal fun BilingualSimulationContainer(
    simulationMode: UiSimulationMode,
    emptyTitle: String,
    emptyDescription: String,
    onResetSimulation: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    when (simulationMode) {
        UiSimulationMode.NORMAL -> Box(modifier = modifier) { content() }
        UiSimulationMode.LOADING -> Column(
            modifier = modifier
                .fillMaxWidth()
                .padding(CampusTheme.spacing.screenHorizontal),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            InlineFeedbackBanner(
                message = bi(
                    "Simulating loading state — tap Reset below to resume.",
                    "محاكاة حالة التحميل — اضغط على إعادة الضبط أدناه للمتابعة."
                )
            )
            SkeletonCardList(count = 4)
            CampusOutlinedButton(
                text = bi("Return to normal mode", "العودة للوضع العادي"),
                onClick = onResetSimulation,
                modifier = Modifier.fillMaxWidth()
            )
        }
        UiSimulationMode.EMPTY -> Box(modifier = modifier.padding(16.dp)) {
            EmptyStateView(
                title = emptyTitle,
                description = emptyDescription,
                actionLabel = bi("Return to normal mode", "العودة للوضع العادي"),
                onAction = onResetSimulation
            )
        }
        UiSimulationMode.ERROR -> Box(modifier = modifier.padding(16.dp)) {
            ErrorStateView(
                title = bi("Unable to load campus data", "تعذر تحميل بيانات الحرم الجامعي"),
                description = bi(
                    "The university service did not respond in time. Try again to restore your view.",
                    "لم تستجب خدمة الجامعة في الوقت المتوقع. حاول مرة أخرى لاستعادة العرض."
                ),
                retryLabel = bi("Try again", "إعادة المحاولة"),
                onRetry = onResetSimulation
            )
        }
        UiSimulationMode.OFFLINE -> Box(modifier = modifier.padding(16.dp)) {
            OfflineStateView(
                title = bi("No internet connection", "لا يوجد اتصال بالإنترنت"),
                description = bi(
                    "Connect to SGU-Secure Wi-Fi or mobile data to sync the latest updates.",
                    "اتصل بشبكة SGU-Secure أو بيانات الهاتف لمزامنة أحدث التحديثات."
                ),
                retryLabel = bi("Reconnect", "إعادة الاتصال"),
                onRetry = onResetSimulation
            )
        }
    }
}
