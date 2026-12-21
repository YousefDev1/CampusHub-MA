package com.sgu.app.features.academic

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState
import com.sgu.app.state.SguUiState

/**
 * Clean, minimal Course Grades Detail screen showing Coursework, Final, and Total scores.
 */
@Composable
fun CourseGradesDetailScreen(
    courseId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val course = remember(uiState.data.courses, courseId) {
        uiState.data.courses.firstOrNull { it.id == courseId }
    }
    val courseGrades = remember(uiState.visibleGradesForCurrentUser, courseId) {
        uiState.visibleGradesForCurrentUser.filter { it.courseId == courseId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = course?.code ?: bi("Course grades", "درجات المقرر"),
                subtitle = course?.let { if (isArabic) it.nameAr else it.nameEn },
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && courseGrades.isEmpty(),
            isOffline = uiState.isOffline && courseGrades.isEmpty(),
            errorMessage = if (courseGrades.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No grades released yet", "لم تُنشر درجات بعد"),
            emptyDescription = bi(
                "Published grades for this course will appear here.",
                "ستظهر الدرجات المنشورة لهذا المقرر هنا."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            if (courseGrades.isEmpty()) {
                EmptyStateView(
                    title = bi("No published grades yet", "لا توجد درجات منشورة بعد"),
                    description = bi(
                        "Grades for this course will appear here once published.",
                        "ستظهر درجات هذا المقرر هنا فور نشرها."
                    ),
                    actionLabel = bi("Open course", "فتح المقرر"),
                    onAction = { appState.navigateTo(SguRoute.CourseDetail(courseId)) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = SguSpacing.screenHorizontal,
                        end = SguSpacing.screenHorizontal,
                        top = SguSpacing.sm,
                        bottom = LocalBottomBarHeight.current + SguSpacing.xl
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    items(courseGrades, key = { it.id }) { grade ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (isArabic) grade.assessmentNameAr else grade.assessmentNameEn,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = surfaceColors.textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (grade.letterGrade.isNotBlank()) {
                                        SguTagChip(
                                            text = grade.letterGrade,
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                                if (grade.courseworkScore > 0.0) {
                                    GradeScoreRow(
                                        label = bi("Coursework", "أعمال السنة"),
                                        value = "${formatCompactGrade(grade.courseworkScore)} / 40"
                                    )
                                }
                                if (grade.finalScore > 0.0) {
                                    GradeScoreRow(
                                        label = bi("Final Exam", "الامتحان النهائي"),
                                        value = "${formatCompactGrade(grade.finalScore)} / 60"
                                    )
                                }
                                GradeScoreRow(
                                    label = bi("Total", "الإجمالي"),
                                    value = "${formatCompactGrade(grade.score)} / ${formatCompactGrade(grade.maxScore)}",
                                    highlight = true
                                )
                            }
                        }
                    }

                    item(key = "open_course_btn") {
                        Spacer(modifier = Modifier.height(4.dp))
                        SguOutlinedButton(
                            text = bi("Open course", "فتح المقرر"),
                            onClick = { appState.navigateTo(SguRoute.CourseDetail(courseId)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeScoreRow(
    label: String,
    value: String,
    highlight: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = if (highlight) FontWeight.Bold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
