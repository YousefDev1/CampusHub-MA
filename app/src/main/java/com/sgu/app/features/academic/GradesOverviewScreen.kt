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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.cards.SguEntityCard
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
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

internal data class MidtermPracticalRow(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val labelEn: String,
    val labelAr: String,
    val score: Double,
    val maxScore: Double
)

internal data class TermCourseGradeRow(
    val id: String,
    val courseId: String,
    val courseCode: String,
    val courseNameEn: String,
    val courseNameAr: String,
    val credits: Int,
    val letterGrade: String,
    val gradePoints: Double,
    val score: Double? = null
)

internal data class TermGradesGroup(
    val termKey: String,
    val termEn: String,
    val termAr: String,
    val termGpa: Double?,
    val totalCredits: Int,
    val courses: List<TermCourseGradeRow>
)

internal data class UnifiedGradesModel(
    val midtermAndPractical: List<MidtermPracticalRow>,
    val termGroups: List<TermGradesGroup>
)

private val MIDTERM_PRACTICAL_KEYWORDS = listOf(
    "midterm", "mid-term", "mid term",
    "practical", "lab", "coursework", "quiz", "oral", "assignment", "activity",
    "ميدتيرم", "ميد", "عملي", "معمل", "اعمال السنة", "أعمال السنة", "كويز", "شفوي"
)

private fun isMidtermOrPracticalGrade(grade: GradeItem): Boolean {
    if (grade.weightPercentage in 1..99) return true
    val combined = "${grade.assessmentNameEn} ${grade.assessmentNameAr}".lowercase(Locale.US)
    return MIDTERM_PRACTICAL_KEYWORDS.any { combined.contains(it) }
}

