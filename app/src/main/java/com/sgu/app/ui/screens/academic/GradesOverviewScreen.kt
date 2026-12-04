package com.sgu.app.ui.screens.academic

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
import com.sgu.app.data.CampusRepository
import com.sgu.app.model.Course
import com.sgu.app.model.GradeItem
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.StudentGradeRow
import com.sgu.app.model.TranscriptEntry
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusSecondaryButton
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.GradeStatusBadge
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.GlassTypography
import com.sgu.app.ui.theme.bi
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
                    maxScore = 30.0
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
                    maxScore = 20.0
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
                val points = CampusRepository.letterToGradePoints(g.letterGrade)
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
        val computedGpa = CampusRepository.calculateGpa(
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
    uiState: CampusUiState,
    appState: CampusAppState,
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
            CampusTopBar(
                title = bi("Grades", "الدرجات"),
                subtitle = currentTermLabel.takeIf { it.isNotBlank() }
                    ?: bi("Academic record", "السجل والدرجات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && !hasAnyData,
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
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.md
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // 1. Compact Cumulative GPA & Credits Summary (Zero clutter, zero buttons)
                item(key = "grades_summary_compact") {
                    CompactGpaSummaryCard(
                        gpa = user.gpa,
                        completedCredits = user.completedCredits,
                        totalRequiredCredits = user.totalRequiredCredits
                    )
                }

                // 2. Midterm & Practical Grades Section
                item(key = "midterm_practical_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                        Text(
                            text = bi("Midterm & Practical", "درجات الميدتيرم والعملي"),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Regular,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            if (unifiedModel.midtermAndPractical.isEmpty()) {
                                Text(
                                    text = bi(
                                        "No midterm or practical grades published yet.",
                                        "لا توجد درجات ميدتيرم أو عملي منشورة حالياً."
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GlassTheme.colors.textSecondary,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            } else {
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
                                            { appState.navigateTo(CampusRoute.CourseGradesDetail(item.courseId)) }
                                        } else null
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. Term-by-Term Sections
                if (unifiedModel.termGroups.isEmpty()) {
                    item(key = "terms_empty") {
                        EmptyStateView(
                            title = bi("No term grades yet", "لا توجد درجات فصول منشورة بعد"),
                            description = bi(
                                "Finalized semester grades will appear organized by term here.",
                                "ستظهر درجات كل تيرم منظمة هنا بعد اعتمادها ونشرها."
                            ),
                            icon = Icons.Default.Grade
                        )
                    }
                } else {
                    items(
                        items = unifiedModel.termGroups,
                        key = { "term_${it.termKey}" }
                    ) { group ->
                        TermGradesSection(
                            group = group,
                            isArabic = isArabic,
                            onCourseClick = { courseId ->
                                if (courseId.isNotBlank()) {
                                    appState.navigateTo(CampusRoute.CourseGradesDetail(courseId))
                                }
                            }
                        )
                    }
                }

                // 4. Subtle Footer Action: Request Official Transcript
                if (user.role == UserRole.STUDENT) {
                    item(key = "request_official_transcript") {
                        CampusSecondaryButton(
                            text = bi("Request official transcript", "طلب بيان درجات رسمي"),
                            onClick = {
                                val transcriptService = uiState.data.universityServices.firstOrNull {
                                    it.nameEn.contains("Transcript", ignoreCase = true) ||
                                        it.nameAr.contains("بيان", ignoreCase = true)
                                }
                                appState.navigateTo(
                                    if (transcriptService != null) {
                                        CampusRoute.ServiceDetail(transcriptService.id)
                                    } else {
                                        CampusRoute.ServiceCatalog
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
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

    GlassHeroBackdropCard(
        modifier = Modifier.fillMaxWidth(),
        meshStyle = SguMeshStyle.RoyalBlue,
        shape = GlassShapes.card,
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
                        style = GlassTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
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
                .clip(GlassShapes.pill)
                .background(Color.White.copy(alpha = 0.18f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(GlassShapes.pill)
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
    val glass = GlassTheme.colors
    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RectangleShape)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(vertical = 4.dp)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = if (isArabic) item.courseNameAr else item.courseNameEn,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glass.textPrimary,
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
                color = glass.textSecondary,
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

@Composable
private fun TermGradesSection(
    group: TermGradesGroup,
    isArabic: Boolean,
    onCourseClick: (String) -> Unit
) {
    val glass = GlassTheme.colors
    val rawTitle = if (isArabic) group.termAr else group.termEn
    val sectionTitle = if (isArabic) {
        if (rawTitle.startsWith("درجات")) rawTitle else "درجات $rawTitle"
    } else {
        rawTitle
    }

    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("${group.totalCredits} cr", "${group.totalCredits} س"),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (group.termGpa != null) {
                    Surface(
                        shape = GlassShapes.pill,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = bi(
                                "GPA ${String.format(Locale.US, "%.2f", group.termGpa)}",
                                "المعدل ${String.format(Locale.US, "%.2f", group.termGpa)}"
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            intensity = GlassIntensity.Regular,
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
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isArabic) row.courseNameAr else row.courseNameEn,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = glass.textPrimary,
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
                            color = glass.textSecondary,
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
}

private fun formatScore(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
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
                            variant = CampusCardVariant.Elevated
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
                                strokeCap = StrokeCap.Butt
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
                        }
                    }
                }
            }
        }
    }
}
