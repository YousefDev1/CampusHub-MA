package com.sgu.app.features.academic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.PaginationFooter
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState
import java.util.Locale

internal data class SimpleCourseGradeItem(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val courseworkScore: Double,
    val finalScore: Double,
    val totalScore: Double,
    val letterGrade: String,
    val credits: Int,
)

internal fun buildSimpleCourseGrades(
    visibleGrades: List<com.sgu.app.core.model.GradeItem>,
    studentGradeRows: List<com.sgu.app.core.model.StudentGradeRow>,
    courses: List<com.sgu.app.core.model.Course>,
    isStudent: Boolean,
): List<SimpleCourseGradeItem> {
    val courseById = courses.associateBy { it.id }
    val courseByCode = courses
        .filter { it.code.isNotBlank() }
        .associateBy { it.code.trim().uppercase(Locale.US) }

    val rowsByCourse = studentGradeRows
        .filter { !isStudent || it.status == GradeStatus.PUBLISHED }
        .associateBy { it.courseCode.trim().uppercase(Locale.US).ifBlank { it.courseId } }

    val seenKeys = mutableSetOf<String>()
    val result = mutableListOf<SimpleCourseGradeItem>()

    visibleGrades.forEach { g ->
        val course = courseById[g.courseId] ?: courseByCode[g.courseCode.trim().uppercase(Locale.US)]
        val code = g.courseCode.ifBlank { course?.code.orEmpty() }
        val key = code.trim().uppercase(Locale.US).ifBlank { g.courseId }
        if (seenKeys.add(key)) {
            val matchedRow = rowsByCourse[key]
            val cw = g.courseworkScore.takeIf { it > 0.0 } ?: matchedRow?.courseworkScore ?: 0.0
            val fn = g.finalScore.takeIf { it > 0.0 } ?: matchedRow?.finalScore ?: 0.0
            val total = g.score.takeIf { it > 0.0 } ?: matchedRow?.totalScore ?: (cw + fn)
            result += SimpleCourseGradeItem(
                id = g.id,
                courseId = course?.id ?: g.courseId,
                courseCode = code,
                courseNameEn = g.courseNameEn.ifBlank { course?.nameEn ?: code },
                courseNameAr = g.courseNameAr.ifBlank { course?.nameAr ?: g.courseNameEn.ifBlank { code } },
                courseworkScore = cw,
                finalScore = fn,
                totalScore = total,
                letterGrade = g.letterGrade.ifBlank { SguRepository.scoreToLetterGrade(total) },
                credits = course?.credits?.takeIf { it > 0 } ?: 3,
            )
        }
    }

    rowsByCourse.values.forEach { row ->
        val course = courseById[row.courseId] ?: courseByCode[row.courseCode.trim().uppercase(Locale.US)]
        val code = row.courseCode.ifBlank { course?.code.orEmpty() }
        val key = code.trim().uppercase(Locale.US).ifBlank { row.courseId }
        if (seenKeys.add(key)) {
            result += SimpleCourseGradeItem(
                id = row.id,
                courseId = course?.id ?: row.courseId,
                courseCode = code,
                courseNameEn = course?.nameEn?.ifBlank { code } ?: code,
                courseNameAr = course?.nameAr?.ifBlank { course.nameEn.ifBlank { code } } ?: code,
                courseworkScore = row.courseworkScore,
                finalScore = row.finalScore,
                totalScore = row.totalScore,
                letterGrade = row.letterGrade.ifBlank { SguRepository.scoreToLetterGrade(row.totalScore) },
                credits = course?.credits?.takeIf { it > 0 } ?: 3,
            )
        }
    }
    return result
}

/**
 * Clean, minimal Student Grades screen displaying GPA summary and per-course scores with pagination.
 */