internal fun buildUnifiedGradesView(
    visibleGrades: List<GradeItem>,
    transcriptEntries: List<TranscriptEntry>,
    studentGradeRows: List<StudentGradeRow>,
    courses: List<Course>,
    currentTermLabel: String,
    isStudent: Boolean
): UnifiedGradesModel {
    val courseById = courses.associateBy { it.id }
    val courseByCode = courses.filter { it.code.isNotBlank() }.associateBy { it.code.trim().uppercase(Locale.US) }

    fun findCourse(courseId: String, courseCode: String): Course? =
        courseById[courseId] ?: courseByCode[courseCode.trim().uppercase(Locale.US)]

    // 1. Midterm & Practical items
    val midtermList = mutableListOf<MidtermPracticalRow>()
    val seenMidtermKeys = mutableSetOf<String>()

    val partialGrades = visibleGrades.filter { isMidtermOrPracticalGrade(it) }
    partialGrades.forEach { g ->
        val course = findCourse(g.courseId, g.courseCode)
        val code = g.courseCode.ifBlank { course?.code.orEmpty() }
        val nameEn = g.courseNameEn.ifBlank { course?.nameEn ?: code }
        val nameAr = g.courseNameAr.ifBlank { course?.nameAr ?: nameEn }
        val labelEn = g.assessmentNameEn.takeIf { it.isNotBlank() && !it.equals(nameEn, ignoreCase = true) }
            ?: "Midterm / Practical"
        val labelAr = g.assessmentNameAr.takeIf { it.isNotBlank() && !it.equals(nameAr, ignoreCase = true) }
            ?: "ميدتيرم / عملي"
        val dedupKey = "${code.uppercase(Locale.US)}::${labelEn.lowercase(Locale.US)}"
        if (seenMidtermKeys.add(dedupKey)) {
            midtermList += MidtermPracticalRow(
                id = g.id,
                courseId = course?.id ?: g.courseId,
                courseCode = code,
                courseNameEn = nameEn,
                courseNameAr = nameAr,
                labelEn = labelEn,
                labelAr = labelAr,
                score = g.score,
                maxScore = g.maxScore.coerceAtLeast(1.0)
            )
        }
    }

    val scopedRows = if (isStudent) {
        studentGradeRows.filter { it.status == GradeStatus.PUBLISHED }
    } else {
        studentGradeRows
    }
    scopedRows.forEach { row ->
        val course = findCourse(row.courseId, row.courseCode)
        val code = row.courseCode.ifBlank { course?.code.orEmpty() }
        val nameEn = course?.nameEn?.ifBlank { row.assessmentNameEn } ?: row.assessmentNameEn.ifBlank { code }
        val nameAr = course?.nameAr?.ifBlank { row.assessmentNameAr } ?: row.assessmentNameAr.ifBlank { nameEn }
        if (row.midtermScore > 0.0) {
            val dedupKey = "${code.uppercase(Locale.US)}::midterm"
            if (seenMidtermKeys.add(dedupKey)) {
                midtermList += MidtermPracticalRow(
                    id = "${row.id}_mid",
                    courseId = course?.id ?: row.courseId,
                    courseCode = code,
                    courseNameEn = nameEn,
                    courseNameAr = nameAr,
                    labelEn = "Midterm",
                    labelAr = "ميدتيرم",
                    score = row.midtermScore,
                    maxScore = row.maxScore.coerceAtLeast(row.midtermScore).coerceAtLeast(1.0)
                )
            }
        }
        if (row.courseworkScore > 0.0) {
            val dedupKey = "${code.uppercase(Locale.US)}::practical"
            if (seenMidtermKeys.add(dedupKey)) {
                midtermList += MidtermPracticalRow(
                    id = "${row.id}_cw",
                    courseId = course?.id ?: row.courseId,
                    courseCode = code,
                    courseNameEn = nameEn,
                    courseNameAr = nameAr,
                    labelEn = "Practical & coursework",
                    labelAr = "العملي وأعمال السنة",
                    score = row.courseworkScore,
                    maxScore = row.maxScore.coerceAtLeast(row.courseworkScore).coerceAtLeast(1.0)
                )
            }
        }
    }

    // 2. Term-by-Term finalized grades (Transcript + finalized Grades merged cleanly without duplicates)
    val defaultTermEn = currentTermLabel.trim().ifBlank { "Current Term" }
    val defaultTermAr = currentTermLabel.trim().ifBlank { "الفصل الحالي" }

    val termEntries = mutableListOf<Triple<String, String, TermCourseGradeRow>>()
    val seenTermCourseKeys = mutableSetOf<String>()
    val declaredTermGpas = mutableMapOf<String, Double>()

    transcriptEntries.forEach { entry ->
        val semEn = entry.semesterEn.trim().ifBlank { defaultTermEn }
        val semAr = entry.semesterAr.trim().ifBlank { semEn }
        val semKey = semEn.lowercase(Locale.US)
        val matchedCourse = findCourse("", entry.courseCode)
        val dedupKey = "$semKey::${entry.courseCode.trim().uppercase(Locale.US)}"
        if (seenTermCourseKeys.add(dedupKey)) {
            if (entry.semesterGpa > 0.0) {
                declaredTermGpas.putIfAbsent(semKey, entry.semesterGpa)
            }
            termEntries += Triple(
                semEn,
                semAr,
                TermCourseGradeRow(
                    id = "tr_${entry.id}",
                    courseId = matchedCourse?.id.orEmpty(),
                    courseCode = entry.courseCode,
                    courseNameEn = entry.courseNameEn.ifBlank { matchedCourse?.nameEn ?: entry.courseCode },
                    courseNameAr = entry.courseNameAr.ifBlank { matchedCourse?.nameAr ?: entry.courseNameEn },
                    credits = entry.credits.coerceAtLeast(1),
                    letterGrade = entry.letterGrade,
                    gradePoints = entry.gradePoints
                )
            )
        }
    }

    val partialIds = partialGrades.map { it.id }.toSet()
    visibleGrades
        .filter { it.id !in partialIds }
        .forEach { g ->
            val semEn = g.semesterEn.trim().ifBlank { defaultTermEn }
            val semAr = g.semesterAr.trim().ifBlank { defaultTermAr }
            val semKey = semEn.lowercase(Locale.US)
            val matchedCourse = findCourse(g.courseId, g.courseCode)
            val code = g.courseCode.ifBlank { matchedCourse?.code.orEmpty() }
            val dedupKey = "$semKey::${code.uppercase(Locale.US)}"
            if (seenTermCourseKeys.add(dedupKey)) {
                val credits = matchedCourse?.credits?.takeIf { it > 0 } ?: 3
                val points = SguRepository.letterToGradePoints(g.letterGrade)
                termEntries += Triple(
                    semEn,
                    semAr,
                    TermCourseGradeRow(
                        id = "gr_${g.id}",
                        courseId = matchedCourse?.id ?: g.courseId,
                        courseCode = code,
                        courseNameEn = g.courseNameEn.ifBlank { matchedCourse?.nameEn ?: code },
                        courseNameAr = g.courseNameAr.ifBlank { matchedCourse?.nameAr ?: g.courseNameEn },
                        credits = credits,
                        letterGrade = g.letterGrade,
                        gradePoints = points,
                        score = g.score.takeIf { it > 0.0 }
                    )
                )
            }
        }

    val grouped = termEntries.groupBy { it.first.lowercase(Locale.US) }
    val normalizedCurrent = currentTermLabel.trim().lowercase(Locale.US)
    val orderedKeys = grouped.keys.sortedWith(
        compareByDescending<String> { it == normalizedCurrent && normalizedCurrent.isNotEmpty() }
    )

    val termGroups = orderedKeys.map { key ->
        val items = grouped[key].orEmpty()
        val termEn = items.first().first
        val termAr = items.first().second
        val courseRows = items.map { it.third }
        val totalCredits = courseRows.sumOf { it.credits }
        val computedGpa = SguRepository.calculateGpa(
            courseRows.map { it.credits to it.gradePoints }
        ).takeIf { it > 0.0 } ?: declaredTermGpas[key]
        TermGradesGroup(
            termKey = key,
            termEn = termEn,
            termAr = termAr,
            termGpa = computedGpa,
            totalCredits = totalCredits,
            courses = courseRows
        )
    }

    return UnifiedGradesModel(
        midtermAndPractical = midtermList,
        termGroups = termGroups
    )
}

