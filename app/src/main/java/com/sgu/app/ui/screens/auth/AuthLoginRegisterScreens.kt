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
import androidx.compose.ui.graphics.drawscope.Stroke
import com.sgu.app.network.BackendConfig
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
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.inputs.CampusDropdownField
import com.sgu.app.ui.components.navigation.CampusModalBottomSheet
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.inputs.CampusPasswordField
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.glass.buildSmoothGlassStyle
import com.sgu.app.ui.components.glass.outwardAmbientShadow
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.CoralAccent
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.GoldAccent
import com.sgu.app.ui.theme.LocalHazeState
import com.sgu.app.ui.theme.bi
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.hazeGlassContainer

private enum class LoginInfoSheet {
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
    val isDark = uiState.isDarkTheme || MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glass = GlassTheme.colors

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

    val pageBackground = if (isDark) Color(0xFF070D1A) else Color(0xFFF3F7FD)
    val cardBackground = if (isDark) Color(0xFF111827) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF24324A) else Color(0xFFDCE8F7)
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
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                                // Crisp subtle architectural rings
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.06f),
                                    radius = w * 0.29f,
                                    center = center,
                                    style = Stroke(width = 1.dp.toPx())
                                )
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.035f),
                                    radius = w * 0.43f,
                                    center = center,
                                    style = Stroke(width = 1.dp.toPx())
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
                                val crestShape = RoundedCornerShape(16.dp)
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
                                        .border(
                                            BorderStroke(1.5.dp, Color.White.copy(alpha = 0.70f)),
                                            crestShape
                                        )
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

                    // 2. Crisp Modern Overlapping Sign-In Card + Compact Footer
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .navigationBarsPadding(),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val cardShape = RoundedCornerShape(28.dp)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .outwardAmbientShadow(
                                    shape = cardShape,
                                    elevation = if (isDark) 10.dp else 16.dp,
                                    color = if (isDark) Color(0x66000000) else Color(0x1C0A1B42)
                                ),
                            shape = cardShape,
                            color = cardBackground,
                            border = BorderStroke(1.dp, cardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 22.dp, vertical = 22.dp)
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
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.error.copy(alpha = 0.30f)
                                            )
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
                                            .clip(RoundedCornerShape(8.dp))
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
                                val buttonShape = RoundedCornerShape(16.dp)
                                Surface(
                                    onClick = ::attemptSignIn,
                                    enabled = !uiState.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .graphicsLayer {
                                            scaleX = loginScale
                                            scaleY = loginScale
                                        }
                                        .outwardAmbientShadow(
                                            shape = buttonShape,
                                            elevation = if (isDark) 6.dp else 10.dp,
                                            color = Color(0xFF2563EB).copy(alpha = if (isDark) 0.30f else 0.28f)
                                        ),
                                    shape = buttonShape,
                                    color = Color.Transparent,
                                    interactionSource = loginInteraction
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(CampusGradients.primary, buttonShape)
                                            .border(
                                                BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                                buttonShape
                                            ),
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
                                    .clip(CircleShape)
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

            // Two-Factor Authentication (2FA) Login Challenge Sheet
            if (!uiState.pendingTwoFactorChallengeToken.isNullOrBlank()) {
                var totpCode by remember(uiState.pendingTwoFactorChallengeToken) { mutableStateOf("") }
                CampusModalBottomSheet(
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
                        CampusPrimaryButton(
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
private fun TopBarTextAction(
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
            .clip(RoundedCornerShape(8.dp))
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
private fun TopBarIconAction(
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
            .clip(RoundedCornerShape(8.dp))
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
private fun LoginCompactField(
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
    val glass = GlassTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    androidx.compose.runtime.LaunchedEffect(isFocused) {
        onFocusChanged?.invoke(isFocused)
    }

    val focusBlue = if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    val idleBorder = if (isDark) Color(0xFF28354D) else Color(0xFFD6E2F0)
    val fillColor by animateColorAsState(
        targetValue = when {
            isFocused && isDark -> Color(0xFF172236)
            isFocused -> Color(0xFFFFFFFF)
            isDark -> Color(0xFF162033)
            else -> Color(0xFFF6F9FE)
        },
        animationSpec = tween(180),
        label = "fieldFill"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> MaterialTheme.colorScheme.error
            isFocused -> focusBlue
            else -> idleBorder
        },
        animationSpec = tween(180),
        label = "fieldBorder"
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
    val borderWidth = if (isFocused || isError) 1.6.dp else 1.dp

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(14.dp),
        color = fillColor,
        border = BorderStroke(borderWidth, borderColor)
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
    onRegistrationSubmitted: (String) -> Unit = { _ -> }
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
                        placeholder = bi("Enter English full name", "أدخل الاسم بالإنجليزية"),
                        errorText = nameEnError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = fullNameAr,
                        onValueChange = { fullNameAr = it },
                        label = bi("Full name (Arabic)", "الاسم الكامل (بالعربية)"),
                        placeholder = bi("Enter Arabic full name", "أدخل الاسم بالعربية"),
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
                        placeholder = bi("Enter your university email", "أدخل بريدك الجامعي"),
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
                val regErr = uiState.authError
                if (!regErr.isNullOrBlank()) {
                    InlineFeedbackBanner(message = regErr, isError = true)
                }

                GlassButton(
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
