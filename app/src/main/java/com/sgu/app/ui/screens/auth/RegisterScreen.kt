package com.sgu.app.ui.screens.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import com.sgu.app.network.BackendConfig
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.max
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.R
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.inputs.SguDropdownField
import com.sgu.app.ui.components.navigation.SguModalBottomSheet
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.inputs.SguPasswordField
import com.sgu.app.ui.components.buttons.SguPrimaryButton
import com.sgu.app.ui.components.inputs.SguTextField
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguSurface
import com.sgu.app.ui.components.surfaces.SguScreenBackdrop
import com.sgu.app.ui.components.surfaces.outwardAmbientShadow
import com.sgu.app.ui.theme.SguGradients
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.CoralAccent
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.SguBackdropVariant
import com.sgu.app.ui.theme.SguSurfaceElevation
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.GoldAccent
import com.sgu.app.ui.theme.bi

@Composable
internal fun OverlappingHeroLayout(
    overlap: androidx.compose.ui.unit.Dp,
    content: @Composable () -> Unit
) {
    Layout(content = content) { measurables, constraints ->
        val overlapPx = overlap.roundToPx()
        val heroPlaceable = measurables[0].measure(constraints)
        val bodyPlaceable = measurables[1].measure(constraints)
        val totalHeight = (heroPlaceable.height + bodyPlaceable.height - overlapPx)
            .coerceAtLeast(heroPlaceable.height)
        layout(constraints.maxWidth, totalHeight) {
            heroPlaceable.placeRelative(0, 0)
            bodyPlaceable.placeRelative(0, heroPlaceable.height - overlapPx)
        }
    }
}

@Composable
internal fun TopBarTextAction(
    onClick: () -> Unit,
    icon: ImageVector?,
    label: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.52f else 1f,
        animationSpec = tween(120),
        label = "topBarTextAlpha"
    )

    Row(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RectangleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { this.alpha = alpha }
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFFCBD5E1),
                modifier = Modifier.size(17.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (icon == null) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 13.5.sp
            ),
            color = Color(0xFFF1F5F9),
            maxLines = 1
        )
    }
}

