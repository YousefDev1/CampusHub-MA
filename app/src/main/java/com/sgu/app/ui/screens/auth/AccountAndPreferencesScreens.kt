package com.sgu.app.ui.screens.auth

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.services.ServicesViewModel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.TabletMac
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.profile.ProfileViewModel
import com.sgu.app.feature.profile.SecurityViewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ActiveSession
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.ui.components.feedback.SguConfirmationDialog
import com.sgu.app.ui.components.buttons.SguDestructiveButton
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.inputs.SguPasswordField
import com.sgu.app.ui.components.feedback.SguStatus
import com.sgu.app.ui.components.feedback.SguConfirmDialog
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.buttons.SguTextButton
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.components.surfaces.SguScreenBackdrop
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.SguBackdropVariant
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.bi

@Composable
fun AccountSettingsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: SecurityViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
    onNavigate: (SguRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val glass = SguSurfaceTheme.colors
    var showActionFeedback by remember { mutableStateOf(false) }
    var showDeactivateDialog by remember { mutableStateOf(false) }
    var deactivatePassword by remember { mutableStateOf("") }

    if (showDeactivateDialog) {
        SguConfirmDialog(
            title = bi("Deactivate account?", "إيقاف الحساب؟"),
            message = bi(
                "Academic transcripts and enrollment records are retained by SGU Registrar under university policy. Enter your current password to confirm account deactivation.",
                "يحتفظ مكتب التسجيل بسجلات الدرجات والقيد وفق لوائح الجامعة. أدخل كلمة المرور الحالية لتأكيد إيقاف الحساب."
            ),
            confirmLabel = bi("Confirm deactivation", "تأكيد الإيقاف"),
            confirmEnabled = deactivatePassword.isNotBlank() && !profileUiState.isMutatingSecurityOrAccount,
            isDestructive = true,
            onConfirm = {
                val pw = deactivatePassword
                showDeactivateDialog = false
                deactivatePassword = ""
                showActionFeedback = true
                profileViewModel.requestAccountDeactivation(pw)
            },
            onDismiss = {
                showDeactivateDialog = false
                deactivatePassword = ""
            }
        ) {
            SguPasswordField(
                value = deactivatePassword,
                onValueChange = { deactivatePassword = it },
                label = bi("Current password", "كلمة المرور الحالية"),
                placeholder = bi("Enter current password", "أدخل كلمة المرور الحالية"),
                showLabel = bi("Show", "إظهار"),
                hideLabel = bi("Hide", "إخفاء")
            )
        }
    }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Account settings", "إعدادات الحساب"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val bannerMsg = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!bannerMsg.isNullOrBlank() && (showActionFeedback || profileUiState.isBannerError)) {
                    InlineFeedbackBanner(
                        message = bannerMsg,
                        isSuccess = !profileUiState.isBannerError,
                        isError = profileUiState.isBannerError
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bi("University account status", "حالة الحساب الجامعي"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glass.textPrimary
                        )
                        StatusBadge(
                            status = if (user.isActive) SguStatus.Approved else SguStatus.Rejected,
                            label = if (user.isActive) bi("Active", "نشط") else bi("Suspended", "موقوف")
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${user.displayName(uiState.isArabic)} · ${user.universityId}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = glass.textPrimary
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                SguSettingsGroupCard {
                    SguSettingsRow(
                        icon = Icons.Default.Edit,
                        title = bi("Edit profile details", "تعديل بيانات الملف الشخصي"),
                        onClick = { onNavigate(SguRoute.EditProfile) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.School,
                        title = bi("Academic record & standing", "السجل والوضع الأكاديمي"),
                        onClick = { onNavigate(SguRoute.AcademicProfile) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.Palette,
                        title = bi("Language and appearance", "اللغة والمظهر"),
                        onClick = { onNavigate(SguRoute.LanguageAppearance) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.Notifications,
                        title = bi("Notification preferences", "تفضيلات الإشعارات"),
                        onClick = { onNavigate(SguRoute.NotificationSettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.PrivacyTip,
                        title = bi("Privacy settings", "إعدادات الخصوصية"),
                        onClick = { onNavigate(SguRoute.PrivacySettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.Security,
                        title = bi("Password and two-factor verification", "كلمة المرور والتحقق بخطوتين"),
                        onClick = { onNavigate(SguRoute.SecuritySettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSettingsRow(
                        icon = Icons.Default.Devices,
                        title = bi("Active sessions", "الجلسات النشطة"),
                        trailingText = profileUiState.activeSessions.size.toString(),
                        onClick = { onNavigate(SguRoute.ActiveSessions) }
                    )
                }

                // Data & Governance section
                SguSectionContainer(
                    title = bi("Account data and governance", "بيانات الحساب والحوكمة"),
                    subtitle = bi(
                        "Download your campus archive or submit an institutional deactivation request.",
                        "نزّل أرشيف بياناتك الجامعية أو قدّم طلب إيقاف رسمي للحساب."
                    )
                ) {
                    SguOutlinedButton(
                        text = bi("Request personal data export", "طلب تصدير بياناتي"),
                        enabled = !profileUiState.isMutatingSecurityOrAccount,
                        onClick = {
                            showActionFeedback = true
                            profileViewModel.requestDataExport()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    SguDestructiveButton(
                        text = bi("Request account deactivation", "طلب إيقاف الحساب"),
                        enabled = !profileUiState.isMutatingSecurityOrAccount,
                        onClick = { showDeactivateDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Module C – Language & Appearance Screen.
 * Dedicated bilingual LTR/RTL selector, Light/Dark mode selector, frosted live preview card,
 * and Prototype UI State Simulation mode switcher.
 */
@Composable
fun LanguageAppearanceScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val glass = SguSurfaceTheme.colors

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Language and preferences", "اللغة والتفضيلات"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SguSectionContainer(
                    title = bi("Interface language", "لغة الواجهة"),
                    subtitle = bi(
                        "Changes take effect immediately across all screens and mirror layout direction.",
                        "تُطبق التغييرات فوراً على جميع الشاشات مع ضبط اتجاه العرض تلقائياً."
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectablePreferenceCard(
                            title = "English",
                            subtitle = bi("Left-to-right (LTR) layout", "اتجاه العرض من اليسار إلى اليمين (LTR)"),
                            selected = !uiState.isArabic,
                            onClick = { appState.setArabic(false) }
                        )
                        SelectablePreferenceCard(
                            title = "العربية",
                            subtitle = bi("Right-to-left (RTL) layout", "اتجاه العرض من اليمين إلى اليسار (RTL)"),
                            selected = uiState.isArabic,
                            onClick = { appState.setArabic(true) }
                        )
                    }
                }

                SguSectionContainer(
                    title = bi("Appearance & theme", "المظهر والوضع الداكن"),
                    subtitle = bi(
                        "Switch between crisp Light Mode and deep high-contrast Dark Mode.",
                        "التبديل بين الوضع الفاتح والوضع الداكن القوي عالي التباين."
                    )
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectablePreferenceCard(
                            title = bi("Light Mode", "الوضع الفاتح"),
                            subtitle = bi("Bright sky-ice surfaces with frosted glass", "خلفيات فاتحة مع تأثير الزجاج"),
                            selected = !uiState.isDarkTheme,
                            onClick = { appState.setDarkTheme(false) }
                        )
                        SelectablePreferenceCard(
                            title = bi("Dark Mode", "الوضع الداكن"),
                            subtitle = bi("Deep midnight dark canvas with crisp contrast", "خلفية داكنة قوية مريحة للعين بتباين عالٍ"),
                            selected = uiState.isDarkTheme,
                            onClick = { appState.setDarkTheme(true) }
                        )
                    }
                }

                val sampleCourse = uiState.data.courses.firstOrNull()
                SguSectionContainer(
                    title = bi("Live preview", "معاينة مباشرة"),
                    tone = SguSurfaceTone.Hero
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = sampleCourse?.let { "${it.code} · ${bi(it.nameEn, it.nameAr)}" }
                                    ?: bi("Selected language & directional layout", "اللغة واتجاه العرض المختار"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Text(
                                text = if (uiState.isArabic) {
                                    "العربية (من اليمين إلى اليسار RTL)"
                                } else {
                                    "English (Left-to-right LTR)"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = glass.textSecondary
                            )
                        }
                        StatusBadge(
                            status = SguStatus.Approved,
                            label = if (uiState.isArabic) "العربية" else "EN"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SelectablePreferenceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null
) {
    val glass = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp),
        onClick = onClick,
        tone = if (selected) SguSurfaceTone.Hero else SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.control,
        accentGlow = if (selected) MaterialTheme.colorScheme.primary else null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = glass.textPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) bi("Selected", "محدد") else bi("Not selected", "غير محدد"),
                tint = if (selected) MaterialTheme.colorScheme.primary else glass.inputBorder
            )
        }
    }
}

/**
 * Module C – Privacy Settings Screen.
 * Transparent controls wired to [ProfileViewModel.updatePrivacySettings].
 */
@Composable
fun PrivacySettingsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() }
) {
    androidx.compose.runtime.DisposableEffect(Unit) {
        profileViewModel.clearBanner()
        onDispose { profileViewModel.clearBanner() }
    }
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val privacy = profileUiState.privacySettings
    val glass = SguSurfaceTheme.colors

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Privacy settings", "إعدادات الخصوصية"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val privBanner = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!privBanner.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = privBanner,
                        isError = profileUiState.isBannerError,
                        isSuccess = !profileUiState.isBannerError
                    )
                }
                InlineFeedbackBanner(
                    message = bi(
                        "Your academic grades and official requests are always private to you and authorized SGU registrars. Controls below govern campus directory visibility.",
                        "درجاتك وطلباتك الرسمية خاصة بك وبالمسجلين المخولين دائماً. تتحكم الخيارات أدناه في ظهورك داخل دليل الجامعة."
                    )
                )

                SguSettingsGroupCard(title = bi("Campus directory visibility", "الظهور في دليل الجامعة")) {
                    SguSwitchRow(
                        title = bi("Show profile to campus members", "إظهار الملف الشخصي لأعضاء الجامعة"),
                        subtitle = bi(
                            "Allow classmates and faculty to view your academic bio and department.",
                            "السماح للزملاء وأعضاء هيئة التدريس بمشاهدة نبذتك الأكاديمية وقسمك."
                        ),
                        icon = Icons.Default.Visibility,
                        checked = privacy.showProfileToStudents,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(showProfileToStudents = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSwitchRow(
                        title = bi("Display university email", "إظهار البريد الجامعي"),
                        subtitle = bi(
                            "Show your university email address on your profile card and study groups.",
                            "عرض بريدك الجامعي في بطاقة ملفك الشخصي ومجموعات المذاكرة."
                        ),
                        icon = Icons.Default.Email,
                        checked = privacy.showEmail,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(showEmail = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSwitchRow(
                        title = bi("Display mobile phone number", "إظهار رقم الهاتف المحمول"),
                        subtitle = bi(
                            "Share your phone number with course instructors and department offices.",
                            "مشاركة رقم هاتفك مع محاضري المقررات ومكاتب القسم."
                        ),
                        icon = Icons.Default.Phone,
                        checked = privacy.showPhone,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(showPhone = it))
                        }
                    )
                }

                SguSettingsGroupCard(title = bi("Communication and presence", "التواصل والحضور")) {
                    SguSwitchRow(
                        title = bi("Allow direct messages", "السماح بالرسائل المباشرة"),
                        subtitle = bi(
                            "Receive direct messages from classmates, TAs, and student affairs staff.",
                            "استقبال الرسائل المباشرة من الزملاء والمعيدين وموظفي شؤون الطلاب."
                        ),
                        icon = Icons.AutoMirrored.Filled.Chat,
                        checked = privacy.allowDirectMessages,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(allowDirectMessages = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSwitchRow(
                        title = bi("Show online status", "إظهار حالة الاتصال"),
                        subtitle = bi(
                            "Display an active indicator next to your avatar in chat rooms.",
                            "عرض مؤشر النشاط بجانب صورتك الرمزية في المحادثات."
                        ),
                        icon = Icons.Default.VerifiedUser,
                        checked = privacy.showOnlineStatus,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(showOnlineStatus = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    SguSwitchRow(
                        title = bi("Share club and academic badges", "مشاركة شارات الأندية والتميز الأكاديمي"),
                        subtitle = bi(
                            "Display your honor roll standing and club memberships on your profile.",
                            "عرض شارات التفوق وعضويات الأندية الطلابية على ملفك."
                        ),
                        icon = Icons.Default.WorkspacePremium,
                        checked = privacy.shareAcademicBadges,
                        onCheckedChange = {
                            profileViewModel.updatePrivacySettings(privacy.copy(shareAcademicBadges = it))
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Module C – Active Sessions & Devices Screen.
 * Lists signed-in devices in frosted SGU glass cards with single & bulk session revocation dialogs.
 */
