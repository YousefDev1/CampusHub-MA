package com.sgu.app.features.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguPasswordField
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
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
import com.sgu.app.state.SguAppState

/**
 * Module A – Screen 4: University Account Registration Screen.
 * Collects English & Arabic full name, University ID, Faculty & Department pickers,
 * University Email, Password with live strength meter, and Privacy/Terms consent,
 * framed over SGU frosted glass containers.
 */
@Composable
fun RegisterScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() },
    onRegistrationSubmitted: (String) -> Unit = { _ -> },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val surfaceColors = SguSurfaceTheme.colors
    val faculties = uiState.data.faculties
    val allDepartments = uiState.data.departments

    var fullNameEn by remember { mutableStateOf("") }
    var fullNameAr by remember { mutableStateOf("") }
    var universityId by remember { mutableStateOf("") }
    var selectedFacultyId by remember { mutableStateOf(faculties.firstOrNull()?.id) }
    val matchingDepartments = remember(selectedFacultyId, allDepartments) {
        allDepartments.filter { it.facultyId == selectedFacultyId }.ifEmpty { allDepartments }
    }
    var selectedDepartmentId by remember(selectedFacultyId) {
        mutableStateOf(matchingDepartments.firstOrNull()?.id)
    }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var acceptedTerms by remember { mutableStateOf(false) }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val selectedFaculty = remember(faculties, selectedFacultyId) {
        faculties.firstOrNull { it.id == selectedFacultyId }
    }
    val selectedDepartment = remember(matchingDepartments, selectedDepartmentId) {
        matchingDepartments.firstOrNull { it.id == selectedDepartmentId }
    }

    val nameEnError = if (attemptedSubmit && fullNameEn.trim().length < 3) {
        bi("Enter your full name in English (at least 3 letters).", "أدخل اسمك الكامل بالإنجليزية (٣ أحرف على الأقل).")
    } else null

    val nameArError = if (attemptedSubmit && fullNameAr.trim().length < 3) {
        bi("Enter your full name in Arabic.", "أدخل اسمك الكامل باللغة العربية.")
    } else null

    val idError = if (attemptedSubmit && universityId.trim().length < 6) {
        bi("Enter your university ID (at least 6 characters).", "أدخل رقمك الجامعي.")
    } else null

    val emailError = if (attemptedSubmit && (!email.contains("@") || !email.contains("."))) {
        bi("Enter a valid university email address.", "أدخل بريداً جامعياً صحيحاً.")
    } else null

    val passwordError = if (attemptedSubmit && password.length < 8) {
        bi("Choose a password with at least 8 characters.", "اختر كلمة مرور من ٨ أحرف على الأقل.")
    } else null

    val confirmError = if ((attemptedSubmit || confirmPassword.isNotEmpty()) && confirmPassword != password) {
        bi("Passwords do not match. Re-enter the same password.", "كلمتا المرور غير متطابقتين. أعد إدخال نفس كلمة المرور.")
    } else null

    val termsError = if (attemptedSubmit && !acceptedTerms) {
        bi("Confirm the SGU academic data & terms notice to continue.", "يرجى الموافقة على إشعار البيانات الأكاديمية والشروط للمتابعة.")
    } else null

    fun submitRegistration() {
        attemptedSubmit = true
        authViewModel.clearAuthError()
        val valid = fullNameEn.trim().length >= 3 &&
            fullNameAr.trim().length >= 3 &&
            universityId.trim().length >= 6 &&
            email.contains("@") && email.contains(".") &&
            password.length >= 8 &&
            confirmPassword == password &&
            acceptedTerms
        if (valid) {
            authViewModel.registerAccount(
                name = fullNameEn.trim(),
                email = email.trim(),
                password = password,
                universityId = universityId.trim(),
                facultyId = selectedFacultyId,
                departmentId = selectedDepartmentId,
                nameAr = fullNameAr.trim(),
                onResult = { ok ->
                    if (ok) onRegistrationSubmitted(email.trim())
                },
            )
        }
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
                    title = bi("Create university account", "إنشاء حساب جامعي"),
                    subtitle = bi("Step 1 of 2 · Academic details", "الخطوة ١ من ٢ · البيانات الأكاديمية"),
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
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = bi(
                        "Register with your official SGU student or faculty information. A 6-digit verification code will be sent to your university email.",
                        "سجّل باستخدام بياناتك الجامعية الرسمية في SGU. سيُرسل رمز تحقق من ٦ أرقام إلى بريدك الجامعي.",
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = surfaceColors.textSecondary,
                )

                SguSectionContainer(title = bi("Identity details", "بيانات الهوية")) {
                    SguTextField(
                        value = fullNameEn,
                        onValueChange = { fullNameEn = it },
                        label = bi("Full name (English)", "الاسم الكامل (بالإنجليزية)"),
                        placeholder = bi("Enter English full name", "أدخل الاسم بالإنجليزية"),
                        errorText = nameEnError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguTextField(
                        value = fullNameAr,
                        onValueChange = { fullNameAr = it },
                        label = bi("Full name (Arabic)", "الاسم الكامل (بالعربية)"),
                        placeholder = bi("Enter Arabic full name", "أدخل الاسم بالعربية"),
                        errorText = nameArError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguTextField(
                        value = universityId,
                        onValueChange = { input ->
                            if (input.length <= 12) universityId = input
                        },
                        label = bi("University ID", "الرقم الجامعي"),
                        placeholder = bi("Enter your university ID", "أدخل رقمك الجامعي"),
                        supportingText = bi("Printed on your SGU smart ID card.", "مطبوع على بطاقتك الجامعية الذكية."),
                        errorText = idError,
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                    )
                }

                SguSectionContainer(title = bi("Academic affiliation", "الانتماء الأكاديمي")) {
                    SguDropdownField(
                        label = bi("Faculty", "الكلية"),
                        options = faculties,
                        selectedOption = selectedFaculty,
                        onOptionSelected = { faculty ->
                            selectedFacultyId = faculty.id
                        },
                        optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) },
                        placeholder = bi("Choose your faculty", "اختر الكلية"),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguDropdownField(
                        label = bi("Department", "القسم"),
                        options = matchingDepartments,
                        selectedOption = selectedDepartment,
                        onOptionSelected = { dept ->
                            selectedDepartmentId = dept.id
                        },
                        optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) },
                        placeholder = bi("Choose your department", "اختر القسم"),
                    )
                }

                SguSectionContainer(title = bi("Credentials & security", "بيانات الدخول والأمان")) {
                    SguTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            authViewModel.clearAuthError()
                        },
                        label = bi("University email", "البريد الجامعي"),
                        placeholder = bi("Enter your university email", "أدخل بريدك الجامعي"),
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguPasswordField(
                        value = password,
                        onValueChange = {
                            password = it
                            authViewModel.clearAuthError()
                        },
                        label = bi("Password", "كلمة المرور"),
                        placeholder = bi("At least 8 characters", "٨ أحرف على الأقل"),
                        errorText = passwordError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء"),
                    )

                    if (password.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        PasswordStrengthMeter(password = password)
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    SguPasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = bi("Confirm password", "تأكيد كلمة المرور"),
                        placeholder = bi("Re-enter password", "أعد إدخال كلمة المرور"),
                        errorText = confirmError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء"),
                    )
                }

                // Terms & Privacy notice (frosted high-contrast box)
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Regular,
                    shape = SguSurfaceShapes.control,
                    elevation = SguSurfaceElevation.subtle,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .background(
                                color = if (termsError != null) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                } else {
                                    Color.Transparent
                                },
                                shape = SguSurfaceShapes.control,
                            )
                            .clickable(
                                role = Role.Checkbox,
                                onClick = { acceptedTerms = !acceptedTerms },
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Checkbox(
                            checked = acceptedTerms,
                            onCheckedChange = null,
                        )
                        Text(
                            text = bi(
                                "I accept the SGU Terms of Use and understand my academic details are used solely to verify my university identity.",
                                "أوافق على شروط استخدام بوابة جامعة الصالحية الجديدة (SGU) وأفهم أن بياناتي الأكاديمية تُستخدم فقط للتحقق من هويتي الجامعية.",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = surfaceColors.textPrimary,
                        )
                    }
                }

                if (termsError != null) {
                    InlineFeedbackBanner(message = termsError, isError = true)
                }
                val regErr = authUiState.authError
                if (!regErr.isNullOrBlank()) {
                    InlineFeedbackBanner(message = regErr, isError = true)
                }

                SguActionButton(
                    text = if (authUiState.isLoading) {
                        bi("Submitting...", "جاري الإرسال...")
                    } else {
                        bi("Create account and verify email", "إنشاء الحساب وتأكيد البريد")
                    },
                    onClick = ::submitRegistration,
                    enabled = !authUiState.isLoading,
                    prominent = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
