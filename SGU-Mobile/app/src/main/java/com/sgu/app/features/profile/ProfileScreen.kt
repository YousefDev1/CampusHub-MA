package com.sgu.app.features.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.features.auth.InlineFeedbackBanner
import com.sgu.app.state.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal val SAFE_USER_ID_REGEX = Regex("[^A-Za-z0-9_-]")

/**
 * Clean, English-only Profile & Edit Profile screen with form validation, short-lived save toast, and sign out.
 */
@Composable
fun ProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
) {
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val user = profileUiState.user
    val surfaceColors = SguSurfaceTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showSignOutDialog by remember { mutableStateOf(false) }
    var avatarError by remember { mutableStateOf<String?>(null) }

    // System photo picker for updating profile avatar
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
                    isArabic = false,
                )
                if (err != null) avatarError = err
            }
        }
    }

    val initialName = user.nameEn.ifBlank { user.nameAr }
    val initialBio = user.bioEn.ifBlank { user.bioAr }

    var name by remember(user.id, initialName) { mutableStateOf(initialName) }
    var phone by remember(user.id, user.phone) { mutableStateOf(user.phone) }
    var bio by remember(user.id, initialBio) { mutableStateOf(initialBio) }
    var attemptedSave by remember { mutableStateOf(false) }
    var savedBanner by remember { mutableStateOf(false) }

    // Auto-dismiss profile saved feedback quickly (~1.8s)
    val feedbackMsg = profileUiState.bannerMessageEn
    LaunchedEffect(feedbackMsg, savedBanner, profileUiState.isBannerError) {
        if (!feedbackMsg.isNullOrBlank() || savedBanner) {
            delay(if (profileUiState.isBannerError) 3000L else 1800L)
            savedBanner = false
            profileViewModel.clearBanner()
        }
    }
    LaunchedEffect(avatarError) {
        if (!avatarError.isNullOrBlank()) {
            delay(3000L)
            avatarError = null
        }
    }

    // Client-side validation for name and optional phone number
    val nameError = if (attemptedSave && name.trim().length < 2) {
        "Name must be at least 2 characters."
    } else null
    val phoneError = if (attemptedSave && phone.isNotBlank() && phone.filter { it.isDigit() }.length < 8) {
        "Enter a valid phone number (at least 8 digits)."
    } else null

    if (showSignOutDialog) {
        SguConfirmationDialog(
            title = "Sign out?",
            message = "You will return to the sign-in screen.",
            confirmLabel = "Sign out",
            dismissLabel = "Cancel",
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
                title = "Profile",
                subtitle = user.role.displayNameEn,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = SguSpacing.screenHorizontal, vertical = SguSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.md),
        ) {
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
                    message = "Profile saved.",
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
                        text = user.displayName(false),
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
                        text = "Change photo",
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
                        label = "Full name",
                        errorText = nameError,
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    )
                    SguTextField(
                        value = phone,
                        onValueChange = { phone = it; savedBanner = false },
                        label = "Phone",
                        placeholder = "Optional",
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
                        label = "Bio",
                        supportingText = "${bio.length} / 240",
                        singleLine = false,
                        maxLines = 4,
                    )

                    val isBusy = profileUiState.isSavingProfile || profileUiState.isUploadingAvatar
                    SguPrimaryButton(
                        text = if (isBusy) "Saving..." else "Save changes",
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
                text = "Sign out",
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
