package com.sgu.app.features.profile

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.cards.CourseCard
import com.sgu.app.core.designsystem.components.cards.SguMetricCard
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.media.SafeUriReadResult
import com.sgu.app.core.designsystem.components.media.SafeUriReader
import com.sgu.app.core.designsystem.components.media.prepareMediaBytesForUpload
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguActionButton
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguScreenBackdrop
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.theme.SguBackdropVariant
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.UserRole
import com.sgu.app.features.auth.RoleBadgePill
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * Module C – Academic Profile Screen.
 * Institutional academic standing, degree credit progress, advisor details,
 * enrolled courses, and recent published grades over SGU frosted glass surfaces.
 */
@Composable
fun AcademicProfileScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = { appState.navigateBack() },
    onOpenTranscript: () -> Unit = { appState.navigateTo(SguRoute.TranscriptView) },
    onOpenCourses: () -> Unit = { appState.navigateTo(SguRoute.CoursesList) },
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val user = uiState.currentUser
    val surfaceColors = SguSurfaceTheme.colors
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
        variant = SguBackdropVariant.Profile,
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                SguTopBar(
                    title = bi("Academic profile", "الملف الأكاديمي"),
                    subtitle = bi(user.facultyEn, user.facultyAr),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة"),
                )
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SguTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Academic Identity Hero Glass Card
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RoleBadgePill(role = user.role)
                        val standingRaw = user.standing?.trim()?.lowercase().orEmpty()
                        if (standingRaw.isNotBlank()) {
                            val (standingStatus, standingEn, standingAr) = when (standingRaw) {
                                "good_standing", "good" -> Triple(SguStatus.Approved, "Good standing", "وضع أكاديمي جيد")
                                "honors", "deans_list", "dean_list" -> Triple(SguStatus.Approved, "Dean's List", "قائمة الشرف")
                                "probation", "academic_probation" -> Triple(SguStatus.Pending, "Academic probation", "إنذار أكاديمي")
                                "warning", "academic_warning" -> Triple(SguStatus.Pending, "Academic warning", "تحذير أكاديمي")
                                "dismissed", "suspended" -> Triple(SguStatus.Rejected, "Suspended", "موقوف أكاديمياً")
                                else -> Triple(SguStatus.Submitted, standingRaw.replace('_', ' ').replaceFirstChar { it.uppercase() }, standingRaw)
                            }
                            StatusBadge(
                                status = standingStatus,
                                label = bi(standingEn, standingAr),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = user.displayName(uiState.isArabic),
                        style = MaterialTheme.typography.headlineSmall,
                        color = surfaceColors.textPrimary,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${user.displayFaculty(uiState.isArabic)} · ${user.displayDepartment(uiState.isArabic)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = surfaceColors.textSecondary,
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = surfaceColors.borderSubtle)
                    Spacer(modifier = Modifier.height(10.dp))

                    AcademicMetaRow(
                        icon = Icons.Default.Badge,
                        label = bi("University ID", "الرقم الجامعي"),
                        value = user.universityId,
                    )
                    AcademicMetaRow(
                        icon = Icons.Default.Email,
                        label = bi("University email", "البريد الجامعي"),
                        value = user.email,
                    )
                    user.advisorNameEn?.takeIf { it.isNotBlank() }?.let { advisorEn ->
                        AcademicMetaRow(
                            icon = Icons.Default.Person,
                            label = bi("Academic advisor", "المرشد الأكاديمي"),
                            value = bi(advisorEn, user.advisorNameAr ?: advisorEn),
                        )
                    }
                    user.officeLocationEn?.takeIf { it.isNotBlank() }?.let { officeLocEn ->
                        AcademicMetaRow(
                            icon = Icons.Default.AccountBalance,
                            label = bi("Office location", "موقع المكتب"),
                            value = bi(officeLocEn, user.officeLocationAr ?: officeLocEn),
                        )
                    }
                    user.officeHoursEn?.takeIf { it.isNotBlank() }?.let { officeHrsEn ->
                        AcademicMetaRow(
                            icon = Icons.Default.Schedule,
                            label = bi("Office hours", "الساعات المكتبية"),
                            value = bi(officeHrsEn, user.officeHoursAr ?: officeHrsEn),
                        )
                    }
                }

                // Degree Progress & GPA Metrics (Student)
                if (user.role == UserRole.STUDENT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SguMetricCard(
                            label = bi("Cumulative GPA", "المعدل التراكمي"),
                            value = user.gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                            supportingText = bi("Out of 4.00", "من ٤.٠٠"),
                            modifier = Modifier.weight(1f),
                        )
                        SguMetricCard(
                            label = bi("Completed credits", "الساعات المنجزة"),
                            value = "${user.completedCredits}",
                            supportingText = bi(
                                "${(user.totalRequiredCredits - user.completedCredits).coerceAtLeast(0)} remaining",
                                "متبقي ${(user.totalRequiredCredits - user.completedCredits).coerceAtLeast(0)} ساعة",
                            ),
                            accentColor = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    SguCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = bi("Degree completion", "نسبة إنجاز التخرج"),
                                style = MaterialTheme.typography.titleMedium,
                                color = surfaceColors.textPrimary,
                            )
                            Text(
                                text = "${(creditProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { creditProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = bi(
                                "${user.completedCredits} of ${user.totalRequiredCredits} credit hours completed (${user.academicLevelEn ?: "Undergraduate"}).",
                                "تم إنجاز ${user.completedCredits} من أصل ${user.totalRequiredCredits} ساعة معتمدة (${user.academicLevelAr ?: "المرحلة الجامعية"}).",
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = surfaceColors.textSecondary,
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
                            onClick = onOpenCourses,
                        )
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        enrolledCourses.take(3).forEach { course ->
                            CourseCard(
                                code = course.code,
                                title = bi(course.nameEn, course.nameAr),
                                instructor = bi(course.instructorEn, course.instructorAr),
                                creditsLabel = bi("${course.credits} credits", "${course.credits} ساعات"),
                                scheduleLabel = bi(course.scheduleSummaryEn, course.scheduleSummaryAr),
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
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
                                onClick = onOpenTranscript,
                            )
                        },
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            visibleGrades.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            SguTagChip(text = item.courseCode)
                                            Text(
                                                text = bi(item.assessmentNameEn, item.assessmentNameAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = surfaceColors.textPrimary,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "${item.score} / ${item.maxScore} · ${item.letterGrade}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = surfaceColors.textSecondary,
                                        )
                                    }
                                    GradeStatusBadge(
                                        status = item.status,
                                        isArabic = uiState.isArabic,
                                    )
                                }
                                HorizontalDivider(color = surfaceColors.borderSubtle)
                            }
                        }
                    }
                }

                if (user.role == UserRole.STUDENT) {
                    SguActionButton(
                        text = bi("Personal Dossier & Documents", "ملفي الشخصي والمستندات"),
                        onClick = { appState.navigateTo(SguRoute.PersonalDossier) },
                        prominent = false,
                        modifier = Modifier.fillMaxWidth(),
                    )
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
    value: String,
) {
    val surfaceColors = SguSurfaceTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = surfaceColors.iconAccent,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = surfaceColors.textSecondary,
            modifier = Modifier.weight(0.42f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = surfaceColors.textPrimary,
            modifier = Modifier.weight(0.58f),
        )
    }
}

