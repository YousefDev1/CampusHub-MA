package com.sgu.app.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ActiveSession
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusDestructiveButton
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.inputs.CampusPasswordField
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.buttons.CampusTextButton
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

/**
 * Module C – Security Settings Screen (Change Password + Two-Factor Authentication).
 */
@Composable
fun SecuritySettingsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenActiveSessions: () -> Unit = { appState.navigateTo(CampusRoute.ActiveSessions) }
) {
    val uiState by appState.uiState.collectAsState()
    val user = uiState.currentUser
    val glass = GlassTheme.colors

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }
    var passwordUpdated by remember { mutableStateOf(false) }

    val currentError = if (attempted && currentPassword.length < 4) {
        bi("Enter your current password to verify your identity.", "أدخل كلمة المرور الحالية للتحقق من هويتك.")
    } else null
    val newError = if (attempted && newPassword.length < 8) {
        bi("Choose a new password with at least 8 characters.", "اختر كلمة مرور جديدة من ٨ أحرف على الأقل.")
    } else if (attempted && newPassword == currentPassword && newPassword.isNotEmpty()) {
        bi("New password must differ from your current password.", "يجب أن تختلف كلمة المرور الجديدة عن الحالية.")
    } else null
    val confirmError = if ((attempted || confirmPassword.isNotEmpty()) && confirmPassword != newPassword) {
        bi("Passwords do not match.", "كلمتا المرور غير متطابقتين.")
    } else null

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Password and security", "كلمة المرور والأمان"),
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Security posture banner
                val extended = CampusTheme.extendedColors
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero,
                    accentGlow = if (user.twoFactorEnabled) extended.success else extended.warning
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = if (user.twoFactorEnabled) extended.successContainer else extended.warningContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (user.twoFactorEnabled) Icons.Default.GppGood else Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (user.twoFactorEnabled) extended.success else extended.warning,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusBadge(
                                status = if (user.twoFactorEnabled) CampusStatus.Approved else CampusStatus.Pending,
                                label = if (user.twoFactorEnabled) {
                                    bi("Account protected", "الحساب محمي")
                                } else {
                                    bi("Recommended: enable 2FA", "يُنصح بتفعيل التحقق بخطوتين")
                                }
                            )
                            Text(
                                text = if (user.twoFactorEnabled) {
                                    bi(
                                        "Two-factor verification protects your SGU account across ${uiState.data.activeSessions.size} active sessions.",
                                        "يحمي التحقق بخطوتين حسابك الجامعي عبر ${uiState.data.activeSessions.size} جلسات نشطة."
                                    )
                                } else {
                                    bi(
                                        "Turn on two-factor verification to require a 6-digit code on unrecognized devices.",
                                        "فعّل التحقق بخطوتين لطلب رمز من ٦ أرقام عند الدخول من أجهزة غير معروفة."
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Two-Factor Authentication frosted group
                var pending2FaSetup by remember { mutableStateOf<com.sgu.app.network.TwoFactorSetupDto?>(null) }
                var twoFaOtpCode by remember { mutableStateOf("") }
                var showDisable2FaDialog by remember { mutableStateOf(false) }
                var disable2FaPassword by remember { mutableStateOf("") }

                pending2FaSetup?.let { setup ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {
                            pending2FaSetup = null
                            twoFaOtpCode = ""
                        },
                        title = {
                            Text(bi("Verify 2FA Setup", "تأكيد تفعيل التحقق بخطوتين"))
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = bi(
                                        "Add this authenticator key to your TOTP app, then enter the 6-digit verification code:",
                                        "أضف مفتاح المصادقة التالي إلى تطبيق المصادقة، ثم أدخل الرمز المكوّن من ٦ أرقام:"
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                setup.secret.takeIf { it.isNotBlank() }?.let { sec ->
                                    CampusTagChip(text = sec)
                                }
                                com.sgu.app.ui.components.inputs.CampusTextField(
                                    value = twoFaOtpCode,
                                    onValueChange = { twoFaOtpCode = it.filter(Char::isDigit).take(6) },
                                    label = bi("6-digit code", "رمز التحقق (٦ أرقام)"),
                                    placeholder = "123456"
                                )
                            }
                        },
                        confirmButton = {
                            CampusTextButton(
                                text = bi("Verify & Enable", "تحقق وتفعيل"),
                                onClick = {
                                    val code = twoFaOtpCode.trim()
                                    if (code.length == 6) {
                                        appState.confirmTwoFactorSetup(code) { ok ->
                                            if (ok) {
                                                pending2FaSetup = null
                                                twoFaOtpCode = ""
                                            }
                                        }
                                    }
                                }
                            )
                        },
                        dismissButton = {
                            CampusTextButton(
                                text = bi("Cancel", "إلغاء"),
                                onClick = {
                                    pending2FaSetup = null
                                    twoFaOtpCode = ""
                                }
                            )
                        }
                    )
                }

                if (showDisable2FaDialog) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = {
                            showDisable2FaDialog = false
                            disable2FaPassword = ""
                        },
                        title = {
                            Text(bi("Disable two-factor verification?", "تعطيل التحقق بخطوتين؟"))
                        },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = bi(
                                        "Enter your current password to disable 2FA on your account.",
                                        "أدخل كلمة المرور الحالية لتعطيل التحقق بخطوتين."
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                CampusPasswordField(
                                    value = disable2FaPassword,
                                    onValueChange = { disable2FaPassword = it },
                                    label = bi("Current password", "كلمة المرور الحالية"),
                                    placeholder = bi("Enter current password", "أدخل كلمة المرور الحالية"),
                                    showLabel = bi("Show", "إظهار"),
                                    hideLabel = bi("Hide", "إخفاء")
                                )
                            }
                        },
                        confirmButton = {
                            CampusTextButton(
                                text = bi("Disable 2FA", "تعطيل"),
                                onClick = {
                                    val pw = disable2FaPassword
                                    if (pw.isNotBlank()) {
                                        appState.disableTwoFactor(pw) { ok ->
                                            if (ok) {
                                                showDisable2FaDialog = false
                                                disable2FaPassword = ""
                                            }
                                        }
                                    }
                                }
                            )
                        },
                        dismissButton = {
                            CampusTextButton(
                                text = bi("Cancel", "إلغاء"),
                                onClick = {
                                    showDisable2FaDialog = false
                                    disable2FaPassword = ""
                                }
                            )
                        }
                    )
                }

                GlassSettingsGroupCard {
                    CampusSwitchRow(
                        title = bi("Two-factor verification (2FA)", "التحقق بخطوتين (2FA)"),
                        subtitle = bi(
                            "Require a 6-digit verification code sent to your SGU email or authenticator app when signing in on a new device.",
                            "طلب رمز تحقق من ٦ أرقام يُرسل إلى بريدك الجامعي أو تطبيق المصادقة عند الدخول من جهاز جديد."
                        ),
                        icon = Icons.Default.VerifiedUser,
                        checked = user.twoFactorEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                appState.initiateTwoFactorSetup { setup ->
                                    if (setup != null) {
                                        pending2FaSetup = setup
                                    }
                                }
                            } else {
                                showDisable2FaDialog = true
                            }
                        }
                    )
                    if (user.twoFactorEnabled) {
                        HorizontalDivider(color = glass.borderSubtle)
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = extended.success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = bi(
                                    "Verified delivery channel: ${user.email}",
                                    "قناة التحقق المعتمدة: ${user.email}"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Change Password Form
                GlassContainer(
                    title = bi("Change password", "تغيير كلمة المرور"),
                    subtitle = bi(
                        "Use a unique password of at least 8 characters.",
                        "استخدم كلمة مرور فريدة من ٨ أحرف على الأقل."
                    )
                ) {
                    if (passwordUpdated) {
                        InlineFeedbackBanner(
                            message = bi(
                                "Your SGU password has been updated.",
                                "تم تحديث كلمة مرور SGU بنجاح."
                            ),
                            isSuccess = true
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    CampusPasswordField(
                        value = currentPassword,
                        onValueChange = {
                            currentPassword = it
                            passwordUpdated = false
                        },
                        label = bi("Current password", "كلمة المرور الحالية"),
                        placeholder = bi("Enter current password", "أدخل كلمة المرور الحالية"),
                        errorText = currentError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusPasswordField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            passwordUpdated = false
                        },
                        label = bi("New password", "كلمة المرور الجديدة"),
                        placeholder = bi("At least 8 characters", "٨ أحرف على الأقل"),
                        errorText = newError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )

                    if (newPassword.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PasswordStrengthMeter(password = newPassword)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusPasswordField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            passwordUpdated = false
                        },
                        label = bi("Confirm new password", "تأكيد كلمة المرور الجديدة"),
                        placeholder = bi("Re-enter new password", "أعد إدخال كلمة المرور الجديدة"),
                        errorText = confirmError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    GlassButton(
                        text = if (uiState.isLoading) bi("Updating...", "جاري التحديث...") else bi("Update password", "تحديث كلمة المرور"),
                        onClick = {
                            attempted = true
                            if (
                                currentPassword.length >= 4 &&
                                newPassword.length >= 8 &&
                                newPassword != currentPassword &&
                                confirmPassword == newPassword
                            ) {
                                appState.changePassword(currentPassword, newPassword) { ok ->
                                    if (ok) {
                                        currentPassword = ""
                                        newPassword = ""
                                        confirmPassword = ""
                                        attempted = false
                                        passwordUpdated = true
                                    }
                                }
                            }
                        },
                        enabled = !uiState.isLoading,
                        prominent = true,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                // Sessions shortcut
                GlassSettingsGroupCard {
                    CampusSettingsRow(
                        icon = Icons.Default.Devices,
                        title = bi("Manage active sessions", "إدارة الجلسات النشطة"),
                        subtitle = bi(
                            "Inspect devices and sign out sessions you don't recognize",
                            "مراجعة الأجهزة وإنهاء أي جلسة غير معروفة"
                        ),
                        trailingText = uiState.data.activeSessions.size.toString(),
                        onClick = onOpenActiveSessions
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Module C – Account Settings Screen.
 * General account controls plus transparent data export and institutional deactivation request.
 */
@Composable
fun AccountSettingsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onNavigate: (CampusRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsState()
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    var exportRequested by remember { mutableStateOf(false) }
    var showDeactivateDialog by remember { mutableStateOf(false) }
    var deactivatePassword by remember { mutableStateOf("") }
    var deactivationSubmitted by remember { mutableStateOf(false) }

    if (showDeactivateDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = {
                showDeactivateDialog = false
                deactivatePassword = ""
            },
            title = {
                Text(bi("Deactivate account?", "إيقاف الحساب؟"))
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = bi(
                            "Academic transcripts and enrollment records are retained by SGU Registrar under university policy. Enter your current password to confirm account deactivation.",
                            "يحتفظ مكتب التسجيل بسجلات الدرجات والقيد وفق لوائح الجامعة. أدخل كلمة المرور الحالية لتأكيد إيقاف الحساب."
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    CampusPasswordField(
                        value = deactivatePassword,
                        onValueChange = { deactivatePassword = it },
                        label = bi("Current password", "كلمة المرور الحالية"),
                        placeholder = bi("Enter current password", "أدخل كلمة المرور الحالية"),
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )
                }
            },
            confirmButton = {
                CampusTextButton(
                    text = bi("Confirm deactivation", "تأكيد الإيقاف"),
                    onClick = {
                        val pw = deactivatePassword
                        if (pw.isNotBlank()) {
                            showDeactivateDialog = false
                            deactivatePassword = ""
                            appState.requestAccountDeactivation(pw)
                        }
                    }
                )
            },
            dismissButton = {
                CampusTextButton(
                    text = bi("Cancel", "إلغاء"),
                    onClick = {
                        showDeactivateDialog = false
                        deactivatePassword = ""
                    }
                )
            }
        )
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (exportRequested) {
                    InlineFeedbackBanner(
                        message = bi(
                            "Academic data archive prepared. A download link will be sent to ${user.email}.",
                            "تم تجهيز أرشيف بياناتك الجامعية وسيُرسل رابط التنزيل إلى ${user.email}."
                        ),
                        isSuccess = true
                    )
                }
                if (deactivationSubmitted) {
                    InlineFeedbackBanner(
                        message = bi(
                            "Deactivation review ticket submitted to SGU IT Governance. You will receive an email update within 2 business days.",
                            "تم إرسال طلب إيقاف الحساب إلى إدارة تكنولوجيا المعلومات. ستصلك رسالة خلال يومي عمل."
                        )
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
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
                            status = if (user.isActive) CampusStatus.Approved else CampusStatus.Rejected,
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

                GlassSettingsGroupCard {
                    CampusSettingsRow(
                        icon = Icons.Default.Edit,
                        title = bi("Edit profile details", "تعديل بيانات الملف الشخصي"),
                        onClick = { onNavigate(CampusRoute.EditProfile) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.School,
                        title = bi("Academic record & standing", "السجل والوضع الأكاديمي"),
                        onClick = { onNavigate(CampusRoute.AcademicProfile) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.Palette,
                        title = bi("Language and appearance", "اللغة والمظهر"),
                        onClick = { onNavigate(CampusRoute.LanguageAppearance) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.Notifications,
                        title = bi("Notification preferences", "تفضيلات الإشعارات"),
                        onClick = { onNavigate(CampusRoute.NotificationSettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.PrivacyTip,
                        title = bi("Privacy settings", "إعدادات الخصوصية"),
                        onClick = { onNavigate(CampusRoute.PrivacySettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.Security,
                        title = bi("Password and two-factor verification", "كلمة المرور والتحقق بخطوتين"),
                        onClick = { onNavigate(CampusRoute.SecuritySettings) }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSettingsRow(
                        icon = Icons.Default.Devices,
                        title = bi("Active sessions", "الجلسات النشطة"),
                        trailingText = uiState.data.activeSessions.size.toString(),
                        onClick = { onNavigate(CampusRoute.ActiveSessions) }
                    )
                }

                // Data & Governance section
                GlassContainer(
                    title = bi("Account data and governance", "بيانات الحساب والحوكمة"),
                    subtitle = bi(
                        "Download your campus archive or submit an institutional deactivation request.",
                        "نزّل أرشيف بياناتك الجامعية أو قدّم طلب إيقاف رسمي للحساب."
                    )
                ) {
                    CampusOutlinedButton(
                        text = bi("Request personal data export", "طلب تصدير بياناتي"),
                        onClick = { appState.requestDataExport() },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CampusDestructiveButton(
                        text = bi("Request account deactivation", "طلب إيقاف الحساب"),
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
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassContainer(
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

                GlassContainer(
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
                GlassContainer(
                    title = bi("Live preview", "معاينة مباشرة"),
                    intensity = GlassIntensity.Hero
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
                            status = CampusStatus.Approved,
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
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 60.dp)
            .then(
                if (selected) {
                    Modifier.border(
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        GlassShapes.control
                    )
                } else {
                    Modifier
                }
            ),
        onClick = onClick,
        intensity = if (selected) GlassIntensity.Hero else GlassIntensity.Regular,
        shape = GlassShapes.control,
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
 * Transparent controls wired to [CampusAppState.updatePrivacySettings].
 */
@Composable
fun PrivacySettingsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val privacy = uiState.privacySettings
    val glass = GlassTheme.colors

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InlineFeedbackBanner(
                    message = bi(
                        "Your academic grades and official requests are always private to you and authorized SGU registrars. Controls below govern campus directory visibility.",
                        "درجاتك وطلباتك الرسمية خاصة بك وبالمسجلين المخولين دائماً. تتحكم الخيارات أدناه في ظهورك داخل دليل الجامعة."
                    )
                )

                GlassSettingsGroupCard(title = bi("Campus directory visibility", "الظهور في دليل الجامعة")) {
                    CampusSwitchRow(
                        title = bi("Show profile to campus members", "إظهار الملف الشخصي لأعضاء الجامعة"),
                        subtitle = bi(
                            "Allow classmates and faculty to view your academic bio and department.",
                            "السماح للزملاء وأعضاء هيئة التدريس بمشاهدة نبذتك الأكاديمية وقسمك."
                        ),
                        icon = Icons.Default.Visibility,
                        checked = privacy.showProfileToStudents,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(showProfileToStudents = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Display university email", "إظهار البريد الجامعي"),
                        subtitle = bi(
                            "Show your university email address on your profile card and study groups.",
                            "عرض بريدك الجامعي في بطاقة ملفك الشخصي ومجموعات المذاكرة."
                        ),
                        icon = Icons.Default.Email,
                        checked = privacy.showEmail,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(showEmail = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Display mobile phone number", "إظهار رقم الهاتف المحمول"),
                        subtitle = bi(
                            "Share your phone number with course instructors and department offices.",
                            "مشاركة رقم هاتفك مع محاضري المقررات ومكاتب القسم."
                        ),
                        icon = Icons.Default.Phone,
                        checked = privacy.showPhone,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(showPhone = it))
                        }
                    )
                }

                GlassSettingsGroupCard(title = bi("Communication and presence", "التواصل والحضور")) {
                    CampusSwitchRow(
                        title = bi("Allow direct messages", "السماح بالرسائل المباشرة"),
                        subtitle = bi(
                            "Receive direct messages from classmates, TAs, and student affairs staff.",
                            "استقبال الرسائل المباشرة من الزملاء والمعيدين وموظفي شؤون الطلاب."
                        ),
                        icon = Icons.AutoMirrored.Filled.Chat,
                        checked = privacy.allowDirectMessages,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(allowDirectMessages = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Show online status", "إظهار حالة الاتصال"),
                        subtitle = bi(
                            "Display an active indicator next to your avatar in chat rooms.",
                            "عرض مؤشر النشاط بجانب صورتك الرمزية في المحادثات."
                        ),
                        icon = Icons.Default.VerifiedUser,
                        checked = privacy.showOnlineStatus,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(showOnlineStatus = it))
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Share club and academic badges", "مشاركة شارات الأندية والتميز الأكاديمي"),
                        subtitle = bi(
                            "Display your honor roll standing and club memberships on your profile.",
                            "عرض شارات التفوق وعضويات الأندية الطلابية على ملفك."
                        ),
                        icon = Icons.Default.WorkspacePremium,
                        checked = privacy.shareAcademicBadges,
                        onCheckedChange = {
                            appState.updatePrivacySettings(privacy.copy(shareAcademicBadges = it))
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
@Composable
fun ActiveSessionsScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    val sessions = uiState.data.activeSessions
    val otherSessionsCount = sessions.count { !it.isCurrent }

    var pendingRevokeSession by remember { mutableStateOf<ActiveSession?>(null) }
    var showRevokeAllDialog by remember { mutableStateOf(false) }

    pendingRevokeSession?.let { target ->
        CampusConfirmationDialog(
            title = bi("Revoke this session?", "إنهاء هذه الجلسة؟"),
            message = bi(
                "Sign out ${target.deviceNameEn} (${target.locationEn}). That device will need to authenticate again.",
                "سيتم تسجيل الخروج من ${target.deviceNameAr} (${target.locationAr}) وسيحتاج لإعادة تسجيل الدخول."
            ),
            confirmLabel = bi("Revoke session", "إنهاء الجلسة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.revokeSession(target.id)
                pendingRevokeSession = null
            },
            onDismiss = { pendingRevokeSession = null }
        )
    }

    if (showRevokeAllDialog) {
        CampusConfirmationDialog(
            title = bi("Revoke all other sessions?", "إنهاء جميع الجلسات الأخرى؟"),
            message = bi(
                "Sign out of $otherSessionsCount other device(s). Your current device will remain signed in.",
                "سيتم تسجيل الخروج من $otherSessionsCount جهاز آخر، وسيبقى جهازك الحالي مسجلاً."
            ),
            confirmLabel = bi("Revoke all sessions", "إنهاء جميع الجلسات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.revokeAllOtherSessions()
                showRevokeAllDialog = false
            },
            onDismiss = { showRevokeAllDialog = false }
        )
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Active sessions", "الجلسات النشطة"),
                    subtitle = bi(
                        "${sessions.size} signed-in device(s)",
                        "${sessions.size} أجهزة مسجل الدخول منها"
                    ),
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val banner = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                if (!banner.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = banner,
                        isError = uiState.isBannerError,
                        isSuccess = !uiState.isBannerError
                    )
                }

                if (sessions.isEmpty()) {
                    com.sgu.app.ui.components.feedback.EmptyStateView(
                        title = bi("No active sessions found", "لا توجد جلسات نشطة"),
                        description = bi(
                            "Registered device sessions synced from the server will appear here.",
                            "ستظهر جلسات الأجهزة المسجلة بعد المزامنة مع الخادم."
                        ),
                        actionLabel = bi("Refresh", "تحديث"),
                        onAction = { appState.refreshFromBackend() }
                    )
                } else {
                    Text(
                        text = bi(
                            "If you see an unfamiliar device or campus location, revoke its session immediately and update your password.",
                            "إذا لاحظت جهازاً أو موقعاً غير مألوف، قم بإنهاء جلسته فوراً وتحديث كلمة المرور."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )

                    sessions.forEach { session ->
                        ActiveSessionCard(
                            session = session,
                            onRevoke = { pendingRevokeSession = session }
                        )
                    }

                    if (otherSessionsCount > 0) {
                        CampusDestructiveButton(
                            text = bi(
                                "Revoke all other sessions ($otherSessionsCount)",
                                "إنهاء جميع الجلسات الأخرى ($otherSessionsCount)"
                            ),
                            onClick = { showRevokeAllDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        InlineFeedbackBanner(
                            message = bi(
                                "Only this device is currently signed in to your SGU account.",
                                "هذا الجهاز فقط مسجل الدخول حالياً إلى حسابك الجامعي."
                            ),
                            isSuccess = true
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ActiveSessionCard(
    session: ActiveSession,
    onRevoke: () -> Unit
) {
    val glass = GlassTheme.colors
    val deviceIcon = when {
        session.deviceNameEn.contains("MacBook", ignoreCase = true) ||
            session.osVersion.contains("macOS", ignoreCase = true) ||
            session.osVersion.contains("Windows", ignoreCase = true) -> Icons.Default.Computer
        session.deviceNameEn.contains("iPad", ignoreCase = true) ||
            session.osVersion.contains("iPadOS", ignoreCase = true) -> Icons.Default.TabletMac
        else -> Icons.Default.PhoneAndroid
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = if (session.isCurrent) GlassIntensity.Hero else GlassIntensity.Regular,
        accentGlow = if (session.isCurrent) CampusTheme.extendedColors.success else null
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = GlassShapes.iconContainer,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = deviceIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi(session.deviceNameEn, session.deviceNameAr),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    if (session.isCurrent) {
                        StatusBadge(
                            status = CampusStatus.Approved,
                            label = bi("Current device", "الجهاز الحالي")
                        )
                    }
                }
                Text(
                    text = "${session.osVersion} · ${bi(session.locationEn, session.locationAr)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
                Text(
                    text = "${bi(session.lastActiveEn, session.lastActiveAr)} · IP ${session.ipAddress}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary
                )
            }
        }

        if (!session.isCurrent) {
            Spacer(modifier = Modifier.height(12.dp))
            CampusOutlinedButton(
                text = bi("Revoke session", "إنهاء الجلسة"),
                onClick = onRevoke,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Module C – Help & About Screen.
 * Institutional version metadata, interactive frosted FAQ accordion,
 * campus office contacts, and accessibility/privacy governance disclosures.
 */
@Composable
fun HelpAboutScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenSupport: () -> Unit = { appState.navigateTo(CampusRoute.SupportHome) }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    var expandedFaqId by remember { mutableStateOf<String?>(uiState.data.faqs.firstOrNull()?.id) }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Help and about", "المساعدة وحول المنصة"),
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Institutional About header
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CampusCrestLogo(size = 60.dp)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = bi("SGU", "SGU · جامعة الصالحية الجديدة"),
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.textPrimary
                            )
                            Text(
                                text = uiState.data.currentTermLabel.ifBlank { bi("SGU Portal", "بوابة الجامعة") },
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = bi(
                                    "El Saleheya El Gadida University Official Portal",
                                    "البوابة الرقمية الرسمية لجامعة الصالحية الجديدة"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Frequently Asked Questions
                GlassContainer(
                    title = bi("Frequently asked questions", "الأسئلة الشائعة"),
                    subtitle = bi("Tap any topic to expand guidance", "اضغط على أي سؤال لعرض الإرشادات")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.data.faqs.forEach { faq ->
                            val expanded = expandedFaqId == faq.id
                            GlassSurface(
                                modifier = Modifier.fillMaxWidth(),
                                intensity = if (expanded) GlassIntensity.Hero else GlassIntensity.Regular,
                                shape = GlassShapes.control,
                                elevation = GlassElevation.subtle
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 52.dp)
                                            .clickable {
                                                expandedFaqId = if (expanded) null else faq.id
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            CampusTagChip(text = bi(faq.categoryEn, faq.categoryAr))
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = bi(faq.questionEn, faq.questionAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = glass.textPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (expanded) {
                                                bi("Collapse answer", "طي الإجابة")
                                            } else {
                                                bi("Expand answer", "عرض الإجابة")
                                            },
                                            tint = glass.textSecondary
                                        )
                                    }
                                    AnimatedVisibility(visible = expanded) {
                                        Column(
                                            modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            HorizontalDivider(color = glass.borderSubtle)
                                            Text(
                                                text = bi(faq.answerEn, faq.answerAr),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = glass.textSecondary
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                CampusTextButton(
                                                    text = if (faq.isMarkedHelpful) {
                                                        bi("Helpful (${faq.helpfulCount})", "مفيد (${faq.helpfulCount})")
                                                    } else {
                                                        bi("Mark helpful (${faq.helpfulCount})", "تحديد كمفيد (${faq.helpfulCount})")
                                                    },
                                                    onClick = { appState.toggleFaqHelpful(faq.id) },
                                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Campus Support Contacts
                GlassContainer(title = bi("University support offices", "مكاتب الدعم الجامعي")) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.data.departmentContacts.take(3).forEach { contact ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = bi(contact.departmentEn, contact.departmentAr),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = "${contact.email} · ${contact.phone}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = bi(contact.officeHoursEn, contact.officeHoursAr),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = glass.textSecondary
                                )
                            }
                            HorizontalDivider(color = glass.borderSubtle)
                        }
                        GlassButton(
                            text = bi("Open campus IT support", "فتح مركز الدعم الفني"),
                            onClick = onOpenSupport,
                            prominent = true,
                            modifier = Modifier.fillMaxWidth(),
                            leadingIcon = {
                                Icon(
                                    Icons.Default.SupportAgent,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        )
                    }
                }

                // Accessibility & Governance note
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
                ) {
                    Text(
                        text = bi("Accessibility and privacy commitment", "التزام إتاحة الوصول والخصوصية"),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = bi(
                            "SGU adheres to WCAG 2.2 AA contrast in Light and Dark themes, supports 200% dynamic font scaling, full Arabic right-to-left mirroring, and strict role-based data protection.",
                            "تلتزم بوابة SGU بمعيار التباين WCAG 2.2 AA في الوضعين الفاتح والداكن وتدعم تكبير الخط حتى ٢٠٠٪ واللغة العربية الكاملة وحماية البيانات القائمة على الأدوار."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
