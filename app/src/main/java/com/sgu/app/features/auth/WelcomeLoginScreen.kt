package com.sgu.app.features.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.R
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguPasswordField
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Login Screen with live form validation and quick language/theme controls.
 */
@Composable
fun WelcomeLoginScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
    onNavigateToRegister: () -> Unit = {},
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val authUiState by authViewModel.uiState.collectAsStateWithLifecycle()

    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val isLoading = authUiState.isLoading
    val isOffline = authUiState.isOffline || uiState.isOffline
    val authError = authUiState.authError

    val identifierError = when {
        !attemptedSubmit -> null
        identifier.isBlank() -> bi("Enter your email or university code.", "أدخل البريد الإلكتروني أو الكود الجامعي.")
        identifier.trim().length < 2 -> bi("Enter at least 2 characters.", "أدخل حرفين على الأقل.")
        else -> null
    }
    val passwordError = when {
        !attemptedSubmit -> null
        password.isBlank() -> bi("Enter your password.", "أدخل كلمة المرور.")
        password.length < 4 -> bi("Password must be at least 4 characters.", "كلمة المرور يجب أن تكون 4 أحرف على الأقل.")
        else -> null
    }

    fun attemptSignIn() {
        if (isLoading) return
        attemptedSubmit = true
        authViewModel.clearAuthError()
        if (identifier.trim().length < 2 || password.length < 4) return
        authViewModel.loginWithCredentials(identifier.trim(), password)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguSpacing.screenHorizontal, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    QuickUtilityControls(
                        isArabic = uiState.isArabic,
                        isDarkTheme = uiState.isDarkTheme,
                        onToggleLanguage = appState::toggleLanguage,
                        onToggleTheme = appState::toggleDarkTheme,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(76.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.salheya_logo),
                        contentDescription = bi("University Logo", "شعار الجامعة"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = bi("Sign in", "تسجيل الدخول"),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = bi("Campus Hub · University Portal", "بوابة الجامعة الذكية"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                if (isOffline) {
                    InlineFeedbackBanner(
                        message = bi("No internet connection.", "لا يوجد اتصال بالإنترنت."),
                        isError = true,
                    )
                } else if (!authError.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = authError,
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
                            value = identifier,
                            onValueChange = {
                                identifier = it
                                authViewModel.clearAuthError()
                            },
                            label = bi("Email or University ID", "البريد أو الكود الجامعي"),
                            placeholder = "student@sgu.edu.eg",
                            errorText = identifierError,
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
                            label = bi("Password", "كلمة المرور"),
                            placeholder = "••••••••",
                            errorText = passwordError,
                            showLabel = bi("Show", "إظهار"),
                            hideLabel = bi("Hide", "إخفاء"),
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        SguPrimaryButton(
                            text = if (isLoading) bi("Signing in...", "جاري الدخول...") else bi("Sign in", "تسجيل الدخول"),
                            onClick = ::attemptSignIn,
                            enabled = !isLoading,
                            loading = isLoading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                TextButton(
                    onClick = onNavigateToRegister,
                    enabled = !isLoading,
                ) {
                    Text(
                        text = bi("Don't have an account? Register", "ليس لديك حساب؟ إنشاء حساب جديد"),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
