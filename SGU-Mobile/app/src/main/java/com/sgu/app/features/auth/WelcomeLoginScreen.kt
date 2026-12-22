package com.sgu.app.features.auth

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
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
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.state.SguAppState

/**
 * Login screen with live form validation, offline/error banner, and link to registration.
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

    // Form input state
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var attemptedSubmit by remember { mutableStateOf(false) }

    val isLoading = authUiState.isLoading
    val isOffline = authUiState.isOffline || uiState.isOffline
    val authError = authUiState.authError

    // Client-side validation messages (shown after first submit attempt)
    val identifierError = when {
        !attemptedSubmit -> null
        identifier.isBlank() -> "Enter your email or university code."
        identifier.trim().length < 2 -> "Enter at least 2 characters."
        else -> null
    }
    val passwordError = when {
        !attemptedSubmit -> null
        password.isBlank() -> "Enter your password."
        password.length < 4 -> "Password must be at least 4 characters."
        else -> null
    }

    // Validate fields and trigger ViewModel login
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
                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(76.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.salheya_logo),
                        contentDescription = "University Logo",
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
                        text = "Sign in",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Campus Hub · University Portal",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                if (isOffline) {
                    InlineFeedbackBanner(
                        message = "No internet connection.",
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
                            label = "Email or University ID",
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
                            label = "Password",
                            placeholder = "••••••••",
                            errorText = passwordError,
                            showLabel = "Show",
                            hideLabel = "Hide",
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        SguPrimaryButton(
                            text = if (isLoading) "Signing in..." else "Sign in",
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
                        text = "Don't have an account? Register",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}
