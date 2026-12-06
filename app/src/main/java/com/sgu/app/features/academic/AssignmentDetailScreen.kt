package com.sgu.app.features.academic

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.features.academic.AcademicViewModel

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.navigation.SguRoute
import com.sgu.app.core.network.ApiResult
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguStateScaffold
import com.sgu.app.core.designsystem.components.feedback.SguStatus
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.inputs.SguTextField
import com.sgu.app.core.designsystem.components.media.SafeUriReadResult
import com.sgu.app.core.designsystem.components.media.SafeUriReader
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorBanner
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.components.feedback.StatusBadge
import com.sgu.app.core.designsystem.components.feedback.SuccessBanner
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.CyanAccent
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.bi
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AssignmentDetailScreen(
    assignmentId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
) {
    val isArabic = uiState.isArabic
    val surfaceColors = SguSurfaceTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val assignment = remember(uiState.data.assignments, assignmentId) {
        uiState.data.assignments.firstOrNull { it.id == assignmentId }
    }

    var submissionNote by rememberSaveable(assignmentId) {
        mutableStateOf(assignment?.submissionNote ?: "")
    }
    var selectedAttachment by rememberSaveable(assignmentId) {
        mutableStateOf(assignment?.attachmentName ?: "")
    }
    var selectedMediaPublicId by rememberSaveable(assignmentId) {
        mutableStateOf<String?>(null)
    }
    var isUploadingAttachment by remember { mutableStateOf(false) }
    var showResubmitForm by rememberSaveable(assignmentId) { mutableStateOf(false) }
    var justSubmitted by rememberSaveable(assignmentId) { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isUploadingAttachment = true
        validationError = null
        scope.launch {
            when (val readResult = SafeUriReader.readUri(
                context = context,
                uri = uri,
                defaultFileName = "submission_file"
            )) {
                is SafeUriReadResult.TooLarge -> {
                    isUploadingAttachment = false
                    validationError = bi(
                        "File exceeds the 15 MB upload limit.",
                        "يتجاوز الملف الحد الأقصى للرفع (١٥ ميجابايت).",
                        isArabic = isArabic
                    )
                }
                SafeUriReadResult.EmptyOrUnreadable -> {
                    isUploadingAttachment = false
                    validationError = bi(
                        "Unable to read the selected file.",
                        "تعذر قراءة الملف المختار.",
                        isArabic = isArabic
                    )
                }
                is SafeUriReadResult.Success -> {
                    appState.uploadMedia(
                        bytes = readResult.bytes,
                        filename = readResult.fileName,
                        mimeType = readResult.mimeType,
                        category = "assignments"
                    ) { result ->
                        isUploadingAttachment = false
                        when (result) {
                            is ApiResult.Success -> {
                                selectedAttachment = readResult.fileName
                                selectedMediaPublicId = result.data.effectiveMediaId.ifBlank { null }
                                validationError = null
                            }
                            is ApiResult.HttpError -> {
                                selectedAttachment = ""
                                selectedMediaPublicId = null
                                validationError = result.message.ifBlank {
                                    bi("Server rejected file upload.", "رفض الخادم رفع الملف.", isArabic = isArabic)
                                }
                            }
                            is ApiResult.NetworkError -> {
                                selectedAttachment = ""
                                selectedMediaPublicId = null
                                validationError = result.message.ifBlank {
                                    bi("Network error during file upload.", "حدث خطأ في الشبكة أثناء رفع الملف.", isArabic = isArabic)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Assignment details", "تفاصيل الواجب"),
                subtitle = assignment?.courseCode,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
            isLoading = uiState.isInitialOrRouteLoading && assignment == null,
            isOffline = uiState.isOffline && assignment == null,
            errorMessage = if (assignment == null) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Assignment unavailable", "الواجب غير متاح"),
            emptyDescription = bi("Return to your course to check other assignments.", "عد إلى المقرر للاطلاع على بقية الواجبات."),
            onRetry = { appState.refreshCurrentScreen() }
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
                    AssignmentStatus.PENDING -> SguStatus.Pending
                    AssignmentStatus.SUBMITTED -> SguStatus.Submitted
                    AssignmentStatus.GRADED -> SguStatus.Approved
                    AssignmentStatus.LATE -> SguStatus.Rejected
                }
                val canSubmitForm = assignment.status == AssignmentStatus.PENDING ||
                    assignment.status == AssignmentStatus.LATE ||
                    showResubmitForm

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                ) {
                    val bannerMsg = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn
                    if (uiState.isBannerError && !bannerMsg.isNullOrBlank()) {
                        item(key = "submission_error_banner") {
                            ErrorBanner(message = bannerMsg)
                        }
                    } else if (justSubmitted) {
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
                                SguTagChip(text = assignment.courseCode)
                                StatusBadge(
                                    status = badgeStatus,
                                    label = if (isArabic) assignment.status.labelAr else assignment.status.labelEn
                                )
                            }
                            Spacer(modifier = Modifier.height(SguSpacing.md))
                            Text(
                                text = if (isArabic) assignment.titleAr else assignment.titleEn,
                                style = MaterialTheme.typography.titleLarge,
                                color = surfaceColors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(SguSpacing.sm))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.lg),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Schedule,
                                        contentDescription = null,
                                        tint = SguSurfaceTheme.colors.iconAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = bi("Due ${assignment.dueDate}", "الموعد ${assignment.dueDate}"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = surfaceColors.textSecondary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Grade,
                                        contentDescription = null,
                                        tint = SguSurfaceTheme.colors.iconAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = bi("Max ${assignment.maxScore} pts", "الدرجة ${assignment.maxScore}"),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(SguSpacing.md))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(SguSpacing.md))
                            Text(
                                text = bi("Instructions", "التعليمات"),
                                style = MaterialTheme.typography.titleSmall,
                                color = surfaceColors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(SguSpacing.xs))
                            Text(
                                text = if (isArabic) assignment.descriptionAr else assignment.descriptionEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }

                    // 2. Instructor Feedback & Grade Card (when graded or feedback present)
                    if (assignment.status == AssignmentStatus.GRADED || !assignment.feedbackEn.isNullOrBlank()) {
                        item(key = "instructor_feedback") {
                            val score = assignment.submittedScore ?: 0
                            val ratio = (score.toFloat() / assignment.maxScore.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val pct = (ratio * 100).roundToInt()

                            SguSectionContainer(
                                title = bi("Instructor feedback", "ملاحظات المحاضر"),
                                subtitle = bi("Evaluated rubric & comments", "التقييم والملاحظات"),
                                tone = SguSurfaceTone.Regular,
                                trailing = {
                                    SguTagChip(
                                        text = "$score / ${assignment.maxScore} ($pct%)",
                                        containerColor = SguTheme.extendedColors.successContainer,
                                        contentColor = SguTheme.extendedColors.onSuccessContainer
                                    )
                                }
                            ) {
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(MaterialTheme.shapes.extraLarge),
                                    color = SguTheme.extendedColors.success,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    strokeCap = StrokeCap.Butt
                                )
                                Spacer(modifier = Modifier.height(SguSpacing.md))
                                Text(
                                    text = if (isArabic) {
                                        assignment.feedbackAr ?: assignment.feedbackEn.orEmpty()
                                    } else {
                                        assignment.feedbackEn.orEmpty()
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textPrimary
                                )

                            }
                        }
                    }

                    // 3. Submission Confirmation State (when SUBMITTED or GRADED)
                    if (assignment.status == AssignmentStatus.SUBMITTED || assignment.status == AssignmentStatus.GRADED) {
                        item(key = "submission_confirmation_card") {
                            SguSectionContainer(
                                title = bi("Submission confirmation", "تأكيد التسليم"),
                                subtitle = assignment.submittedAt?.let {
                                    bi("Submitted $it", "تم التسليم $it")
                                },
                                tone = SguSurfaceTone.Regular,
                                trailing = {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SguTheme.extendedColors.success,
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
                                            modifier = Modifier.padding(SguSpacing.md),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = null,
                                                tint = SguSurfaceTheme.colors.iconAccent
                                            )
                                            Text(
                                                text = assignment.attachmentName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(SguSpacing.sm))
                                }
                                if (!assignment.submissionNote.isNullOrBlank()) {
                                    Text(
                                        text = bi("Student note", "ملاحظة الطالب"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = surfaceColors.textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = assignment.submissionNote,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = surfaceColors.textPrimary
                                    )
                                }
                                if (assignment.status == AssignmentStatus.SUBMITTED && !showResubmitForm) {
                                    Spacer(modifier = Modifier.height(SguSpacing.md))
                                    SguOutlinedButton(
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
                            SguSectionContainer(
                                title = bi("Submit assignment", "تسليم الواجب"),
                                subtitle = bi(
                                    "Attach your file and include any reviewer notes",
                                    "أرفق ملف الحل وأضف ملاحظاتك للمحاضر"
                                ),
                                tone = SguSurfaceTone.Regular
                            ) {
                                Text(
                                    text = bi("Attachment", "ملف مرفق"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = surfaceColors.textPrimary
                                )
                                Spacer(modifier = Modifier.height(SguSpacing.sm))

                                SguOutlinedButton(
                                    text = if (isUploadingAttachment) {
                                        bi("Uploading file...", "جاري رفع الملف...")
                                    } else {
                                        bi("Choose file from device", "اختيار ملف من الجهاز")
                                    },
                                    onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
                                    enabled = !isUploadingAttachment && !uiState.isLoading,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.AttachFile,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                if (selectedAttachment.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(SguSpacing.sm))
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = SguSurfaceTheme.colors.iconAccent.copy(alpha = 0.10f),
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
                                                    tint = SguSurfaceTheme.colors.iconAccent
                                                )
                                                Text(
                                                    text = selectedAttachment,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = SguSurfaceTheme.colors.textPrimary
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    selectedAttachment = ""
                                                    selectedMediaPublicId = null
                                                },
                                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = bi("Remove attachment", "إزالة المرفق"),
                                                    tint = SguSurfaceTheme.colors.iconAccent
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(SguSpacing.md))

                                SguTextField(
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

                                Spacer(modifier = Modifier.height(SguSpacing.lg))

                                SguPrimaryButton(
                                    text = bi("Submit assignment", "تسليم الواجب"),
                                    loading = uiState.isLoading,
                                    enabled = !isUploadingAttachment,
                                    onClick = {
                                        if (selectedAttachment.isBlank() && submissionNote.trim().length < 5) {
                                            validationError = if (isArabic) {
                                                "أرفق ملفاً أو اكتب ملاحظة تسليم (٥ أحرف على الأقل)."
                                            } else {
                                                "Attach a file or add a brief submission note (at least 5 characters)."
                                            }
                                        } else {
                                            academicViewModel.submitAssignment(
                                                assignmentId = assignment.id,
                                                note = submissionNote.trim(),
                                                mediaPublicId = selectedMediaPublicId,
                                                attachmentName = selectedAttachment.ifBlank { null }
                                            ) { ok ->
                                                if (ok) {
                                                    showResubmitForm = false
                                                    justSubmitted = true
                                                }
                                            }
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
