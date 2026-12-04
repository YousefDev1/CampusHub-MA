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
import androidx.compose.ui.graphics.RectangleShape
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
import com.sgu.app.navigation.SguRoute
import com.sgu.app.network.BackendConfig
import com.sgu.app.navigation.homeRouteForRole
import com.sgu.app.state.*
import com.sgu.app.ui.components.cards.SguAvatar
import com.sgu.app.ui.components.feedback.SguConfirmationDialog
import com.sgu.app.ui.components.buttons.SguDestructiveButton
import com.sgu.app.ui.components.cards.SguMetricCard
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.feedback.SguStatus
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.inputs.SguTextField
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.components.cards.CourseCard
import com.sgu.app.ui.components.surfaces.SguActionButton
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguIconButton
import com.sgu.app.ui.components.feedback.GradeStatusBadge
import com.sgu.app.ui.components.surfaces.SguScreenBackdrop
import com.sgu.app.ui.components.media.SafeUriReadResult
import com.sgu.app.ui.components.media.SafeUriReader
import com.sgu.app.ui.components.media.prepareMediaBytesForUpload
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.SguGradients
import com.sgu.app.ui.theme.SguTheme
import com.sgu.app.ui.theme.SguBackdropVariant
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal val SAFE_USER_ID_REGEX = Regex("[^A-Za-z0-9_-]")

/**
 * Module C – Profile Hub Screen.
 * Editorial centered glass identity card with SGU brand pill CTA and clean grouped
 * frosted option cards matching Light & Dark SGU themes.
 */
