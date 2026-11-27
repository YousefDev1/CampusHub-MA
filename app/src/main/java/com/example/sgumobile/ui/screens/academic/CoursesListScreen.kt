package com.example.sgumobile.ui.screens.academic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.Course
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GlassTypography
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import kotlin.math.roundToInt

private data class AcademicShortcutPill(
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector,
    val route: CampusRoute
)

@Composable
fun CoursesListScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    var semesterFilterIndex by rememberSaveable { mutableIntStateOf(0) }

    val semesterOptions = listOf(
        bi("Enrolled", "المسجلة"),
        bi("Fall 2026", "خريف ٢٠٢٦"),
        bi("Spring 2027", "ربيع ٢٠٢٧"),
        bi("All courses", "كل المقررات")
    )

    val academicTools = listOf(
        AcademicShortcutPill("Grades", "الدرجات", Icons.Default.Grade, CampusRoute.GradesOverview),
        AcademicShortcutPill("Timetable", "الجدول", Icons.Default.CalendarMonth, CampusRoute.Timetable),
        AcademicShortcutPill("Transcript", "السجل", Icons.Default.Description, CampusRoute.TranscriptView),
        AcademicShortcutPill("GPA calc", "حاسبة GPA", Icons.Default.Calculate, CampusRoute.GpaCalculator),
        AcademicShortcutPill("Registration", "التسجيل", Icons.Default.HowToReg, CampusRoute.CourseRegistration),
        AcademicShortcutPill("Attendance", "الحضور", Icons.AutoMirrored.Filled.FactCheck, CampusRoute.AttendanceOverview),
        AcademicShortcutPill("Exams", "الامتحانات", Icons.Default.Quiz, CampusRoute.ExamsSchedule)
    )

    val enrolledCourses = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }
    }
    val enrolledCredits = remember(enrolledCourses) { enrolledCourses.sumOf { it.credits } }
    val avgProgress = remember(enrolledCourses) {
        if (enrolledCourses.isEmpty()) 0 else (enrolledCourses.map { it.progress }.average() * 100).roundToInt()
    }

    val filteredCourses = remember(uiState.data.courses, semesterFilterIndex, query) {
        val q = query.trim().lowercase()
        uiState.data.courses.filter { course ->
            val semesterMatch = when (semesterFilterIndex) {
                0 -> course.isEnrolled
                1 -> course.semesterEn.equals("Fall 2026", ignoreCase = true)
                2 -> course.semesterEn.equals("Spring 2027", ignoreCase = true)
                else -> true
            }
            val queryMatch = q.isEmpty() ||
                course.code.lowercase().contains(q) ||
                course.nameEn.lowercase().contains(q) ||
                course.nameAr.contains(query.trim()) ||
                course.instructorEn.lowercase().contains(q) ||
                course.instructorAr.contains(query.trim())
            semesterMatch && queryMatch
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("My courses", "مقرراتي الدراسية"),
                subtitle = bi(
                    "${uiState.currentUser.departmentEn} · Fall 2026",
                    "${uiState.currentUser.departmentAr} · خريف ٢٠٢٦"
                ),
                actions = {
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.GlobalSearch) },
                        icon = Icons.Default.Search,
                        contentDescription = bi("Global search", "البحث الشامل")
                    )
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No enrolled courses", "لا توجد مقررات مسجلة"),
            emptyDescription = bi(
                "Browse available Fall and Spring courses to build your semester schedule.",
                "تصفح المقررات المتاحة لبناء جدولك الدراسي لهذا الفصل."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = CampusSpacing.screenHorizontal,
                    end = CampusSpacing.screenHorizontal,
                    top = CampusSpacing.md,
                    bottom = CampusSpacing.md + LocalBottomBarHeight.current
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // Quick Academic Navigation Strip (Frosted Glass Pills)
                item(key = "academic_tools_strip") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                    ) {
                        items(academicTools, key = { it.labelEn }) { tool ->
                            GlassCard(
                                onClick = { appState.navigateTo(tool.route) },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                intensity = GlassIntensity.Regular,
                                shape = GlassShapes.control,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.defaultMinSize(minHeight = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = tool.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = bi(tool.labelEn, tool.labelAr),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = glass.textPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // Semester Load Hero Metrics (Frosted Hero Glass)
                item(key = "semester_metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.CourseRegistration) },
                            modifier = Modifier.weight(1f),
                            intensity = GlassIntensity.Hero,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = bi("Enrolled load", "العبء الدراسي"),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = bi("$enrolledCredits cr", "$enrolledCredits ساعة"),
                                style = GlassTypography.metricValue.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi("${enrolledCourses.size} active courses", "${enrolledCourses.size} مقررات نشطة"),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.GradesOverview) },
                            modifier = Modifier.weight(1f),
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Text(
                                text = bi("Avg. progress", "متوسط الإنجاز"),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$avgProgress%",
                                style = GlassTypography.metricValue.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi("Week 9 of 14", "الأسبوع ٩ من ١٤"),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Frosted Search & Semester Filter Dock
                item(key = "course_filters") {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        intensity = GlassIntensity.Regular,
                        shape = GlassShapes.card,
                        contentPadding = PaddingValues(CampusSpacing.md)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                            CampusSearchBar(
                                query = query,
                                onQueryChange = { query = it },
                                placeholder = bi("Filter courses or instructors...", "تصفية المقررات أو المحاضرين...")
                            )
                            CampusFilterChipRow(
                                options = semesterOptions,
                                selectedIndex = semesterFilterIndex,
                                onSelected = { semesterFilterIndex = it }
                            )
                        }
                    }
                }

                if (filteredCourses.isEmpty()) {
                    item(key = "courses_empty_filter") {
                        EmptyStateView(
                            title = bi("No matching courses", "لا توجد مقررات مطابقة"),
                            description = bi(
                                "Adjust your semester filter or search keyword to view available courses.",
                                "جرّب تعديل فلتر الفصل الدراسي أو كلمة البحث."
                            ),
                            icon = Icons.Default.School,
                            actionLabel = bi("Reset filters", "إعادة ضبط الفلاتر"),
                            onAction = {
                                query = ""
                                semesterFilterIndex = 0
                            }
                        )
                    }
                } else {
                    items(filteredCourses, key = { it.id }) { course ->
                        AcademicCourseListCard(
                            course = course,
                            isArabic = isArabic,
                            onClick = { appState.navigateTo(CampusRoute.CourseDetail(course.id)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AcademicCourseListCard(
    course: Course,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val progressPercent = (course.progress * 100).roundToInt()

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = course.code)
                CampusTagChip(
                    text = bi("${course.credits} credits", "${course.credits} ساعات"),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            StatusBadge(
                status = if (course.isEnrolled) CampusStatus.Approved else CampusStatus.Pending,
                label = if (course.isEnrolled) bi("Enrolled", "مسجل") else bi("Open", "متاح")
            )
        }

        Spacer(modifier = Modifier.height(CampusSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) course.nameAr else course.nameEn,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${if (isArabic) course.instructorAr else course.instructorEn} · ${if (isArabic) course.semesterAr else course.semesterEn}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (course.scheduleSummaryEn.isNotBlank()) {
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${if (isArabic) course.scheduleSummaryAr else course.scheduleSummaryEn} · ${course.room}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (course.isEnrolled) {
            Spacer(modifier = Modifier.height(CampusSpacing.md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = bi("Course progress", "تقدم المقرر"),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$progressPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { course.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(MaterialTheme.shapes.extraLarge),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
        }
    }
}
