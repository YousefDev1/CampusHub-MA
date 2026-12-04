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
fun AcademicProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenTranscript: () -> Unit = { appState.navigateTo(SguRoute.TranscriptView) },
    onOpenCourses: () -> Unit = { appState.navigateTo(SguRoute.CoursesList) }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val user = uiState.currentUser
    val glass = SguSurfaceTheme.colors
    val enrolledCourses = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }
    }
    val visibleGrades = remember(uiState.data.grades, user.role) {
        uiState.visibleGradesForCurrentUser.take(3)
    }
    val creditProgress = if (user.totalRequiredCredits > 0) {
        (user.completedCredits.toFloat() / user.totalRequiredCredits.toFloat()).coerceIn(0f, 1f)
    } else 0f

    SguScreenBackdrop(
        modifier = modifier.fillMaxSize(),
        variant = SguBackdropVariant.Profile
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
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
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Academic Identity Hero Glass Card
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RoleBadgePill(role = user.role)
                        StatusBadge(
                            status = SguStatus.Approved,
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
                        SguMetricCard(
                            label = bi("Cumulative GPA", "المعدل التراكمي"),
                            value = user.gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                            supportingText = bi("Out of 4.00", "من ٤.٠٠"),
                            modifier = Modifier.weight(1f)
                        )
                        SguMetricCard(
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

                    SguCard(modifier = Modifier.fillMaxWidth()) {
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
                SguSectionContainer(
                    title = bi("Active courses (${enrolledCourses.size})", "المقررات الحالية (${enrolledCourses.size})"),
                    subtitle = uiState.data.currentTermLabel.ifBlank { bi("Current semester", "الفصل الحالي") },
                    trailing = {
                        SguOutlinedButton(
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
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) }
                            )
                        }
                    }
                }

                // Recent Published Grades Snapshot
                if (visibleGrades.isNotEmpty()) {
                    SguSectionContainer(
                        title = bi("Recent official grades", "أحدث الدرجات الرسمية"),
                        trailing = {
                            SguOutlinedButton(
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
                                            SguTagChip(text = item.courseCode)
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
    val glass = SguSurfaceTheme.colors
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

internal suspend fun saveAndUploadProfileAvatar(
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
