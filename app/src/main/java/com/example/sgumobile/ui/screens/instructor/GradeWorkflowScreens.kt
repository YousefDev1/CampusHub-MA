package com.example.sgumobile.ui.screens.instructor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.model.StudentGradeRow
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusFilterChipRow
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassSurface
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTextStyles
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassElevation
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.LocalBottomBarHeight
import com.example.sgumobile.ui.theme.bi
import java.util.Locale

/**
 * Module E – Grade Approval Queue (Department Head / Academic Affairs / Admin):
 * Review SUBMITTED grades, Approve via `appState.approveGrade` or Return to Draft
 * with reason via `appState.rejectGradeToDraft` with confirmation.
 */
@Composable
fun GradeApprovalQueueScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val isAllowed = uiState.currentUser.role.canApproveGrades
    var selectedTab by remember { mutableIntStateOf(0) }
    var courseFilterIndex by remember { mutableIntStateOf(0) }
    var approveTarget by remember { mutableStateOf<StudentGradeRow?>(null) }
    var rejectTarget by remember { mutableStateOf<StudentGradeRow?>(null) }
    var showApproveAllDialog by remember { mutableStateOf(false) }

    val allRows = uiState.data.studentGradeRows
    val submittedRows = allRows.filter { it.status == GradeStatus.SUBMITTED }
    val approvedRows = allRows.filter { it.status == GradeStatus.APPROVED }

    val courseCodes = remember(allRows, uiState.isArabic) {
        listOf(bi("All courses", "جميع المقررات", uiState.isArabic)) +
            allRows.map { it.courseCode }.distinct()
    }
    val selectedCode = if (courseFilterIndex == 0) null else courseCodes.getOrNull(courseFilterIndex)

    val displayedRows = remember(selectedTab, submittedRows, approvedRows, selectedCode) {
        val base = if (selectedTab == 0) submittedRows else approvedRows
        base.filter { selectedCode == null || it.courseCode == selectedCode }
    }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Grade approval queue", "قائمة اعتماد الدرجات"),
        subtitle = bi("Department Head governance gate", "بوابة الاعتماد الأكاديمي لرئيس القسم"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No grades waiting for approval", "لا توجد درجات بانتظار الاعتماد"),
            emptyDescription = bi(
                "Submitted course grades from instructors will appear here.",
                "ستظهر الدرجات المُرسلة من المحاضرين هنا للمراجعة والاعتماد."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = listOf(
                        bi("Submitted (${submittedRows.size})", "مُرسلة (${submittedRows.size})"),
                        bi("Approved (${approvedRows.size})", "مُعتمدة (${approvedRows.size})")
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
                    item {
                        InlineBannerFeedback(
                            uiState = uiState,
                            onDismiss = { appState.clearBannerMessage() }
                        )
                    }

                    item {
                        GradeWorkflowPipelineStrip(
                            draftCount = allRows.count { it.status == GradeStatus.DRAFT },
                            submittedCount = submittedRows.size,
                            approvedCount = approvedRows.size,
                            publishedCount = allRows.count { it.status == GradeStatus.PUBLISHED }
                        )
                    }

                    item {
                        CampusFilterChipRow(
                            options = courseCodes,
                            selectedIndex = courseFilterIndex.coerceIn(0, courseCodes.lastIndex),
                            onSelected = { courseFilterIndex = it }
                        )
                    }

                    if (selectedTab == 0 && displayedRows.isNotEmpty()) {
                        item {
                            GlassSurface(
                                intensity = GlassIntensity.Thick,
                                shape = GlassShapes.card,
                                elevation = GlassElevation.card,
                                accentGlow = MaterialTheme.colorScheme.primary
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = bi(
                                            "${displayedRows.size} submitted grade record(s) awaiting review",
                                            "${displayedRows.size} سجل درجات مُرسل بانتظار الاعتماد"
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlassTheme.colors.textSecondary
                                    )
                                    CampusPrimaryButton(
                                        text = bi(
                                            "Approve all shown (${displayedRows.size})",
                                            "اعتماد الكل المعروض (${displayedRows.size})"
                                        ),
                                        onClick = { showApproveAllDialog = true },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Verified,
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

                    if (displayedRows.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = if (selectedTab == 0) {
                                    bi("All submitted grades reviewed", "تمت مراجعة جميع الدرجات المُرسلة")
                                } else {
                                    bi("No approved grades yet", "لا توجد درجات مُعتمدة بعد")
                                },
                                description = if (selectedTab == 0) {
                                    bi(
                                        "No instructor submissions are currently waiting in your queue.",
                                        "لا توجد درجات مُرسلة من المحاضرين بانتظار المراجعة حالياً."
                                    )
                                } else {
                                    bi(
                                        "Approved grades move to Academic Affairs for official publication.",
                                        "تنتقل الدرجات المعتمدة إلى مكتب الشؤون الأكاديمية للنشر الرسمي."
                                    )
                                },
                                icon = Icons.Filled.Verified
                            )
                        }
                    } else {
                        items(displayedRows, key = { it.id }) { row ->
                            ApprovalQueueGradeCard(
                                row = row,
                                showActions = selectedTab == 0,
                                onApprove = { approveTarget = row },
                                onReturnToDraft = { rejectTarget = row }
                            )
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    // Approve single grade confirmation
    approveTarget?.let { target ->
        CampusConfirmationDialog(
            title = bi("Approve grade record?", "اعتماد سجل الدرجة؟"),
            message = bi(
                "Approve ${target.studentNameEn} (${target.letterGrade}, ${String.format(Locale.US, "%.1f", target.totalScore)}/${target.maxScore.toInt()}) in ${target.courseCode}. It will be queued for Academic Affairs publishing.",
                "اعتماد درجة ${target.studentNameAr} (${target.letterGrade}، ${String.format(Locale.US, "%.1f", target.totalScore)}/${target.maxScore.toInt()}) في مقرر ${target.courseCode} وإحالتها للشؤون الأكاديمية للنشر."
            ),
            confirmLabel = bi("Approve grade", "اعتماد الدرجة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.approveGrade(target.id)
                approveTarget = null
            },
            onDismiss = { approveTarget = null }
        )
    }

    // Approve all confirmation
    if (showApproveAllDialog) {
        CampusConfirmationDialog(
            title = bi("Approve ${displayedRows.size} submitted grades?", "اعتماد ${displayedRows.size} درجات مُرسلة؟"),
            message = bi(
                "All ${displayedRows.size} selected grade records will move to Approved status for Academic Affairs publishing.",
                "ستنتقل جميع السجلات المحددة (${displayedRows.size}) إلى حالة مُعتمد للنشر من قِبل الشؤون الأكاديمية."
            ),
            confirmLabel = bi("Approve all", "اعتماد الكل"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                displayedRows.forEach { appState.approveGrade(it.id) }
                showApproveAllDialog = false
            },
            onDismiss = { showApproveAllDialog = false }
        )
    }

    // Return to Draft with mandatory reason
    rejectTarget?.let { target ->
        ReturnToDraftDialog(
            row = target,
            isArabic = uiState.isArabic,
            onDismiss = { rejectTarget = null },
            onConfirmReturn = { reason ->
                appState.rejectGradeToDraft(target.id, reason, reason)
                rejectTarget = null
            }
        )
    }
}

@Composable
private fun ApprovalQueueGradeCard(
    row: StudentGradeRow,
    showActions: Boolean,
    onApprove: () -> Unit,
    onReturnToDraft: () -> Unit
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusTagChip(text = row.courseCode)
            WorkflowGradeBadge(status = row.status)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "${bi(row.studentNameEn, row.studentNameAr)} · ${row.studentId}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = bi(
                "Midterm ${row.midtermScore} · Work ${row.courseworkScore} · Final ${row.finalScore}",
                "منتصف ${row.midtermScore} · أعمال ${row.courseworkScore} · نهائي ${row.finalScore}"
            ),
            style = CampusTextStyles.tabularBody,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = bi(
                    "Submitted by ${row.lastModifiedByEn} · ${row.updatedAt}",
                    "مُرسل بواسطة ${row.lastModifiedByAr} · ${row.updatedAt}"
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", row.totalScore)} (${row.letterGrade})",
                style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (showActions) {
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CampusOutlinedButton(
                    text = bi("Return to draft", "إعادة لمسودة"),
                    onClick = onReturnToDraft,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Undo,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Approve", "اعتماد"),
                    onClick = onApprove,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ReturnToDraftDialog(
    row: StudentGradeRow,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onConfirmReturn: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val glassColors = GlassTheme.colors

    Dialog(onDismissRequest = onDismiss) {
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            intensity = GlassIntensity.Thick,
            shape = GlassShapes.dialog,
            elevation = GlassElevation.modal,
            accentGlow = MaterialTheme.colorScheme.error
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = bi("Return grade to draft?", "إعادة الدرجة إلى مسودة؟"),
                    style = MaterialTheme.typography.titleLarge,
                    color = glassColors.textPrimary
                )
                Text(
                    text = bi(
                        "Explain what the instructor needs to verify for ${row.studentNameEn} (${row.courseCode}). This reason will be recorded in the audit log.",
                        "وضح ما يجب على المحاضر مراجعته لدرجة ${row.studentNameAr} (${row.courseCode}). سيتم توثيق السبب في سجل التدقيق."
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = glassColors.textSecondary
                )
                CampusTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        error = null
                    },
                    label = bi("Return reason", "سبب الإعادة"),
                    placeholder = bi("e.g., Recheck final exam curve calculation", "مثال: يرجى مراجعة مجموع الامتحان النهائي"),
                    errorText = error,
                    singleLine = false,
                    maxLines = 3
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CampusOutlinedButton(
                        text = bi("Cancel", "إلغاء"),
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    )
                    CampusDestructiveButton(
                        text = bi("Return to draft", "إعادة لمسودة"),
                        onClick = {
                            if (reason.trim().length < 4) {
                                error = bi(
                                    "Enter a brief reason for returning this grade.",
                                    "يرجى كتابة سبب مختصر لإعادة الدرجة.",
                                    isArabic
                                )
                            } else {
                                onConfirmReturn(reason.trim())
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Module E – Grade Publishing Center (Academic Affairs / Admin):
 * Review APPROVED grades and publish officially to student records & transcripts via
 * `appState.publishGrade` / `appState.publishCourseGradesBatch` with confirmation dialog.
 */
@Composable
fun GradePublishingScreen(
    appState: CampusAppState,
    uiState: CampusUiState,
    modifier: Modifier = Modifier
) {
    val isAllowed = uiState.currentUser.role.canPublishGrades
    var selectedTab by remember { mutableIntStateOf(0) }
    var publishCourseBatch by remember { mutableStateOf<Pair<String, String>?>(null) }
    var publishSingleRow by remember { mutableStateOf<StudentGradeRow?>(null) }

    val allRows = uiState.data.studentGradeRows
    val approvedRows = allRows.filter { it.status == GradeStatus.APPROVED }
    val publishedRows = allRows.filter { it.status == GradeStatus.PUBLISHED }
    val approvedByCourse = remember(approvedRows) { approvedRows.groupBy { it.courseId } }

    InstructorRoleGuard(
        isAllowed = isAllowed,
        title = bi("Grade publishing", "نشر الدرجات الرسمية"),
        subtitle = bi("Academic Affairs official publication gate", "بوابة النشر الرسمي للشؤون الأكاديمية"),
        appState = appState,
        uiState = uiState,
        showBack = uiState.backStack.size > 1
    ) { contentModifier ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = contentModifier.then(modifier),
            emptyTitle = bi("No grades ready to publish", "لا توجد درجات جاهزة للنشر"),
            emptyDescription = bi(
                "Department-approved grade batches will appear here for final release.",
                "ستظهر دفعات الدرجات المعتمدة من الأقسام هنا للنشر النهائي للطلاب."
            ),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CampusTabBar(
                    tabs = listOf(
                        bi("Ready to publish (${approvedRows.size})", "جاهزة للنشر (${approvedRows.size})"),
                        bi("Published (${publishedRows.size})", "منشورة (${publishedRows.size})")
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
                    item {
                        InlineBannerFeedback(
                            uiState = uiState,
                            onDismiss = { appState.clearBannerMessage() }
                        )
                    }

                    item {
                        GradeWorkflowPipelineStrip(
                            draftCount = allRows.count { it.status == GradeStatus.DRAFT },
                            submittedCount = allRows.count { it.status == GradeStatus.SUBMITTED },
                            approvedCount = approvedRows.size,
                            publishedCount = publishedRows.size
                        )
                    }

                    if (selectedTab == 0) {
                        if (approvedRows.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = bi("All approved grades published", "تم نشر جميع الدرجات المعتمدة"),
                                    description = bi(
                                        "No additional Department-approved records are waiting for release.",
                                        "لا توجد سجلات معتمدة أخرى بانتظار النشر الرسمي."
                                    ),
                                    icon = Icons.Filled.Public
                                )
                            }
                        } else {
                            // Course Batch Release Cards
                            item {
                                InstructorSectionHeader(
                                    title = bi("Course batches ready for release", "دفعات المقررات الجاهزة للنشر")
                                )
                            }
                            approvedByCourse.forEach { (cId, rows) ->
                                val code = rows.first().courseCode
                                val courseObj = uiState.data.courses.firstOrNull { it.id == cId }
                                item(key = "batch-$cId") {
                                    val glassColors = GlassTheme.colors
                                    GlassCard(
                                        intensity = GlassIntensity.Hero,
                                        accentGlow = CampusTheme.extendedColors.success
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                CampusTagChip(text = code)
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = courseObj?.let { bi(it.nameEn, it.nameAr) } ?: code,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = glassColors.textPrimary
                                                )
                                                Text(
                                                    text = bi(
                                                        "${rows.size} approved student record(s)",
                                                        "${rows.size} سجل درجات معتمد"
                                                    ),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = glassColors.textSecondary
                                                )
                                            }
                                            WorkflowGradeBadge(status = GradeStatus.APPROVED)
                                        }
                                        Spacer(modifier = Modifier.height(12.dp))
                                        CampusPrimaryButton(
                                            text = bi("Publish course batch (${rows.size})", "نشر دفعة المقرر (${rows.size})"),
                                            onClick = { publishCourseBatch = cId to code },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Filled.Publish,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            // Individual Approved Records
                            item {
                                InstructorSectionHeader(
                                    title = bi("Individual approved records", "سجلات الدرجات المعتمدة")
                                )
                            }
                            items(approvedRows, key = { it.id }) { row ->
                                PublishableGradeCard(
                                    row = row,
                                    onPublishClick = { publishSingleRow = row }
                                )
                            }
                        }
                    } else {
                        if (publishedRows.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = bi("No published grades yet", "لم يتم نشر درجات بعد"),
                                    description = bi(
                                        "Published grades appear immediately on student records and transcripts.",
                                        "تظهر الدرجات المنشورة فوراً في سجلات الطلاب وكشوف الدرجات."
                                    ),
                                    icon = Icons.Filled.Public
                                )
                            }
                        } else {
                            items(publishedRows, key = { it.id }) { row ->
                                PublishableGradeCard(row = row, onPublishClick = null)
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    // Batch Publish Confirmation Dialog
    publishCourseBatch?.let { (cId, code) ->
        val batchCount = approvedRows.count { it.courseId == cId }
        CampusConfirmationDialog(
            title = bi("Publish $code grade batch?", "نشر درجات مقرر $code رسمياً؟"),
            message = bi(
                "Publishing releases $batchCount approved grade record(s) directly to student transcripts and triggers instant notifications. This action cannot be undone by instructors.",
                "سيتم نشر $batchCount سجل درجات معتمد مباشرة في كشوف الطلاب وإرسال إشعارات فورية. لا يمكن للمحاضرين التراجع عن هذا الإجراء."
            ),
            confirmLabel = bi("Publish grades", "نشر الدرجات"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.publishCourseGradesBatch(cId)
                publishCourseBatch = null
            },
            onDismiss = { publishCourseBatch = null }
        )
    }

    // Single Record Publish Confirmation Dialog
    publishSingleRow?.let { target ->
        CampusConfirmationDialog(
            title = bi("Publish official grade?", "نشر الدرجة رسمياً؟"),
            message = bi(
                "Publish ${target.studentNameEn}'s final grade (${target.letterGrade}, ${String.format(Locale.US, "%.1f", target.totalScore)}/${target.maxScore.toInt()}) for ${target.courseCode} to the student record.",
                "نشر درجة ${target.studentNameAr} (${target.letterGrade}، ${String.format(Locale.US, "%.1f", target.totalScore)}/${target.maxScore.toInt()}) لمقرر ${target.courseCode} في سجل الطالب."
            ),
            confirmLabel = bi("Publish grade", "نشر الدرجة"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.publishGrade(target.id)
                publishSingleRow = null
            },
            onDismiss = { publishSingleRow = null }
        )
    }
}

@Composable
private fun PublishableGradeCard(
    row: StudentGradeRow,
    onPublishClick: (() -> Unit)?
) {
    CampusCard(variant = CampusCardVariant.Outlined) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            CampusTagChip(text = row.courseCode)
            WorkflowGradeBadge(status = row.status)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bi(row.studentNameEn, row.studentNameAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${row.studentId} · ${bi(row.lastModifiedByEn, row.lastModifiedByAr)} · ${row.updatedAt}",
                    style = CampusTextStyles.tabularLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${String.format(Locale.US, "%.1f", row.totalScore)} (${row.letterGrade})",
                style = CampusTextStyles.tabularMetric.copy(fontSize = 18.sp),
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (onPublishClick != null) {
            Spacer(modifier = Modifier.height(10.dp))
            CampusPrimaryButton(
                text = bi("Publish to student record", "نشر في سجل الطالب"),
                onClick = onPublishClick,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
