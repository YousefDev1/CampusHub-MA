package com.example.sgumobile.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.model.UserRole
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusDropdownField
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.components.SearchNoResultsView
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi

/**
 * Module N / P – System Reports & Analytics Screen:
 * Clean Jetpack Compose Canvas bar/donut/progress charts with tabular numerals & accessible legends.
 */
@Composable
fun SystemAnalyticsScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var periodIndex by remember { mutableIntStateOf(0) }
    val periods = listOf(
        bi("Fall 2026", "خريف ٢٠٢٦"),
        bi("Spring 2026", "ربيع ٢٠٢٦"),
        bi("Full year", "العام الكامل")
    )
    val multiplier = when (periodIndex) {
        1 -> 0.94f
        2 -> 1.06f
        else -> 1.0f
    }

    val faculties = uiState.data.faculties
    val totalEnrollment = (faculties.sumOf { it.studentsCount } * multiplier).toInt()
    val avgAttendance = when (periodIndex) {
        1 -> 87.6f
        2 -> 88.9f
        else -> 89.4f
    }
    val slaResolutionRate = when (periodIndex) {
        1 -> 90.2f
        2 -> 93.4f
        else -> 92.5f
    }

    val gradeBands = remember(periodIndex) {
        when (periodIndex) {
            1 -> listOf("A+/A" to 26, "A-/B+" to 31, "B/B-" to 24, "C+/C" to 13, "D/F" to 6)
            2 -> listOf("A+/A" to 30, "A-/B+" to 32, "B/B-" to 21, "C+/C" to 12, "D/F" to 5)
            else -> listOf("A+/A" to 28, "A-/B+" to 33, "B/B-" to 22, "C+/C" to 12, "D/F" to 5)
        }
    }

    val officeSlaMetrics = listOf(
        Triple(bi("IT & Support Helpdesk", "الدعم الفني"), 0.945f, bi("1.4h avg", "١.٤ ساعة")),
        Triple(bi("Student Affairs", "شؤون الطلاب"), 0.920f, bi("1.8d avg", "١.٨ يوم")),
        Triple(bi("Academic Affairs", "الشؤون الأكاديمية"), 0.910f, bi("2.1d avg", "٢.١ يوم")),
        Triple(bi("Department Heads", "رؤساء الأقسام"), 0.885f, bi("2.4d avg", "٢.٤ يوم"))
    )

    val attendanceCourses = listOf(
        "CS401" to (92f * (if (periodIndex == 1) 0.97f else 1f)).toInt(),
        "CS405" to (87f * (if (periodIndex == 1) 0.98f else 1f)).toInt(),
        "AI310" to (91f * (if (periodIndex == 1) 0.96f else 1f)).toInt(),
        "SE302" to (84f * (if (periodIndex == 2) 1.03f else 1f)).toInt()
    )

    AdminRoleGuard(
        title = bi("Reports & analytics", "التقارير والتحليلات"),
        subtitle = bi("Institutional metrics & academic insights", "مؤشرات الأداء والتحليلات المؤسسية"),
        appState = appState,
        uiState = uiState
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.screenVertical
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                item {
                    CampusFilterChipRow(
                        options = periods,
                        selectedIndex = periodIndex,
                        onSelected = { periodIndex = it }
                    )
                }

                // Top Executive KPIs
                item {
                    val extended = CampusTheme.extendedColors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AdminKpiTile(
                            label = bi("Total enrollment", "إجمالي التسجيل"),
                            value = "%,d".format(totalEnrollment),
                            supporting = periods[periodIndex],
                            icon = Icons.Filled.Analytics,
                            accentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        AdminKpiTile(
                            label = bi("SLA resolved", "نسبة التزام SLA"),
                            value = "$slaResolutionRate%",
                            supporting = bi("Avg attendance $avgAttendance%", "متوسط الحضور $avgAttendance%"),
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            accentColor = extended.success,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Chart 1: Enrollment by Faculty (Canvas Horizontal Bar Chart)
                item {
                    val primary = MaterialTheme.colorScheme.primary
                    val secondary = MaterialTheme.colorScheme.secondary
                    val info = CampusTheme.extendedColors.info
                    val success = CampusTheme.extendedColors.success
                    val barPalette = listOf(primary, secondary, info, success)
                    val trackColor = MaterialTheme.colorScheme.surfaceVariant
                    val maxStudents = faculties.maxOfOrNull { it.studentsCount }?.coerceAtLeast(1) ?: 1

                    val glassColors = GlassTheme.colors
                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        accentGlow = primary
                    ) {
                        Text(
                            text = bi("Enrollment by faculty", "أعداد الطلاب حسب الكلية"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glassColors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bi("Active student distribution across SGU faculties", "توزيع الطلاب النشطين عبر كليات الجامعة"),
                            style = MaterialTheme.typography.bodySmall,
                            color = glassColors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        faculties.forEachIndexed { idx, faculty ->
                            val scaledCount = (faculty.studentsCount * multiplier).toInt()
                            val fraction = (faculty.studentsCount.toFloat() / maxStudents).coerceIn(0.05f, 1f)
                            val color = barPalette[idx % barPalette.size]
                            val barDesc = bi(
                                "${faculty.nameEn}: $scaledCount students",
                                "${faculty.nameAr}: $scaledCount طالب"
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                                    .semantics { contentDescription = barDesc }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${faculty.code} · ${bi(faculty.nameEn, faculty.nameAr)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "%,d".format(scaledCount),
                                        style = CampusTextStyles.tabularBody.copy(fontWeight = FontWeight.Bold),
                                        color = color
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                ) {
                                    drawRoundRect(
                                        color = trackColor,
                                        size = size,
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                    drawRoundRect(
                                        color = color,
                                        size = Size(size.width * fraction, size.height),
                                        cornerRadius = CornerRadius(8f, 8f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Chart 2: Grade Distribution (Canvas Vertical Column Chart)
                item {
                    val extended = CampusTheme.extendedColors
                    val scheme = MaterialTheme.colorScheme
                    val bandColors = listOf(
                        extended.success,
                        scheme.primary,
                        scheme.secondary,
                        extended.warning,
                        scheme.error
                    )
                    val maxPct = gradeBands.maxOf { it.second }.coerceAtLeast(1)
                    val chartDesc = bi(
                        "Grade distribution chart: " + gradeBands.joinToString { "${it.first} ${it.second}%" },
                        "توزيع التقديرات: " + gradeBands.joinToString { "${it.first} ${it.second}%" }
                    )

                    val glassColors = GlassTheme.colors
                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        accentGlow = scheme.secondary
                    ) {
                        Text(
                            text = bi("Grade distribution", "توزيع التقديرات الأكاديمية"),
                            style = MaterialTheme.typography.titleMedium,
                            color = glassColors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bi("Percentage of graded assessments by letter band", "نسبة التقييمات حسب شريحة التقدير"),
                            style = MaterialTheme.typography.bodySmall,
                            color = glassColors.textSecondary
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .semantics { contentDescription = chartDesc }
                        ) {
                            val barCount = gradeBands.size
                            val slotWidth = size.width / barCount
                            val barWidth = (slotWidth * 0.52f).coerceAtMost(56f)
                            gradeBands.forEachIndexed { idx, (_, pct) ->
                                val barHeight = (pct.toFloat() / maxPct) * (size.height - 12f)
                                val x = idx * slotWidth + (slotWidth - barWidth) / 2f
                                val y = size.height - barHeight
                                drawRoundRect(
                                    color = bandColors[idx % bandColors.size],
                                    topLeft = Offset(x, y),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            gradeBands.forEachIndexed { idx, (label, pct) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$pct%",
                                        style = CampusTextStyles.tabularLabel,
                                        color = bandColors[idx % bandColors.size]
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = scheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Chart 3: SLA Request Resolution Rate (Canvas Donut Gauge + Office Breakdown)
                item {
                    val extended = CampusTheme.extendedColors
                    val scheme = MaterialTheme.colorScheme
                    val trackColor = scheme.surfaceVariant
                    val sweep = (slaResolutionRate / 100f) * 360f

                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        accentGlow = extended.success
                    ) {
                        Text(
                            text = bi("SLA request resolution rate", "معدل إنجاز الطلبات ضمن SLA"),
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(96.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokeWidth = 14.dp.toPx()
                                    drawArc(
                                        color = trackColor,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = extended.success,
                                        startAngle = -90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                Text(
                                    text = "$slaResolutionRate%",
                                    style = CampusTextStyles.tabularBody.copy(fontWeight = FontWeight.Bold),
                                    color = extended.success
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                officeSlaMetrics.forEach { (officeName, rate, turnaround) ->
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = officeName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = scheme.onSurface
                                            )
                                            Text(
                                                text = "${(rate * 100).toInt()}% · $turnaround",
                                                style = CampusTextStyles.tabularLabel,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                        ) {
                                            drawRoundRect(
                                                color = trackColor,
                                                size = size,
                                                cornerRadius = CornerRadius(6f, 6f)
                                            )
                                            drawRoundRect(
                                                color = scheme.secondary,
                                                size = Size(size.width * rate, size.height),
                                                cornerRadius = CornerRadius(6f, 6f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Chart 4: Attendance Average with 85% Institutional Target Line
                item {
                    val extended = CampusTheme.extendedColors
                    val scheme = MaterialTheme.colorScheme
                    val trackColor = scheme.surfaceVariant

                    val glassColors = GlassTheme.colors
                    GlassCard(
                        intensity = GlassIntensity.Regular,
                        accentGlow = scheme.primary
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bi("Attendance average by course", "متوسط الحضور حسب المقرر"),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = glassColors.textPrimary
                                )
                                Text(
                                    text = bi("Dashed line indicates 85% policy threshold", "الخط المتقطع يمثل الحد الأدنى المعتمد 85%"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = glassColors.textSecondary
                                )
                            }
                            Text(
                                text = "$avgAttendance%",
                                style = CampusTextStyles.tabularMetric,
                                color = scheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        attendanceCourses.forEach { (code, pct) ->
                            val meetsPolicy = pct >= 85
                            val fillColor = if (meetsPolicy) extended.success else extended.warning
                            Column(modifier = Modifier.padding(vertical = 5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = code,
                                        style = CampusTextStyles.courseCode,
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = "$pct% ${if (meetsPolicy) bi("· On target", "· مطابق") else bi("· Below 85%", "· أقل من 85%")}",
                                        style = CampusTextStyles.tabularLabel,
                                        color = fillColor
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(14.dp)
                                ) {
                                    val barY = 3.dp.toPx()
                                    val barH = size.height - 6.dp.toPx()
                                    drawRoundRect(
                                        color = trackColor,
                                        topLeft = Offset(0f, barY),
                                        size = Size(size.width, barH),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    drawRoundRect(
                                        color = fillColor,
                                        topLeft = Offset(0f, barY),
                                        size = Size(size.width * (pct / 100f), barH),
                                        cornerRadius = CornerRadius(6f, 6f)
                                    )
                                    val thresholdX = size.width * 0.85f
                                    drawLine(
                                        color = scheme.onSurfaceVariant,
                                        start = Offset(thresholdX, 0f),
                                        end = Offset(thresholdX, size.height),
                                        strokeWidth = 2.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Export Audit Action
                item {
                    CampusOutlinedButton(
                        text = bi("Export analytics summary (PDF)", "تصدير ملخص التحليلات (PDF)"),
                        onClick = {
                            appState.logAudit(
                                actionEn = "Exported institutional analytics report (${periods[periodIndex]})",
                                actionAr = "تصدير تقرير التحليلات المؤسسية (${periods[periodIndex]})",
                                targetEn = "System Analytics",
                                targetAr = "تحليلات النظام"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

/**
 * Module N / P – Audit Logs & System Activity Screen:
 * Tab 0: Searchable, severity-filterable Audit Logs (actor, role, IP, target, timestamp)
 * Tab 1: System Activity metrics & live platform telemetry
 */
@Composable
fun AuditLogsScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var severityIndex by remember { mutableIntStateOf(0) }

    val severityOptions = listOf(
        bi("All severities", "كل المستويات"),
        bi("Info", "معلومات"),
        bi("Warning", "تحذيرات"),
        bi("Critical", "حرج")
    )

    val logs = uiState.data.auditLogs
    val filteredLogs = remember(logs, searchQuery, severityIndex) {
        logs.filter { entry ->
            val matchesQuery = searchQuery.isBlank() ||
                entry.actionEn.contains(searchQuery, ignoreCase = true) ||
                entry.actionAr.contains(searchQuery, ignoreCase = true) ||
                entry.actorNameEn.contains(searchQuery, ignoreCase = true) ||
                entry.actorNameAr.contains(searchQuery, ignoreCase = true) ||
                entry.targetEn.contains(searchQuery, ignoreCase = true) ||
                entry.ipAddress.contains(searchQuery, ignoreCase = true)
            val matchesSeverity = when (severityIndex) {
                1 -> entry.severity.equals("INFO", ignoreCase = true)
                2 -> entry.severity.equals("WARN", ignoreCase = true) || entry.severity.equals("WARNING", ignoreCase = true)
                3 -> entry.severity.equals("ERROR", ignoreCase = true) || entry.severity.equals("CRITICAL", ignoreCase = true)
                else -> true
            }
            matchesQuery && matchesSeverity
        }
    }

    AdminRoleGuard(
        title = bi("Audit logs & activity", "سجلات التدقيق والنشاط"),
        subtitle = bi("${logs.size} immutable governance records", "${logs.size} سجل تدقيق موثق"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = listOf(
                        bi("Audit logs", "سجلات التدقيق"),
                        bi("System activity", "نشاط النظام")
                    ),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it }
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = CampusSpacing.screenHorizontal,
                        end = CampusSpacing.screenHorizontal,
                        top = CampusSpacing.screenVertical,
                        bottom = CampusSpacing.screenVertical + LocalBottomBarHeight.current
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    if (selectedTab == 0) {
                        item {
                            CampusSearchBar(
                                query = searchQuery,
                                onQueryChange = { searchQuery = it },
                                placeholder = bi("Search action, actor, target, or IP...", "ابحث بالإجراء أو المنفذ أو عنوان IP...")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            CampusFilterChipRow(
                                options = severityOptions,
                                selectedIndex = severityIndex,
                                onSelected = { severityIndex = it }
                            )
                        }

                        if (filteredLogs.isEmpty()) {
                            item {
                                SearchNoResultsView(
                                    query = searchQuery.ifBlank { severityOptions[severityIndex] },
                                    onClearSearch = {
                                        searchQuery = ""
                                        severityIndex = 0
                                    }
                                )
                            }
                        } else {
                            items(filteredLogs, key = { it.id }) { entry ->
                                CampusCard(variant = CampusCardVariant.Outlined) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AuditSeverityBadge(severity = entry.severity)
                                        Text(
                                            text = entry.timestamp,
                                            style = CampusTextStyles.tabularLabel,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = bi(entry.actionEn, entry.actionAr),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = bi(entry.actorNameEn, entry.actorNameAr),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        CampusTagChip(text = entry.actorRole.displayName(uiState.isArabic))
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = bi("Target: ${entry.targetEn}", "الهدف: ${entry.targetAr}"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = entry.ipAddress,
                                            style = CampusTextStyles.courseCode,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(uiState.data.systemActivities, key = { it.id }) { item ->
                            val isUp = !item.metricDelta.startsWith("-")
                            val extended = CampusTheme.extendedColors
                            CampusCard(variant = CampusCardVariant.Outlined) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        CampusTagChip(text = item.category)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = bi(item.titleEn, item.titleAr),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = bi(item.subtitleEn, item.subtitleAr),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = item.metricValue,
                                            style = CampusTextStyles.tabularDisplay,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isUp) Icons.AutoMirrored.Filled.TrendingUp else Icons.AutoMirrored.Filled.TrendingDown,
                                                contentDescription = null,
                                                tint = if (isUp) extended.success else extended.info,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = item.metricDelta,
                                                style = CampusTextStyles.tabularLabel,
                                                color = if (isUp) extended.success else extended.info
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

/**
 * Module N / P – System Settings & Governance Configuration Screen:
 * Semester config, maintenance banner preview, links to Announcements Mgmt, Events Mgmt, Admin Requests, etc.
 */
@Composable
fun SystemSettingsScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val terms = listOf(
        "Fall 2026" to "خريف ٢٠٢٦",
        "Spring 2027" to "ربيع ٢٠٢٧",
        "Summer 2027" to "صيف ٢٠٢٧"
    )
    var activeTerm by remember { mutableStateOf(terms.first()) }
    var earlyRegistrationOpen by remember { mutableStateOf(true) }
    var requireDeptApproval by remember { mutableStateOf(true) }
    var maintenanceBannerEnabled by remember { mutableStateOf(false) }
    var maintenanceMessage by remember {
        mutableStateOf(
            if (uiState.isArabic) {
                "صيانة مجدولة لبوابة التسجيل يوم الجمعة من ٢:٠٠ إلى ٤:٠٠ صباحاً."
            } else {
                "Scheduled portal maintenance Friday 2:00 – 4:00 AM Cairo time."
            }
        )
    }

    AdminRoleGuard(
        title = bi("System settings", "إعدادات النظام"),
        subtitle = bi("Semester rules, banners & campus management", "إعدادات الفصل وتنبيهات الصيانة وإدارة المحتوى"),
        appState = appState,
        uiState = uiState
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.screenVertical
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                item {
                    AdminBannerStrip(
                        uiState = uiState,
                        onDismiss = { appState.clearBannerMessage() }
                    )
                }

                // Maintenance Banner Live Preview
                if (maintenanceBannerEnabled) {
                    item {
                        val extended = CampusTheme.extendedColors
                        GlassSurface(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Thick,
                            shape = GlassShapes.card,
                            elevation = GlassElevation.card,
                            accentGlow = extended.warning
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = extended.warning,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = maintenanceMessage,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = GlassTheme.colors.textPrimary
                                )
                            }
                        }
                    }
                }

                // Semester Configuration
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        Text(
                            text = bi("Academic term configuration", "إعدادات الفصل الدراسي"),
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        CampusDropdownField(
                            label = bi("Active academic semester", "الفصل الدراسي النشط"),
                            options = terms,
                            selectedOption = activeTerm,
                            onOptionSelected = { activeTerm = it },
                            optionLabel = { bi(it.first, it.second, uiState.isArabic) }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsSwitchItem(
                            title = bi("Open early registration window", "فتح نافذة التسجيل المبكر"),
                            subtitle = bi("Allows eligible students (GPA 3.0+) to register courses.", "يتيح للطلاب المؤهلين تسجيل المقررات مبكراً."),
                            checked = earlyRegistrationOpen,
                            onCheckedChange = { earlyRegistrationOpen = it }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsSwitchItem(
                            title = bi("Enforce Department Head grade approval", "إلزام اعتماد رئيس القسم للدرجات"),
                            subtitle = bi("Blocks grade publishing until approved by Department Head.", "يمنع نشر الدرجات قبل اعتماد رئيس القسم."),
                            checked = requireDeptApproval,
                            onCheckedChange = { requireDeptApproval = it }
                        )
                    }
                }

                // Maintenance Banner Config
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        Text(
                            text = bi("Campus-wide maintenance banner", "شريط تنبيه الصيانة العام"),
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingsSwitchItem(
                            title = bi("Display maintenance banner", "عرض شريط الصيانة"),
                            subtitle = bi("Visible to all signed-in roles across SGU.", "يظهر لجميع المستخدمين المسجلين على المنصة."),
                            checked = maintenanceBannerEnabled,
                            onCheckedChange = { maintenanceBannerEnabled = it }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CampusTextField(
                            value = maintenanceMessage,
                            onValueChange = { maintenanceMessage = it },
                            label = bi("Banner message", "نص رسالة التنبيه"),
                            singleLine = false,
                            maxLines = 3
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        CampusPrimaryButton(
                            text = bi("Save system configuration", "حفظ إعدادات النظام"),
                            onClick = {
                                appState.logAudit(
                                    actionEn = "Updated system settings (Term: ${activeTerm.first}, Banner: ${if (maintenanceBannerEnabled) "ON" else "OFF"})",
                                    actionAr = "تحديث إعدادات النظام (الفصل: ${activeTerm.second})",
                                    targetEn = "System Settings",
                                    targetAr = "إعدادات النظام",
                                    severity = "WARN"
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Content & Operations Management Links
                item {
                    AdminSectionHeader(
                        title = bi("Content & operations governance", "حوكمة المحتوى والعمليات")
                    )
                }
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        SettingsNavigationRow(
                            icon = Icons.Filled.Campaign,
                            title = bi("Announcements management", "إدارة الإعلانات"),
                            subtitle = bi("Publish, pin, or edit official campus notices", "نشر وتثبيت وتعديل الإعلانات الرسمية"),
                            onClick = { appState.navigateTo(CampusRoute.AnnouncementsFeed) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            icon = Icons.Filled.Event,
                            title = bi("Events management", "إدارة الفعاليات"),
                            subtitle = bi("Oversee campus events, capacities, and check-ins", "متابعة الفعاليات والسعة وتسجيل الحضور"),
                            onClick = { appState.navigateTo(CampusRoute.EventsList) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            title = bi("Administrative requests queue", "طلبات الخدمات الإدارية"),
                            subtitle = bi("Inspect student service petitions and SLAs", "مراجعة طلبات الخدمات الطلابية"),
                            onClick = { appState.navigateTo(CampusRoute.MyRequests) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            icon = Icons.Filled.SupportAgent,
                            title = bi("IT support & complaints", "الدعم الفني والشكاوى"),
                            subtitle = bi("Monitor escalated campus helpdesk tickets", "متابعة تذاكر الدعم والشكاوى"),
                            onClick = { appState.navigateTo(CampusRoute.SupportTickets) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            icon = Icons.Filled.AdminPanelSettings,
                            title = bi("Roles & RBAC matrix", "الأدوار ومصفوفة الصلاحيات"),
                            subtitle = bi("Adjust module privileges per institutional role", "تعديل صلاحيات الوحدات لكل دور"),
                            onClick = { appState.navigateTo(CampusRoute.RolesPermissions) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SettingsNavigationRow(
                            icon = Icons.Filled.History,
                            title = bi("Audit logs", "سجلات التدقيق"),
                            subtitle = bi("Review immutable security & governance events", "مراجعة سجلات الأمان والحوكمة"),
                            onClick = { appState.navigateTo(CampusRoute.AuditLogs) }
                        )
                    }
                }

                // Appearance, RTL & QA Simulation Diagnostics
                item {
                    GlassCard(intensity = GlassIntensity.Regular) {
                        Text(
                            text = bi("Preview & QA diagnostics", "أدوات المعاينة والاختبار"),
                            style = MaterialTheme.typography.titleMedium,
                            color = GlassTheme.colors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        SettingsSwitchItem(
                            title = bi("Arabic language (RTL)", "اللغة العربية (RTL)"),
                            subtitle = bi("Switch bilingual interface and mirrored layout.", "التبديل للواجهة العربية وانعكاس التخطيط."),
                            checked = uiState.isArabic,
                            onCheckedChange = { appState.setArabic(it) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        CampusFilterChipRow(
                            options = UiSimulationMode.entries.map { bi(it.labelEn, it.labelAr, uiState.isArabic) },
                            selectedIndex = UiSimulationMode.entries.indexOf(uiState.simulationMode),
                            onSelected = { idx ->
                                appState.setSimulationMode(UiSimulationMode.entries[idx])
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun SettingsSwitchItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsNavigationRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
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
    }
}
