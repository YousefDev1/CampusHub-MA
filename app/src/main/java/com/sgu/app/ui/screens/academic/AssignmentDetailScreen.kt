package com.sgu.app.ui.screens.academic

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.academic.AcademicViewModel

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
import com.sgu.app.model.AssignmentStatus
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.network.ApiResult
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.components.media.SafeUriReadResult
import com.sgu.app.ui.components.media.SafeUriReader
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorBanner
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.components.feedback.SuccessBanner
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AssignmentDetailScreen(
    assignmentId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    academicViewModel: AcademicViewModel = viewModel(),
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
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
            CampusTopBar(
                title = bi("Assignment details", "تفاصيل الواجب"),
                subtitle = assignment?.courseCode,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && assignment == null,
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
                                    text = bi("Attachment", "ملف مرفق"),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = glass.textPrimary
                                )
                                Spacer(modifier = Modifier.height(CampusSpacing.sm))

                                CampusOutlinedButton(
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
                                                onClick = {
                                                    selectedAttachment = ""
                                                    selectedMediaPublicId = null
                                                },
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