@Composable
internal fun TopBarIconAction(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val alpha by animateFloatAsState(
        targetValue = if (isPressed) 0.52f else 1f,
        animationSpec = tween(120),
        label = "topBarIconAlpha"
    )

    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RectangleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .graphicsLayer { this.alpha = alpha },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color(0xFFE2E8F0),
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
internal fun LoginCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    isDark: Boolean,
    leadingIcon: ImageVector,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val glass = SguSurfaceTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    androidx.compose.runtime.LaunchedEffect(isFocused) {
        onFocusChanged?.invoke(isFocused)
    }

    val focusBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val fillColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
            isFocused && isDark -> Color(0xFF1D2B48)
            isFocused -> Color(0xFFE7EFFA)
            isDark -> Color(0xFF162033)
            else -> Color(0xFFF1F5FA)
        },
        animationSpec = tween(180),
        label = "fieldFill"
    )
    val iconTint by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> focusBlue
            else -> glass.textSecondary
        },
        animationSpec = tween(180),
        label = "fieldIconTint"
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RectangleShape,
        color = fillColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    interactionSource = interactionSource,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = glass.textPrimary
                    ),
                    cursorBrush = SolidColor(focusBlue),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions
                )
            }
            if (trailingContent != null) {
                trailingContent()
            }
        }
    }
}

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
    onBack: () -> Unit = { appState.navigateBack() },
    onRegistrationSubmitted: (String) -> Unit = { _ -> }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = SguSurfaceTheme.colors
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
        val valid = fullNameEn.trim().length >= 3 &&
            fullNameAr.trim().length >= 3 &&
            universityId.trim().length >= 6 &&
            email.contains("@") && email.contains(".") &&
            password.length >= 8 &&
            confirmPassword == password &&
            acceptedTerms
        if (valid) {
            appState.registerAccount(
                name = fullNameEn.trim(),
                email = email.trim(),
                password = password,
                universityId = universityId.trim(),
                facultyId = selectedFacultyId,
                departmentId = selectedDepartmentId,
                onResult = { ok ->
                    if (ok) onRegistrationSubmitted(email.trim())
                }
            )
        }
    }

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Auth
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Create university account", "إنشاء حساب جامعي"),
                    subtitle = bi("Step 1 of 2 · Academic details", "الخطوة ١ من ٢ · البيانات الأكاديمية"),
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = bi(
                        "Register with your official SGU student or faculty information. A 6-digit verification code will be sent to your university email.",
                        "سجّل باستخدام بياناتك الجامعية الرسمية في SGU. سيُرسل رمز تحقق من ٦ أرقام إلى بريدك الجامعي."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glass.textSecondary
                )

                SguSectionContainer(title = bi("Identity details", "بيانات الهوية")) {
                    SguTextField(
                        value = fullNameEn,
                        onValueChange = { fullNameEn = it },
                        label = bi("Full name (English)", "الاسم الكامل (بالإنجليزية)"),
                        placeholder = bi("Enter English full name", "أدخل الاسم بالإنجليزية"),
                        errorText = nameEnError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguTextField(
                        value = fullNameAr,
                        onValueChange = { fullNameAr = it },
                        label = bi("Full name (Arabic)", "الاسم الكامل (بالعربية)"),
                        placeholder = bi("Enter Arabic full name", "أدخل الاسم بالعربية"),
                        errorText = nameArError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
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
                            imeAction = ImeAction.Next
                        )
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
                        placeholder = bi("Choose your faculty", "اختر الكلية")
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
                        placeholder = bi("Choose your department", "اختر القسم")
                    )
                }

                SguSectionContainer(title = bi("Credentials & security", "بيانات الدخول والأمان")) {
                    SguTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = bi("University email", "البريد الجامعي"),
                        placeholder = bi("Enter your university email", "أدخل بريدك الجامعي"),
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguPasswordField(
                        value = password,
                        onValueChange = { password = it },
                        label = bi("Password", "كلمة المرور"),
                        placeholder = bi("At least 8 characters", "٨ أحرف على الأقل"),
                        errorText = passwordError,
                        showLabel = bi("Show", "إظهار"),
                        hideLabel = bi("Hide", "إخفاء")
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
                        hideLabel = bi("Hide", "إخفاء")
                    )
                }

                // Terms & Privacy notice (frosted high-contrast box)
                SguSurface(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Regular,
                    shape = SguSurfaceShapes.control,
                    elevation = SguSurfaceElevation.subtle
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
                                shape = SguSurfaceShapes.control
                            )
                            .clickable(
                                role = Role.Checkbox,
                                onClick = { acceptedTerms = !acceptedTerms }
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Checkbox(
                            checked = acceptedTerms,
                            onCheckedChange = null
                        )
                        Text(
                            text = bi(
                                "I accept the SGU Terms of Use and understand my academic details are used solely to verify my university identity.",
                                "أوافق على شروط استخدام بوابة جامعة الصالحية الجديدة (SGU) وأفهم أن بياناتي الأكاديمية تُستخدم فقط للتحقق من هويتي الجامعية."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textPrimary
                        )
                    }
                }

                if (termsError != null) {
                    InlineFeedbackBanner(message = termsError, isError = true)
                }
                val regErr = uiState.authError
                if (!regErr.isNullOrBlank()) {
                    InlineFeedbackBanner(message = regErr, isError = true)
                }

                SguActionButton(
                    text = if (uiState.isLoading) {
                        bi("Submitting...", "جاري الإرسال...")
                    } else {
                        bi("Create account and verify email", "إنشاء الحساب وتأكيد البريد")
                    },
                    onClick = ::submitRegistration,
                    enabled = !uiState.isLoading,
                    prominent = true,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.PersonAdd,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
