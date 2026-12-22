package com.sgu.app.features.auth

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.state.SguAppState

/**
 * Student registration screen with form validation and faculty/department pickers.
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
    // Load public faculties and departments for the dropdowns
    LaunchedEffect(Unit) { authViewModel.loadPublicCatalogIfNeeded() }
    val faculties = uiState.data.faculties
    val allDepartments = uiState.data.departments

    // Form input state
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var selectedFacultyId by remember(faculties) { mutableStateOf(faculties.firstOrNull()?.id) }
    val matchingDepartments = remember(selectedFacultyId, allDepartments) {
        allDepartments.filter { it.facultyId == selectedFacultyId }.ifEmpty { allDepartments }
    }
    var selectedDepartmentId by remember(selectedFacultyId, matchingDepartments) {
        mutableStateOf(matchingDepartments.firstOrNull()?.id)
    }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val selectedFaculty = faculties.firstOrNull { it.id == selectedFacultyId }
    val selectedDepartment = matchingDepartments.firstOrNull { it.id == selectedDepartmentId }

    // Client-side validation rules
    val nameError = if (attemptedSubmit && fullName.trim().length < 3) {
        "Enter your full name (at least 3 characters)."
    } else null
    val emailError = if (attemptedSubmit && (!email.contains("@") || !email.contains("."))) {
        "Enter a valid email address."
    } else null
    val passwordError = if (attemptedSubmit && password.length < 8) {
        "Password must be at least 8 characters."
    } else null
    val confirmError = if ((attemptedSubmit || confirmPassword.isNotEmpty()) && confirmPassword != password) {
        "Passwords do not match."
    } else null

    // Validate all fields and submit student registration to backend
    fun submitRegistration() {
        attemptedSubmit = true
        authViewModel.clearAuthError()
        val valid = fullName.trim().length >= 3 &&
            email.contains("@") && email.contains(".") &&
            password.length >= 8 &&
            confirmPassword == password
        if (!valid) return
        val cleanName = fullName.trim()
        authViewModel.registerAccount(
            name = cleanName,
            email = email.trim(),
            password = password,
            universityId = "",
            facultyId = selectedFacultyId,
            departmentId = selectedDepartmentId,
            nameAr = cleanName,
            onResult = { ok ->
                if (ok) onRegistrationSubmitted(email.trim())
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = "Create account",
                subtitle = "Student registration",
                onBack = onBack,
                backContentDescription = "Go back",
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SguSpacing.screenHorizontal, vertical = SguSpacing.md),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
        ) {
            authUiState.authError?.takeIf { it.isNotBlank() }?.let { err ->
                InlineFeedbackBanner(
                    message = err,
                    isError = true,
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SguTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = "Full name",
                        placeholder = "Enter your full name",
                        errorText = nameError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )

                    SguTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            authViewModel.clearAuthError()
                        },
                        label = "Email",
                        placeholder = "student@sgu.edu.eg",
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next,
                        ),
                    )

                    SguPasswordField(
                        value = password,
                        onValueChange = {
                            password = it
                            authViewModel.clearAuthError()
                        },
                        label = "Password",
                        placeholder = "At least 8 characters",
                        errorText = passwordError,
                        showLabel = "Show",
                        hideLabel = "Hide",
                    )

                    SguPasswordField(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "Confirm password",
                        placeholder = "Re-enter password",
                        errorText = confirmError,
                        showLabel = "Show",
                        hideLabel = "Hide",
                    )

                    if (faculties.isNotEmpty()) {
                        SguDropdownField(
                            label = "Faculty",
                            options = faculties,
                            selectedOption = selectedFaculty,
                            onOptionSelected = { selectedFacultyId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) },
                            placeholder = "Choose faculty",
                        )
                    }
                    if (matchingDepartments.isNotEmpty()) {
                        SguDropdownField(
                            label = "Department",
                            options = matchingDepartments,
                            selectedOption = selectedDepartment,
                            onOptionSelected = { selectedDepartmentId = it.id },
                            optionLabel = { bi(it.nameEn, it.nameAr, uiState.isArabic) },
                            placeholder = "Choose department",
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    SguPrimaryButton(
                        text = if (authUiState.isLoading) "Creating..." else "Create account",
                        onClick = ::submitRegistration,
                        enabled = !authUiState.isLoading,
                        loading = authUiState.isLoading,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
