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

/**
 * Module C – Security Settings Screen (Change Password + Two-Factor Authentication).
 */
@Composable
fun SecuritySettingsScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: SecurityViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenActiveSessions: () -> Unit = { appState.navigateTo(SguRoute.ActiveSessions) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val glass = SguSurfaceTheme.colors

    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }
    var passwordUpdated by remember { mutableStateOf(false) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        profileViewModel.clearBanner()
        onDispose { profileViewModel.clearBanner() }
    }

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

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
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
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val secBanner = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!secBanner.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = secBanner,
                        isError = profileUiState.isBannerError,
                        isSuccess = !profileUiState.isBannerError
                    )
                }
                // Security posture banner
                val extended = SguTheme.extendedColors
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = if (user.twoFactorEnabled) extended.success else extended.warning
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = RectangleShape,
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
                                status = if (user.twoFactorEnabled) SguStatus.Approved else SguStatus.Pending,
                                label = if (user.twoFactorEnabled) {
                                    bi("Account protected", "الحساب محمي")
                                } else {
                                    bi("Recommended: enable 2FA", "يُنصح بتفعيل التحقق بخطوتين")
                                }
                            )
                            Text(
                                text = if (user.twoFactorEnabled) {
                                    bi(
                                        "Two-factor verification protects your SGU account across ${profileUiState.activeSessions.size} active sessions.",
                                        "يحمي التحقق بخطوتين حسابك الجامعي عبر ${profileUiState.activeSessions.size} جلسات نشطة."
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
                var twoFaOtpCode by remember { mutableStateOf("") }
                var showDisable2FaDialog by remember { mutableStateOf(false) }
                var disable2FaPassword by remember { mutableStateOf("") }
                val pending2FaSetup = profileUiState.pendingTwoFactorSetup

                pending2FaSetup?.let { setup ->
                    SguConfirmDialog(
                        title = bi("Verify 2FA Setup", "تأكيد تفعيل التحقق بخطوتين"),
                        message = bi(
                            "Add this authenticator key to your TOTP app, then enter the 6-digit verification code:",
                            "أضف مفتاح المصادقة التالي إلى تطبيق المصادقة، ثم أدخل الرمز المكوّن من ٦ أرقام:"
                        ),
                        confirmLabel = bi("Verify & Enable", "تحقق وتفعيل"),
                        confirmEnabled = twoFaOtpCode.trim().length == 6 && !profileUiState.isMutatingSecurityOrAccount,
                        onConfirm = {
                            val code = twoFaOtpCode.trim()
                            profileViewModel.confirmTwoFactorSetup(code) { ok ->
                                if (ok) {
                                    twoFaOtpCode = ""
                                }
                            }
                        },
                        onDismiss = {
                            profileViewModel.dismissTwoFactorSetup()
                            twoFaOtpCode = ""
                        }
                    ) {
                        setup.secret.takeIf { it.isNotBlank() }?.let { sec ->
                            SguTagChip(text = sec)
                        }
                        com.sgu.app.ui.components.inputs.SguTextField(
                            value = twoFaOtpCode,
                            onValueChange = { twoFaOtpCode = it.filter(Char::isDigit).take(6) },
                            label = bi("6-digit code", "رمز التحقق (٦ أرقام)"),
                            placeholder = "123456"
                        )
                    }
                }

                if (showDisable2FaDialog) {
                    SguConfirmDialog(
                        title = bi("Disable two-factor verification?", "تعطيل التحقق بخطوتين؟"),
                        message = bi(
                            "Enter your current password to disable 2FA on your account.",
                            "أدخل كلمة المرور الحالية لتعطيل التحقق بخطوتين."
                        ),
                        confirmLabel = bi("Disable 2FA", "تعطيل"),
                        confirmEnabled = disable2FaPassword.isNotBlank(),
                        isDestructive = true,
                        onConfirm = {
                            val pw = disable2FaPassword
                            profileViewModel.disableTwoFactor(pw) { ok ->
                                if (ok) {
                                    showDisable2FaDialog = false
                                    disable2FaPassword = ""
                                }
                            }
                        },
                        onDismiss = {
                            showDisable2FaDialog = false
                            disable2FaPassword = ""
                        }
                    ) {
                        SguPasswordField(
                            value = disable2FaPassword,
                            onValueChange = { disable2FaPassword = it },
                            label = bi("Current password", "كلمة المرور الحالية"),
                            placeholder = bi("Enter current password", "أدخل كلمة المرور الحالية"),
                            showLabel = bi("Show", "إظهار"),
                            hideLabel = bi("Hide", "إخفاء")
                        )
                    }
                }

                SguSettingsGroupCard {
                    SguSwitchRow(
                        title = bi("Two-factor verification (2FA)", "التحقق بخطوتين (2FA)"),
                        subtitle = bi(
                            "Require a 6-digit verification code sent to your SGU email or authenticator app when signing in on a new device.",
                            "طلب رمز تحقق من ٦ أرقام يُرسل إلى بريدك الجامعي أو تطبيق المصادقة عند الدخول من جهاز جديد."
                        ),
                        icon = Icons.Default.VerifiedUser,
                        checked = user.twoFactorEnabled,
                        onCheckedChange = { enable ->
                            if (enable) {
                                profileViewModel.initiateTwoFactorSetup()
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
                SguSectionContainer(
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

                    SguPasswordField(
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

                    SguPasswordField(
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

                    SguPasswordField(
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

                    val isSecurityBusy = profileUiState.isChangingPassword || profileUiState.isMutatingSecurityOrAccount
                    SguActionButton(
                        text = if (isSecurityBusy) bi("Updating...", "جاري التحديث...") else bi("Update password", "تحديث كلمة المرور"),
                        onClick = {
                            attempted = true
                            if (
                                currentPassword.length >= 4 &&
                                newPassword.length >= 8 &&
                                newPassword != currentPassword &&
                                confirmPassword == newPassword
                            ) {
                                profileViewModel.changePassword(currentPassword, newPassword) { ok ->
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
                        enabled = !isSecurityBusy,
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
                SguSettingsGroupCard {
                    SguSettingsRow(
                        icon = Icons.Default.Devices,
                        title = bi("Manage active sessions", "إدارة الجلسات النشطة"),
                        subtitle = bi(
                            "Inspect devices and sign out sessions you don't recognize",
                            "مراجعة الأجهزة وإنهاء أي جلسة غير معروفة"
                        ),
                        trailingText = profileUiState.activeSessions.size.toString(),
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
