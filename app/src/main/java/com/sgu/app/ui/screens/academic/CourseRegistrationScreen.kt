package com.sgu.app.ui.screens.academic

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.academic.AcademicViewModel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.Course
import com.sgu.app.model.EnrollmentRecord
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusDestructiveButton
import com.sgu.app.ui.components.inputs.CampusFilterChipRow
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.navigation.CampusTabBar
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassSurface
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.components.feedback.SuccessBanner
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassElevation
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun CourseRegistrationScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingEnrollCourse by remember { mutableStateOf<Course?>(null) }
    var pendingDropCourse by remember { mutableStateOf<Course?>(null) }

    val enrolledCredits = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }.sumOf { it.credits }
    }
    val maxCredits = 18
    val creditRatio = (enrolledCredits.toFloat() / maxCredits).coerceIn(0f, 1f)

    val tabs = listOf(
        bi("Browse & register", "تصفح وتسجيل"),
        bi("Enrollment history", "سجل التسجيل")
    )
    val filterLabels = listOf(
        bi("All", "الكل"),
        bi("Available", "متاح للتسجيل"),
        bi("Enrolled", "مسجل حالياً")
    )

    val filteredCourses = remember(uiState.data.courses, filterIndex, searchQuery) {
        val q = searchQuery.trim().lowercase()
        uiState.data.courses.filter { course ->
            val stateMatch = when (filterIndex) {
                1 -> !course.isEnrolled
                2 -> course.isEnrolled
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                course.code.lowercase().contains(q) ||
                course.nameEn.lowercase().contains(q) ||
                course.nameAr.contains(searchQuery.trim())
            stateMatch && queryMatch
        }
    }

    val historyRecords = remember(
        uiState.data.enrollmentRecords,
        uiState.currentUser.universityId,
        uiState.currentUser.studentNumericId,
        uiState.currentUser.id
    ) {
        val studentKeys = setOf(
            uiState.currentUser.universityId,
            uiState.currentUser.studentNumericId,
            uiState.currentUser.id
        ).filter { it.isNotBlank() }
        if (studentKeys.isEmpty()) {
            uiState.data.enrollmentRecords
        } else {
            uiState.data.enrollmentRecords.filter { it.studentId.isBlank() || it.studentId in studentKeys }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Course registration", "تسجيل المقررات"),
                subtitle = uiState.data.currentTermLabel.ifBlank { bi("Semester enrollment", "التسجيل الفصلي") },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.courses.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.courses.isEmpty(),
            errorMessage = if (uiState.data.courses.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No courses available", "لا توجد مقررات متاحة"),
            emptyDescription = bi("Course catalog will appear here once synced from the server.", "ستظهر قائمة المقررات هنا بعد المزامنة مع الخادم."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                // Floating Frosted Credit-Hour Summary Bar (always visible while scrolling)
                GlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = CampusSpacing.screenHorizontal,
                            vertical = CampusSpacing.sm
                        ),
                    intensity = GlassIntensity.Thick,
                    shape = GlassShapes.card,
                    elevation = GlassElevation.floating,
                    accentGlow = CyanAccent
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CampusSpacing.lg, vertical = CampusSpacing.md)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = bi("Current credit load", "الساعات المسجلة حالياً"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = glass.textSecondary
                                )
                                Text(
                                    text = bi("$enrolledCredits / $maxCredits credits", "$enrolledCredits / $maxCredits ساعة"),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val remainingCredits = (maxCredits - enrolledCredits).coerceAtLeast(0)
                            StatusBadge(
                                status = if (remainingCredits > 0) CampusStatus.Approved else CampusStatus.Pending,
                                label = if (remainingCredits > 0) {
                                    bi("$remainingCredits cr remaining", "متاح $remainingCredits ساعة")
                                } else {
                                    bi("Credit limit reached", "اكتمل الحد الأقصى")
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(CampusSpacing.sm))
                        LinearProgressIndicator(
                            progress = { creditRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(MaterialTheme.shapes.extraLarge),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = CampusSpacing.screenHorizontal,
                        end = CampusSpacing.screenHorizontal,
                        top = CampusSpacing.sm,
                        bottom = CampusSpacing.xxxl
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                ) {
                    val banner = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                    if (!banner.isNullOrBlank()) {
                        item(key = "registration_banner") {
                            if (uiState.isBannerError) {
                                ErrorBanner(message = banner)
                            } else {
                                SuccessBanner(message = banner)
                            }
                        }
                    }

                    if (selectedTab == 0) {
                        item(key = "reg_filters") {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                intensity = GlassIntensity.Regular,
                                shape = GlassShapes.card,
                                contentPadding = PaddingValues(CampusSpacing.md)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                                    CampusSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi("Search course code or title...", "ابحث بكود المقرر أو الاسم...")
                                    )
                                    CampusFilterChipRow(
                                        options = filterLabels,
                                        selectedIndex = filterIndex,
                                        onSelected = { filterIndex = it }
                                    )
                                }
                            }
                        }

                        if (filteredCourses.isEmpty()) {
                            item(key = "reg_empty") {
                                EmptyStateView(
                                    title = bi("No courses match filter", "لا توجد مقررات مطابقة"),
                                    description = bi("Switch back to All to inspect every offered course.", "اختر الكل لعرض جميع المقررات المطروحة."),
                                    actionLabel = bi("Show all courses", "عرض كل المقررات"),
                                    onAction = {
                                        searchQuery = ""
                                        filterIndex = 0
                                    }
                                )
                            }
                        } else {
                            items(filteredCourses, key = { it.id }) { course ->
                                RegistrationCourseCard(
                                    course = course,
                                    isArabic = isArabic,
                                    canAffordCredits = enrolledCredits + course.credits <= maxCredits,
                                    onOpenDetails = { appState.navigateTo(CampusRoute.CourseDetail(course.id)) },
                                    onRequestEnroll = { pendingEnrollCourse = course },
                                    onRequestDrop = { pendingDropCourse = course }
                                )
                            }
                        }
                    } else {
                        if (historyRecords.isEmpty()) {
                            item(key = "history_empty") {
                                EmptyStateView(
                                    title = bi("No enrollment history yet", "لا يوجد سجل تسجيل بعد"),
                                    description = bi("Courses you enroll in will be logged here with timestamps.", "سيتم توثيق جميع المقررات المسجلة هنا.")
                                )
                            }
                        } else {
                            items(historyRecords, key = { it.id }) { record ->
                                EnrollmentHistoryCard(record = record, isArabic = isArabic)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingEnrollCourse?.let { course ->
        CampusConfirmationDialog(
            title = bi("Enroll in ${course.code}?", "تسجيل مقرر ${course.code}؟"),
            message = bi(
                "Add ${course.nameEn} (${course.credits} credits, ${course.semesterEn}) to your academic schedule?",
                "إضافة مقرر ${course.nameAr} (${course.credits} ساعات، ${course.semesterAr}) إلى جدولك الدراسي؟"
            ),
            confirmLabel = bi("Enroll course", "تأكيد التسجيل"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                academicViewModel.enrollInCourse(course.id)
                pendingEnrollCourse = null
            },
            onDismiss = { pendingEnrollCourse = null }
        )
    }

    pendingDropCourse?.let { course ->
        CampusConfirmationDialog(
            title = bi("Drop ${course.code}?", "حذف مقرر ${course.code}؟"),
            message = bi(
                "Dropping ${course.nameEn} removes it from your current semester timetable and releases your seat.",
                "حذف مقرر ${course.nameAr} سيزيله من جدول الفصل الحالي ويحرر مقعدك."
            ),
            confirmLabel = bi("Drop course", "حذف المقرر"),
            dismissLabel = bi("Keep course", "إبقاء المقرر"),
            isDestructive = true,
            onConfirm = {
                academicViewModel.dropCourse(course.id)
                pendingDropCourse = null
            },
            onDismiss = { pendingDropCourse = null }
        )
    }
}

@Composable
private fun RegistrationCourseCard(
    course: Course,
    isArabic: Boolean,
    canAffordCredits: Boolean,
    onOpenDetails: () -> Unit,
    onRequestEnroll: () -> Unit,
    onRequestDrop: () -> Unit
) {
    val seatsRemaining = (course.capacity - course.enrolledCount).coerceAtLeast(0)
    val hasOffering = course.offeringId.isNotBlank()

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                CampusTagChip(text = course.code)
                CampusTagChip(
                    text = bi("${course.credits} cr", "${course.credits} س"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                status = if (course.isEnrolled) CampusStatus.Approved else CampusStatus.Pending,
                label = when {
                    course.isEnrolled -> bi("Enrolled", "مسجل")
                    !hasOffering -> bi("Not offered", "غير مطروح")
                    else -> bi("$seatsRemaining seats left", "$seatsRemaining مقعد متاح")
                }
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Text(
            text = if (isArabic) course.nameAr else course.nameEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        val instructorText = if (isArabic) course.instructorAr else course.instructorEn
        val semesterText = if (isArabic) course.semesterAr else course.semesterEn
        val metaLine = listOf(instructorText, semesterText).filter { it.isNotBlank() }.joinToString(" · ")
        if (metaLine.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (course.scheduleSummaryEn.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isArabic) course.scheduleSummaryAr else course.scheduleSummaryEn,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.md))
        if (course.isEnrolled) {
            CampusDestructiveButton(
                text = bi("Drop course", "حذف المقرر"),
                onClick = onRequestDrop,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            CampusPrimaryButton(
                text = bi("Enroll in course", "تسجيل في المقرر"),
                onClick = onRequestEnroll,
                enabled = hasOffering && seatsRemaining > 0 && canAffordCredits,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun EnrollmentHistoryCard(
    record: EnrollmentRecord,
    isArabic: Boolean
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                CampusTagChip(text = record.courseCode)
                Text(
                    text = if (isArabic) record.semesterAr else record.semesterEn,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            StatusBadge(
                status = CampusStatus.Approved,
                label = if (isArabic) record.statusAr else record.statusEn
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Text(
            text = if (isArabic) record.courseNameAr else record.courseNameEn,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (record.enrolledAt.isNotBlank()) {
                bi(
                    "${record.credits} credits · Enrolled on ${record.enrolledAt}",
                    "${record.credits} ساعات معتمدة · تاريخ التسجيل ${record.enrolledAt}"
                )
            } else {
                bi("${record.credits} credits", "${record.credits} ساعات معتمدة")
            },
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
