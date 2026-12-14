package com.sgu.app.features.academic

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.features.academic.AcademicViewModel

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
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.EnrollmentRecord
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.buttons.SguDestructiveButton
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.navigation.SguTabBar
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.feedback.SuccessBanner
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi

@Composable
fun CourseRegistrationScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var filterIndex by rememberSaveable { mutableIntStateOf(0) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var pendingEnrollCourse by remember { mutableStateOf<Course?>(null) }
    var pendingDropCourse by remember { mutableStateOf<Course?>(null) }

    val enrolledCredits = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }.sumOf { it.credits }
    }
    val registrationOpen = uiState.data.platformPolicy.registrationOpen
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
            SguTopBar(
                title = bi("Course registration", "تسجيل المقررات"),
                subtitle = uiState.data.currentTermLabel.ifBlank { bi("Semester enrollment", "التسجيل الفصلي") },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && uiState.data.courses.isEmpty(),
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
                SguTabBar(
                    tabs = tabs,
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                // Floating Frosted Credit-Hour Summary Bar (always visible while scrolling)
                SguSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = SguSpacing.screenHorizontal,
                            vertical = SguSpacing.sm
                        ),
                    tone = SguSurfaceTone.Thick,
                    shape = SguSurfaceShapes.card,
                    elevation = SguSurfaceElevation.floating,
                    accentGlow = CyanAccent
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = SguSpacing.lg, vertical = SguSpacing.md)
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
                                    color = surfaceColors.textSecondary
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
                                status = if (remainingCredits > 0) SguStatus.Approved else SguStatus.Pending,
                                label = if (remainingCredits > 0) {
                                    bi("$remainingCredits cr remaining", "متاح $remainingCredits ساعة")
                                } else {
                                    bi("Credit limit reached", "اكتمل الحد الأقصى")
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(SguSpacing.sm))
                        LinearProgressIndicator(
                            progress = { creditRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(MaterialTheme.shapes.extraLarge),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Butt
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = SguSpacing.screenHorizontal,
                        end = SguSpacing.screenHorizontal,
                        top = SguSpacing.sm,
                        bottom = SguSpacing.xxxl
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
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
                            SguCard(
                                modifier = Modifier.fillMaxWidth(),
                                tone = SguSurfaceTone.Regular,
                                shape = SguSurfaceShapes.card,
                                contentPadding = PaddingValues(SguSpacing.md)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
                                    SguSearchBar(
                                        query = searchQuery,
                                        onQueryChange = { searchQuery = it },
                                        placeholder = bi("Search course code or title...", "ابحث بكود المقرر أو الاسم...")
                                    )
                                    SguFilterChipRow(
                                        options = filterLabels,
                                        selectedIndex = filterIndex,
                                        onSelected = { filterIndex = it }
                                    )
                                }
                            }
                        }

                        if (filteredCourses.isEmpty() && uiState.data.courses.isEmpty() && uiState.isInitialOrRouteLoading) {
                            item(key = "reg_loading") {
                                SkeletonCardList(count = 3)
                            }
                        } else if (filteredCourses.isEmpty()) {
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
                                    registrationOpen = registrationOpen,
                                    onOpenDetails = { appState.navigateTo(SguRoute.CourseDetail(course.id)) },
                                    onRequestEnroll = { pendingEnrollCourse = course },
                                    onRequestDrop = { pendingDropCourse = course }
                                )
                            }
                        }
                    } else {
                        if (historyRecords.isEmpty() && uiState.isInitialOrRouteLoading) {
                            item(key = "history_loading") {
                                SkeletonCardList(count = 3)
                            }
                        } else if (historyRecords.isEmpty()) {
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
        SguConfirmationDialog(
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
        SguConfirmationDialog(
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
    registrationOpen: Boolean,
    onOpenDetails: () -> Unit,
    onRequestEnroll: () -> Unit,
    onRequestDrop: () -> Unit
) {
    val seatsRemaining = (course.capacity - course.enrolledCount).coerceAtLeast(0)
    val hasOffering = course.offeringId.isNotBlank()

    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onOpenDetails
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                SguTagChip(text = course.code)
                SguTagChip(
                    text = bi("${course.credits} cr", "${course.credits} س"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                status = if (course.isEnrolled) SguStatus.Approved else SguStatus.Pending,
                label = when {
                    course.isEnrolled -> bi("Enrolled", "مسجل")
                    !hasOffering -> bi("Not offered", "غير مطروح")
                    else -> bi("$seatsRemaining seats left", "$seatsRemaining مقعد متاح")
                }
            )
        }
        Spacer(modifier = Modifier.height(SguSpacing.sm))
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
        Spacer(modifier = Modifier.height(SguSpacing.md))
        if (course.isEnrolled) {
            SguDestructiveButton(
                text = if (registrationOpen) bi("Drop course", "حذف المقرر") else bi("Registration closed", "التسجيل مغلق"),
                onClick = onRequestDrop,
                enabled = registrationOpen,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            SguPrimaryButton(
                text = if (registrationOpen) bi("Enroll in course", "تسجيل في المقرر") else bi("Registration closed", "التسجيل مغلق"),
                onClick = onRequestEnroll,
                enabled = registrationOpen && hasOffering && seatsRemaining > 0 && canAffordCredits,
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
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                SguTagChip(text = record.courseCode)
                Text(
                    text = if (isArabic) record.semesterAr else record.semesterEn,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            StatusBadge(
                status = SguStatus.Approved,
                label = if (isArabic) record.statusAr else record.statusEn
            )
        }
        Spacer(modifier = Modifier.height(SguSpacing.sm))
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
