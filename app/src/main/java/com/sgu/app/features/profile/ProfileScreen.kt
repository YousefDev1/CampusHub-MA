package com.sgu.app.features.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguDestructiveButton
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.outwardAmbientShadow
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.state.SguAppState
import com.sgu.app.state.logout
import kotlinx.coroutines.launch

internal val SAFE_USER_ID_REGEX = Regex("[^A-Za-z0-9_-]")

/**
 * Module C – Direct Profile & Edit Profile Screen.
 * Combines identity summary, avatar upload, direct editable profile fields,
 * language/theme toggles, and sign out on one clean screen.
 */
@Composable
fun ProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val surfaceColors = SguSurfaceTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSignOutDialog by remember { mutableStateOf(false) }
    var avatarError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            avatarError = null
            scope.launch {
                val err = saveAndUploadProfileAvatar(
                    context = context,
                    uri = uri,
                    userId = user.id,
                    profileViewModel = profileViewModel,
                    isArabic = uiState.isArabic,
                )
                if (err != null) avatarError = err
            }
        }
    }

    var phone by remember(user.id, user.phone) { mutableStateOf(user.phone) }
    var bioEn by remember(user.id, user.bioEn) { mutableStateOf(user.bioEn) }
    var bioAr by remember(user.id, user.bioAr) { mutableStateOf(user.bioAr) }
    var attemptedSave by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    val phoneError = if (attemptedSave && phone.isNotBlank() && phone.filter { it.isDigit() }.length < 8) {
        bi("Enter a valid phone number with at least 8 digits.", "أدخل رقم هاتف صحيحاً من ٨ أرقام على الأقل.")
    } else null

    if (showSignOutDialog) {
        SguConfirmationDialog(
            title = bi("Sign out of SGU?", "تسجيل الخروج من SGU؟"),
            message = bi(
                "You will return to the sign-in screen. Your saved preferences and enrolled data remain synced with SGU.",
                "ستعود إلى شاشة تسجيل الدخول، وستبقى تفضيلاتك وبياناتك الجامعية محفوظة.",
            ),
            confirmLabel = bi("Sign out", "تسجيل الخروج"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                showSignOutDialog = false
                appState.logout()
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    SguScreenBackdrop(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("My Profile", "حسابي"),
                    subtitle = bi(user.role.displayNameEn, user.role.displayNameAr),
                    actions = {
                        ProfileHeaderToggleButton(
                            onClick = { appState.toggleLanguage() },
                            isDarkTheme = uiState.isDarkTheme,
                            contentDescription = bi("Switch language", "تبديل اللغة"),
                        ) {
                            Text(
                                text = if (uiState.isArabic) "EN" else "ع",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = surfaceColors.iconAccent,
                            )
                        }
                        ProfileHeaderToggleButton(
                            onClick = { appState.toggleDarkTheme() },
                            isDarkTheme = uiState.isDarkTheme,
                            contentDescription = if (uiState.isDarkTheme) {
                                bi("Switch to light mode", "التبديل للوضع الفاتح")
                            } else {
                                bi("Switch to dark mode", "التبديل للوضع الداكن")
                            },
                        ) {
                            Icon(
                                imageVector = if (uiState.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                val feedbackMsg = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn
                if (!avatarError.isNullOrBlank()) {
                    InlineFeedbackBanner(message = avatarError!!, isError = true)
                } else if (!feedbackMsg.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = feedbackMsg,
                        isError = profileUiState.isBannerError,
                        isSuccess = !profileUiState.isBannerError,
                    )
                } else if (savedBanner) {
                    InlineFeedbackBanner(
                        message = bi("Profile changes saved.", "تم حفظ تعديلات الملف الشخصي."),
                        isSuccess = true,
                    )
                }

                // Identity & Avatar Card
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Regular,
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                                .padding(3.dp)
                                .clip(CircleShape)
                                .clickable(enabled = !profileUiState.isUploadingAvatar) {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            SguAvatar(
                                initials = user.avatarInitials,
                                size = 76.dp,
                                isOnline = false,
                                avatarRes = user.avatarRes,
                                avatarPath = user.avatarLocalPath,
                                avatarUrl = user.avatarUrl,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = user.displayName(uiState.isArabic),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = surfaceColors.textPrimary,
                            textAlign = TextAlign.Center,
                        )

                        if (user.universityId.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = user.universityId,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        if (user.email.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = user.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        SguOutlinedButton(
                            text = bi("Change photo", "تغيير الصورة"),
                            enabled = !profileUiState.isUploadingAvatar,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                        )
                    }
                }

                // Direct Editable Contact & Bio Form
                SguSectionContainer(title = bi("Contact details", "بيانات التواصل")) {
                    SguTextField(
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
                            imeAction = ImeAction.Next,
                        ),
                    )
                }

                SguSectionContainer(title = bi("Academic bio", "النبذة الأكاديمية")) {
                    SguTextField(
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
                        maxLines = 4,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    SguTextField(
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
                        maxLines = 4,
                    )
                }

                val isBusy = profileUiState.isSavingProfile || profileUiState.isUploadingAvatar
                SguPrimaryButton(
                    text = if (isBusy) bi("Saving...", "جاري الحفظ...") else bi("Save changes", "حفظ التغييرات"),
                    onClick = {
                        attemptedSave = true
                        val validPhone = phone.isBlank() || phone.filter { it.isDigit() }.length >= 8
                        if (validPhone) {
                            savedBanner = false
                            profileViewModel.updateProfile(
                                nameEn = user.nameEn,
                                nameAr = user.nameAr,
                                phone = phone.trim(),
                                bioEn = bioEn.trim(),
                                bioAr = bioAr.trim(),
                            ) { ok ->
                                savedBanner = ok
                            }
                        }
                    },
                    enabled = !isBusy,
                    loading = isBusy,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                SguDestructiveButton(
                    text = bi("Sign out", "تسجيل الخروج"),
                    onClick = { showSignOutDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )

                Spacer(
                    modifier = Modifier
                        .height(16.dp + LocalBottomBarHeight.current)
                        .navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun ProfileHeaderToggleButton(
    onClick: () -> Unit,
    isDarkTheme: Boolean,
    contentDescription: String,
    content: @Composable () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        label = "profileHeaderToggleScale",
    )
    val borderColor = surfaceColors.iconAccent.copy(alpha = if (isDarkTheme) 0.42f else 0.28f)
    val fillColor = if (isDarkTheme) Color(0xFF141C2E) else Color.White

    IconButton(
        onClick = onClick,
        modifier = Modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .semantics { this.contentDescription = contentDescription }
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        interactionSource = interactionSource,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .outwardAmbientShadow(
                    shape = CircleShape,
                    elevation = SguSurfaceElevation.subtle,
                    color = surfaceColors.ambientShadowColor,
                )
                .clip(CircleShape)
                .background(fillColor, CircleShape)
                .border(1.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
