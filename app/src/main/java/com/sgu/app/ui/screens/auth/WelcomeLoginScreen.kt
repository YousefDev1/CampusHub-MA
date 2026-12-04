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

internal enum class LoginInfoSheet {
    CONTACT_US,
    LOCATION
}

/**
 * Module A – Screen 3: SGU Welcome & Sign-In Screen.
 * Modern executive university portal login with architectural royal-navy hero,
 * smartly integrated SGU graduate mascot (with subtle float & password privacy tilt),
 * crisp Light/Dark adaptive sign-in card, and quick Support / Theme / Language / Location controls.
 */
@Composable
fun WelcomeLoginScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    initialUseUniversityId: Boolean = true,
    onNavigateToRegister: () -> Unit = { appState.navigateTo(SguRoute.Register) },
    onNavigateToForgotPassword: () -> Unit = { appState.navigateTo(SguRoute.ForgotPassword) },
    onNavigateToRoleSelection: () -> Unit = { appState.navigateTo(SguRoute.RoleSelection) },
    onNavigateToAccountPending: () -> Unit = { appState.navigateTo(SguRoute.AccountPending) }
) {
    val uiState by appState.uiState.collectAsState()
    val context = LocalContext.current
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glass = SguSurfaceTheme.colors

    var identifier by remember(initialUseUniversityId) { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var passwordFocused by remember { mutableStateOf(false) }
    var touchedIdentifier by remember { mutableStateOf(false) }
    var touchedPassword by remember { mutableStateOf(false) }
    var submitErrorEn by remember { mutableStateOf<String?>(null) }
    var submitErrorAr by remember { mutableStateOf<String?>(null) }
    var activeSheet by remember { mutableStateOf<LoginInfoSheet?>(null) }

    val identifierError = when {
        !touchedIdentifier -> null
        identifier.isBlank() -> bi(
            "Enter your university code or email.",
            "أدخل الكود الجامعي أو البريد الجامعي."
        )
        identifier.trim().length < 2 -> bi(
            "Enter at least 2 characters.",
            "أدخل حرفين على الأقل."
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
        if (uiState.isLoading) return
        touchedIdentifier = true
        touchedPassword = true
        submitErrorEn = null
        submitErrorAr = null
        appState.clearAuthError()

        val idValid = identifier.trim().length >= 2
        val passValid = password.length >= 4
        if (!idValid || !passValid) return

        val started = appState.loginWithCredentials(identifier, password)
        if (!started && uiState.authError == null) {
            submitErrorEn = "Unable to start sign-in. Check your credentials and connection."
            submitErrorAr = "تعذر بدء تسجيل الدخول. تحقق من البيانات والاتصال."
        }
    }

    // Gentle living float for the graduate mascot
    val infiniteTransition = rememberInfiniteTransition(label = "mascotFloat")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mascotFloatY"
    )

    // Choreographed eyes-covered transition when typing a hidden password
    val coverEyesActive = passwordFocused && !passwordVisible
    val coverProgress by animateFloatAsState(
        targetValue = if (coverEyesActive) 1f else 0f,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "mascotCoverProgress"
    )
    val mascotScale by animateFloatAsState(
        targetValue = if (coverEyesActive) 1.02f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "mascotScale"
    )
    val mascotNodDp by animateDpAsState(
        targetValue = if (coverEyesActive) 3.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMediumLow),
        label = "mascotNod"
    )

    val pageBackground = if (isDark) Color(0xFF111827) else Color(0xFFFFFFFF)
    val cardBackground = if (isDark) Color(0xFF111827) else Color(0xFFFFFFFF)
    val primaryLinkColor = if (isDark) Color(0xFF60A5FA) else Color(0xFF1D4ED8)
    val heroBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color(0xFF040B1C), Color(0xFF0B1C45), Color(0xFF132E6B))
        } else {
            listOf(Color(0xFF071638), Color(0xFF0F275E), Color(0xFF1B4091))
        }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(pageBackground)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                OverlappingHeroLayout(overlap = 26.dp) {
                    // 1. Executive Royal-Navy Hero Stage + Smart Graduate Mascot
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(heroBrush)
                            .drawBehind {
                                val w = size.width
                                val h = size.height
                                if (w <= 0f || h <= 0f) return@drawBehind
                                // Focused top-center skylight halo behind the mascot
                                val center = Offset(w * 0.5f, h * 0.72f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFF3B82F6).copy(alpha = 0.36f),
                                            Color(0xFF1D4ED8).copy(alpha = 0.14f),
                                            Color.Transparent
                                        ),
                                        center = center,
                                        radius = w * 0.48f
                                    ),
                                    radius = w * 0.48f,
                                    center = center
                                )
                                // Subtle golden warmth echoing the graduation cap tassel
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            GoldAccent.copy(alpha = 0.16f),
                                            Color.Transparent
                                        ),
                                        center = Offset(w * 0.64f, h * 0.58f),
                                        radius = w * 0.24f
                                    ),
                                    radius = w * 0.24f,
                                    center = Offset(w * 0.64f, h * 0.58f)
                                )
                            }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Minimal Native Top Utility Bar (Clean, borderless, zero glass-pill clutter)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TopBarTextAction(
                                    onClick = { activeSheet = LoginInfoSheet.CONTACT_US },
                                    icon = Icons.Default.SupportAgent,
                                    label = bi("Support", "الدعم")
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    TopBarTextAction(
                                        onClick = appState::toggleLanguage,
                                        icon = null,
                                        label = if (uiState.isArabic) "EN" else "العربية"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(14.dp)
                                            .background(Color.White.copy(alpha = 0.24f))
                                    )
                                    TopBarIconAction(
                                        onClick = appState::toggleDarkTheme,
                                        icon = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                        contentDescription = if (isDark) {
                                            bi("Switch to light mode", "التبديل للوضع الفاتح")
                                        } else {
                                            bi("Switch to dark mode", "التبديل للوضع الداكن")
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Prominent Executive University Crest & Title Lockup
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val crestShape = RectangleShape
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .outwardAmbientShadow(
                                            shape = crestShape,
                                            elevation = 10.dp,
                                            color = Color(0x45040B1C)
                                        )
                                        .clip(crestShape)
                                        .background(Color.White, crestShape)
                                        .padding(5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.salheya_logo),
                                        contentDescription = bi("SGU Logo", "شعار جامعة الصالحية الجديدة"),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    horizontalAlignment = Alignment.Start
                                ) {
                                    Text(
                                        text = bi(
                                            "El Saleheya University",
                                            "جامعة الصالحية الجديدة"
                                        ),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 17.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bi(
                                            "SGU · Smart Campus Portal",
                                            "SGU · البوابة الجامعية الذكية"
                                        ),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Medium,
                                            letterSpacing = 0.3.sp
                                        ),
                                        color = Color(0xFFBFDBFE),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Smartly Integrated Graduate Boy Mascot with pixel-locked eyes-covered transition
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .height(148.dp)
                                        .graphicsLayer {
                                            translationY = (floatOffset.dp + mascotNodDp).toPx()
                                            scaleX = mascotScale
                                            scaleY = mascotScale
                                        },
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.sgu_login_graduate),
                                        contentDescription = bi(
                                            "SGU Graduate Welcome Illustration",
                                            "شخصية الطالب الخريج الترحيبية لجامعة الصالحية الجديدة"
                                        ),
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .height(148.dp)
                                            .graphicsLayer {
                                                alpha = 1f - coverProgress
                                            }
                                    )
                                    Image(
                                        painter = painterResource(id = R.drawable.sgu_login_graduate_cover),
                                        contentDescription = null,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .height(148.dp)
                                            .graphicsLayer {
                                                alpha = coverProgress
                                                translationY = ((1f - coverProgress) * 5f).dp.toPx()
                                            }
                                    )
                                }
                            }
                        }
                    }

                    // 2. Full-Width Edge-to-Edge Sign-In Sheet (no side margins, no border)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val sheetShape = RectangleShape
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = sheetShape,
                            color = cardBackground
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 26.dp)
                            ) {
                                // Card Header
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi("Welcome back", "أهلاً بعودتك"),
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 22.sp
                                            ),
                                            color = glass.textPrimary
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = bi(
                                                "Sign in with your university code to continue",
                                                "سجّل دخولك بكودك الجامعي للمتابعة"
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                            color = glass.textSecondary
                                        )
                                    }

                                    if (uiState.isOffline) {
                                        Surface(
                                            shape = RectangleShape,
                                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.WifiOff,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = bi("Offline", "غير متصل"),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }

                                val bannerMessage = if (uiState.isArabic) {
                                    uiState.lastBannerMessageAr
                                } else {
                                    uiState.lastBannerMessageEn
                                }
                                val showTopBanner = !bannerMessage.isNullOrBlank() &&
                                    bannerMessage != uiState.authError &&
                                    bannerMessage != submitErrorEn &&
                                    bannerMessage != submitErrorAr
                                if (showTopBanner) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    InlineFeedbackBanner(
                                        message = bannerMessage!!,
                                        isError = uiState.isBannerError,
                                        isSuccess = !uiState.isBannerError
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // University Code / Email Field
                                Text(
                                    text = bi("University Code or Email", "الكود الجامعي أو البريد"),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = glass.textPrimary
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                LoginCompactField(
                                    value = identifier,
                                    onValueChange = {
                                        identifier = it
                                        touchedIdentifier = true
                                        submitErrorEn = null
                                        submitErrorAr = null
                                        appState.clearAuthError()
                                    },
                                    placeholder = bi("e.g. 241650 or student@sgu.edu.eg", "مثال: 241650 أو البريد الجامعي"),
                                    isError = identifierError != null,
                                    isDark = isDark,
                                    leadingIcon = Icons.Outlined.Badge,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Text,
                                        imeAction = ImeAction.Next
                                    )
                                )
                                if (identifierError != null) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = identifierError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                // Password Field
                                Text(
                                    text = bi("Password", "كلمة المرور"),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = glass.textPrimary
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                LoginCompactField(
                                    value = password,
                                    onValueChange = {
                                        password = it
                                        touchedPassword = true
                                        submitErrorEn = null
                                        submitErrorAr = null
                                        appState.clearAuthError()
                                    },
                                    placeholder = bi("Enter your password", "أدخل كلمة المرور"),
                                    isError = passwordError != null,
                                    isDark = isDark,
                                    leadingIcon = Icons.Outlined.Lock,
                                    onFocusChanged = { passwordFocused = it },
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
                                                imageVector = if (passwordVisible) {
                                                    Icons.Default.VisibilityOff
                                                } else {
                                                    Icons.Default.Visibility
                                                },
                                                contentDescription = if (passwordVisible) {
                                                    bi("Hide password", "إخفاء كلمة المرور")
                                                } else {
                                                    bi("Show password", "إظهار كلمة المرور")
                                                },
                                                tint = glass.textSecondary,
                                                modifier = Modifier.size(19.dp)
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
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = passwordError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                // Forgot Password link aligned to end
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = bi("Forgot Password?", "نسيت كلمة المرور؟"),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = primaryLinkColor,
                                        modifier = Modifier
                                            .clip(RectangleShape)
                                            .clickable(onClick = onNavigateToForgotPassword)
                                            .padding(horizontal = 6.dp, vertical = 6.dp)
                                    )
                                }

                                val displayedSubmitError = submitErrorEn?.let { bi(it, submitErrorAr ?: it) }
                                    ?: uiState.authError
                                if (!displayedSubmitError.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    InlineFeedbackBanner(
                                        message = displayedSubmitError,
                                        isError = true
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                // Primary Login CTA Button
                                val loginInteraction = remember { MutableInteractionSource() }
                                val loginPressed by loginInteraction.collectIsPressedAsState()
                                val loginScale by animateFloatAsState(
                                    targetValue = if (loginPressed && !uiState.isLoading) 0.975f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "loginBtnScale"
                                )
                                val buttonShape = RectangleShape
                                Surface(
                                    onClick = ::attemptSignIn,
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .graphicsLayer {
                                            scaleX = loginScale
                                            scaleY = loginScale
                                        },
                                    shape = buttonShape,
                                    color = if (isDark) Color(0xFF2563EB) else Color(0xFF1D4ED8),
                                    interactionSource = loginInteraction
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (uiState.isLoading) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(19.dp),
                                                    color = Color.White,
                                                    strokeWidth = 2.2.dp
                                                )
                                            }
                                            Text(
                                                text = if (uiState.isLoading) {
                                                    bi("Signing in...", "جاري تسجيل الدخول...")
                                                } else {
                                                    bi("Sign In", "تسجيل الدخول")
                                                },
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                ),
                                                color = Color.White
                                            )
                                            if (!uiState.isLoading) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Campus Footer (Location Sheet + Version)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(RectangleShape)
                                    .clickable { activeSheet = LoginInfoSheet.LOCATION }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.LocationOn,
                                    contentDescription = null,
                                    tint = primaryLinkColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = bi("Campus Location", "موقع الجامعة"),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = primaryLinkColor
                                )
                            }

                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )

                            Text(
                                text = "SGU v${BackendConfig.APP_VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }
            }

            // Contextual Bottom Sheets for Contact Us and Campus Location
            when (activeSheet) {
                LoginInfoSheet.CONTACT_US -> {
                    SguModalBottomSheet(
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
                            SguPrimaryButton(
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
                    SguModalBottomSheet(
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
                            SguPrimaryButton(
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

            // Two-Factor Authentication (2FA) Login Challenge Sheet
            if (!uiState.pendingTwoFactorChallengeToken.isNullOrBlank()) {
                var totpCode by remember(uiState.pendingTwoFactorChallengeToken) { mutableStateOf("") }
                SguModalBottomSheet(
                    onDismissRequest = { if (!uiState.isLoading) appState.cancelTwoFactorChallenge() },
                    title = bi("Two-Factor Verification", "التحقق الثنائي (2FA)")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = bi(
                                "Enter the 6-digit verification code from your authenticator app to finish signing in.",
                                "أدخل رمز التحقق المكوّن من 6 أرقام من تطبيق المصادقة لإتمام تسجيل الدخول."
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = glass.textSecondary
                        )
                        LoginCompactField(
                            value = totpCode,
                            onValueChange = { raw ->
                                totpCode = raw.filter { it.isDigit() }.take(6)
                                appState.clearAuthError()
                            },
                            placeholder = bi("6-digit code (e.g. 123456)", "رمز من 6 أرقام (مثال: 123456)"),
                            isError = !uiState.authError.isNullOrBlank(),
                            isDark = isDark,
                            leadingIcon = Icons.Default.VerifiedUser,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    if (!uiState.isLoading && totpCode.length == 6) {
                                        appState.submitTwoFactorLoginCode(totpCode)
                                    }
                                }
                            )
                        )
                        if (!uiState.authError.isNullOrBlank()) {
                            InlineFeedbackBanner(
                                message = uiState.authError!!,
                                isError = true
                            )
                        }
                        SguPrimaryButton(
                            text = if (uiState.isLoading) {
                                bi("Verifying...", "جاري التحقق...")
                            } else {
                                bi("Verify & Sign In", "تأكيد وتسجيل الدخول")
                            },
                            onClick = { appState.submitTwoFactorLoginCode(totpCode) },
                            enabled = !uiState.isLoading && totpCode.length == 6,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

