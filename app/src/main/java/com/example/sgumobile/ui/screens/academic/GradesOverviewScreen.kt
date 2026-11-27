package com.example.sgumobile.ui.screens.academic

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.GradeItem
import com.example.sgumobile.model.TranscriptEntry
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.GradeStatusBadge
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GlassTypography
import com.example.sgumobile.ui.theme.OnCyanBrand
import com.example.sgumobile.ui.theme.bi
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GradesOverviewScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    var selectedSemesterIndex by rememberSaveable { mutableIntStateOf(0) }

    // Strictly respect RBAC visibility: students only see PUBLISHED grades
    val visibleGrades = uiState.visibleGradesForCurrentUser

    val currentTermLabel = uiState.data.currentTermLabel.trim()
    val pastSemestersList = remember(uiState.data.transcriptEntries, currentTermLabel) {
        uiState.data.transcriptEntries
            .map { it.semesterEn.trim() to it.semesterAr.trim() }
            .filter { it.first.isNotEmpty() && !it.first.equals(currentTermLabel, ignoreCase = true) }
            .distinctBy { it.first.lowercase() }
    }
    val semesterFilters = remember(pastSemestersList, currentTermLabel, isArabic) {
        buildList {
            add(bi("All semesters", "كل الفصول", isArabic = isArabic))
            add(currentTermLabel.ifBlank { bi("Current semester", "الفصل الحالي", isArabic = isArabic) })
            pastSemestersList.forEach { (en, ar) ->
                add(if (isArabic) ar.ifBlank { en } else en)
            }
        }
    }

    val filteredCurrentGrades = remember(visibleGrades, selectedSemesterIndex) {
        when (selectedSemesterIndex) {
            0, 1 -> visibleGrades
            else -> emptyList()
        }
    }

    val selectedPastSemesterEn = pastSemestersList.getOrNull(selectedSemesterIndex - 2)?.first
    val filteredHistory = remember(uiState.data.transcriptEntries, selectedSemesterIndex, selectedPastSemesterEn) {
        when (selectedSemesterIndex) {
            0 -> uiState.data.transcriptEntries
            1 -> emptyList()
            else -> selectedPastSemesterEn?.let { target ->
                uiState.data.transcriptEntries.filter { it.semesterEn.trim().equals(target, ignoreCase = true) }
            } ?: emptyList()
        }
    }

    val groupedByCourse = remember(filteredCurrentGrades) {
        filteredCurrentGrades.groupBy { it.courseId }
    }

    val semesterGpaTrend = remember(uiState.data.transcriptEntries) {
        uiState.data.transcriptEntries
            .groupBy { it.semesterEn }
            .mapNotNull { (semEn, list) ->
                val semGpa = list.firstOrNull()?.semesterGpa ?: return@mapNotNull null
                val semAr = list.firstOrNull()?.semesterAr ?: semEn
                Triple(semEn, semAr, semGpa)
            }
            .reversed()
    }

    val hasAnyAcademicData = visibleGrades.isNotEmpty() || uiState.data.transcriptEntries.isNotEmpty() || user.gpa != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Grades & GPA", "الدرجات والمعدل"),
                subtitle = bi("Published academic records", "السجلات الأكاديمية المنشورة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && !hasAnyAcademicData,
            isOffline = uiState.isOffline && !hasAnyAcademicData,
            errorMessage = if (!hasAnyAcademicData) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No published grades yet", "لا توجد درجات منشورة بعد"),
            emptyDescription = bi(
                "Published grades will appear here once approved by the Department Head and released by Academic Affairs.",
                "ستظهر الدرجات هنا بعد اعتمادها من رئيس القسم ونشرها من الشؤون الأكاديمية."
            ),
            onRetry = { appState.refreshFromBackend() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // 1. GPA Overview Signature Hero Card (True Haze Backdrop Glass)
                item(key = "gpa_overview_card") {
                    GlassHeroBackdropCard(
                        modifier = Modifier.fillMaxWidth(),
                        meshStyle = SguMeshStyle.RoyalBlue,
                        shape = GlassShapes.hero,
                        contentPadding = PaddingValues(20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = bi("Cumulative GPA", "المعدل التراكمي"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = user.gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                        style = GlassTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "/ 4.00",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        color = Color.White,
                                        modifier = Modifier.padding(bottom = 8.dp)
                                    )
                                }
                            }
                            if ((user.gpa ?: 0.0) >= 3.5) {
                                // High-contrast Honor List badge (10.2:1 OnCyanBrand on CyanAccent)
                                Surface(
                                    shape = GlassShapes.pill,
                                    color = CyanAccent,
                                    shadowElevation = 0.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = OnCyanBrand,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = bi("Honor list", "قائمة الشرف"),
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = OnCyanBrand
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(CampusSpacing.md))

                        // Translucent Frosted Stats Strip
                        Surface(
                            shape = GlassShapes.control,
                            color = Color(0x4708142E),
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = CampusSpacing.md, vertical = CampusSpacing.md),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Credits completed", "الساعات المنجزة"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${user.completedCredits} / ${user.totalRequiredCredits}",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = Color.White
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Published items", "الدرجات المنشورة"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = visibleGrades.size.toString(),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = CyanAccent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(CampusSpacing.md))

                        // High-contrast Action Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            Surface(
                                onClick = { appState.navigateTo(CampusRoute.TranscriptView) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                                shape = GlassShapes.control,
                                color = CyanAccent,
                                shadowElevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = null,
                                        tint = OnCyanBrand,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = bi("Transcript", "السجل"),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = OnCyanBrand,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                onClick = { appState.navigateTo(CampusRoute.GpaCalculator) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                                shape = GlassShapes.control,
                                color = Color(0x4708142E),
                                shadowElevation = 0.dp,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.48f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Calculate,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(
                                        text = bi("GPA calc", "حاسبة GPA"),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(CampusSpacing.sm))

                        Surface(
                            onClick = { appState.navigateTo(CampusRoute.InstructorFeedbackList) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = GlassShapes.control,
                            color = Color(0x4708142E),
                            shadowElevation = 0.dp,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.48f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Comment,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = bi("Instructor feedback", "ملاحظات المحاضرين"),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Transparency Notice for Students (Grade Publication Policy)
                if (user.role == UserRole.STUDENT) {
                    item(key = "published_policy_notice") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = CampusTheme.extendedColors.infoContainer,
                            contentColor = CampusTheme.extendedColors.onInfoContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(CampusSpacing.md),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bi(
                                        "Only officially published grades appear here. Draft and pending assessments remain hidden until Academic Affairs publishes them.",
                                        "تظهر هنا الدرجات المنشورة رسمياً فقط. تبقى المسودات والدرجات قيد الاعتماد مخفية حتى نشرها من الشؤون الأكاديمية."
                                    ),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // 2. Academic Performance Trend Breakdown (Frosted Glass Container)
                if (semesterGpaTrend.isNotEmpty()) {
                    item(key = "performance_breakdown") {
                        GlassContainer(
                            title = bi("GPA progression", "تطور المعدل الفصلي"),
                            subtitle = bi("Semester-by-semester comparison (4.00 scale)", "مقارنة الفصول الدراسية على مقياس ٤.٠٠"),
                            intensity = GlassIntensity.Regular
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)) {
                                semesterGpaTrend.forEach { (semEn, semAr, semGpa) ->
                                    val ratio = (semGpa / 4.0).toFloat().coerceIn(0f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isArabic) semAr else semEn,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = glass.textPrimary
                                            )
                                            Text(
                                                text = String.format(Locale.US, "%.2f / 4.00", semGpa),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { ratio },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                                .clip(MaterialTheme.shapes.extraLarge),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                            strokeCap = StrokeCap.Round
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Semester Filter Chips
                item(key = "semester_filter_chips") {
                    CampusFilterChipRow(
                        options = semesterFilters,
                        selectedIndex = selectedSemesterIndex,
                        onSelected = { selectedSemesterIndex = it }
                    )
                }

                // 4. Current Semester Published Grades (grouped by course)
                if (groupedByCourse.isNotEmpty()) {
                    item(key = "current_grades_header") {
                        val headerText = if (currentTermLabel.isNotBlank()) {
                            bi("Current semester · $currentTermLabel", "الفصل الحالي · $currentTermLabel")
                        } else {
                            bi("Current semester", "الفصل الحالي")
                        }
                        Text(
                            text = headerText,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    groupedByCourse.forEach { (courseId, courseGrades) ->
                        item(key = "course_grade_$courseId") {
                            PublishedCourseGradeCard(
                                grades = courseGrades,
                                isArabic = isArabic,
                                onClick = { appState.navigateTo(CampusRoute.CourseGradesDetail(courseId)) }
                            )
                        }
                    }
                } else if (selectedSemesterIndex == 1 || (selectedSemesterIndex == 0 && filteredHistory.isEmpty())) {
                    item(key = "fall_empty") {
                        EmptyStateView(
                            title = bi("No published grades yet", "لا توجد درجات منشورة بعد"),
                            description = bi("Published results will appear as soon as Academic Affairs releases them.", "ستظهر النتائج فور نشرها من الشؤون الأكاديمية."),
                            icon = Icons.Default.Grade
                        )
                    }
                }

                // 5. Past Semesters Grade History
                if (filteredHistory.isNotEmpty()) {
                    item(key = "grade_history_header") {
                        Text(
                            text = bi("Grade history", "سجل الدرجات السابق"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    items(filteredHistory, key = { it.id }) { entry ->
                        GradeHistoryRowCard(entry = entry, isArabic = isArabic)
                    }
                }
            }
        }
    }
}

@Composable
private fun PublishedCourseGradeCard(
    grades: List<GradeItem>,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val first = grades.first()
    val totalScore = grades.sumOf { it.score }
    val totalMax = grades.sumOf { it.maxScore }.coerceAtLeast(1.0)
    val percent = ((totalScore / totalMax) * 100.0).roundToInt()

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
                CampusTagChip(text = first.courseCode)
                GradeStatusBadge(status = first.status, isArabic = isArabic)
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = first.letterGrade,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(CampusSpacing.sm))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isArabic) first.courseNameAr else first.courseNameEn,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = bi(
                        "${grades.size} published assessment(s) · Updated ${first.updatedAt}",
                        "${grades.size} تقييم منشور · آخر تحديث ${first.updatedAt}"
                    ),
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

        Spacer(modifier = Modifier.height(CampusSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "%.1f / %.0f", totalScore, totalMax),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { (totalScore / totalMax).toFloat().coerceIn(0f, 1f) },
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

@Composable
private fun GradeHistoryRowCard(
    entry: TranscriptEntry,
    isArabic: Boolean
) {
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CampusTagChip(text = entry.courseCode)
                    Text(
                        text = if (isArabic) entry.semesterAr else entry.semesterEn,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = bi(
                        "${entry.credits} credits · ${String.format(Locale.US, "%.1f", entry.gradePoints)} pts",
                        "${entry.credits} ساعات · ${String.format(Locale.US, "%.1f", entry.gradePoints)} نقطة"
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = entry.letterGrade,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun CourseGradesDetailScreen(
    courseId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val course = remember(uiState.data.courses, courseId) {
        uiState.data.courses.firstOrNull { it.id == courseId }
    }
    val courseGrades = remember(uiState.visibleGradesForCurrentUser, courseId) {
        uiState.visibleGradesForCurrentUser.filter { it.courseId == courseId }
    }

    val totalScore = courseGrades.sumOf { it.score }
    val totalMax = courseGrades.sumOf { it.maxScore }.coerceAtLeast(1.0)
    val totalWeight = courseGrades.sumOf { it.weightPercentage }
    val avgPercent = if (courseGrades.isEmpty()) 0 else ((totalScore / totalMax) * 100.0).roundToInt()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = course?.code ?: bi("Course grades", "درجات المقرر"),
                subtitle = course?.let { if (isArabic) it.nameAr else it.nameEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && courseGrades.isEmpty(),
            isOffline = uiState.isOffline && courseGrades.isEmpty(),
            errorMessage = if (courseGrades.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No grades released yet", "لم تُنشر درجات بعد"),
            emptyDescription = bi("Published assessment scores for this course will appear here.", "ستظهر درجات التقييمات المنشورة لهذا المقرر هنا."),
            onRetry = { appState.refreshFromBackend() }
        ) {
            if (courseGrades.isEmpty()) {
                EmptyStateView(
                    title = bi("No published assessments yet", "لا توجد تقييمات منشورة بعد"),
                    description = bi(
                        "Assessments for ${course?.code ?: "this course"} are still being graded or awaiting Academic Affairs publication.",
                        "تقييمات هذا المقرر ما زالت قيد التصحيح أو في انتظار النشر من الشؤون الأكاديمية."
                    ),
                    icon = Icons.Default.Grade,
                    actionLabel = bi("Open course details", "فتح تفاصيل المقرر"),
                    onAction = { appState.navigateTo(CampusRoute.CourseDetail(courseId)) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                ) {
                    item(key = "course_grade_summary") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = bi("Evaluated standing", "المستوى الحالي"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary
                                    )
                                    Text(
                                        text = "$avgPercent%",
                                        style = GlassTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = courseGrades.first().letterGrade,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.sm))
                            Text(
                                text = bi(
                                    "Evaluated weight: $totalWeight% of total course grade · ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} pts",
                                    "الوزن المُقيّم: $totalWeight% من إجمالي المقرر · ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} درجة"
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = glass.textSecondary
                            )
                        }
                    }

                    item(key = "assessments_section_title") {
                        Text(
                            text = bi("Assessment weights & scores", "الأوزان والدرجات التفصيلية"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    items(courseGrades, key = { it.id }) { grade ->
                        val ratio = (grade.score / grade.maxScore.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
                        CampusCard(
                            modifier = Modifier.fillMaxWidth(),
                            variant = CampusCardVariant.Outlined
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (isArabic) grade.assessmentNameAr else grade.assessmentNameEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                GradeStatusBadge(status = grade.status, isArabic = isArabic)
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.sm))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = bi("Weight: ${grade.weightPercentage}%", "الوزن: ${grade.weightPercentage}%"),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", grade.score)} / ${String.format(Locale.US, "%.0f", grade.maxScore)} (${grade.letterGrade})",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.xs))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(MaterialTheme.shapes.extraLarge),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                            if (!grade.feedbackEn.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(CampusSpacing.md))
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (isArabic) {
                                            grade.feedbackAr ?: grade.feedbackEn
                                        } else {
                                            grade.feedbackEn
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(CampusSpacing.md)
                                    )
                                }
                            }
                            if (!grade.approvedByEn.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                                Text(
                                    text = bi(
                                        "Approved by ${grade.approvedByEn} · ${grade.updatedAt}",
                                        "معتمد من ${grade.approvedByAr ?: grade.approvedByEn} · ${grade.updatedAt}"
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item(key = "course_grades_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            CampusOutlinedButton(
                                text = bi("Open course", "فتح المقرر"),
                                onClick = { appState.navigateTo(CampusRoute.CourseDetail(courseId)) },
                                modifier = Modifier.weight(1f)
                            )
                            CampusPrimaryButton(
                                text = bi("All feedback", "كل الملاحظات"),
                                onClick = { appState.navigateTo(CampusRoute.InstructorFeedbackList) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
