package com.example.sgumobile.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.navigation.homeRouteForRole
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusMetricCard
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.CourseCard
import com.example.sgumobile.ui.components.GlassButton
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.GradeStatusBadge
import com.example.sgumobile.ui.components.GradientBackground
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.theme.CampusGradients
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassBackdropVariant
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import java.util.Locale

/**
 * Module C – Profile Hub Screen.
 * Editorial centered glass identity card with SGU brand pill CTA and clean grouped
 * frosted option cards matching Light & Dark SGU themes.
 */
@Composable
fun ProfileScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onNavigate: (CampusRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsState()
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showPreviewTools by remember { mutableStateOf(false) }

    if (showSignOutDialog) {
        CampusConfirmationDialog(
            title = bi("Sign out of SGU?", "تسجيل الخروج من SGU؟"),
            message = bi(
                "You will return to the sign-in screen. Your saved preferences and enrolled data remain synced with SGU.",
                "ستعود إلى شاشة تسجيل الدخول، وستبقى تفضيلاتك وبياناتك الجامعية محفوظة."
            ),
            confirmLabel = bi("Sign out", "تسجيل الخروج"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                showSignOutDialog = false
                appState.logout()
            },
            onDismiss = { showSignOutDialog = false }
        )
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 12.dp)
        ) {
            // Top bar: Circular back button + instant Language/Theme controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    onClick = {
                        if (uiState.backStack.size > 1) {
                            appState.navigateBack()
                        } else {
                            appState.selectBottomTab(homeRouteForRole(user.role))
                        }
                    },
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = bi("Go back", "العودة")
                )
                QuickUtilityControls(
                    isArabic = uiState.isArabic,
                    isDarkTheme = uiState.isDarkTheme,
                    onToggleLanguage = { appState.setArabic(!uiState.isArabic) },
                    onToggleTheme = { appState.setDarkTheme(!uiState.isDarkTheme) }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = bi("Profile", "حسابي"),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = glass.textPrimary
            )

            Spacer(modifier = Modifier.height(6.dp))

            BilingualSimulationContainer(
                simulationMode = uiState.simulationMode,
                emptyTitle = bi("Profile unavailable", "الملف الشخصي غير متاح"),
                emptyDescription = bi(
                    "Simulated empty state active. Return to normal mode to inspect your SGU profile.",
                    "وضع المحاكاة الفارغ قيد التفعيل. عُد للوضع العادي لعرض ملفك الجامعي."
                ),
                onResetSimulation = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Centered Frosted Identity Card with straddling top-center avatar (half above, half inside)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 46.dp),
                            intensity = GlassIntensity.Hero,
                            shape = GlassShapes.hero,
                            accentGlow = MaterialTheme.colorScheme.primary,
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 58.dp,
                                bottom = 24.dp
                            )
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = user.displayName(uiState.isArabic),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = glass.textPrimary,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(4.dp))

                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textSecondary,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = user.role.displayName(uiState.isArabic),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary
                                    )
                                    Text(
                                        text = "  ·  ",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary
                                    )
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "${user.displayFaculty(uiState.isArabic)} · ${user.universityId}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = glass.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.height(18.dp))

                                // SGU Brand Pill CTA Button
                                Surface(
                                    onClick = { onNavigate(CampusRoute.EditProfile) },
                                    shape = GlassShapes.pill,
                                    color = Color.Transparent,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 46.dp)
                                        .clip(GlassShapes.pill)
                                        .background(CampusGradients.primary, GlassShapes.pill)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 26.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = bi("Edit Profile", "تعديل الملف الشخصي"),
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // Half-outside / half-inside centered portrait avatar straddling top edge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .size(92.dp)
                                .background(Color.White, CircleShape)
                                .border(BorderStroke(1.5.dp, Color(0xFFCDE1F5)), CircleShape)
                                .padding(4.dp)
                                .clip(CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            CampusAvatar(
                                initials = user.avatarInitials,
                                size = 84.dp,
                                isOnline = user.isActive,
                                avatarRes = user.avatarRes
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Group 1: Language & Academic (clean individual frosted cards)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileOptionCard(
                            icon = Icons.Outlined.Translate,
                            title = bi("Language", "اللغة"),
                            trailingText = if (uiState.isArabic) "العربية" else "English",
                            onClick = { onNavigate(CampusRoute.LanguageAppearance) }
                        )
                        ProfileOptionCard(
                            icon = Icons.Outlined.School,
                            title = bi("Academic Profile", "الملف الأكاديمي"),
                            trailingText = if (user.role == UserRole.STUDENT && user.gpa != null) {
                                "${bi("GPA", "المعدل")} ${String.format(Locale.US, "%.2f", user.gpa)}"
                            } else {
                                user.displayDepartment(uiState.isArabic)
                            },
                            onClick = { onNavigate(CampusRoute.AcademicProfile) }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Group 2: Security & Account Management (clean individual frosted cards)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ProfileOptionCard(
                            icon = Icons.Outlined.Security,
                            title = bi("Application Security", "أمان التطبيق"),
                            trailingText = if (user.twoFactorEnabled) bi("2FA On", "مفعّل") else null,
                            onClick = { onNavigate(CampusRoute.SecuritySettings) }
                        )
                        ProfileOptionCard(
                            icon = Icons.Outlined.Devices,
                            title = bi("Manage Devices", "إدارة الأجهزة"),
                            trailingText = uiState.data.activeSessions.size.toString(),
                            onClick = { onNavigate(CampusRoute.ActiveSessions) }
                        )
                        ProfileOptionCard(
                            icon = Icons.Outlined.Notifications,
                            title = bi("Notification Preferences", "تفضيلات الإشعارات"),
                            onClick = { onNavigate(CampusRoute.NotificationSettings) }
                        )
                        ProfileOptionCard(
                            icon = Icons.Outlined.PrivacyTip,
                            title = bi("Privacy Settings", "إعدادات الخصوصية"),
                            onClick = { onNavigate(CampusRoute.PrivacySettings) }
                        )
                        ProfileOptionCard(
                            icon = Icons.Outlined.ManageAccounts,
                            title = bi("Account Settings", "إعدادات الحساب"),
                            onClick = { onNavigate(CampusRoute.AccountSettings) }
                        )
                        ProfileOptionCard(
                            icon = Icons.AutoMirrored.Outlined.HelpOutline,
                            title = bi("Help & About SGU", "المساعدة وحول SGU"),
                            onClick = { onNavigate(CampusRoute.HelpAbout) }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Expandable Prototype Role Switcher & UI State Simulation
                    GlassCard(
                        onClick = { showPreviewTools = !showPreviewTools },
                        modifier = Modifier.fillMaxWidth(),
                        intensity = GlassIntensity.UltraThin,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = glass.textPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Text(
                                text = bi("Role & UI State Preview", "معاينة الأدوار وحالات الواجهة"),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                color = glass.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showPreviewTools) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = glass.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showPreviewTools) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            GlassContainer(
                                title = bi("Role switcher", "تبديل الدور"),
                                subtitle = bi(
                                    "Preview SGU across all 7 university roles",
                                    "معاينة SGU عبر جميع أدوار الجامعة السبعة"
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UserRole.entries.forEach { role ->
                                        val selected = user.role == role
                                        FilterChip(
                                            selected = selected,
                                            onClick = { appState.switchRole(role) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            label = {
                                                Text(
                                                    text = role.displayName(uiState.isArabic),
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (selected) Icons.Default.Check else roleIcon(role),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            GlassContainer(
                                title = bi("Prototype UI state simulation", "محاكاة حالات الواجهة"),
                                subtitle = bi(
                                    "Test loading skeletons, empty, error, and offline layouts",
                                    "اختبار حالات التحميل والفراغ والخطأ وعدم الاتصال"
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    UiSimulationMode.entries.forEach { mode ->
                                        val selected = uiState.simulationMode == mode
                                        FilterChip(
                                            selected = selected,
                                            onClick = { appState.setSimulationMode(mode) },
                                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                            label = {
                                                Text(
                                                    text = bi(mode.labelEn, mode.labelAr),
                                                    style = MaterialTheme.typography.labelMedium
                                                )
                                            },
                                            leadingIcon = if (selected) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    CampusDestructiveButton(
                        text = bi("Sign out", "تسجيل الخروج"),
                        onClick = { showSignOutDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )

                    Spacer(
                        modifier = Modifier
                            .height(16.dp + LocalBottomBarHeight.current)
                            .navigationBarsPadding()
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileOptionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null
) {
    val glass = GlassTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = glass.textPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = glass.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!trailingText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trailingText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Module C – Edit Profile Screen.
 * Allows editing English/Arabic display names, phone, and bio with inline validation
 * framed inside frosted SGU glass containers.
 */
@Composable
fun EditProfileScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsState()
    val user = uiState.currentUser
    val glass = GlassTheme.colors

    var nameEn by remember(user.id) { mutableStateOf(user.nameEn) }
    var nameAr by remember(user.id) { mutableStateOf(user.nameAr) }
    var phone by remember(user.id) { mutableStateOf(user.phone) }
    var bioEn by remember(user.id) { mutableStateOf(user.bioEn) }
    var bioAr by remember(user.id) { mutableStateOf(user.bioAr) }
    var attemptedSave by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    val nameEnError = if (attemptedSave && nameEn.trim().length < 2) {
        bi("Enter your English full name.", "أدخل اسمك الكامل بالإنجليزية.")
    } else null
    val nameArError = if (attemptedSave && nameAr.trim().length < 2) {
        bi("Enter your Arabic full name.", "أدخل اسمك الكامل بالعربية.")
    } else null
    val phoneError = if (attemptedSave && phone.trim().length < 8) {
        bi("Enter a valid phone number with at least 8 digits.", "أدخل رقم هاتف صحيحاً من ٨ أرقام على الأقل.")
    } else null

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Edit profile", "تعديل الملف الشخصي"),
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
                if (savedBanner) {
                    InlineFeedbackBanner(
                        message = bi("Profile changes saved.", "تم حفظ تعديلات الملف الشخصي."),
                        isSuccess = true
                    )
                }

                // Read-only official university identity summary
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CampusAvatar(initials = user.avatarInitials, size = 56.dp, isOnline = true)
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Text(
                                text = "${bi("University ID", "الرقم الجامعي")}: ${user.universityId}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = bi(
                                    "Institutional email and ID are managed by SGU Registrar.",
                                    "تُدار بيانات البريد والرقم الجامعي من مكتب التسجيل."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                GlassContainer(title = bi("Personal information", "المعلومات الشخصية")) {
                    CampusTextField(
                        value = nameEn,
                        onValueChange = {
                            nameEn = it
                            savedBanner = false
                        },
                        label = bi("Full name (English)", "الاسم الكامل (بالإنجليزية)"),
                        errorText = nameEnError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = nameAr,
                        onValueChange = {
                            nameAr = it
                            savedBanner = false
                        },
                        label = bi("Full name (Arabic)", "الاسم الكامل (بالعربية)"),
                        errorText = nameArError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            savedBanner = false
                        },
                        label = bi("Mobile phone", "رقم الهاتف"),
                        placeholder = "+20 100 555 0199",
                        errorText = phoneError,
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        )
                    )
                }

                GlassContainer(title = bi("Academic bio", "النبذة الأكاديمية")) {
                    CampusTextField(
                        value = bioEn,
                        onValueChange = {
                            if (it.length <= 240) {
                                bioEn = it
                                savedBanner = false
                            }
                        },
                        label = bi("Bio (English)", "النبذة (بالإنجليزية)"),
                        supportingText = "${bioEn.length} / 240",
                        singleLine = false,
                        maxLines = 4
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    CampusTextField(
                        value = bioAr,
                        onValueChange = {
                            if (it.length <= 240) {
                                bioAr = it
                                savedBanner = false
                            }
                        },
                        label = bi("Bio (Arabic)", "النبذة (بالعربية)"),
                        supportingText = "${bioAr.length} / 240",
                        singleLine = false,
                        maxLines = 4
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CampusOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = onBack,
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = bi("Save changes", "حفظ التغييرات"),
                        onClick = {
                            attemptedSave = true
                            if (nameEn.trim().length >= 2 && nameAr.trim().length >= 2 && phone.trim().length >= 8) {
                                appState.updateProfile(
                                    nameEn = nameEn.trim(),
                                    nameAr = nameAr.trim(),
                                    phone = phone.trim(),
                                    bioEn = bioEn.trim(),
                                    bioAr = bioAr.trim()
                                )
                                savedBanner = true
                            }
                        },
                        prominent = true,
                        modifier = Modifier.weight(1.4f),
                        leadingIcon = {
                            Icon(
                                Icons.Default.Save,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Module C – Academic Profile Screen.
 * Institutional academic standing, degree credit progress, advisor details,
 * enrolled courses, and recent published grades over SGU frosted glass surfaces.
 */
@Composable
fun AcademicProfileScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenTranscript: () -> Unit = { appState.navigateTo(CampusRoute.TranscriptView) },
    onOpenCourses: () -> Unit = { appState.navigateTo(CampusRoute.CoursesList) }
) {
    val uiState by appState.uiState.collectAsState()
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    val enrolledCourses = uiState.data.courses.filter { it.isEnrolled }
    val visibleGrades = uiState.visibleGradesForCurrentUser.take(3)
    val creditProgress = if (user.totalRequiredCredits > 0) {
        (user.completedCredits.toFloat() / user.totalRequiredCredits.toFloat()).coerceIn(0f, 1f)
    } else 0f

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Academic profile", "الملف الأكاديمي"),
                    subtitle = bi(user.facultyEn, user.facultyAr),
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Academic Identity Hero Glass Card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoleBadgePill(role = user.role)
                        StatusBadge(
                            status = CampusStatus.Approved,
                            label = bi("Good standing", "وضع أكاديمي ممتاز")
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = user.displayName(uiState.isArabic),
                        style = MaterialTheme.typography.headlineSmall,
                        color = glass.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${user.displayFaculty(uiState.isArabic)} · ${user.displayDepartment(uiState.isArabic)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = glass.textSecondary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = glass.borderSubtle)
                    Spacer(modifier = Modifier.height(10.dp))

                    AcademicMetaRow(
                        icon = Icons.Default.Badge,
                        label = bi("University ID", "الرقم الجامعي"),
                        value = user.universityId
                    )
                    AcademicMetaRow(
                        icon = Icons.Default.Email,
                        label = bi("University email", "البريد الجامعي"),
                        value = user.email
                    )
                    if (!user.advisorNameEn.isNullOrBlank()) {
                        AcademicMetaRow(
                            icon = Icons.Default.Person,
                            label = bi("Academic advisor", "المرشد الأكاديمي"),
                            value = bi(user.advisorNameEn, user.advisorNameAr ?: user.advisorNameEn)
                        )
                    }
                    if (!user.officeLocationEn.isNullOrBlank()) {
                        AcademicMetaRow(
                            icon = Icons.Default.AccountBalance,
                            label = bi("Office location", "موقع المكتب"),
                            value = bi(user.officeLocationEn, user.officeLocationAr ?: user.officeLocationEn)
                        )
                    }
                    if (!user.officeHoursEn.isNullOrBlank()) {
                        AcademicMetaRow(
                            icon = Icons.Default.Schedule,
                            label = bi("Office hours", "الساعات المكتبية"),
                            value = bi(user.officeHoursEn, user.officeHoursAr ?: user.officeHoursEn)
                        )
                    }
                }

                // Degree Progress & GPA Metrics (Student)
                if (user.role == UserRole.STUDENT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CampusMetricCard(
                            label = bi("Cumulative GPA", "المعدل التراكمي"),
                            value = String.format(Locale.US, "%.2f", user.gpa ?: 0.0),
                            supportingText = bi("Out of 4.00", "من ٤.٠٠"),
                            modifier = Modifier.weight(1f)
                        )
                        CampusMetricCard(
                            label = bi("Completed credits", "الساعات المنجزة"),
                            value = "${user.completedCredits}",
                            supportingText = bi(
                                "${(user.totalRequiredCredits - user.completedCredits).coerceAtLeast(0)} remaining",
                                "متبقي ${(user.totalRequiredCredits - user.completedCredits).coerceAtLeast(0)} ساعة"
                            ),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bi("Degree completion", "نسبة إنجاز التخرج"),
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                text = "${(creditProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { creditProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bi(
                                "${user.completedCredits} of ${user.totalRequiredCredits} credit hours completed (${user.academicLevelEn ?: "Undergraduate"}).",
                                "تم إنجاز ${user.completedCredits} من أصل ${user.totalRequiredCredits} ساعة معتمدة (${user.academicLevelAr ?: "المرحلة الجامعية"})."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary
                        )
                    }
                }

                // Enrolled / Associated Courses
                GlassContainer(
                    title = bi("Active courses (${enrolledCourses.size})", "المقررات الحالية (${enrolledCourses.size})"),
                    subtitle = bi("Fall 2026 semester", "فصل خريف ٢٠٢٦"),
                    trailing = {
                        CampusOutlinedButton(
                            text = bi("View all", "عرض الكل"),
                            onClick = onOpenCourses
                        )
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        enrolledCourses.take(3).forEach { course ->
                            CourseCard(
                                code = course.code,
                                title = bi(course.nameEn, course.nameAr),
                                instructor = bi(course.instructorEn, course.instructorAr),
                                creditsLabel = bi("${course.credits} credits", "${course.credits} ساعات"),
                                scheduleLabel = bi(course.scheduleSummaryEn, course.scheduleSummaryAr),
                                onClick = { appState.navigateTo(CampusRoute.CourseDetail(course.id)) }
                            )
                        }
                    }
                }

                // Recent Published Grades Snapshot
                if (visibleGrades.isNotEmpty()) {
                    GlassContainer(
                        title = bi("Recent official grades", "أحدث الدرجات الرسمية"),
                        trailing = {
                            CampusOutlinedButton(
                                text = bi("Transcript", "كشف الدرجات"),
                                onClick = onOpenTranscript
                            )
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            visibleGrades.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CampusTagChip(text = item.courseCode)
                                            Text(
                                                text = bi(item.assessmentNameEn, item.assessmentNameAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = glass.textPrimary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${item.score} / ${item.maxScore} · ${item.letterGrade}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = glass.textSecondary
                                        )
                                    }
                                    GradeStatusBadge(
                                        status = item.status,
                                        isArabic = uiState.isArabic
                                    )
                                }
                                HorizontalDivider(color = glass.borderSubtle)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun AcademicMetaRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    val glass = GlassTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = glass.textPrimary,
            modifier = Modifier.weight(0.58f)
        )
    }
}
