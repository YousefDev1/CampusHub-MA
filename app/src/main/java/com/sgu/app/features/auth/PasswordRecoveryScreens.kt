package com.sgu.app.features.auth

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguTextButton
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.inputs.SguPasswordField
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguBackdropVariant
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.logout
import com.sgu.app.state.restoreSession

/**
 * Module A – Screen 5: Forgot Password Screen.
 * Validates the university email inline inside a frosted SGU glass card.
 */
@Composable
fun ForgotPasswordScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
) {
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    var email by remember { mutableStateOf(authUiState.pendingResetEmail) }
    var touched by remember { mutableStateOf(false) }
    var submitFailed by remember { mutableStateOf(false) }

    val emailError = when {
        !touched && !submitFailed -> null
        email.isBlank() -> bi(
            "Enter your SGU email address to receive a code.",
            "أدخل بريدك الجامعي لاستلام رمز التحقق.",
        )
        !email.contains("@") -> bi(
            "Enter a complete email address such as name@sgu.edu.eg.",
            "أدخل بريداً إلكترونياً كاملاً مثل name@sgu.edu.eg.",
        )
        else -> null
    }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Forgot password", "نسيت كلمة المرور"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RectangleShape,
                    color = surfaceColors.iconAccent.copy(alpha = 0.10f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LockReset,
                            contentDescription = null,
                            tint = surfaceColors.iconAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Reset your SGU password", "إعادة تعيين كلمة مرور حساب SGU"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = surfaceColors.textPrimary,
                    )
                    Text(
                        text = bi(
                            "Enter the university email linked to your account. A 6-digit verification code will be sent to your inbox.",
                            "أدخل البريد الجامعي المرتبط بحسابك وسيُرسل رمز تحقق مكون من ٦ أرقام إلى بريدك.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary,
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                ) {
                    SguTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            touched = true
                            submitFailed = false
                            authViewModel.clearAuthError()
                        },
                        label = bi("University email", "البريد الجامعي"),
                        placeholder = bi("Enter your university email", "أدخل بريدك الجامعي"),
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done,
                        ),
                    )

                    if (!authUiState.authError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        InlineFeedbackBanner(
                            message = authUiState.authError!!,
                            isError = true,
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    SguActionButton(
                        text = if (authUiState.isLoading) {
                            bi("Sending...", "جاري الإرسال...")
                        } else {
                            bi("Send verification code", "إرسال رمز التحقق")
                        },
                        onClick = {
                            touched = true
                            if (email.contains("@")) {
                                authViewModel.requestPasswordReset(email) {
                                    appState.navigateTo(SguRoute.OtpVerification)
                                }
                            } else {
                                submitFailed = true
                            }
                        },
                        enabled = !authUiState.isLoading,
                        prominent = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/**
 * Module A – Screen 6: Email Verification & 6-Digit OTP Screen.
 * High-contrast frosted OTP cells with explicit input borders & WCAG AA text tokens,
 * preserving LTR numeral order even inside Arabic RTL layout.
 */
@Composable
fun OtpVerificationScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    isEmailVerification: Boolean = false,
    authViewModel: AuthViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
    onVerified: (() -> Unit)? = null,
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    val targetEmail = authUiState.pendingResetEmail.ifBlank { uiState.currentUser.email }
    var otpCode by remember { mutableStateOf("") }
    var errorMessageEn by remember { mutableStateOf<String?>(null) }
    var errorMessageAr by remember { mutableStateOf<String?>(null) }
    var resentMessage by remember { mutableStateOf(false) }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = if (isEmailVerification) {
                        bi("Verify university email", "تأكيد البريد الجامعي")
                    } else {
                        bi("Enter verification code", "أدخل رمز التحقق")
                    },
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RectangleShape,
                    color = surfaceColors.iconAccent.copy(alpha = 0.10f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = null,
                            tint = surfaceColors.iconAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Check your SGU inbox", "تحقق من بريدك الجامعي"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = surfaceColors.textPrimary,
                    )
                    Text(
                        text = bi(
                            "Enter the 6-digit code sent to $targetEmail.",
                            "أدخل الرمز المكون من ٦ أرقام المرسل إلى $targetEmail.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary,
                    )
                }

                if (resentMessage) {
                    InlineFeedbackBanner(
                        message = bi(
                            "A new 6-digit code was sent to $targetEmail.",
                            "تم إرسال رمز تحقق جديد إلى $targetEmail.",
                        ),
                        isSuccess = true,
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                ) {
                    Text(
                        text = bi("6-digit verification code", "رمز التحقق المكون من ٦ أرقام"),
                        style = MaterialTheme.typography.labelLarge,
                        color = surfaceColors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val displayedError = errorMessageEn?.let { bi(it, errorMessageAr ?: it) }
                        ?: authUiState.authError

                    // Digits always stay left-to-right even in Arabic RTL
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BasicTextField(
                            value = otpCode,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                otpCode = digits
                                errorMessageEn = null
                                errorMessageAr = null
                                authViewModel.clearAuthError()
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done,
                            ),
                            decorationBox = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    repeat(6) { index ->
                                        val char = otpCode.getOrNull(index)?.toString() ?: ""
                                        val focused = index == otpCode.length || (otpCode.length == 6 && index == 5)
                                        val cellBg = when {
                                            displayedError != null -> MaterialTheme.colorScheme.errorContainer
                                            char.isNotEmpty() || focused -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                        val digitColor = when {
                                            displayedError != null -> MaterialTheme.colorScheme.onErrorContainer
                                            char.isNotEmpty() || focused -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> surfaceColors.textSecondary
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 56.dp)
                                                .background(
                                                    color = cellBg,
                                                    shape = SguSurfaceShapes.control,
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = char.ifEmpty { "•" },
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum",
                                                ),
                                                color = digitColor,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (!displayedError.isNullOrBlank()) {
                        InlineFeedbackBanner(
                            message = displayedError,
                            isError = true,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    SguActionButton(
                        text = if (authUiState.isLoading) {
                            bi("Verifying...", "جاري التحقق...")
                        } else {
                            bi("Verify code", "تأكيد الرمز")
                        },
                        onClick = {
                            if (otpCode.length < 6) {
                                errorMessageEn = "Enter all 6 digits from your university email."
                                errorMessageAr = "أدخل الأرقام الستة كاملة من بريدك الجامعي."
                            } else {
                                authViewModel.verifyOtp(otpCode) {
                                    if (onVerified != null) {
                                        onVerified()
                                    } else if (isEmailVerification) {
                                        appState.navigateTo(SguRoute.AccountPending)
                                    } else {
                                        appState.navigateTo(SguRoute.ResetPassword)
                                    }
                                }
                            }
                        },
                        enabled = !authUiState.isLoading,
                        prominent = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SguTextButton(
                            text = bi("Resend code", "إعادة إرسال الرمز"),
                            onClick = {
                                if (targetEmail.isNotBlank()) {
                                    authViewModel.requestPasswordReset(targetEmail) {
                                        resentMessage = true
                                    }
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Module A – Screen 7: Reset Password Screen.
 * Enforces dynamic strength validation inside a frosted glass container.
 */
@Composable
fun ResetPasswordScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
) {
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }

    val hasMinLength = newPassword.length >= 8
    val hasNumber = newPassword.any { it.isDigit() }
    val hasUpper = newPassword.any { it.isUpperCase() }
    val matches = newPassword.isNotEmpty() && newPassword == confirmPassword

    val passwordError = if (attempted && newPassword.length < 8) {
        bi("Choose a password with at least 8 characters.", "اختر كلمة مرور من ٨ أحرف على الأقل.")
    } else null

    val confirmError = if ((attempted || confirmPassword.isNotEmpty()) && confirmPassword != newPassword) {
        bi("Passwords do not match. Re-enter your new password.", "كلمتا المرور غير متطابقتين. أعد إدخال كلمة المرور الجديدة.")
    } else null

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Create new password", "إنشاء كلمة مرور جديدة"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = RectangleShape,
                    color = surfaceColors.iconAccent.copy(alpha = 0.10f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = surfaceColors.iconAccent,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Set a new password", "تعيين كلمة مرور جديدة"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = surfaceColors.textPrimary,
                    )
                    Text(
                        text = bi(
                            "Choose a strong password you don't use on other services.",
                            "اختر كلمة مرور قوية لا تستخدمها في خدمات أخرى.",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary,
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                ) {
                    SguPasswordField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            authViewModel.clearAuthError()
                        },
                        label = bi("New password", "كلمة المرور الجديدة"),
                        placeholder = bi("Enter new password", "أدخل كلمة المرور الجديدة"),
                        errorText = passwordError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء"),
                    )

                    if (newPassword.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        PasswordStrengthMeter(password = newPassword)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SguPasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = bi("Confirm new password", "تأكيد كلمة المرور الجديدة"),
                        placeholder = bi("Re-enter new password", "أعد إدخال كلمة المرور الجديدة"),
                        errorText = confirmError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء"),
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PasswordCriterionRow(
                            met = hasMinLength,
                            text = bi("At least 8 characters", "٨ أحرف على الأقل"),
                        )
                        PasswordCriterionRow(
                            met = hasUpper,
                            text = bi("Includes an uppercase letter", "تحتوي على حرف كبير"),
                        )
                        PasswordCriterionRow(
                            met = hasNumber,
                            text = bi("Includes at least one number", "تحتوي على رقم واحد على الأقل"),
                        )
                        PasswordCriterionRow(
                            met = matches,
                            text = bi("Both password fields match", "تطابق حقلي كلمة المرور"),
                        )
                    }

                    if (!authUiState.authError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        InlineFeedbackBanner(
                            message = authUiState.authError!!,
                            isError = true,
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    SguActionButton(
                        text = if (authUiState.isLoading) {
                            bi("Updating...", "جاري التحديث...")
                        } else {
                            bi("Update password", "تحديث كلمة المرور")
                        },
                        onClick = {
                            attempted = true
                            if (newPassword.length >= 8 && newPassword == confirmPassword) {
                                authViewModel.resetPassword(newPassword) {
                                    appState.navigateTo(SguRoute.Login)
                                }
                            }
                        },
                        enabled = !authUiState.isLoading,
                        prominent = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
internal fun PasswordCriterionRow(
    met: Boolean,
    text: String,
) {
    val extended = SguTheme.extendedColors
    val tint = if (met) extended.success else SguSurfaceTheme.colors.textSecondary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint,
        )
    }
}

/**
 * Module A – Screen 8: Account Pending Approval Screen.
 * Displays real account status from [uiState.currentUser] and lets the user re-check verification.
 */
@Composable
fun AccountPendingScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBackToSignIn: () -> Unit = { appState.logout() },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    val user = uiState.currentUser
    val registeredEmail = user.email.trim()
    val bannerMsg = if (uiState.isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Account verification", "التحقق من الحساب"),
                    onBack = onBackToSignIn,
                    backContentDescription = bi("Return to sign in", "العودة لتسجيل الدخول"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (!bannerMsg.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = bannerMsg,
                        isError = uiState.isBannerError,
                        isSuccess = !uiState.isBannerError,
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = SguTheme.extendedColors.warning,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = RectangleShape,
                            color = SguTheme.extendedColors.warningContainer,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = SguTheme.extendedColors.warning,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatusBadge(
                                status = SguStatus.Pending,
                                label = bi("Pending registrar review", "بانتظار مراجعة التسجيل"),
                            )
                            Text(
                                text = bi("Your university account is under review", "حسابك الجامعي قيد المراجعة"),
                                style = MaterialTheme.typography.titleMedium,
                                color = surfaceColors.textPrimary,
                            )
                        }
                    }
                }

                SguSectionContainer(title = bi("Account details", "بيانات الحساب")) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (user.displayName(uiState.isArabic).isNotBlank()) {
                            Text(
                                text = user.displayName(uiState.isArabic),
                                style = MaterialTheme.typography.titleSmall,
                                color = surfaceColors.textPrimary,
                            )
                        }
                        Text(
                            text = if (registeredEmail.isNotBlank()) {
                                registeredEmail
                            } else {
                                bi("Registered university email", "البريد الجامعي المسجل")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = surfaceColors.textSecondary,
                        )
                        if (user.universityId.isNotBlank()) {
                            Text(
                                text = bi(
                                    "University ID: ${user.universityId}",
                                    "الرقم الجامعي: ${user.universityId}",
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = surfaceColors.textSecondary,
                            )
                        }
                        Text(
                            text = bi(
                                "SGU administration will activate your account once your enrollment or staff credentials are verified.",
                                "سيقوم مسؤول النظام بتفعيل حسابك فور التحقق من بيانات القيد أو الوظيفة الجامعية.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = surfaceColors.textSecondary,
                        )
                    }
                }

                SguActionButton(
                    text = bi("Check verification status", "تحديث حالة التحقق"),
                    onClick = { appState.restoreSession() },
                    prominent = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                SguTextButton(
                    text = bi("Return to sign in", "العودة لتسجيل الدخول"),
                    onClick = onBackToSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp),
                )
            }
        }
    }
}

/**
 * Module A – Screen 9: Role Overview Screen.
 * Explains the 7 SGU role workspaces assigned upon sign-in.
 */
@Composable
fun RoleSelectionScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors

    val academicRoles = listOf(
        UserRole.STUDENT,
        UserRole.TEACHING_ASSISTANT,
        UserRole.STAFF_DEPT_HEAD,
    )
    val administrationRoles = listOf(
        UserRole.ADMIN,
        UserRole.STAFF_STUDENT_AFFAIRS,
        UserRole.STAFF_ACADEMIC_AFFAIRS,
        UserRole.STAFF_SUPPORT,
        UserRole.STAFF_FINANCE,
        UserRole.STAFF_GENERAL,
    )

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("SGU role workspaces", "مساحات عمل جامعة SGU"),
                    subtitle = bi("7 role-tailored SGU workspaces", "٧ مساحات عمل مخصصة لأدوار جامعة SGU"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
            bottomBar = {
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Thick,
                    shape = RectangleShape,
                    elevation = SguSurfaceElevation.floating,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        SguActionButton(
                            text = bi(
                                "Sign in to your account",
                                "تسجيل الدخول بحسابك",
                            ),
                            onClick = { appState.navigateTo(SguRoute.Login) },
                            prominent = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = bi(
                        "Your university account automatically opens the workspace, navigation bar, and permissions assigned to your SGU role.",
                        "يفتح حسابك الجامعي تلقائياً مساحة العمل وشريط التنقل والصلاحيات المخصصة لدورك في الجامعة.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = surfaceColors.textSecondary,
                )

                Text(
                    text = bi("Academic roles", "الأدوار الأكاديمية"),
                    style = MaterialTheme.typography.titleMedium,
                    color = surfaceColors.textPrimary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                academicRoles.forEach { role ->
                    RoleOverviewCard(
                        role = role,
                        isArabic = uiState.isArabic,
                    )
                }

                Text(
                    text = bi("Administration and campus services", "الإدارة والخدمات الجامعية"),
                    style = MaterialTheme.typography.titleMedium,
                    color = surfaceColors.textPrimary,
                    modifier = Modifier.padding(top = 8.dp),
                )
                administrationRoles.forEach { role ->
                    RoleOverviewCard(
                        role = role,
                        isArabic = uiState.isArabic,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RoleOverviewCard(
    role: UserRole,
    isArabic: Boolean,
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp),
        tone = SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.card,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = SguSurfaceShapes.iconContainer,
                color = surfaceColors.iconAccent.copy(alpha = 0.10f),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = roleIcon(role),
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = role.displayName(isArabic),
                    style = MaterialTheme.typography.titleMedium,
                    color = surfaceColors.textPrimary,
                )
                Text(
                    text = roleSummary(role, isArabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = surfaceColors.textSecondary,
                )
            }
        }
    }
}
