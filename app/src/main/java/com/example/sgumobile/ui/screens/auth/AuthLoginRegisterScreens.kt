package com.example.sgumobile.ui.screens.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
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
import com.example.sgumobile.R
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusModalBottomSheet
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPasswordField
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.buildSmoothGlassStyle
import com.example.sgumobile.ui.components.outwardAmbientShadow
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CoralAccent
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GoldAccent
import com.example.sgumobile.ui.theme.LocalHazeState
import com.example.sgumobile.ui.theme.bi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer

private enum class LoginInfoSheet {
    DEMO_ROLES,
    CONTACT_US,
    LOCATION
}

/**
 * Module A – Screen 3: SGU Welcome & Sign-In Screen.
 * Preserves the exact compact single-screen layout (fits 720x1600 without scrolling)
 * enhanced with SGU frosted glass surfaces, ambient hero glow, WCAG 2.2 AA contrast,
 * crisp field borders, and tactile press feedback.
 */
@Composable
fun WelcomeLoginScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    initialUseUniversityId: Boolean = true,
    onNavigateToRegister: () -> Unit = { appState.navigateTo(CampusRoute.Register) },
    onNavigateToForgotPassword: () -> Unit = { appState.navigateTo(CampusRoute.ForgotPassword) },
    onNavigateToRoleSelection: () -> Unit = { appState.navigateTo(CampusRoute.RoleSelection) },
    onNavigateToAccountPending: () -> Unit = { appState.navigateTo(CampusRoute.AccountPending) }
) {
    val uiState by appState.uiState.collectAsState()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glass = GlassTheme.colors

    var identifier by remember(initialUseUniversityId) { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var touchedIdentifier by remember { mutableStateOf(false) }
    var touchedPassword by remember { mutableStateOf(false) }
    var submitErrorEn by remember { mutableStateOf<String?>(null) }
    var submitErrorAr by remember { mutableStateOf<String?>(null) }
    var activeSheet by remember { mutableStateOf<LoginInfoSheet?>(null) }

    val identifierError = when {
        !touchedIdentifier -> null
        identifier.isBlank() -> bi(
            "Enter your ID or username.",
            "أدخل الرقم الجامعي أو اسم المستخدم."
        )
        identifier.trim().length < 2 -> bi(
            "Enter at least 2 characters (e.g. 20230418 or admin).",
            "أدخل حرفين على الأقل (مثل 20230418 أو admin)."
        )
        else -> null
    }

    val passwordError = when {
        !touchedPassword -> null
        password.isBlank() -> bi("Enter your password to sign in.", "أدخل كلمة المرور لتسجيل الدخول.")
        password.length < 4 -> bi(
            "Password must be at least 4 characters.",
            "يجب أن تتكون كلمة المرور من ٤ أحرف على الأقل."
        )
        else -> null
    }

    fun attemptSignIn() {
        touchedIdentifier = true
        touchedPassword = true
        submitErrorEn = null
        submitErrorAr = null

        val idValid = identifier.trim().length >= 2
        val passValid = password.length >= 4
        if (!idValid || !passValid) return

        val success = appState.loginWithCredentials(identifier, password)
        if (!success) {
            submitErrorEn = "Account not found. Try a student ID (e.g. 20230418) or staff username (e.g. admin, ta, support)."
            submitErrorAr = "الحساب غير موجود. جرّب رقم الطالب (مثل 20230418) أو اسم مستخدم للإدارة (مثل admin أو ta أو support)."
        }
    }

    val heroBrush = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF0A1B42),
            Color(0xFF153272)
        )
    )
    val headerHaze = rememberHazeState()

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Auth
    ) {
        val backdropHaze = LocalHazeState.current
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                OverlappingHeroLayout(overlap = 20.dp) {
                    // 1. Navy Hero Header with luminous multi-orb SGU hazeSource backdrop (exact compact vertical rhythm)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .hazeSource(state = headerHaze, zIndex = 0f)
                                .then(
                                    if (backdropHaze != null) {
                                        Modifier.hazeSource(state = backdropHaze, zIndex = 1f)
                                    } else {
                                        Modifier
                                    }
                                )
                                .background(heroBrush)
                                .drawBehind {
                                    val w = size.width
                                    val h = size.height
                                    if (w <= 0f || h <= 0f) return@drawBehind
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                CyanAccent.copy(alpha = 0.42f),
                                                Color.Transparent
                                            ),
                                            center = Offset(w * 0.14f, h * 0.22f),
                                            radius = max(w, h) * 0.62f
                                        )
                                    )
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color(0xFF3B82F6).copy(alpha = 0.55f),
                                                Color.Transparent
                                            ),
                                            center = Offset(w * 0.86f, h * 0.34f),
                                            radius = max(w, h) * 0.68f
                                        )
                                    )
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                GoldAccent.copy(alpha = 0.22f),
                                                CoralAccent.copy(alpha = 0.14f),
                                                Color.Transparent
                                            ),
                                            center = Offset(w * 0.22f, h * 0.96f),
                                            radius = max(w, h) * 0.46f
                                        )
                                    )
                                }
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(bottom = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Top bar for Quick Roles, Language, and Theme
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                HeaderGlassPill(
                                    onClick = { activeSheet = LoginInfoSheet.DEMO_ROLES },
                                    icon = Icons.Default.VerifiedUser,
                                    label = bi("Roles", "الأدوار"),
                                    hazeState = headerHaze
                                )

                                HeaderGlassPill(
                                    onClick = appState::toggleLanguage,
                                    icon = Icons.Default.Translate,
                                    label = if (uiState.isArabic) "EN" else "العربية",
                                    hazeState = headerHaze
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            // Rounded square Salheya University crest badge (outward-only shadow)
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                val crestShape = RoundedCornerShape(18.dp)
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .outwardAmbientShadow(
                                            shape = crestShape,
                                            elevation = 8.dp,
                                            color = Color(0x38050B18)
                                        )
                                        .clip(crestShape)
                                        .background(Color.White, crestShape)
                                        .border(
                                            BorderStroke(1.5.dp, Color.White.copy(alpha = 0.55f)),
                                            crestShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.salheya_logo),
                                        contentDescription = bi("SGU Logo", "شعار جامعة الصالحية الجديدة"),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = "SGU",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.4.sp
                                ),
                                color = Color.White
                            )
                            Text(
                                text = bi(
                                    "El Saleheya El Gadida University",
                                    "جامعة الصالحية الجديدة"
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFDBEAFE),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    // 2. Overlapping Frosted Glass Sign-in Card + Compact Footer Actions
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Thick,
                            shape = RoundedCornerShape(22.dp),
                            elevation = GlassElevation.floating,
                            tintOverride = if (isDark) Color(0xD90F1F40) else Color(0xD9FFFFFF)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp)
                            ) {
                                Text(
                                    text = bi("Welcome back, SGU!", "مرحباً بعودتك في SGU!"),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    ),
                                    color = glass.textPrimary
                                )
                                Text(
                                    text = bi(
                                        "Sign in with your ID or username",
                                        "سجّل الدخول بالرقم الجامعي أو اسم المستخدم"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glass.textSecondary
                                )

                                val bannerMessage = if (uiState.isArabic) {
                                    uiState.lastBannerMessageAr
                                } else {
                                    uiState.lastBannerMessageEn
                                }
                                if (!bannerMessage.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    InlineFeedbackBanner(
                                        message = bannerMessage,
                                        isSuccess = true
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                // ID / Username Field Header
                                Text(
                                    text = bi("ID / USERNAME", "الرقم الجامعي / اسم المستخدم"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = glass.textSecondary
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                LoginCompactField(
                                    value = identifier,
                                    onValueChange = {
                                        identifier = it
                                        touchedIdentifier = true
                                        submitErrorEn = null
                                        submitErrorAr = null
                                    },
                                    placeholder = bi("Enter your username", "أدخل اسم المستخدم"),
                                    isError = identifierError != null,
                                    leadingIcon = Icons.Outlined.Badge,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    )
                                )
                                if (identifierError != null) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = identifierError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Password Field Header
                                Text(
                                    text = bi("PASSWORD", "كلمة المرور"),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 0.5.sp
                                    ),
                                    color = glass.textSecondary
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                LoginCompactField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        touchedPassword = true
                                        submitErrorEn = null
                                        submitErrorAr = null
                                    },
                                    placeholder = bi("Enter your password", "أدخل كلمة المرور"),
                                    isError = passwordError != null,
                                    leadingIcon = Icons.Outlined.Lock,
                                    visualTransformation = if (passwordVisible) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingContent = {
                                        IconButton(
                                            onClick = { passwordVisible = !passwordVisible },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = if (passwordVisible) {
                                                    bi("Hide password", "إخفاء كلمة المرور")
                                                } else {
                                                    bi("Show password", "إظهار كلمة المرور")
                                                },
                                                tint = glass.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = { attemptSignIn() })
                                )
                                if (passwordError != null) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = passwordError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                // Forget Password link aligned to end
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = bi("Forget Password", "نسيت كلمة المرور؟"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable(onClick = onNavigateToForgotPassword)
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }

                                if (submitErrorEn != null) {
                                    InlineFeedbackBanner(
                                        message = bi(submitErrorEn!!, submitErrorAr!!),
                                        isError = true
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Primary Login button + Quick-access / Face icon square button (tactile press)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val loginInteraction = remember { MutableInteractionSource() }
                                    val loginPressed by loginInteraction.collectIsPressedAsState()
                                    val loginScale by animateFloatAsState(
                                        targetValue = if (loginPressed) 0.98f else 1f,
                                        label = "loginBtnScale"
                                    )
                                    val buttonShape = RoundedCornerShape(13.dp)
                                    Surface(
                                        onClick = ::attemptSignIn,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(46.dp)
                                            .graphicsLayer {
                                                scaleX = loginScale
                                                scaleY = loginScale
                                            },
                                        shape = buttonShape,
                                        color = Color.Transparent,
                                        interactionSource = loginInteraction
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(CampusGradients.primary, buttonShape)
                                                .border(
                                                    BorderStroke(1.dp, glass.borderHighlight),
                                                    buttonShape
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = bi("Login", "تسجيل الدخول"),
                                                    style = MaterialTheme.typography.titleSmall.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = Color.White
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    val faceInteraction = remember { MutableInteractionSource() }
                                    val facePressed by faceInteraction.collectIsPressedAsState()
                                    val faceScale by animateFloatAsState(
                                        targetValue = if (facePressed) 0.94f else 1f,
                                        label = "faceBtnScale"
                                    )
                                    Surface(
                                        onClick = { activeSheet = LoginInfoSheet.DEMO_ROLES },
                                        modifier = Modifier
                                            .size(46.dp)
                                            .graphicsLayer {
                                                scaleX = faceScale
                                                scaleY = faceScale
                                            },
                                        shape = RoundedCornerShape(13.dp),
                                        color = glass.inputFill,
                                        border = BorderStroke(1.dp, glass.inputBorder),
                                        interactionSource = faceInteraction
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Outlined.Face,
                                                contentDescription = bi(
                                                    "Quick sign-in and demo roles",
                                                    "الدخول السريع وأدوار التجربة"
                                                ),
                                                tint = glass.textPrimary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Need help? divider
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = glass.borderSubtle
                            )
                            Text(
                                text = bi("Need help?", "تحتاج مساعدة؟"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
                            )
                            HorizontalDivider(
                                modifier = Modifier.weight(1f),
                                color = glass.borderSubtle
                            )
                        }

                        // Frosted Contact Us & Email card on Login screen
                        GlassSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { activeSheet = LoginInfoSheet.CONTACT_US },
                            intensity = GlassIntensity.Regular,
                            shape = RoundedCornerShape(16.dp),
                            elevation = GlassElevation.subtle
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:01555446464"))
                                                )
                                            } catch (_: Exception) {
                                                activeSheet = LoginInfoSheet.CONTACT_US
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Phone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi("Contact Us", "اتصل بنا"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary
                                        )
                                        Text(
                                            text = "01555446464 – 01557750450",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                                HorizontalDivider(color = glass.borderSubtle)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            try {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:admin@sgu.edu.eg"))
                                                )
                                            } catch (_: Exception) {
                                                activeSheet = LoginInfoSheet.CONTACT_US
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Email,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi("Email", "البريد الإلكتروني"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = glass.textSecondary
                                        )
                                        Text(
                                            text = "admin@sgu.edu.eg",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = glass.textPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // 3 Bottom Frosted Quick Action Tiles: Location, Website, Apply Now (uniform neutral glass)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LoginFooterTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Outlined.LocationOn,
                                label = bi("Location", "الموقع"),
                                tintOverride = null,
                                contentColor = glass.textPrimary,
                                accentGlow = null,
                                onClick = { activeSheet = LoginInfoSheet.LOCATION }
                            )
                            LoginFooterTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.Language,
                                label = bi("Website", "الموقع الرسمي"),
                                tintOverride = null,
                                contentColor = glass.textPrimary,
                                accentGlow = null,
                                onClick = {
                                    try {
                                        uriHandler.openUri("https://sgu.edu.eg")
                                    } catch (_: Exception) {
                                        activeSheet = LoginInfoSheet.CONTACT_US
                                    }
                                }
                            )
                            LoginFooterTile(
                                modifier = Modifier.weight(1f),
                                icon = Icons.Default.PersonAdd,
                                label = bi("Apply Now", "قدّم الآن"),
                                tintOverride = null,
                                contentColor = glass.textPrimary,
                                accentGlow = null,
                                onClick = onNavigateToRegister
                            )
                        }
                    }
                }
            }

            // Contextual Frosted Bottom Sheets for Quick Demo Roles, Contact Us, and Campus Location
            when (activeSheet) {
                LoginInfoSheet.DEMO_ROLES -> {
                    CampusModalBottomSheet(
                        onDismissRequest = { activeSheet = null },
                        title = bi("Quick demo sign-in (7 roles)", "الدخول السريع حسب الدور")
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            UserRole.entries.forEach { role ->
                                val persona = uiState.data.users.firstOrNull { it.role == role }
                                val alias = when (role) {
                                    UserRole.STUDENT -> null
                                    UserRole.TEACHING_ASSISTANT -> "ta"
                                    UserRole.ADMIN -> "admin"
                                    UserRole.STAFF_STUDENT_AFFAIRS -> "affairs"
                                    UserRole.STAFF_ACADEMIC_AFFAIRS -> "academic"
                                    UserRole.STAFF_DEPT_HEAD -> "head"
                                    UserRole.STAFF_SUPPORT -> "support"
                                }
                                val idWithAlias = listOfNotNull(persona?.universityId, alias)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                QuickRoleDemoRow(
                                    role = role,
                                    personaName = persona?.displayName(uiState.isArabic)
                                        ?: role.displayName(uiState.isArabic),
                                    universityId = idWithAlias,
                                    summary = roleSummary(role, uiState.isArabic),
                                    avatarInitials = persona?.avatarInitials ?: "SG",
                                    avatarRes = persona?.avatarRes,
                                    onClick = {
                                        activeSheet = null
                                        appState.loginAsRole(role)
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CampusOutlinedButton(
                                    text = bi("Compare roles", "مقارنة الأدوار"),
                                    onClick = {
                                        activeSheet = null
                                        onNavigateToRoleSelection()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = bi("Pending status", "حالة التفعيل"),
                                    onClick = {
                                        activeSheet = null
                                        onNavigateToAccountPending()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                LoginInfoSheet.CONTACT_US -> {
                    CampusModalBottomSheet(
                        onDismissRequest = { activeSheet = null },
                        title = bi("SGU Student Support", "الدعم والتواصل — جامعة الصالحية الجديدة")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = bi(
                                    "Phone: 01555446464 – 01557750450\nEmail: admin@sgu.edu.eg\nWebsite: https://sgu.edu.eg\nWorking hours: Sun – Thu, 9:00 AM – 4:00 PM",
                                    "اتصل بنا: 01555446464 – 01557750450\nالبريد الإلكتروني: admin@sgu.edu.eg\nالموقع الرسمي: https://sgu.edu.eg\nمواعيد العمل: الأحد – الخميس، ٩:٠٠ صباحاً – ٤:٠٠ عصراً"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                            CampusPrimaryButton(
                                text = bi("Call 01555446464", "اتصال بـ 01555446464"),
                                onClick = {
                                    activeSheet = null
                                    try {
                                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:01555446464"))
                                        context.startActivity(dialIntent)
                                    } catch (_: Exception) {
                                        // Safe no-op if dialer is unavailable
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                LoginInfoSheet.LOCATION -> {
                    CampusModalBottomSheet(
                        onDismissRequest = { activeSheet = null },
                        title = bi("Campus Location", "موقع الجامعة")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = bi(
                                    "El Saleheya El Gadida University (SGU)\nEl Saleheya El Gadida City, Sharkia Governorate, Egypt",
                                    "جامعة الصالحية الجديدة (SGU)\nمدينة الصالحية الجديدة، محافظة الشرقية، جمهورية مصر العربية"
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textPrimary
                            )
                            CampusPrimaryButton(
                                text = bi("Open in Maps", "فتح في الخرائط"),
                                onClick = {
                                    activeSheet = null
                                    try {
                                        val mapIntent = Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("geo:0,0?q=El+Saleheya+El+Gadida+University")
                                        )
                                        context.startActivity(mapIntent)
                                    } catch (_: Exception) {
                                        // Safe no-op if no map app handles geo URI
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                null -> Unit
            }
        }
    }
}

@Composable
private fun OverlappingHeroLayout(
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
private fun HeaderGlassPill(
    onClick: () -> Unit,
    icon: ImageVector,
    label: String,
    hazeState: HazeState?
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        label = "headerPillScale"
    )
    val rimBrush = Brush.linearGradient(
        colors = listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.14f))
    )
    val pillGlassStyle = remember {
        buildSmoothGlassStyle(
            shape = CircleShape,
            tint = Color.White.copy(alpha = 0.16f),
            blurRadius = 16.dp,
            specularIntensity = 0.30f,
            useClearPreset = true
        )
    }
    val blurModifier = if (hazeState != null) {
        Modifier.hazeGlass(
            input = HazeInput.Sources(hazeState),
            style = pillGlassStyle
        )
    } else {
        Modifier.background(Color.White.copy(alpha = 0.20f), CircleShape)
    }

    Box(
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .outwardAmbientShadow(
                shape = CircleShape,
                elevation = GlassElevation.subtle,
                color = Color(0x28050B18)
            )
            .clip(CircleShape)
            .then(blurModifier)
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.16f), Color.Transparent),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                )
            }
            .border(BorderStroke(1.dp, rimBrush), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LoginCompactField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean,
    leadingIcon: ImageVector,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val glass = GlassTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val borderColor = when {
        isError -> MaterialTheme.colorScheme.error
        isFocused -> glass.inputBorderFocused
        else -> glass.inputBorder
    }
    val borderWidth = if (isFocused || isError) 1.5.dp else 1.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        shape = RoundedCornerShape(12.dp),
        color = glass.inputFill,
        border = BorderStroke(borderWidth, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = if (isFocused) glass.inputBorderFocused else glass.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary,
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
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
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

@Composable
private fun LoginFooterTile(
    icon: ImageVector,
    label: String,
    tintOverride: Color?,
    contentColor: Color,
    accentGlow: Color?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        label = "footerTileScale"
    )
    val tileShape = RoundedCornerShape(14.dp)
    GlassSurface(
        modifier = modifier
            .height(56.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(tileShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        intensity = GlassIntensity.Regular,
        shape = tileShape,
        elevation = GlassElevation.subtle,
        accentGlow = accentGlow,
        tintOverride = tintOverride
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickRoleDemoRow(
    role: UserRole,
    personaName: String,
    universityId: String,
    summary: String,
    avatarInitials: String = "SG",
    avatarRes: Int? = null,
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp),
        onClick = onClick,
        intensity = GlassIntensity.Regular,
        shape = GlassShapes.control,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            CampusAvatar(
                initials = avatarInitials,
                size = 44.dp,
                isOnline = true,
                avatarRes = avatarRes
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = role.displayName(CampusTheme.isArabic),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = glass.textPrimary
                    )
                    if (universityId.isNotBlank()) {
                        Text(
                            text = "· $universityId",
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
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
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
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onRegistrationSubmitted: (String) -> Unit = { email ->
        appState.requestPasswordReset(email)
    }
) {
    val uiState by appState.uiState.collectAsState()
    val glass = GlassTheme.colors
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

    val selectedFaculty = faculties.firstOrNull { it.id == selectedFacultyId }
    val selectedDepartment = matchingDepartments.firstOrNull { it.id == selectedDepartmentId }

    val nameEnError = if (attemptedSubmit && fullNameEn.trim().length < 3) {
        bi("Enter your full name in English (at least 3 letters).", "أدخل اسمك الكامل بالإنجليزية (٣ أحرف على الأقل).")
    } else null

    val nameArError = if (attemptedSubmit && fullNameAr.trim().length < 3) {
        bi("Enter your full name in Arabic.", "أدخل اسمك الكامل باللغة العربية.")
    } else null

    val idError = if (attemptedSubmit && universityId.trim().length < 6) {
        bi("Enter your 8-digit SGU university ID.", "أدخل رقمك الجامعي المكون من ٦ إلى ١٠ أرقام.")
    } else null

    val emailError = if (attemptedSubmit && (!email.contains("@") || !email.contains("."))) {
        bi("Enter a valid university email such as student@sgu.edu.eg.", "أدخل بريداً جامعياً صحيحاً مثل student@sgu.edu.eg.")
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
            onRegistrationSubmitted(email.trim())
        }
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
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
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

                GlassContainer(title = bi("Identity details", "بيانات الهوية")) {
                    CampusTextField(
                        value = fullNameEn,
                        onValueChange = { fullNameEn = it },
                        label = bi("Full name (English)", "الاسم الكامل (بالإنجليزية)"),
                        placeholder = "Nadia El-Masry",
                        errorText = nameEnError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = fullNameAr,
                        onValueChange = { fullNameAr = it },
                        label = bi("Full name (Arabic)", "الاسم الكامل (بالعربية)"),
                        placeholder = "نادية المصري",
                        errorText = nameArError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = universityId,
                        onValueChange = { input ->
                            if (input.length <= 12) universityId = input
                        },
                        label = bi("University ID", "الرقم الجامعي"),
                        placeholder = "20260418",
                        supportingText = bi("Printed on your SGU smart ID card.", "مطبوع على بطاقتك الجامعية الذكية."),
                        errorText = idError,
                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next
                        )
                    )
                }

                GlassContainer(title = bi("Academic affiliation", "الانتماء الأكاديمي")) {
                    CampusDropdownField(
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

                    CampusDropdownField(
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

                GlassContainer(title = bi("Credentials & security", "بيانات الدخول والأمان")) {
                    CampusTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = bi("University email", "البريد الجامعي"),
                        placeholder = "name@sgu.edu.eg",
                        errorText = emailError,
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusPasswordField(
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

                    CampusPasswordField(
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
                GlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Regular,
                    shape = GlassShapes.control,
                    elevation = GlassElevation.subtle
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .border(
                                width = if (termsError != null) 1.5.dp else 0.dp,
                                color = if (termsError != null) MaterialTheme.colorScheme.error else Color.Transparent,
                                shape = GlassShapes.control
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

                GlassButton(
                    text = bi("Create account and verify email", "إنشاء الحساب وتأكيد البريد"),
                    onClick = ::submitRegistration,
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
