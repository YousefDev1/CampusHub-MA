package com.sgu.app.features.academic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.data.SguRepository
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.TranscriptEntry
import com.sgu.app.core.model.UserRole
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.GradeStatusBadge
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTypography
import com.sgu.app.core.designsystem.theme.bi
import java.util.Locale
import kotlin.math.roundToInt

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

    val totalScore = courseGrades.sumOf { it.score }
    val totalMax = courseGrades.sumOf { it.maxScore }.coerceAtLeast(1.0)
    val totalWeight = courseGrades.sumOf { it.weightPercentage }
    val avgPercent = when {
        courseGrades.isEmpty() -> 0
        totalWeight > 0 -> {
            val weightedSum = courseGrades.sumOf { g ->
                val pct = (g.score / g.maxScore.coerceAtLeast(1.0)) * 100.0
                pct * g.weightPercentage
            }
            (weightedSum / totalWeight).roundToInt()
        }
        else -> ((totalScore / totalMax) * 100.0).roundToInt()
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
            emptyDescription = bi("Published assessment scores for this course will appear here.", "ستظهر درجات التقييمات المنشورة لهذا المقرر هنا."),
            onRetry = { appState.refreshCurrentScreen() }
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
                    onAction = { appState.navigateTo(SguRoute.CourseDetail(courseId)) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                ) {
                    item(key = "course_grade_summary") {
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Hero,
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
                                        color = surfaceColors.textSecondary
                                    )
                                    Text(
                                        text = "$avgPercent%",
                                        style = SguSurfaceTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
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
                            Spacer(modifier = Modifier.height(SguSpacing.sm))
                            Text(
                                text = if (totalWeight > 0) {
                                    bi(
                                        "Evaluated weight: $totalWeight% of total course grade · ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} pts",
                                        "الوزن المُقيّم: $totalWeight% من إجمالي المقرر · ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} درجة"
                                    )
                                } else {
                                    bi(
                                        "Total score: ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} pts",
                                        "إجمالي الدرجات: ${String.format(Locale.US, "%.1f", totalScore)} / ${String.format(Locale.US, "%.0f", totalMax)} درجة"
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = surfaceColors.textSecondary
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
                        SguSurfaceCard(
                            modifier = Modifier.fillMaxWidth(),
                            variant = SguCardVariant.Elevated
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
                            Spacer(modifier = Modifier.height(SguSpacing.sm))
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
                            Spacer(modifier = Modifier.height(SguSpacing.xs))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(MaterialTheme.shapes.extraLarge),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Butt
                            )
                            if (!grade.feedbackEn.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(SguSpacing.md))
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
                                        modifier = Modifier.padding(SguSpacing.md)
                                    )
                                }
                            }
                            if (!grade.approvedByEn.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(SguSpacing.sm))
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
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            SguOutlinedButton(
                                text = bi("Open course", "فتح المقرر"),
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(courseId)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