@Composable
fun GradesOverviewScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val currentTermLabel = uiState.data.currentTermLabel.trim()

    val unifiedModel = remember(
        uiState.visibleGradesForCurrentUser,
        uiState.data.transcriptEntries,
        uiState.data.studentGradeRows,
        uiState.data.courses,
        currentTermLabel,
        user.role
    ) {
        buildUnifiedGradesView(
            visibleGrades = uiState.visibleGradesForCurrentUser,
            transcriptEntries = uiState.data.transcriptEntries,
            studentGradeRows = uiState.data.studentGradeRows,
            courses = uiState.data.courses,
            currentTermLabel = currentTermLabel,
            isStudent = user.role == UserRole.STUDENT
        )
    }

    val hasAnyData = unifiedModel.midtermAndPractical.isNotEmpty() ||
        unifiedModel.termGroups.isNotEmpty() ||
        user.gpa != null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Grades", "الدرجات"),
                subtitle = currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Academic record", "السجل والدرجات"),
                onBack = { appState.navigateBack() },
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
            emptyTitle = bi("No grades yet", "لا توجد درجات بعد"),
            emptyDescription = bi(
                "Published grades will appear here once released.",
                "ستظهر الدرجات هنا بمجرد نشرها."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                // 1. Compact Cumulative GPA & Credits Summary (Zero clutter, zero buttons)
                item(key = "grades_summary_compact") {
                    CompactGpaSummaryCard(
                        gpa = user.gpa,
                        completedCredits = user.completedCredits,
                        totalRequiredCredits = user.totalRequiredCredits
                    )
                }

                // 2. Grade categories – tap a category to open its grade list.
                val hasCategories = unifiedModel.midtermAndPractical.isNotEmpty() ||
                    unifiedModel.termGroups.isNotEmpty()

                if (!hasCategories && uiState.isInitialOrRouteLoading) {
                    item(key = "categories_loading") {
                        SkeletonCardList(count = 3)
                    }
                } else if (!hasCategories) {
                    item(key = "categories_empty") {
                        EmptyStateView(
                            title = bi("No grades yet", "لا توجد درجات بعد"),
                            description = bi(
                                "Published grades will appear organized by section and term here.",
                                "ستظهر الدرجات هنا منظمة حسب القسم والتيرم بعد نشرها."
                            ),
                            icon = Icons.Default.Grade
                        )
                    }
                } else {
                    if (unifiedModel.midtermAndPractical.isNotEmpty()) {
                        item(key = "category_midterm") {
                            GradesCategoryCard(
                                title = bi("Midterm & Practical", "درجات الميدتيرم والعملي"),
                                subtitle = bi(
                                    "${unifiedModel.midtermAndPractical.size} graded items",
                                    "${unifiedModel.midtermAndPractical.size} عنصر مُقيّم"
                                ),
                                trailingText = null,
                                onClick = {
                                    appState.navigateTo(SguRoute.GradesCategoryDetail(GRADES_MIDTERM_KEY))
                                }
                            )
                        }
                    }
                    items(
                        items = unifiedModel.termGroups,
                        key = { "category_${it.termKey}" }
                    ) { group ->
                        val rawTitle = if (isArabic) group.termAr else group.termEn
                        val cardTitle = if (isArabic) {
                            if (rawTitle.startsWith("درجات")) rawTitle else "درجات $rawTitle"
                        } else {
                            rawTitle
                        }
                        GradesCategoryCard(
                            title = cardTitle,
                            subtitle = bi(
                                "${group.courses.size} courses · ${group.totalCredits} cr",
                                "${group.courses.size} مقررات · ${group.totalCredits} ساعات"
                            ),
                            trailingText = group.termGpa?.let {
                                bi(
                                    "GPA ${String.format(Locale.US, "%.2f", it)}",
                                    "المعدل ${String.format(Locale.US, "%.2f", it)}"
                                )
                            },
                            onClick = {
                                appState.navigateTo(
                                    SguRoute.GradesCategoryDetail(gradesTermCategoryKey(group.termKey))
                                )
                            }
                        )
                    }
                }

                item(key = "grades_bottom_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

@Composable
private fun CompactGpaSummaryCard(
    gpa: Double?,
    completedCredits: Int,
    totalRequiredCredits: Int
) {
    val safeTotal = totalRequiredCredits.coerceAtLeast(1)
    val safeCompleted = completedCredits.coerceIn(0, safeTotal)
    val progress = (safeCompleted.toFloat() / safeTotal).coerceIn(0f, 1f)

    SguBannerCard(
        modifier = Modifier.fillMaxWidth(),
        bannerStyle = SguBannerStyle.RoyalBlue,
        shape = SguSurfaceShapes.card,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column {
                Text(
                    text = bi("Cumulative GPA", "المعدل التراكمي"),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        style = SguSurfaceTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = "/ 4.00",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = CyanAccent,
                        modifier = Modifier.padding(bottom = 7.dp)
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = bi("Credits", "الساعات"),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$safeCompleted / $totalRequiredCredits",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(SguSurfaceShapes.pill)
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(SguSurfaceShapes.pill)
                    .background(CyanAccent)
            )
        }
    }
}

@Composable
private fun MidtermPracticalItemRow(
    item: MidtermPracticalRow,
    isArabic: Boolean,
    onClick: (() -> Unit)?
) {
    val surfaceColors = SguSurfaceTheme.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RectangleShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(vertical = 4.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (isArabic) item.courseNameAr else item.courseNameEn,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = surfaceColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subText = listOfNotNull(
                item.courseCode.takeIf { it.isNotBlank() },
                if (isArabic) item.labelAr else item.labelEn
            ).joinToString(" · ")
            Text(
                text = subText,
                style = MaterialTheme.typography.bodySmall,
                color = surfaceColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = "${formatScore(item.score)} / ${formatScore(item.maxScore)}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    textDirection = TextDirection.Ltr
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

internal const val GRADES_MIDTERM_KEY = "midterm"
internal const val GRADES_TERM_PREFIX = "term::"

internal fun gradesTermCategoryKey(termKey: String): String = GRADES_TERM_PREFIX + termKey

/**
 * Tappable category card used on the Grades overview. Pressing it opens the
 * category's full grade list ([GradesCategoryDetailScreen]).
 */
@Composable
private fun GradesCategoryCard(
    title: String,
    subtitle: String,
    trailingText: String?,
    onClick: () -> Unit
) {
    SguEntityCard(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        trailing = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (trailingText != null) {
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = SguSurfaceTheme.colors.textSecondary
                )
            }
        }
    )
}

@Composable
private fun TermCoursesCard(
    group: TermGradesGroup,
    isArabic: Boolean,
    onCourseClick: (String) -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    SguCard(
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        group.courses.forEachIndexed { idx, row ->
            if (idx > 0) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RectangleShape)
                    .then(
                        if (row.courseId.isNotBlank()) {
                            Modifier.clickable { onCourseClick(row.courseId) }
                        } else Modifier
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isArabic) row.courseNameAr else row.courseNameEn,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = surfaceColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        if (row.courseCode.isNotBlank()) append(row.courseCode).append(" · ")
                        append(bi("${row.credits} cr", "${row.credits} ساعات"))
                        row.score?.let { sc ->
                            append(" · ").append(formatScore(sc)).append("%")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RectangleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = row.letterGrade,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            textDirection = TextDirection.Ltr
                        ),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

/**
 * Grade detail for a single category selected on the Grades overview.
 * [categoryKey] is either [GRADES_MIDTERM_KEY] or a key produced by
 * [gradesTermCategoryKey]. Each course row opens [SguRoute.CourseGradesDetail].
 */
@Composable
fun GradesCategoryDetailScreen(
    categoryKey: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val currentTermLabel = uiState.data.currentTermLabel.trim()

    val unifiedModel = remember(
        uiState.visibleGradesForCurrentUser,
        uiState.data.transcriptEntries,
        uiState.data.studentGradeRows,
        uiState.data.courses,
        currentTermLabel,
        user.role
    ) {
        buildUnifiedGradesView(
            visibleGrades = uiState.visibleGradesForCurrentUser,
            transcriptEntries = uiState.data.transcriptEntries,
            studentGradeRows = uiState.data.studentGradeRows,
            courses = uiState.data.courses,
            currentTermLabel = currentTermLabel,
            isStudent = user.role == UserRole.STUDENT
        )
    }

    val isMidterm = categoryKey == GRADES_MIDTERM_KEY
    val termGroup = if (categoryKey.startsWith(GRADES_TERM_PREFIX)) {
        val key = categoryKey.removePrefix(GRADES_TERM_PREFIX)
        unifiedModel.termGroups.firstOrNull { it.termKey == key }
    } else {
        null
    }

    val headerTitle = when {
        isMidterm -> bi("Midterm & Practical", "درجات الميدتيرم والعملي")
        termGroup != null -> {
            val raw = if (isArabic) termGroup.termAr else termGroup.termEn
            if (isArabic) {
                if (raw.startsWith("درجات")) raw else "درجات $raw"
            } else {
                raw
            }
        }
        else -> bi("Grades", "الدرجات")
    }

    val hasContent = if (isMidterm) unifiedModel.midtermAndPractical.isNotEmpty() else termGroup != null

    fun openCourse(courseId: String) {
        if (courseId.isNotBlank()) {
            appState.navigateTo(SguRoute.CourseGradesDetail(courseId))
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = headerTitle,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && !hasContent,
            isOffline = uiState.isOffline && !hasContent,
            errorMessage = if (!hasContent) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = !hasContent && !uiState.isInitialOrRouteLoading && !uiState.isOffline,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No grades in this section", "لا توجد درجات في هذا القسم"),
            emptyDescription = bi(
                "Grades will appear here once released.",
                "ستظهر الدرجات هنا بمجرد نشرها."
            ),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = SguSpacing.screenHorizontal,
                    vertical = SguSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                if (isMidterm) {
                    item(key = "midterm_rows") {
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Regular,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            unifiedModel.midtermAndPractical.forEachIndexed { idx, item ->
                                if (idx > 0) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                MidtermPracticalItemRow(
                                    item = item,
                                    isArabic = isArabic,
                                    onClick = if (item.courseId.isNotBlank()) {
                                        { openCourse(item.courseId) }
                                    } else null
                                )
                            }
                        }
                    }
                } else if (termGroup != null) {
                    item(key = "term_rows") {
                        TermCoursesCard(
                            group = termGroup,
                            isArabic = isArabic,
                            onCourseClick = ::openCourse
                        )
                    }
                }

                item(key = "category_bottom_spacer") {
                    Spacer(modifier = Modifier.navigationBarsPadding())
                }
            }
        }
    }
}

internal fun formatScore(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

