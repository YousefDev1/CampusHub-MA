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

@Composable
fun EditProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() }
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

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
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
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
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
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero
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
                            SguAvatar(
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
                            SguOutlinedButton(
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

                SguSectionContainer(title = bi("Personal information", "المعلومات الشخصية")) {
                    SguTextField(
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

                    SguTextField(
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
                            imeAction = ImeAction.Next
                        )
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
                        maxLines = 4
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
                        maxLines = 4
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SguOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = onBack,
                        modifier = Modifier.weight(1f)
                    )
                    val isBusy = profileUiState.isSavingProfile || profileUiState.isUploadingAvatar
                    SguActionButton(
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
