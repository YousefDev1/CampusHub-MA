package com.example.sgumobile.ui.screens.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPasswordField
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTextButton
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTimeline
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.components.TimelineItemData
import com.example.sgumobile.ui.components.TimelineStepState
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi

/**
 * Module A – Screen 5: Forgot Password Screen.
 * Validates the university email inline inside a frosted SGU glass card.
 */
@Composable
fun ForgotPasswordScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    var email by remember { mutableStateOf(uiState.pendingResetEmail) }
    var touched by remember { mutableStateOf(false) }
    var submitFailed by remember { mutableStateOf(false) }

    val emailError = when {
        !touched && !submitFailed -> null
        email.isBlank() -> bi(
            "Enter your SGU email address to receive a code.",
            "أدخل بريدك الجامعي لاستلام رمز التحقق."
        )
        !email.contains("@") -> bi(
            "Enter a complete email address such as name@sgu.edu.eg.",
            "أدخل بريداً إلكترونياً كاملاً مثل name@sgu.edu.eg."
        )
        else -> null
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Forgot password", "نسيت كلمة المرور"),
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.LockReset,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Reset your SGU password", "إعادة تعيين كلمة مرور حساب SGU"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = bi(
                            "Enter the university email linked to your account. A 6-digit verification code will be sent to your inbox.",
                            "أدخل البريد الجامعي المرتبط بحسابك وسيُرسل رمز تحقق مكون من ٦ أرقام إلى بريدك."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick
                ) {
                    CampusTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            touched = true
                            submitFailed = false
                        },
                        label = bi("University email", "البريد الجامعي"),
                        placeholder = "yousef.mansour@sgu.edu.eg",
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Done
                        )
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    GlassButton(
                        text = bi("Send verification code", "إرسال رمز التحقق"),
                        onClick = {
                            touched = true
                            val ok = appState.requestPasswordReset(email)
                            submitFailed = !ok
                        },
                        prominent = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                CampusTextButton(
                    text = bi("Use demo email (yousef.mansour@sgu.edu.eg)", "استخدام البريد التجريبي"),
                    onClick = {
                        email = "yousef.mansour@sgu.edu.eg"
                        touched = true
                        submitFailed = false
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

/**
 * Module A – Screen 6: Email Verification & 6-Digit OTP Screen.
 * High-contrast frosted OTP cells with explicit input borders & WCAG AA text tokens,
 * preserving LTR numeral order even inside Arabic RTL layout (right-to-left.md).
 */
@Composable
fun OtpVerificationScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    isEmailVerification: Boolean = false,
    onBack: () -> Unit = { appState.navigateBack() },
    onVerified: (() -> Unit)? = null
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    val targetEmail = uiState.pendingResetEmail.ifBlank { uiState.currentUser.email }
    var otpCode by remember { mutableStateOf("") }
    var errorMessageEn by remember { mutableStateOf<String?>(null) }
    var errorMessageAr by remember { mutableStateOf<String?>(null) }
    var resentMessage by remember { mutableStateOf(false) }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = if (isEmailVerification) {
                        bi("Verify university email", "تأكيد البريد الجامعي")
                    } else {
                        bi("Enter verification code", "أدخل رمز التحقق")
                    },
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.MarkEmailRead,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Check your SGU inbox", "تحقق من بريدك الجامعي"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = bi(
                            "Enter the 6-digit code sent to $targetEmail.",
                            "أدخل الرمز المكون من ٦ أرقام المرسل إلى $targetEmail."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }

                if (resentMessage) {
                    InlineFeedbackBanner(
                        message = bi(
                            "A new 6-digit code was sent to $targetEmail.",
                            "تم إرسال رمز تحقق جديد إلى $targetEmail."
                        ),
                        isSuccess = true
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick
                ) {
                    Text(
                        text = bi("6-digit verification code", "رمز التحقق المكون من ٦ أرقام"),
                        style = MaterialTheme.typography.labelLarge,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Digits always stay left-to-right even in Arabic RTL (right-to-left.md)
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        BasicTextField(
                            value = otpCode,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                otpCode = digits
                                errorMessageEn = null
                                errorMessageAr = null
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.NumberPassword,
                                imeAction = ImeAction.Done
                            ),
                            decorationBox = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    repeat(6) { index ->
                                        val char = otpCode.getOrNull(index)?.toString() ?: ""
                                        val focused = index == otpCode.length || (otpCode.length == 6 && index == 5)
                                        val cellBg = if (char.isNotEmpty()) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            glass.inputFill
                                        }
                                        val cellBorderColor = when {
                                            errorMessageEn != null -> MaterialTheme.colorScheme.error
                                            focused -> glass.inputBorderFocused
                                            else -> glass.inputBorder
                                        }
                                        val digitColor = if (char.isNotEmpty()) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            glass.textSecondary
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .defaultMinSize(minHeight = 56.dp)
                                                .background(
                                                    color = cellBg,
                                                    shape = GlassShapes.control
                                                )
                                                .border(
                                                    width = if (focused || errorMessageEn != null) 2.dp else 1.dp,
                                                    color = cellBorderColor,
                                                    shape = GlassShapes.control
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = char.ifEmpty { "•" },
                                                style = MaterialTheme.typography.headlineSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = digitColor,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (errorMessageEn != null) {
                        InlineFeedbackBanner(
                            message = bi(errorMessageEn!!, errorMessageAr!!),
                            isError = true
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    GlassButton(
                        text = bi("Verify code", "تأكيد الرمز"),
                        onClick = {
                            if (otpCode.length < 6) {
                                errorMessageEn = "Enter all 6 digits from your university email."
                                errorMessageAr = "أدخل الأرقام الستة كاملة من بريدك الجامعي."
                            } else if (isEmailVerification) {
                                if (onVerified != null) {
                                    onVerified()
                                } else {
                                    appState.navigateTo(CampusRoute.AccountPending)
                                }
                            } else {
                                val ok = appState.verifyOtp(otpCode)
                                if (ok) {
                                    onVerified?.invoke()
                                } else {
                                    errorMessageEn = "That code could not be verified. Request a new code and try again."
                                    errorMessageAr = "تعذر التحقق من الرمز. اطلب رمزاً جديداً وحاول مرة أخرى."
                                }
                            }
                        },
                        prominent = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CampusTextButton(
                            text = bi("Resend code", "إعادة إرسال الرمز"),
                            onClick = { resentMessage = true },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        )
                        CampusTextButton(
                            text = bi("Fill demo code", "تعبئة رمز تجريبي"),
                            onClick = {
                                otpCode = "482910"
                                errorMessageEn = null
                                errorMessageAr = null
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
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
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val glass = GlassTheme.colors
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var attempted by remember { mutableStateOf(false) }

    val hasMinLength = newPassword.length >= 8
    val hasNumber = newPassword.any { it.isDigit() }
    val hasUpper = newPassword.any { it.isUpperCase() }
    val matches = newPassword.isNotEmpty() && newPassword == confirmPassword

    val passwordError = if (attempted && newPassword.length < 6) {
        bi("Choose a password with at least 6 characters (8+ recommended).", "اختر كلمة مرور من ٦ أحرف على الأقل (يُفضل ٨ فأكثر).")
    } else null

    val confirmError = if ((attempted || confirmPassword.isNotEmpty()) && confirmPassword != newPassword) {
        bi("Passwords do not match. Re-enter your new password.", "كلمتا المرور غير متطابقتين. أعد إدخال كلمة المرور الجديدة.")
    } else null

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Create new password", "إنشاء كلمة مرور جديدة"),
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    modifier = Modifier.size(60.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Set a new password", "تعيين كلمة مرور جديدة"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = bi(
                            "Choose a strong password you don't use on other services.",
                            "اختر كلمة مرور قوية لا تستخدمها في خدمات أخرى."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick
                ) {
                    CampusPasswordField(
                        value = newPassword,
                        onValueChange = { newPassword = it },
                        label = bi("New password", "كلمة المرور الجديدة"),
                        placeholder = bi("Enter new password", "أدخل كلمة المرور الجديدة"),
                        errorText = passwordError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )

                    if (newPassword.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        PasswordStrengthMeter(password = newPassword)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    CampusPasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = bi("Confirm new password", "تأكيد كلمة المرور الجديدة"),
                        placeholder = bi("Re-enter new password", "أعد إدخال كلمة المرور الجديدة"),
                        errorText = confirmError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        PasswordCriterionRow(
                            met = hasMinLength,
                            text = bi("At least 8 characters", "٨ أحرف على الأقل")
                        )
                        PasswordCriterionRow(
                            met = hasUpper,
                            text = bi("Includes an uppercase letter", "تحتوي على حرف كبير")
                        )
                        PasswordCriterionRow(
                            met = hasNumber,
                            text = bi("Includes at least one number", "تحتوي على رقم واحد على الأقل")
                        )
                        PasswordCriterionRow(
                            met = matches,
                            text = bi("Both password fields match", "تطابق حقلي كلمة المرور")
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    GlassButton(
                        text = bi("Update password", "تحديث كلمة المرور"),
                        onClick = {
                            attempted = true
                            if (newPassword.length >= 6 && newPassword == confirmPassword) {
                                appState.resetPassword(newPassword)
                            }
                        },
                        prominent = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
internal fun PasswordCriterionRow(
    met: Boolean,
    text: String
) {
    val extended = CampusTheme.extendedColors
    val tint = if (met) extended.success else GlassTheme.colors.textSecondary
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (met) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint
        )
    }
}

/**
 * Module A – Screen 8: Account Pending Approval Screen.
 * Transparent institutional verification timeline rendered in frosted SGU glass cards.
 */
@Composable
fun AccountPendingScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBackToSignIn: () -> Unit = { appState.logout() },
    onSwitchToDemo: () -> Unit = { appState.loginAsRole(UserRole.STUDENT) }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    var refreshedNotice by remember { mutableStateOf(false) }

    val steps = listOf(
        TimelineItemData(
            title = bi("Account request submitted", "تم تقديم طلب إنشاء الحساب"),
            subtitle = bi("University email and affiliation recorded.", "تم تسجيل البريد الجامعي والانتماء الأكاديمي."),
            timestamp = bi("Completed", "مكتمل"),
            state = TimelineStepState.Completed
        ),
        TimelineItemData(
            title = bi("University email verified", "تم التحقق من البريد الجامعي"),
            subtitle = bi(
                uiState.pendingResetEmail.ifBlank { "student@sgu.edu.eg" },
                uiState.pendingResetEmail.ifBlank { "student@sgu.edu.eg" }
            ),
            timestamp = bi("Completed", "مكتمل"),
            state = TimelineStepState.Completed
        ),
        TimelineItemData(
            title = bi("Registrar ID verification", "مراجعة الرقم الجامعي بالتسجيل"),
            subtitle = bi(
                "Student Affairs is verifying your SGU enrollment record. Typically completed within 24 hours.",
                "تقوم إدارة شؤون الطلاب بمراجعة سجل قيدك الجامعي. يكتمل التحقق عادة خلال ٢٤ ساعة."
            ),
            timestamp = bi("In progress", "قيد المراجعة"),
            actor = bi("Student Affairs Directorate", "إدارة شؤون الطلاب"),
            state = TimelineStepState.Current
        ),
        TimelineItemData(
            title = bi("SGU access activated", "تفعيل الدخول إلى بوابة SGU"),
            subtitle = bi("You will receive an email confirmation once approved.", "ستصلك رسالة تأكيد فور الاعتماد."),
            state = TimelineStepState.Upcoming
        )
    )

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Account verification", "التحقق من الحساب"),
                    onBack = onBackToSignIn,
                    backContentDescription = bi("Return to sign in", "العودة لتسجيل الدخول")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero,
                    accentGlow = CampusTheme.extendedColors.warning
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(52.dp),
                            shape = CircleShape,
                            color = CampusTheme.extendedColors.warningContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.HourglassTop,
                                    contentDescription = null,
                                    tint = CampusTheme.extendedColors.warning,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusBadge(
                                status = CampusStatus.Pending,
                                label = bi("Pending registrar review", "بانتظار مراجعة التسجيل")
                            )
                            Text(
                                text = bi("Your university account is under review", "حسابك الجامعي قيد المراجعة"),
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary
                            )
                        }
                    }
                }

                if (refreshedNotice) {
                    InlineFeedbackBanner(
                        message = bi(
                            "Status checked just now — your request is in the Student Affairs queue.",
                            "تم فحص الحالة الآن — طلبك في قائمة مراجعة شؤون الطلاب."
                        )
                    )
                }

                GlassContainer(title = bi("Verification progress", "مراحل التحقق")) {
                    CampusTimeline(items = steps)
                }

                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = bi("Need urgent activation?", "هل تحتاج تفعيلاً عاجلاً؟"),
                        style = MaterialTheme.typography.titleSmall,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = bi(
                            "Visit Student Services Building, Window 3 (Sun–Thu, 8:30 AM – 2:30 PM) or email student.affairs@sgu.edu.eg.",
                            "تفضل بزيارة مبنى خدمات الطلاب، شباك ٣ (الأحد–الخميس، ٨:٣٠ ص – ٢:٣٠ م) أو راسل student.affairs@sgu.edu.eg."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textSecondary
                    )
                }

                GlassButton(
                    text = bi("Check verification status", "تحديث حالة التحقق"),
                    onClick = { refreshedNotice = true },
                    prominent = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )

                CampusOutlinedButton(
                    text = bi("Explore demo student account", "استكشاف حساب طالب تجريبي"),
                    onClick = onSwitchToDemo,
                    modifier = Modifier.fillMaxWidth()
                )

                CampusTextButton(
                    text = bi("Return to sign in", "العودة لتسجيل الدخول"),
                    onClick = onBackToSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}

/**
 * Module A – Screen 9: Role Selection Screen.
 * Lets users compare and enter any of the 7 SGU roles with frosted glass selection cards.
 */
@Composable
fun RoleSelectionScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
    var selectedRole by remember(uiState.currentUser.role) { mutableStateOf(uiState.currentUser.role) }

    val academicRoles = listOf(
        UserRole.STUDENT,
        UserRole.TEACHING_ASSISTANT,
        UserRole.STAFF_DEPT_HEAD
    )
    val administrationRoles = listOf(
        UserRole.ADMIN,
        UserRole.STAFF_STUDENT_AFFAIRS,
        UserRole.STAFF_ACADEMIC_AFFAIRS,
        UserRole.STAFF_SUPPORT
    )

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Choose your role", "اختر دورك الجامعي"),
                    subtitle = bi("7 role-tailored SGU workspaces", "٧ مساحات عمل مخصصة لأدوار جامعة SGU"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            },
            bottomBar = {
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Thick,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    elevation = GlassElevation.floating
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        GlassButton(
                            text = bi(
                                "Continue as ${selectedRole.displayNameEn}",
                                "المتابعة بدور ${selectedRole.displayNameAr}"
                            ),
                            onClick = { appState.loginAsRole(selectedRole) },
                            prominent = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = bi(
                        "Each role opens a dedicated navigation bar, dashboard, and permission scope.",
                        "يفتح كل دور شريط تنقل ولوحة تحكم ونطاق صلاحيات مخصصاً لمهامه."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )

                Text(
                    text = bi("Academic roles", "الأدوار الأكاديمية"),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                academicRoles.forEach { role ->
                    val persona = uiState.data.users.firstOrNull { it.role == role }
                    RoleSelectionOptionCard(
                        role = role,
                        personaName = persona?.displayName(uiState.isArabic) ?: role.displayName(uiState.isArabic),
                        universityId = persona?.universityId ?: "",
                        selected = selectedRole == role,
                        onSelect = { selectedRole = role }
                    )
                }

                Text(
                    text = bi("Administration and campus services", "الإدارة والخدمات الجامعية"),
                    style = MaterialTheme.typography.titleMedium,
                    color = glass.textPrimary,
                    modifier = Modifier.padding(top = 8.dp)
                )
                administrationRoles.forEach { role ->
                    val persona = uiState.data.users.firstOrNull { it.role == role }
                    RoleSelectionOptionCard(
                        role = role,
                        personaName = persona?.displayName(uiState.isArabic) ?: role.displayName(uiState.isArabic),
                        universityId = persona?.universityId ?: "",
                        selected = selectedRole == role,
                        onSelect = { selectedRole = role }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RoleSelectionOptionCard(
    role: UserRole,
    personaName: String,
    universityId: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    val isArabic = CampusTheme.isArabic
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 72.dp)
            .then(
                if (selected) {
                    Modifier.border(
                        BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                        GlassShapes.card
                    )
                } else {
                    Modifier
                }
            ),
        onClick = onSelect,
        intensity = if (selected) GlassIntensity.Hero else GlassIntensity.Regular,
        shape = GlassShapes.card,
        accentGlow = if (selected) MaterialTheme.colorScheme.primary else null,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(44.dp),
                shape = GlassShapes.iconContainer,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = roleIcon(role),
                        contentDescription = null,
                        tint = if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = role.displayName(isArabic),
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    if (universityId.isNotBlank()) {
                        Text(
                            text = universityId,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Text(
                    text = personaName,
                    style = MaterialTheme.typography.labelMedium,
                    color = glass.textSecondary
                )
                Text(
                    text = roleSummary(role, isArabic),
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = if (selected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                contentDescription = if (selected) {
                    bi("Selected", "محدد")
                } else {
                    bi("Not selected", "غير محدد")
                },
                tint = if (selected) MaterialTheme.colorScheme.primary else glass.inputBorder
            )
        }
    }
}