@Composable
fun GradesOverviewScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val currentTermLabel = uiState.data.currentTermLabel.trim()
    var visibleCount by remember { mutableIntStateOf(10) }

    val gradeItems = remember(
        uiState.visibleGradesForCurrentUser,
        uiState.data.studentGradeRows,
        uiState.data.courses,
        user.role
    ) {
        buildSimpleCourseGrades(
            visibleGrades = uiState.visibleGradesForCurrentUser,
            studentGradeRows = uiState.data.studentGradeRows,
            courses = uiState.data.courses,
            isStudent = user.role == UserRole.STUDENT,
        )
    }

    val computedGpa = remember(user.gpa, gradeItems) {
        user.gpa ?: SguRepository.calculateGpa(
            gradeItems.map { it.credits to SguRepository.letterToGradePoints(it.letterGrade) }
        ).takeIf { it > 0.0 }
    }
    val totalCredits = remember(user.completedCredits, gradeItems) {
        user.completedCredits.takeIf { it > 0 } ?: gradeItems.sumOf { it.credits }
    }
    val hasAnyData = gradeItems.isNotEmpty() || computedGpa != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Grades", "الدرجات"),
                subtitle = currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Academic record", "السجل الأكاديمي"),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && !hasAnyData,
            isOffline = uiState.isOffline && !hasAnyData,
            errorMessage = if (!hasAnyData) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No grades published yet", "لا توجد درجات منشورة بعد"),
            emptyDescription = bi(
                "Published grades will appear here.",
                "ستظهر درجاتك المنشورة هنا."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = SguSpacing.screenHorizontal,
                    end = SguSpacing.screenHorizontal,
                    top = SguSpacing.sm,
                    bottom = LocalBottomBarHeight.current + SguSpacing.xl
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                if (hasAnyData) {
                    item(key = "gpa_summary") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GradeSummaryStat(
                                    label = bi("GPA", "المعدل"),
                                    value = computedGpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                    highlight = true
                                )
                                GradeSummaryStat(
                                    label = bi("Courses", "المقررات"),
                                    value = gradeItems.size.toString()
                                )
                                GradeSummaryStat(
                                    label = bi("Credits", "الساعات"),
                                    value = totalCredits.toString()
                                )
                            }
                        }
                    }
                }

                if (gradeItems.isEmpty() && uiState.isInitialOrRouteLoading) {
                    item(key = "grades_loading") { SkeletonCardList(count = 3) }
                } else if (gradeItems.isEmpty()) {
                    item(key = "grades_empty") {
                        EmptyStateView(
                            title = bi("No grades released yet", "لا توجد درجات منشورة بعد"),
                            description = bi(
                                "Published coursework and final grades will appear here.",
                                "ستظهر درجات أعمال السنة والامتحان النهائي هنا فور نشرها."
                            ),
                            icon = Icons.Default.Grade
                        )
                    }
                } else {
                    val pagedGrades = gradeItems.take(visibleCount)
                    items(pagedGrades, key = { it.id }) { item ->
                        SimpleGradeCard(
                            item = item,
                            isArabic = isArabic,
                            onClick = {
                                if (item.courseId.isNotBlank()) {
                                    appState.navigateTo(SguRoute.CourseGradesDetail(item.courseId))
                                }
                            }
                        )
                    }
                    item(key = "grades_pagination") {
                        PaginationFooter(
                            shownCount = pagedGrades.size,
                            totalCount = gradeItems.size,
                            hasMore = pagedGrades.size < gradeItems.size,
                            onLoadMore = { visibleCount += 10 },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeSummaryStat(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SimpleGradeCard(
    item: SimpleCourseGradeItem,
    isArabic: Boolean,
    onClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val cwText = formatCompactGrade(item.courseworkScore)
    val fnText = formatCompactGrade(item.finalScore)
    val totText = formatCompactGrade(item.totalScore)

    val breakdown = when {
        item.courseworkScore > 0.0 && item.finalScore > 0.0 -> bi(
            "Coursework: $cwText/40 · Final: $fnText/60 · Total: $totText/100",
            "أعمال السنة: $cwText/40 · النهائي: $fnText/60 · الإجمالي: $totText/100"
        )
        item.courseworkScore > 0.0 -> bi(
            "Coursework: $cwText / 40",
            "أعمال السنة: $cwText / 40"
        )
        else -> bi(
            "Total: $totText / 100",
            "الإجمالي: $totText / 100"
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (item.courseCode.isNotBlank()) {
                    Text(
                        text = item.courseCode,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = if (isArabic) item.courseNameAr else item.courseNameEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = surfaceColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = breakdown,
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = surfaceColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.letterGrade.isNotBlank()) {
                SguTagChip(
                    text = item.letterGrade,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

internal fun formatCompactGrade(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString()
    else String.format(Locale.US, "%.1f", value)