internal suspend fun saveAndUploadProfileAvatar(
    context: Context,
    uri: Uri,
    userId: String,
    profileViewModel: ProfileViewModel,
    isArabic: Boolean,
): String? {
    return when (
        val readResult = SafeUriReader.readUri(
            context = context,
            uri = uri,
            defaultFileName = "avatar.jpg",
            defaultMimeType = "image/jpeg",
        )
    ) {
        is SafeUriReadResult.TooLarge -> bi(
            "Image exceeds the 15 MB upload limit.",
            "يتجاوز حجم الصورة الحد الأقصى للرفع (١٥ ميجابايت).",
            isArabic = isArabic,
        )
        SafeUriReadResult.EmptyOrUnreadable -> bi(
            "Unable to read the selected image.",
            "تعذر قراءة الصورة المختارة.",
            isArabic = isArabic,
        )
        is SafeUriReadResult.Success -> {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val (uploadBytes, _, uploadMime) = prepareMediaBytesForUpload(
                        bytes = readResult.bytes,
                        filename = readResult.fileName,
                        mimeType = readResult.mimeType,
                        maxDimension = 1024,
                        jpegQuality = 85,
                    )
                    val ext = when {
                        uploadMime.contains("png", ignoreCase = true) -> "png"
                        uploadMime.contains("webp", ignoreCase = true) -> "webp"
                        else -> "jpg"
                    }
                    val avatarsDir = File(context.filesDir, "avatars").apply { mkdirs() }
                    val safeId = userId.replace(SAFE_USER_ID_REGEX, "_")
                    val destFile = File(avatarsDir, "avatar_${safeId}_${System.currentTimeMillis()}.$ext")
                    destFile.writeBytes(uploadBytes)
                    Triple(destFile.absolutePath, uploadBytes, destFile.name to uploadMime)
                }.getOrNull()
            }
            if (saved == null) {
                bi(
                    "Unable to process the selected image.",
                    "تعذر معالجة الصورة المختارة.",
                    isArabic = isArabic,
                )
            } else {
                val (localPath, uploadBytes, nameAndMime) = saved
                profileViewModel.updateProfileAvatar(
                    localPath = localPath,
                    bytes = uploadBytes,
                    filename = nameAndMime.first,
                    mimeType = nameAndMime.second,
                )
                null
            }
        }
    }
}
