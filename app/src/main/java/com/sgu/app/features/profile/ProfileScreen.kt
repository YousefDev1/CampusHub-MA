package com.sgu.app.features.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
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
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.state.SguAppState
import com.sgu.app.state.logout
import kotlinx.coroutines.launch

internal val SAFE_USER_ID_REGEX = Regex("[^A-Za-z0-9_-]")

/**
 * Clean, minimal Profile & Edit Profile screen with form validation, language/theme toggles, and sign out.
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

    val initialName = if (uiState.isArabic) user.nameAr.ifBlank { user.nameEn } else user.nameEn.ifBlank { user.nameAr }
    val initialBio = if (uiState.isArabic) user.bioAr.ifBlank { user.bioEn } else user.bioEn.ifBlank { user.bioAr }

    var name by remember(user.id, initialName) { mutableStateOf(initialName) }
    var phone by remember(user.id, user.phone) { mutableStateOf(user.phone) }
    var bio by remember(user.id, initialBio) { mutableStateOf(initialBio) }
    var attemptedSave by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    val nameError = if (attemptedSave && name.trim().length < 2) {
        bi("Name must be at least 2 characters.", "الاسم يجب أن يكون حرفين على الأقل.")
    } else null
    val phoneError = if (attemptedSave && phone.isNotBlank() && phone.filter { it.isDigit() }.length < 8) {
        bi("Enter a valid phone number (at least 8 digits).", "أدخل رقم هاتف صحيحاً (8 أرقام على الأقل).")
    } else null

    if (showSignOutDialog) {
        SguConfirmationDialog(
            title = bi("Sign out?", "تسجيل الخروج؟"),
            message = bi("You will return to the sign-in screen.", "ستعود إلى شاشة تسجيل الدخول."),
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

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Profile", "حسابي"),
                subtitle = bi(user.role.displayNameEn, user.role.displayNameAr),
                actions = {
                    IconButton(onClick = { appState.toggleLanguage() }) {
                        Text(
                            text = if (uiState.isArabic) "EN" else "ع",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = { appState.toggleDarkTheme() }) {
                        Icon(
                            imageVector = if (uiState.isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = bi("Toggle theme", "تبديل المظهر"),
                            tint = MaterialTheme.colorScheme.primary,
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
                .padding(horizontal = SguSpacing.screenHorizontal, vertical = SguSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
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
                    message = bi("Profile saved.", "تم حفظ الملف الشخصي."),
                    isSuccess = true,
                )
            }

            // Identity Card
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(80.dp)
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

                    Text(
                        text = user.displayName(uiState.isArabic),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = surfaceColors.textPrimary,
                        textAlign = TextAlign.Center,
                    )

                    val subLine = listOf(user.universityId, user.email).filter { it.isNotBlank() }.joinToString(" · ")
                    if (subLine.isNotBlank()) {
                        Text(
                            text = subLine,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = surfaceColors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    SguOutlinedButton(
                        text = bi("Change photo", "تغيير الصورة"),
                        enabled = !profileUiState.isUploadingAvatar,
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                    )
                }
            }

            // Edit Profile Form Card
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
                        value = name,
                        onValueChange = { name = it; savedBanner = false },
                        label = bi("Full name", "الاسم الكامل"),
                        errorText = nameError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                    SguTextField(
                        value = phone,
                        onValueChange = { phone = it; savedBanner = false },
                        label = bi("Phone", "رقم الهاتف"),
                        placeholder = bi("Optional", "اختياري"),
                        errorText = phoneError,
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    SguTextField(
                        value = bio,
                        onValueChange = {
                            if (it.length <= 240) {
                                bio = it
                                savedBanner = false
                            }
                        },
                        label = bi("Bio", "النبذة"),
                        supportingText = "${bio.length} / 240",
                        singleLine = false,
                        maxLines = 4,
                    )

                    val isBusy = profileUiState.isSavingProfile || profileUiState.isUploadingAvatar
                    SguPrimaryButton(
                        text = if (isBusy) bi("Saving...", "جاري الحفظ...") else bi("Save changes", "حفظ التغييرات"),
                        onClick = {
                            attemptedSave = true
                            val validName = name.trim().length >= 2
                            val validPhone = phone.isBlank() || phone.filter { it.isDigit() }.length >= 8
                            if (validName && validPhone) {
                                savedBanner = false
                                val cleanName = name.trim()
                                val cleanBio = bio.trim()
                                profileViewModel.updateProfile(
                                    nameEn = cleanName,
                                    nameAr = cleanName,
                                    phone = phone.trim(),
                                    bioEn = cleanBio,
                                    bioAr = cleanBio,
                                ) { ok -> savedBanner = ok }
                            }
                        },
                        enabled = !isBusy,
                        loading = isBusy,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                    )
                }
            }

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
