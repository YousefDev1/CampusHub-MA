package com.sgu.app.features.academic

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.sgu.app.core.model.InstructorFeedback
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.inputs.SguDropdownField
import com.sgu.app.core.designsystem.components.inputs.SguFilterChipRow
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.buttons.SguTextButton
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTypography
import com.sgu.app.core.designsystem.theme.OnCyanBrand
import com.sgu.app.core.designsystem.theme.bi
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class SimulatedCourseRow(
    val id: Int,
    val title: String,
    val credits: Int,
    val letterGrade: String
)

@Composable
fun GpaCalculatorScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val currentGpa = uiState.currentUser.gpa
    val priorCredits = uiState.currentUser.completedCredits
    val gradeOptions = listOf("A+", "A", "A-", "B+", "B", "B-", "C+", "C", "D+", "D", "F")

    val initialRows = remember(uiState.data.courses, isArabic) {
        uiState.data.courses.filter { it.isEnrolled }.mapIndexed { idx, course ->
            SimulatedCourseRow(
                id = idx + 1,
                title = "${course.code} · ${if (isArabic) course.nameAr else course.nameEn}",
                credits = course.credits,
                letterGrade = "A"
            )
        }
    }

    val rows = remember(initialRows) { mutableStateListOf<SimulatedCourseRow>().apply { addAll(initialRows) } }
    var nextRowId by remember(initialRows) { mutableIntStateOf(initialRows.size + 1) }

    val semesterGpa = SguRepository.calculateGpa(
        rows.map { it.credits to SguRepository.letterToGradePoints(it.letterGrade) }
    )
    val simCredits = rows.sumOf { it.credits }
    val projectedCumulativeGpa = if (priorCredits + simCredits > 0) {
        val totalWeighted = ((currentGpa ?: 0.0) * priorCredits) +
            rows.sumOf { it.credits * SguRepository.letterToGradePoints(it.letterGrade) }
        ((totalWeighted / (priorCredits + simCredits)) * 100.0).roundToInt() / 100.0
    } else 0.0
    val delta = if (currentGpa != null) {
        ((projectedCumulativeGpa - currentGpa) * 100.0).roundToInt() / 100.0
    } else 0.0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("GPA calculator", "حاسبة المعدل التراكمي"),
                subtitle = bi("Simulate your projected semester & cumulative GPA", "محاكاة المعدل الفصلي والتراكمي المتوقع"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                horizontal = SguSpacing.screenHorizontal,
                vertical = SguSpacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
        ) {
            // Live Projected GPA Card (Frosted Hero Glass)
            item(key = "gpa_projection_hero") {
                val extended = SguTheme.extendedColors
                val isPositive = delta >= 0.0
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
                                text = bi("Projected cumulative GPA", "المعدل التراكمي المتوقع"),
                                style = MaterialTheme.typography.labelMedium,
                                color = surfaceColors.textSecondary
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", projectedCumulativeGpa),
                                style = SguSurfaceTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Surface(
                            shape = MaterialTheme.shapes.extraLarge,
                            color = if (isPositive) extended.successContainer else MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPositive) {
                                        Icons.AutoMirrored.Filled.TrendingUp
                                    } else {
                                        Icons.AutoMirrored.Filled.TrendingDown
                                    },
                                    contentDescription = null,
                                    tint = if (isPositive) extended.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${if (isPositive) "+" else "-"}${String.format(Locale.US, "%.2f", abs(delta))}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = if (isPositive) extended.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(SguSpacing.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(SguSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = bi("Simulated semester GPA", "معدل الفصل المحاكى"),
                                style = MaterialTheme.typography.labelSmall,
                                color = surfaceColors.textSecondary
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", semesterGpa),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = bi("Baseline ($priorCredits cr)", "الحالي ($priorCredits ساعة)"),
                                style = MaterialTheme.typography.labelSmall,
                                color = surfaceColors.textSecondary
                            )
                            Text(
                                text = currentGpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = surfaceColors.textPrimary
                            )
                        }
                    }
                }
            }

            item(key = "sim_courses_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bi("Simulated courses ($simCredits cr)", "المقررات المحاكاة ($simCredits ساعة)"),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SguTextButton(
                        text = bi("Reset", "إعادة ضبط"),
                        onClick = {
                            rows.clear()
                            rows.addAll(initialRows)
                        }
                    )
                }
            }

            itemsIndexed(rows, key = { _, item -> item.id }) { index, row ->
                SguSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    variant = SguCardVariant.Outlined
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SguTextField(
                            value = row.title,
                            onValueChange = { updated ->
                                rows[index] = row.copy(title = updated)
                            },
                            label = bi("Course name or code", "اسم أو كود المقرر"),
                            modifier = Modifier.weight(1f)
                        )
                        if (rows.size > 1) {
                            IconButton(
                                onClick = { rows.removeAt(index) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = bi("Remove course", "حذف المقرر"),
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(SguSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(SguSpacing.md),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Credits Stepper
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Credits", "الساعات"),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (row.credits > 1) rows[index] = row.copy(credits = row.credits - 1)
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = bi("Decrease credits", "تقليل الساعات"),
                                        tint = SguSurfaceTheme.colors.iconAccent
                                    )
                                    }
                                }
                                Text(
                                    text = "${row.credits}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (row.credits < 6) rows[index] = row.copy(credits = row.credits + 1)
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = bi("Increase credits", "زيادة الساعات"),
                                        tint = SguSurfaceTheme.colors.iconAccent
                                    )
                                    }
                                }
                            }
                        }

                        // Grade Dropdown
                        SguDropdownField(
                            label = bi("Expected grade", "التقدير المتوقع"),
                            options = gradeOptions,
                            selectedOption = row.letterGrade,
                            onOptionSelected = { selected ->
                                rows[index] = row.copy(letterGrade = selected)
                            },
                            optionLabel = { grade ->
                                "$grade (${String.format(Locale.US, "%.1f", SguRepository.letterToGradePoints(grade))})"
                            },
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }

            item(key = "add_course_sim_btn") {
                SguOutlinedButton(
                    text = bi("Add another course", "إضافة مقرر آخر"),
                    onClick = {
                        val id = nextRowId++
                        rows.add(
                            SimulatedCourseRow(
                                id = id,
                                title = if (isArabic) "مقرر اختياري $id" else "Elective Course $id",
                                credits = 3,
                                letterGrade = "A-"
                            )
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
fun InstructorFeedbackScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val courseCodes = remember(uiState.data.instructorFeedbacks) {
        listOf("ALL") + uiState.data.instructorFeedbacks.map { it.courseCode }.distinct()
    }
    var selectedChipIndex by rememberSaveable { mutableIntStateOf(0) }
    val chipLabels = courseCodes.mapIndexed { idx, code ->
        if (idx == 0) bi("All courses", "كل المقررات") else code
    }

    val filteredFeedback = remember(uiState.data.instructorFeedbacks, selectedChipIndex, courseCodes) {
        if (selectedChipIndex == 0 || selectedChipIndex >= courseCodes.size) {
            uiState.data.instructorFeedbacks
        } else {
            val targetCode = courseCodes[selectedChipIndex]
            uiState.data.instructorFeedbacks.filter { it.courseCode == targetCode }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Instructor feedback", "ملاحظات المحاضرين"),
                subtitle = bi("Rubric comments and assessment reviews", "تعليقات التقييم والملاحظات الأكاديمية"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && uiState.data.instructorFeedbacks.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.instructorFeedbacks.isEmpty(),
            errorMessage = if (uiState.data.instructorFeedbacks.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = uiState.data.instructorFeedbacks.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No feedback yet", "لا توجد ملاحظات بعد"),
            emptyDescription = bi("Written feedback from instructors and TAs will appear here after grading.", "ستظهر تعليقات المحاضرين والمعيدين هنا بعد التقييم."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                item(key = "feedback_filter_chips") {
                    SguFilterChipRow(
                        options = chipLabels,
                        selectedIndex = selectedChipIndex,
                        onSelected = { selectedChipIndex = it }
                    )
                }

                if (filteredFeedback.isEmpty()) {
                    item(key = "feedback_empty") {
                        EmptyStateView(
                            title = bi("No feedback for this course", "لا توجد ملاحظات لهذا المقرر"),
                            description = bi("Select All courses to view feedback across your schedule.", "اختر كل المقررات لعرض كافة الملاحظات."),
                            icon = Icons.AutoMirrored.Filled.Comment,
                            actionLabel = bi("Show all", "عرض الكل"),
                            onAction = { selectedChipIndex = 0 }
                        )
                    }
                } else {
                    items(filteredFeedback, key = { it.id }) { fb ->
                        InstructorFeedbackCard(
                            feedback = fb,
                            isArabic = isArabic,
                            onOpenCourse = { appState.navigateTo(SguRoute.CourseDetail(fb.courseId)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InstructorFeedbackCard(
    feedback: InstructorFeedback,
    isArabic: Boolean,
    onOpenCourse: () -> Unit
) {
    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onOpenCourse
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SguTagChip(text = feedback.courseCode)
                SguTagChip(
                    text = feedback.scoreLabel,
                    containerColor = SguTheme.extendedColors.successContainer,
                    contentColor = SguTheme.extendedColors.onSuccessContainer
                )
            }
            Text(
                text = feedback.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(SguSpacing.sm))
        Text(
            text = if (isArabic) feedback.assessmentTitleAr else feedback.assessmentTitleEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(SguSpacing.sm))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isArabic) feedback.commentAr else feedback.commentEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(SguSpacing.md)
            )
        }
        Spacer(modifier = Modifier.height(SguSpacing.md))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
        ) {
            SguAvatar(
                initials = feedback.instructorEn.split(" ")
                    .filter { it.isNotBlank() && !it.endsWith(".") }
                    .take(2)
                    .joinToString("") { it.first().uppercase() }
                    .ifBlank { "IN" },
                size = 32.dp
            )
            Text(
                text = if (isArabic) feedback.instructorAr else feedback.instructorEn,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
