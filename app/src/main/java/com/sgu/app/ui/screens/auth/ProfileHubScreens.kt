package com.sgu.app.ui.screens.auth

import android.content.Context
import android.net.Uri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.profile.ProfileViewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.FactCheck
import androidx.compose.material.icons.outlined.Grading
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.graphics.graphicsLayer
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.BackendConfig
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusDestructiveButton
import com.sgu.app.ui.components.cards.CampusMetricCard
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.cards.CourseCard
import com.sgu.app.ui.components.glass.GlassButton
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.feedback.GradeStatusBadge
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.media.SafeUriReadResult
import com.sgu.app.ui.components.media.SafeUriReader
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.CampusGradients
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val SAFE_USER_ID_REGEX = Regex("[^A-Za-z0-9_-]")

/**
 * Module C – Profile Hub Screen.
 * Editorial centered glass identity card with SGU brand pill CTA and clean grouped
 * frosted option cards matching Light & Dark SGU themes.
 */
@Composable
fun ProfileScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
    onNavigate: (CampusRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val glass = GlassTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var avatarError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            avatarError = null
            scope.launch {
                val err = saveAndUploadProfileAvatar(
                    context = context,
                    uri = uri,
                    userId = user.id,
                    profileViewModel = profileViewModel,
                    isArabic = uiState.isArabic
                )
                if (err != null) avatarError = err
            }
        }
    }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showAvatarPreview by remember { mutableStateOf(false) }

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


    if (showAvatarPreview) {
        Dialog(
            onDismissRequest = { showAvatarPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var appeared by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { appeared = true }
            val scale by animateFloatAsState(
                targetValue = if (appeared) 1f else 0.72f,
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "instagramAvatarScale"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showAvatarPreview = false },
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = { showAvatarPreview = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = bi("Close", "إغلاق"),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {}
                ) {
                    Box(
                        modifier = Modifier
                            .size(268.dp)
                            .border(BorderStroke(2.5.dp, Color.White.copy(alpha = 0.35f)), CircleShape)
                            .padding(5.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        CampusAvatar(
                            initials = user.avatarInitials,
                            size = 258.dp,
                            isOnline = false,
                            avatarRes = user.avatarRes,
                            avatarPath = user.avatarLocalPath,
                            avatarUrl = user.avatarUrl
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = user.displayName(uiState.isArabic),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = user.universityId.ifBlank { user.email },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                    }

                    Surface(
                        onClick = {
                            showAvatarPreview = false
                            onNavigate(CampusRoute.EditProfile)
                        },
                        shape = GlassShapes.pill,
                        color = Color.White.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = bi("Change Photo", "تغيير الصورة"),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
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
            // Clean centered Profile title (no back arrow, no duplicate language toggle)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = bi("My Profile", "حسابي"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                avatarError?.let { err ->
                    InlineFeedbackBanner(
                        message = err,
                        isError = true,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                }
                    // Centered Frosted Identity Card with straddling top-center avatar (half above, half inside)
                    Box(modifier = Modifier.fillMaxWidth()) {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 34.dp),
                            intensity = GlassIntensity.Hero,
                            shape = GlassShapes.hero,
                            accentGlow = MaterialTheme.colorScheme.primary,
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 40.dp,
                                bottom = 14.dp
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

                                Spacer(modifier = Modifier.height(10.dp))

                                // SGU Brand Pill CTA Button
                                Surface(
                                    onClick = { onNavigate(CampusRoute.EditProfile) },
                                    shape = GlassShapes.pill,
                                    color = Color.Transparent,
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 38.dp)
                                        .clip(GlassShapes.pill)
                                        .background(CampusGradients.primary, GlassShapes.pill)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                if (user.role == UserRole.STUDENT) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Surface(
                                        onClick = { onNavigate(CampusRoute.PersonalDossier) },
                                        shape = GlassShapes.pill,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.School,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = bi("Personal Dossier & Military Education", "ملفي الشخصي والتربية العسكرية"),
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Half-outside / half-inside centered portrait avatar straddling top edge
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .size(70.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                .border(BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant), CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .clickable { showAvatarPreview = true },
                            contentAlignment = Alignment.Center
                        ) {
                            CampusAvatar(
                                initials = user.avatarInitials,
                                size = 64.dp,
                                isOnline = false,
                                avatarRes = user.avatarRes,
                                avatarPath = user.avatarLocalPath,
                                avatarUrl = user.avatarUrl
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    // Sleek 4x2 Bento Settings Grid (all 8 controls visible on 1 screen, zero duplication)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val (roleIcon, roleTitle, roleSubtitle, roleRoute) = when (user.role) {
                                UserRole.STUDENT -> RoleShortcutSpec(
                                    Icons.Outlined.School,
                                    bi("Academic Profile", "الملف الأكاديمي"),
                                    if (user.gpa != null) {
                                        "${bi("GPA", "المعدل")} ${String.format(Locale.US, "%.2f", user.gpa)}"
                                    } else {
                                        user.displayDepartment(uiState.isArabic)
                                    },
                                    CampusRoute.AcademicProfile
                                )
                                UserRole.ADMIN -> RoleShortcutSpec(
                                    Icons.Outlined.Settings,
                                    bi("System Settings", "إعدادات النظام"),
                                    bi("Governance", "إدارة النظام"),
                                    CampusRoute.RoleManage
                                )
                                UserRole.TEACHING_ASSISTANT -> RoleShortcutSpec(
                                    Icons.Outlined.Grading,
                                    bi("Gradebook", "إدارة الدرجات"),
                                    bi("Courses", "المقررات"),
                                    CampusRoute.RoleManage
                                )
                                UserRole.STAFF_DEPT_HEAD -> RoleShortcutSpec(
                                    Icons.Outlined.FactCheck,
                                    bi("Approvals", "اعتماد الدرجات"),
                                    user.displayDepartment(uiState.isArabic),
                                    CampusRoute.RoleManage
                                )
                                UserRole.STAFF_ACADEMIC_AFFAIRS -> RoleShortcutSpec(
                                    Icons.Outlined.Publish,
                                    bi("Grade Publishing", "نشر النتائج"),
                                    bi("Registrar", "التسجيل"),
                                    CampusRoute.RoleManage
                                )
                                UserRole.STAFF_STUDENT_AFFAIRS -> RoleShortcutSpec(
                                    Icons.AutoMirrored.Outlined.Assignment,
                                    bi("Student Requests", "طلبات الطلاب"),
                                    bi("Affairs", "شؤون الطلاب"),
                                    CampusRoute.MyRequests
                                )
                                UserRole.STAFF_SUPPORT -> RoleShortcutSpec(
                                    Icons.Outlined.SupportAgent,
                                    bi("Support Tickets", "تذاكر الدعم"),
                                    bi("IT Desk", "الدعم الفني"),
                                    CampusRoute.SupportTickets
                                )
                            }
                            ProfileBentoTile(
                                icon = roleIcon,
                                title = roleTitle,
                                subtitle = roleSubtitle,
                                onClick = { onNavigate(roleRoute) },
                                modifier = Modifier.weight(1f)
                            )
                            ProfileBentoTile(
                                icon = Icons.Outlined.Translate,
                                title = bi("Language & Theme", "اللغة والمظهر"),
                                subtitle = if (uiState.isArabic) "العربية" else "English",
                                onClick = { onNavigate(CampusRoute.LanguageAppearance) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileBentoTile(
                                icon = Icons.Outlined.Security,
                                title = bi("App Security", "أمان التطبيق"),
                                subtitle = if (user.twoFactorEnabled) bi("2FA On", "التحقق مفعّل") else bi("Password & 2FA", "الحماية"),
                                onClick = { onNavigate(CampusRoute.SecuritySettings) },
                                modifier = Modifier.weight(1f)
                            )
                            ProfileBentoTile(
                                icon = Icons.Outlined.Devices,
                                title = bi("Active Devices", "إدارة الأجهزة"),
                                subtitle = bi("${profileUiState.activeSessions.size} active", "${profileUiState.activeSessions.size} نشط"),
                                onClick = { onNavigate(CampusRoute.ActiveSessions) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (user.role == UserRole.STUDENT) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ProfileBentoTile(
                                    icon = Icons.Outlined.Notifications,
                                    title = bi("Notifications", "الإشعارات"),
                                    subtitle = bi("Alerts & quiet hours", "التنبيهات"),
                                    onClick = { onNavigate(CampusRoute.NotificationSettings) },
                                    modifier = Modifier.weight(1f)
                                )
                                ProfileBentoTile(
                                    icon = Icons.Outlined.PrivacyTip,
                                    title = bi("Privacy", "الخصوصية"),
                                    subtitle = bi("Visibility", "الظهور"),
                                    onClick = { onNavigate(CampusRoute.PrivacySettings) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileBentoTile(
                                icon = Icons.Outlined.ManageAccounts,
                                title = bi("Account", "الحساب"),
                                subtitle = bi("Data & export", "البيانات"),
                                onClick = { onNavigate(CampusRoute.AccountSettings) },
                                modifier = Modifier.weight(1f)
                            )
                            ProfileBentoTile(
                                icon = Icons.AutoMirrored.Outlined.HelpOutline,
                                title = bi("Help & About", "المساعدة"),
                                subtitle = "v${BackendConfig.APP_VERSION_NAME}",
                                onClick = { onNavigate(CampusRoute.HelpAbout) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(26.dp))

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

private data class RoleShortcutSpec(val icon: ImageVector, val title: String, val subtitle: String, val route: CampusRoute)

@Composable
private fun ProfileBentoTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = GlassTheme.colors
    GlassCard(
        onClick = onClick,
        modifier = modifier,
        intensity = GlassIntensity.Regular,
        shape = RoundedCornerShape(16.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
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
    profileViewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val glass = GlassTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var avatarError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            avatarError = null
            scope.launch {
                val err = saveAndUploadProfileAvatar(
                    context = context,
                    uri = uri,
                    userId = user.id,
                    profileViewModel = profileViewModel,
                    isArabic = uiState.isArabic
                )
                if (err != null) avatarError = err
            }
        }
    }

    var nameEn by remember(user.id, user.nameEn) { mutableStateOf(user.nameEn) }
    var nameAr by remember(user.id, user.nameAr) { mutableStateOf(user.nameAr) }
    var phone by remember(user.id, user.phone) { mutableStateOf(user.phone) }
    var bioEn by remember(user.id, user.bioEn) { mutableStateOf(user.bioEn) }
    var bioAr by remember(user.id, user.bioAr) { mutableStateOf(user.bioAr) }
    var attemptedSave by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    val nameEnError = if (attemptedSave && nameEn.trim().length < 2) {
        bi("Enter your English full name.", "أدخل اسمك الكامل بالإنجليزية.")
    } else null
    val nameArError = if (attemptedSave && nameAr.isNotBlank() && nameAr.trim().length < 2) {
        bi("Enter a valid Arabic name.", "أدخل اسماً عربياً صحيحاً.")
    } else null
    val phoneError = if (attemptedSave && phone.isNotBlank() && phone.trim().length < 8) {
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
                val feedbackMsg = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!avatarError.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = avatarError!!,
                        isError = true
                    )
                } else if (!feedbackMsg.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = feedbackMsg,
                        isError = profileUiState.isBannerError,
                        isSuccess = !profileUiState.isBannerError
                    )
                } else if (savedBanner) {
                    InlineFeedbackBanner(
                        message = bi("Profile changes saved on server.", "تم حفظ تعديلات الملف الشخصي على الخادم."),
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
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = !profileUiState.isUploadingAvatar) {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            CampusAvatar(
                                initials = user.avatarInitials,
                                size = 64.dp,
                                isOnline = false,
                                avatarRes = user.avatarRes,
                                avatarPath = user.avatarLocalPath,
                                avatarUrl = user.avatarUrl
                            )
                        }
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
                            Spacer(modifier = Modifier.height(6.dp))
                            CampusOutlinedButton(
                                text = bi("Change photo", "تغيير الصورة"),
                                enabled = !profileUiState.isUploadingAvatar,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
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
                        placeholder = bi("Enter mobile phone", "أدخل رقم الهاتف"),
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
                    val isBusy = profileUiState.isSavingProfile || profileUiState.isUploadingAvatar
                    GlassButton(
                        text = if (isBusy) bi("Saving...", "جاري الحفظ...") else bi("Save changes", "حفظ التغييرات"),
                        onClick = {
                            attemptedSave = true
                            val validAr = nameAr.isBlank() || nameAr.trim().length >= 2
                            val validPhone = phone.isBlank() || phone.trim().length >= 8
                            if (nameEn.trim().length >= 2 && validAr && validPhone) {
                                savedBanner = false
                                profileViewModel.updateProfile(
                                    nameEn = nameEn.trim(),
                                    nameAr = nameAr.trim(),
                                    phone = phone.trim(),
                                    bioEn = bioEn.trim(),
                                    bioAr = bioAr.trim()
                                ) { ok ->
                                    savedBanner = ok
                                }
                            }
                        },
                        enabled = !isBusy,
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
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    val enrolledCourses = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }
    }
    val visibleGrades = remember(uiState.data.grades, user.role) {
        uiState.visibleGradesForCurrentUser.take(3)
    }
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
                            value = user.gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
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
                    subtitle = uiState.data.currentTermLabel.ifBlank { bi("Current semester", "الفصل الحالي") },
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

private suspend fun saveAndUploadProfileAvatar(
    context: Context,
    uri: Uri,
    userId: String,
    profileViewModel: ProfileViewModel,
    isArabic: Boolean
): String? {
    return when (val readResult = SafeUriReader.readUri(
        context = context,
        uri = uri,
        defaultFileName = "avatar.jpg",
        defaultMimeType = "image/jpeg"
    )) {
        is SafeUriReadResult.TooLarge -> bi(
            "Image exceeds the 15 MB upload limit.",
            "يتجاوز حجم الصورة الحد الأقصى للرفع (١٥ ميجابايت).",
            isArabic = isArabic
        )
        SafeUriReadResult.EmptyOrUnreadable -> bi(
            "Unable to read the selected image.",
            "تعذر قراءة الصورة المختارة.",
            isArabic = isArabic
        )
        is SafeUriReadResult.Success -> {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val (uploadBytes, _, uploadMime) = prepareMediaBytesForUpload(
                        bytes = readResult.bytes,
                        filename = readResult.fileName,
                        mimeType = readResult.mimeType,
                        maxDimension = 1024,
                        jpegQuality = 85
                    )
                    val ext = when {
                        uploadMime.contains("png", ignoreCase = true) -> "png"
                        uploadMime.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    val avatarsDir = java.io.File(context.filesDir, "avatars").apply { mkdirs() }
                    val safeId = userId.replace(SAFE_USER_ID_REGEX, "_")
                    val destFile = java.io.File(avatarsDir, "avatar_${safeId}_${System.currentTimeMillis()}.$ext")
                    destFile.writeBytes(uploadBytes)
                    Triple(destFile.absolutePath, uploadBytes, destFile.name to uploadMime)
                }.getOrNull()
            }
            if (saved == null) {
                bi(
                    "Unable to process the selected image.",
                    "تعذر معالجة الصورة المختارة.",
                    isArabic = isArabic
                )
            } else {
                val (localPath, uploadBytes, nameAndMime) = saved
                profileViewModel.updateProfileAvatar(
                    localPath = localPath,
                    bytes = uploadBytes,
                    filename = nameAndMime.first,
                    mimeType = nameAndMime.second
                )
                null
            }
        }
    }
}