@Composable
fun ProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
    onNavigate: (SguRoute) -> Unit = { appState.navigateTo(it) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val glass = SguSurfaceTheme.colors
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
        SguConfirmationDialog(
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
                            .padding(5.dp)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        SguAvatar(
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
                            onNavigate(SguRoute.EditProfile)
                        },
                        shape = SguSurfaceShapes.pill,
                        color = Color.White.copy(alpha = 0.14f)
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

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 12.dp)
        ) {
            // Header row with Language toggle (left), Profile title (center), Dark/Light toggle (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    onClick = { appState.toggleLanguage() },
                    shape = RectangleShape,
                    color = glass.fallbackFillRegular,
                    modifier = Modifier
                        .defaultMinSize(minWidth = 44.dp, minHeight = 42.dp)
                        .border(
                            0.5.dp,
                            if (uiState.isDarkTheme) Color(0x24E2E8F0) else Color(0x1A0F172A),
                            RectangleShape
                        )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (uiState.isArabic) "EN" else "ع",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = glass.textPrimary
                        )
                    }
                }

                Text(
                    text = bi("My Profile", "حــســابــي"),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = glass.textPrimary,
                    textAlign = TextAlign.Center
                )

                SguIconButton(
                    onClick = { appState.toggleDarkTheme() },
                    icon = if (uiState.isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                    contentDescription = if (uiState.isDarkTheme) {
                        bi("Switch to light mode", "التبديل للوضع الفاتح")
                    } else {
                        bi("Switch to dark mode", "التبديل للوضع الداكن")
                    },
                    tint = glass.textPrimary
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

                // Clean centered identity stack: Avatar -> Name -> Code -> Gmail
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                            .padding(3.dp)
                            .clip(CircleShape)
                            .clickable { showAvatarPreview = true },
                        contentAlignment = Alignment.Center
                    ) {
                        SguAvatar(
                            initials = user.avatarInitials,
                            size = 78.dp,
                            isOnline = false,
                            avatarRes = user.avatarRes,
                            avatarPath = user.avatarLocalPath,
                            avatarUrl = user.avatarUrl
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = user.displayName(uiState.isArabic),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = glass.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (user.universityId.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = user.universityId,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Medium
                            ),
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    if (user.email.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = glass.textSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Single-column full-width list (one item per row)
                val (roleIcon, roleTitle, roleSubtitle, roleRoute) = when (user.role) {
                    UserRole.STUDENT -> RoleShortcutSpec(
                        Icons.Outlined.School,
                        bi("Academic Profile", "الـمـلـف الاكـاديــمـي"),
                        if (user.gpa != null) {
                            "${bi("GPA", "المعدل")} ${String.format(Locale.US, "%.2f", user.gpa)}"
                        } else {
                            user.displayDepartment(uiState.isArabic)
                        },
                        SguRoute.AcademicProfile
                    )
                    UserRole.ADMIN -> RoleShortcutSpec(
                        Icons.Outlined.Settings,
                        bi("System Settings", "إعدادات النظام"),
                        bi("Governance", "إدارة النظام"),
                        SguRoute.RoleManage
                    )
                    UserRole.TEACHING_ASSISTANT -> RoleShortcutSpec(
                        Icons.Outlined.Grading,
                        bi("Gradebook", "إدارة الدرجات"),
                        bi("Courses", "المقررات"),
                        SguRoute.RoleManage
                    )
                    UserRole.STAFF_DEPT_HEAD -> RoleShortcutSpec(
                        Icons.Outlined.FactCheck,
                        bi("Approvals", "اعتماد الدرجات"),
                        user.displayDepartment(uiState.isArabic),
                        SguRoute.RoleManage
                    )
                    UserRole.STAFF_ACADEMIC_AFFAIRS -> RoleShortcutSpec(
                        Icons.Outlined.Publish,
                        bi("Grade Publishing", "نشر النتائج"),
                        bi("Registrar", "التسجيل"),
                        SguRoute.RoleManage
                    )
                    UserRole.STAFF_STUDENT_AFFAIRS -> RoleShortcutSpec(
                        Icons.AutoMirrored.Outlined.Assignment,
                        bi("Student Requests", "طلبات الطلاب"),
                        bi("Affairs", "شؤون الطلاب"),
                        SguRoute.MyRequests
                    )
                    UserRole.STAFF_SUPPORT -> RoleShortcutSpec(
                        Icons.Outlined.SupportAgent,
                        bi("Support Tickets", "تذاكر الدعم"),
                        bi("IT Desk", "الدعم الفني"),
                        SguRoute.SupportTickets
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileOptionCard(
                        icon = Icons.Default.Edit,
                        title = bi("Edit profile", "تــعــديــل الـمـلــف الـشــخــصــي"),
                        onClick = { onNavigate(SguRoute.EditProfile) }
                    )
                    ProfileOptionCard(
                        icon = roleIcon,
                        title = roleTitle,
                        trailingText = roleSubtitle,
                        onClick = { onNavigate(roleRoute) }
                    )
                    ProfileOptionCard(
                        icon = Icons.Outlined.Security,
                        title = bi("App security", "أمـــــــان الــتــطــبـــيـــق"),
                        trailingText = if (user.twoFactorEnabled) bi("2FA On", "التحقق مفعّل") else null,
                        onClick = { onNavigate(SguRoute.SecuritySettings) }
                    )
                    ProfileOptionCard(
                        icon = Icons.Outlined.Devices,
                        title = bi("Active devices", "ادارة الأجـــــــــهــــــزة"),
                        trailingText = bi("${profileUiState.activeSessions.size} active", "${profileUiState.activeSessions.size} نشط"),
                        onClick = { onNavigate(SguRoute.ActiveSessions) }
                    )
                    ProfileOptionCard(
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
                        title = bi("About app", "حـــول التــــطــبــيــق"),
                        trailingText = "v${BackendConfig.APP_VERSION_NAME}",
                        onClick = { onNavigate(SguRoute.HelpAbout) }
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                SguDestructiveButton(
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

private data class RoleShortcutSpec(val icon: ImageVector, val title: String, val subtitle: String, val route: SguRoute)

@Composable
private fun ProfileOptionCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingText: String? = null,
    iconTint: Color = SguSurfaceTheme.colors.textPrimary,
    titleColor: Color = SguSurfaceTheme.colors.textPrimary,
    enabled: Boolean = true
) {
    val glass = SguSurfaceTheme.colors
    SguCard(
        onClick = if (enabled) onClick else null,
        modifier = modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        shape = RectangleShape,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) iconTint else glass.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) titleColor else glass.textSecondary,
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
            Spacer(modifier = Modifier.width(6.dp))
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
