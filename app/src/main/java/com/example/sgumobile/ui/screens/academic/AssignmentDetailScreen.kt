package com.example.sgumobile.ui.screens.academic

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.AssignmentStatus
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPrimaryButton
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusStatus
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTextField
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.StatusBadge
import com.example.sgumobile.ui.components.SuccessBanner
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.bi
import kotlin.math.roundToInt

@Composable
fun AssignmentDetailScreen(
    assignmentId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val assignment = remember(uiState.data.assignments, assignmentId) {
        uiState.data.assignments.firstOrNull { it.id == assignmentId }
            ?: uiState.data.assignments.firstOrNull()
    }

    var submissionNote by rememberSaveable(assignmentId) {
        mutableStateOf(assignment?.submissionNote ?: "")
    }
    var selectedAttachment by rememberSaveable(assignmentId) {
        mutableStateOf(assignment?.attachmentName ?: "")
    }
    var showResubmitForm by rememberSaveable(assignmentId) { mutableStateOf(false) }
    var justSubmitted by rememberSaveable(assignmentId) { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val presetFiles = remember(assignment?.courseCode) {
        val code = assignment?.courseCode ?: "SGU"
        listOf(
            "${code}_Submission_20230418.pdf",
            "${code}_Source_Archive.zip",
            "${code}_Design_Report.docx"
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Assignment details", "تفاصيل الواجب"),
                subtitle = assignment?.courseCode,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Assignment unavailable", "الواجب غير متاح"),
            emptyDescription = bi("Return to your course to check other assignments.", "عد إلى المقرر للاطلاع على بقية الواجبات."),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            if (assignment == null) {
                EmptyStateView(
                    title = bi("Assignment not found", "الواجب غير موجود"),
                    description = bi("This assignment may have been removed.", "قد يكون هذا الواجب غير متوفر حالياً."),
                    actionLabel = bi("Go back", "رجوع"),
                    onAction = { appState.navigateBack() }
                )
            } else {
                val badgeStatus = when (assignment.status) {
                    AssignmentStatus.PENDING -> CampusStatus.Pending
                    AssignmentStatus.SUBMITTED -> CampusStatus.Submitted
                    AssignmentStatus.GRADED -> CampusStatus.Approved
                    AssignmentStatus.LATE -> CampusStatus.Rejected
                }
                val canSubmitForm = assignment.status == AssignmentStatus.PENDING ||
                    assignment.status == AssignmentStatus.LATE ||
                    showResubmitForm

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
                ) {
                    if (justSubmitted) {
                        item(key = "submission_confirmation_banner") {
                            SuccessBanner(
                                message = bi(
                                    "Submission received · Your work has been timestamped and sent for review.",
                                    "تم استلام التسليم بنجاح · تم تسجيل الوقت وإرسال العمل للمراجعة."
                                )
                            )
                        }
                    }

                    // 1. Overview & Instructions (Frosted Hero Card)
                    item(key = "assignment_overview") {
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
                                CampusTagChip(text = assignment.courseCode)
                                StatusBadge(
                                    status = badgeStatus,
                                    label = if (isArabic) assignment.status.labelAr else assignment.status.labelEn
                                )
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            Text(
                                text = if (isArabic) assignment.titleAr else assignment.titleEn,
                                style = MaterialTheme.typography.titleLarge,
                                color = glass.textPrimary
                            )
                            Spacer(modifier = Modifier.height(CampusSpacing.sm))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.lg),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = bi("Due ${assignment.dueDate}", "الموعد ${assignment.dueDate}"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = glass.textSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Grade,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = bi("Max ${assignment.maxScore} pts", "الدرجة ${assignment.maxScore}"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            Text(
                                text = bi("Instructions", "التعليمات"),
                                style = MaterialTheme.typography.titleSmall,
                                color = glass.textPrimary
                            )
                            Spacer(modifier = Modifier.height(CampusSpacing.xs))
                            Text(
                                text = if (isArabic) assignment.descriptionAr else assignment.descriptionEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = glass.textSecondary
                            )
                        }
                    }

                    // 2. Instructor Feedback & Grade Card (when graded or feedback present)
                    if (assignment.status == AssignmentStatus.GRADED || !assignment.feedbackEn.isNullOrBlank()) {
                        item(key = "instructor_feedback") {
                            val score = assignment.submittedScore ?: 0
                            val ratio = (score.toFloat() / assignment.maxScore.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val pct = (ratio * 100).roundToInt()

                            GlassContainer(
                                title = bi("Instructor feedback", "ملاحظات المحاضر"),
                                subtitle = bi("Evaluated rubric & comments", "التقييم والملاحظات"),
                                intensity = GlassIntensity.Regular,
                                trailing = {
                                    CampusTagChip(
                                        text = "$score / ${assignment.maxScore} ($pct%)",
                                        containerColor = CampusTheme.extendedColors.successContainer,
                                        contentColor = CampusTheme.extendedColors.onSuccessContainer
                                    )
                                }
                            ) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(MaterialTheme.shapes.extraLarge),
                                    color = CampusTheme.extendedColors.success,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Round
                                )
                                Spacer(modifier = Modifier.height(CampusSpacing.md))
                                Text(
                                    text = if (isArabic) {
                                        assignment.feedbackAr ?: assignment.feedbackEn.orEmpty()
                                    } else {
                                        assignment.feedbackEn.orEmpty()
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = glass.textPrimary
                                )
                                Spacer(modifier = Modifier.height(CampusSpacing.md))
                                CampusOutlinedButton(
                                    text = bi("View all course feedback", "عرض كل ملاحظات المحاضرين"),
                                    onClick = { appState.navigateTo(CampusRoute.InstructorFeedbackList) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // 3. Submission Confirmation State (when SUBMITTED or GRADED)
                    if (assignment.status == AssignmentStatus.SUBMITTED || assignment.status == AssignmentStatus.GRADED) {
                        item(key = "submission_confirmation_card") {
                            GlassContainer(
                                title = bi("Submission confirmation", "تأكيد التسليم"),
                                subtitle = assignment.submittedAt?.let {
                                    bi("Submitted $it", "تم التسليم $it")
                                },
                                intensity = GlassIntensity.Regular,
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CampusTheme.extendedColors.success,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            ) {
                                if (!assignment.attachmentName.isNullOrBlank()) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(CampusSpacing.md),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = assignment.attachmentName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(CampusSpacing.sm))
                                }
                                if (!assignment.submissionNote.isNullOrBlank()) {
                                    Text(
                                        text = bi("Student note", "ملاحظة الطالب"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = glass.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = assignment.submissionNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textPrimary
                                    )
                                }
                                if (assignment.status == AssignmentStatus.SUBMITTED && !showResubmitForm) {
                                    Spacer(modifier = Modifier.height(CampusSpacing.md))
                                    CampusOutlinedButton(
                                        text = bi("Update submission", "تحديث التسليم"),
                                        onClick = { showResubmitForm = true },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // 4. Interactive Submission Form
                    if (canSubmitForm) {
                        item(key = "submission_form") {
                            GlassContainer(
                                title = bi("Submit assignment", "تسليم الواجب"),
                                subtitle = bi(
                                    "Attach your file and include any reviewer notes",
                                    "أرفق ملف الحل وأضف ملاحظاتك للمحاضر"
                                ),
                                intensity = GlassIntensity.Regular
                            ) {
                                Text(
                                    text = bi("Select attachment", "اختيار ملف مرفق"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.textPrimary
                                )
                                Spacer(modifier = Modifier.height(CampusSpacing.sm))

                                Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
                                    presetFiles.forEach { fileName ->
                                        val isSelected = selectedAttachment == fileName
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                selectedAttachment = if (isSelected) "" else fileName
                                                validationError = null
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp),
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.AttachFile,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = fileName,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        )
                                    }
                                }

                                if (selectedAttachment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(CampusSpacing.sm))
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.UploadFile,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                                Text(
                                                    text = selectedAttachment,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            IconButton(
                                                onClick = { selectedAttachment = "" },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = bi("Remove attachment", "إزالة المرفق"),
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(CampusSpacing.md))

                                CampusTextField(
                                    value = submissionNote,
                                    onValueChange = {
                                        submissionNote = it
                                        validationError = null
                                    },
                                    label = bi("Submission notes", "ملاحظات التسليم"),
                                    placeholder = bi(
                                        "Summarize key implementation details or test results...",
                                        "لخص أهم تفاصيل التنفيذ أو نتائج الاختبار..."
                                    ),
                                    singleLine = false,
                                    maxLines = 4,
                                    errorText = validationError
                                )

                                Spacer(modifier = Modifier.height(CampusSpacing.lg))

                                CampusPrimaryButton(
                                    text = bi("Submit assignment", "تسليم الواجب"),
                                    onClick = {
                                        if (selectedAttachment.isBlank() && submissionNote.trim().length < 5) {
                                            validationError = if (isArabic) {
                                                "اختر ملفاً مرفقاً أو اكتب ملاحظة تسليم (٥ أحرف على الأقل)."
                                            } else {
                                                "Select an attachment or add a brief submission note (at least 5 characters)."
                                            }
                                        } else {
                                            appState.submitAssignment(
                                                assignmentId = assignment.id,
                                                note = submissionNote.trim(),
                                                attachmentName = selectedAttachment.ifBlank { null }
                                            )
                                            showResubmitForm = false
                                            justSubmitted = true
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.UploadFile,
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
        }
    }
}
