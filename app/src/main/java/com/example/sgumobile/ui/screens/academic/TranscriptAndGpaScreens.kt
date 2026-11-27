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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.model.InstructorFeedback
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextButton
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassHeroBackdropCard
import com.example.sgumobile.ui.components.SguMeshStyle
import com.example.sgumobile.ui.components.StatusBadge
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
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun TranscriptScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    val glass = GlassTheme.colors
    val completedCredits = user.completedCredits
    val totalCredits = user.totalRequiredCredits.coerceAtLeast(1)
    val inProgressCredits = remember(uiState.data.courses) {
        uiState.data.courses.filter { it.isEnrolled }.sumOf { it.credits }
    }
    val remainingCredits = (totalCredits - completedCredits - inProgressCredits).coerceAtLeast(0)
    val progress = (completedCredits.toFloat() / totalCredits).coerceIn(0f, 1f)

    val semesters = remember(uiState.data.transcriptEntries) {
        uiState.data.transcriptEntries.groupBy { it.semesterEn }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Academic transcript", "السجل الأكاديمي"),
                subtitle = bi("Unofficial record · SGU Registrar", "سجل غير رسمي · مكتب التسجيل"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.transcriptEntries.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.transcriptEntries.isEmpty(),
            errorMessage = if (uiState.data.transcriptEntries.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Transcript unavailable", "السجل الأكاديمي غير متاح"),
            emptyDescription = bi("Completed semesters will appear here once finalized.", "ستظهر الفصول الدراسية المكتملة هنا بعد اعتمادها."),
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
                // 1. Official Student Academic Header (True Haze Backdrop Glass)
                item(key = "transcript_identity") {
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName(isArabic),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = bi("ID ${user.universityId} · ${user.facultyEn}", "الرقم ${user.universityId} · ${user.facultyAr}"),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = user.displayDepartment(isArabic),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanAccent
                                )
                            }
                            Surface(
                                shape = GlassShapes.control,
                                color = CyanAccent,
                                shadowElevation = 0.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = bi("CGPA", "التراكمي"),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = OnCyanBrand
                                    )
                                    Text(
                                        text = user.gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                                        style = GlassTypography.metricValue.copy(fontWeight = FontWeight.Bold),
                                        color = OnCyanBrand
                                    )
                                }
                            }
                        }
                        if (!user.advisorNameEn.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            Surface(
                                shape = GlassShapes.control,
                                color = Color(0x4708142E),
                                shadowElevation = 0.dp,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val levelLabelEn = user.academicLevelEn?.takeIf { it.isNotBlank() }?.let { " · Standing: $it" } ?: ""
                                val levelLabelAr = user.academicLevelAr?.takeIf { it.isNotBlank() }?.let { " · المستوى: $it" } ?: ""
                                Text(
                                    text = bi(
                                        "Academic advisor: ${user.advisorNameEn}$levelLabelEn",
                                        "المرشد الأكاديمي: ${user.advisorNameAr ?: user.advisorNameEn}$levelLabelAr"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Credit Hours & Academic Progress Tracker (Frosted Glass Container)
                item(key = "credit_hours_tracker") {
                    GlassContainer(
                        title = bi("Academic progress", "تقدم الساعات المعتمدة"),
                        subtitle = bi("B.Sc. degree requirement: $totalCredits credit hours", "متطلب التخرج: $totalCredits ساعة معتمدة"),
                        intensity = GlassIntensity.Regular,
                        trailing = {
                            Text(
                                text = "${(progress * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    ) {
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(MaterialTheme.shapes.extraLarge),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(modifier = Modifier.height(CampusSpacing.md))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            CreditPillStat(
                                label = bi("Completed", "مكتملة"),
                                value = "$completedCredits",
                                modifier = Modifier.weight(1f)
                            )
                            CreditPillStat(
                                label = bi("In progress", "قيد الدراسة"),
                                value = "$inProgressCredits",
                                modifier = Modifier.weight(1f)
                            )
                            CreditPillStat(
                                label = bi("Remaining", "متبقية"),
                                value = "$remainingCredits",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 3. Semester-by-Semester Breakdown (Frosted Glass Containers)
                semesters.forEach { (semesterEn, entries) ->
                    item(key = "transcript_sem_$semesterEn") {
                        val semAr = entries.firstOrNull()?.semesterAr ?: semesterEn
                        val semGpa = entries.firstOrNull()?.semesterGpa
                        val semCredits = entries.sumOf { it.credits }

                        GlassContainer(
                            title = if (isArabic) semAr else semesterEn,
                            subtitle = bi("$semCredits credit hours", "$semCredits ساعة معتمدة"),
                            intensity = GlassIntensity.Regular,
                            trailing = {
                                if (semGpa != null) {
                                    StatusBadge(
                                        status = CampusStatus.Published,
                                        label = bi(
                                            "GPA ${String.format(Locale.US, "%.2f", semGpa)}",
                                            "المعدل ${String.format(Locale.US, "%.2f", semGpa)}"
                                        )
                                    )
                                }
                            }
                        ) {
                            entries.forEachIndexed { idx, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = CampusSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                                ) {
                                    CampusTagChip(text = entry.courseCode)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = glass.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = bi(
                                                "${entry.credits} cr · ${String.format(Locale.US, "%.1f", entry.gradePoints)} pts",
                                                "${entry.credits} س · ${String.format(Locale.US, "%.1f", entry.gradePoints)} نقطة"
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = glass.textSecondary
                                        )
                                    }
                                    Text(
                                        text = entry.letterGrade,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                if (idx < entries.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                // 4. Request Official Sealed Transcript CTA
                item(key = "request_official_transcript") {
                    CampusPrimaryButton(
                        text = bi("Request sealed official transcript", "طلب بيان درجات رسمي مختوم"),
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
        }
    }
}

@Composable
private fun CreditPillStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class SimulatedCourseRow(
    val id: Int,
    val title: String,
    val credits: Int,
    val letterGrade: String
)

@Composable
fun GpaCalculatorScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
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

    val semesterGpa = CampusRepository.calculateGpa(
        rows.map { it.credits to CampusRepository.letterToGradePoints(it.letterGrade) }
    )
    val simCredits = rows.sumOf { it.credits }
    val projectedCumulativeGpa = if (priorCredits + simCredits > 0) {
        val totalWeighted = ((currentGpa ?: 0.0) * priorCredits) +
            rows.sumOf { it.credits * CampusRepository.letterToGradePoints(it.letterGrade) }
        ((totalWeighted / (priorCredits + simCredits)) * 100.0).roundToInt() / 100.0
    } else 0.0
    val delta = if (currentGpa != null) {
        ((projectedCumulativeGpa - currentGpa) * 100.0).roundToInt() / 100.0
    } else 0.0

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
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
                horizontal = CampusSpacing.screenHorizontal,
                vertical = CampusSpacing.lg
            ),
            verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
        ) {
            // Live Projected GPA Card (Frosted Hero Glass)
            item(key = "gpa_projection_hero") {
                val extended = CampusTheme.extendedColors
                val isPositive = delta >= 0.0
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
                                text = bi("Projected cumulative GPA", "المعدل التراكمي المتوقع"),
                                style = MaterialTheme.typography.labelMedium,
                                color = glass.textSecondary
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", projectedCumulativeGpa),
                                style = GlassTypography.heroNumber.copy(fontWeight = FontWeight.Bold),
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
                    Spacer(modifier = Modifier.height(CampusSpacing.md))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(CampusSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = bi("Simulated semester GPA", "معدل الفصل المحاكى"),
                                style = MaterialTheme.typography.labelSmall,
                                color = glass.textSecondary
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
                                color = glass.textSecondary
                            )
                            Text(
                                text = String.format(Locale.US, "%.2f", currentGpa),
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = glass.textPrimary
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
                    CampusTextButton(
                        text = bi("Reset", "إعادة ضبط"),
                        onClick = {
                            rows.clear()
                            rows.addAll(initialRows)
                        }
                    )
                }
            }

            itemsIndexed(rows, key = { _, item -> item.id }) { index, row ->
                CampusCard(
                    modifier = Modifier.fillMaxWidth(),
                    variant = CampusCardVariant.Outlined
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        CampusTextField(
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
                    Spacer(modifier = Modifier.height(CampusSpacing.md))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md),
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
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)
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
                                            contentDescription = bi("Decrease credits", "تقليل الساعات")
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
                                            contentDescription = bi("Increase credits", "زيادة الساعات")
                                        )
                                    }
                                }
                            }
                        }

                        // Grade Dropdown
                        CampusDropdownField(
                            label = bi("Expected grade", "التقدير المتوقع"),
                            options = gradeOptions,
                            selectedOption = row.letterGrade,
                            onOptionSelected = { selected ->
                                rows[index] = row.copy(letterGrade = selected)
                            },
                            optionLabel = { grade ->
                                "$grade (${String.format(Locale.US, "%.1f", CampusRepository.letterToGradePoints(grade))})"
                            },
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }

            item(key = "add_course_sim_btn") {
                CampusOutlinedButton(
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
    uiState: CampusUiState,
    appState: CampusAppState,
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
            CampusTopBar(
                title = bi("Instructor feedback", "ملاحظات المحاضرين"),
                subtitle = bi("Rubric comments and assessment reviews", "تعليقات التقييم والملاحظات الأكاديمية"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.instructorFeedbacks.isEmpty(),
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
                item(key = "feedback_filter_chips") {
                    CampusFilterChipRow(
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
                            onOpenCourse = { appState.navigateTo(CampusRoute.CourseDetail(fb.courseId)) }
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
    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onOpenCourse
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
                CampusTagChip(text = feedback.courseCode)
                CampusTagChip(
                    text = feedback.scoreLabel,
                    containerColor = CampusTheme.extendedColors.successContainer,
                    contentColor = CampusTheme.extendedColors.onSuccessContainer
                )
            }
            Text(
                text = feedback.timestamp,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Text(
            text = if (isArabic) feedback.assessmentTitleAr else feedback.assessmentTitleEn,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(CampusSpacing.sm))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (isArabic) feedback.commentAr else feedback.commentEn,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(CampusSpacing.md)
            )
        }
        Spacer(modifier = Modifier.height(CampusSpacing.md))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
        ) {
            CampusAvatar(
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
