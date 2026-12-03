package com.sgu.app.ui.screens.timetable

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.NotificationsViewModel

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ExamItem
import com.sgu.app.model.ExamNotification
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.inputs.CampusSearchBar
import com.sgu.app.ui.components.feedback.CampusStateScaffold
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.OnCyanBrand
import com.sgu.app.ui.theme.bi

@Composable
fun ExamsScheduleScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: NotificationsViewModel = viewModel()
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    var query by rememberSaveable { mutableStateOf("") }
    val unreadExamAlerts = uiState.data.examNotifications.count { !it.isRead }
    val nextExam = uiState.data.exams.firstOrNull()

    val filteredExams = remember(uiState.data.exams, query) {
        val q = query.trim().lowercase()
        uiState.data.exams.filter { exam ->
            q.isEmpty() ||
                exam.courseCode.lowercase().contains(q) ||
                exam.courseNameEn.lowercase().contains(q) ||
                exam.courseNameAr.contains(query.trim()) ||
                exam.hall.lowercase().contains(q) ||
                exam.seatNumber.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Exams schedule", "جدول الامتحانات"),
                subtitle = uiState.data.currentTermLabel.takeIf { it.isNotBlank() }?.let {
                    bi("$it final examinations", "الامتحانات النهائية · $it")
                } ?: bi("Final examinations", "جدول الامتحانات"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.ExamNotifications) },
                        icon = Icons.Default.Notifications,
                        contentDescription = bi("Exam alerts", "تنبيهات الامتحانات"),
                        badgeCount = unreadExamAlerts
                    )
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.exams.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.exams.isEmpty(),
            errorMessage = if (uiState.data.exams.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = uiState.data.exams.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No exams scheduled", "لا توجد امتحانات مجدولة"),
            emptyDescription = bi("Exam dates and seat assignments will appear here once finalized.", "ستظهر مواعيد الامتحانات وأرقام المقاعد هنا بعد اعتمادها."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                // Next Exam Admit Summary (Frosted Hero Glass)
                if (nextExam != null) {
                    item(key = "next_exam_summary") {
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.ExamDetail(nextExam.id)) },
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent
                        ) {
                            val nextTag = if (nextExam.courseCode.isNotBlank()) {
                                bi("Next exam · ${nextExam.courseCode}", "الامتحان القادم · ${nextExam.courseCode}")
                            } else {
                                bi("Next exam", "الامتحان القادم")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(text = nextTag)
                                if (nextExam.seatNumber.isNotBlank()) {
                                    Surface(
                                        shape = GlassShapes.pill,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = bi("Seat ${nextExam.seatNumber}", "مقعد ${nextExam.seatNumber}"),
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
                            val nextCourseName = (if (isArabic) nextExam.courseNameAr else nextExam.courseNameEn).trim()
                            if (nextCourseName.isNotBlank()) {
                                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                                Text(
                                    text = nextCourseName,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = glass.textPrimary
                                )
                            }
                            val nextMeta = listOf(nextExam.date, nextExam.time, nextExam.hall)
                                .map { it.trim() }
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                            if (nextMeta.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = nextMeta,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }
                }

                // Quick Exam Alerts Callout (Frosted Glass Card)
                if (unreadExamAlerts > 0) {
                    item(key = "exam_alerts_banner") {
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.ExamNotifications) },
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Regular,
                            accentGlow = MaterialTheme.colorScheme.primary
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("$unreadExamAlerts unread exam alert", "$unreadExamAlerts تنبيه جديد للامتحانات"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = bi("Review hall seating & permitted materials", "راجع أرقام المقاعد والأدوات المسموح بها"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = glass.textSecondary
                                )
                            }
                        }
                    }
                }

                item(key = "exams_search") {
                    CampusSearchBar(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = bi("Search course, hall, or seat number...", "ابحث بالمقرر أو القاعة أو رقم المقعد...")
                    )
                }

                if (filteredExams.isEmpty()) {
                    item(key = "exams_empty_search") {
                        EmptyStateView(
                            title = bi("No matching exams", "لا توجد امتحانات مطابقة"),
                            description = bi("Try another course code or hall name.", "جرّب البحث بكود مقرر أو اسم قاعة آخر."),
                            icon = Icons.Default.Quiz,
                            actionLabel = bi("Clear search", "مسح البحث"),
                            onAction = { query = "" }
                        )
                    }
                } else {
                    items(filteredExams, key = { it.id }) { exam ->
                        ExamScheduleRowCard(
                            exam = exam,
                            isArabic = isArabic,
                            onClick = { appState.navigateTo(CampusRoute.ExamDetail(exam.id)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamScheduleRowCard(
    exam: ExamItem,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val examType = (if (isArabic) exam.examTypeAr else exam.examTypeEn).trim()
    val courseName = (if (isArabic) exam.courseNameAr else exam.courseNameEn).trim()
    val building = (if (isArabic) exam.buildingAr else exam.buildingEn).trim()
    val dateTimeText = listOf(exam.date.trim(), exam.time.trim()).filter { it.isNotBlank() }.joinToString(" · ")
    val durationBuildingText = listOfNotNull(
        exam.durationMinutes.takeIf { it > 0 }?.let { bi("$it min", "$it دقيقة") },
        building.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    val hallSeatBadge = listOfNotNull(
        exam.hall.trim().takeIf { it.isNotBlank() },
        exam.seatNumber.trim().takeIf { it.isNotBlank() }?.let { bi("Seat $it", "مقعد $it") }
    ).joinToString(" · ")

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        if (exam.courseCode.isNotBlank() || examType.isNotBlank() || exam.reminderEnabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (exam.courseCode.isNotBlank()) {
                        CampusTagChip(text = exam.courseCode)
                    }
                    if (examType.isNotBlank()) {
                        CampusTagChip(
                            text = examType,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (exam.reminderEnabled) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = bi("Reminder active", "التذكير مفعل"),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (courseName.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = courseName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (dateTimeText.isNotBlank() || durationBuildingText.isNotBlank() || hallSeatBadge.isNotBlank()) {
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (dateTimeText.isNotBlank()) {
                        Text(
                            text = dateTimeText,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (durationBuildingText.isNotBlank()) {
                        Text(
                            text = durationBuildingText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (hallSeatBadge.isNotBlank()) {
                    CampusTagChip(
                        text = hallSeatBadge,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

@Composable
fun ExamDetailScreen(
    examId: String,
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: NotificationsViewModel = viewModel()
) {
    val isArabic = uiState.isArabic
    val glass = GlassTheme.colors
    val exam = remember(uiState.data.exams, examId) {
        uiState.data.exams.firstOrNull { it.id == examId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Exam details", "تفاصيل الامتحان"),
                subtitle = exam?.courseCode,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && exam == null,
            isOffline = uiState.isOffline && exam == null,
            errorMessage = if (exam == null) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("Exam unavailable", "تفاصيل الامتحان غير متاحة"),
            emptyDescription = bi("Return to your exams list to inspect scheduled assessments.", "عد إلى جدول الامتحانات لعرض المواعيد."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            if (exam == null) {
                EmptyStateView(
                    title = bi("Exam not found", "الامتحان غير موجود"),
                    description = bi("This exam record could not be located.", "تعذر العثور على بيانات هذا الامتحان."),
                    actionLabel = bi("Back", "رجوع"),
                    onAction = { appState.navigateBack() }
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
                    // Digital Exam Admit Header (True Haze Backdrop Glass + Seat Badge)
                    item(key = "exam_admit_header") {
                        GlassHeroBackdropCard(
                            modifier = Modifier.fillMaxWidth(),
                            meshStyle = SguMeshStyle.RoyalBlue,
                            shape = GlassShapes.hero,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val detailTag = listOf(exam.courseCode.trim(), (if (isArabic) exam.examTypeAr else exam.examTypeEn).trim())
                                    .filter { it.isNotBlank() }
                                    .joinToString(" · ")
                                if (detailTag.isNotBlank()) {
                                    Surface(
                                        shape = GlassShapes.pill,
                                        color = Color(0x9908142E),
                                        shadowElevation = 0.dp,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.42f))
                                    ) {
                                        Text(
                                            text = detailTag,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                                if (exam.seatNumber.isNotBlank()) {
                                    Surface(
                                        shape = GlassShapes.pill,
                                        color = CyanAccent,
                                        shadowElevation = 0.dp
                                    ) {
                                        Text(
                                            text = bi("Seat ${exam.seatNumber}", "مقعد ${exam.seatNumber}"),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = OnCyanBrand,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            Text(
                                text = if (isArabic) exam.courseNameAr else exam.courseNameEn,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = bi(
                                    "Digital admit card · Student ID ${uiState.currentUser.universityId}",
                                    "بطاقة دخول الامتحان · الرقم الجامعي ${uiState.currentUser.universityId}"
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White
                            )
                        }
                    }

                    // Digital Exam Admit Specs Card (Frosted Hero Glass)
                    item(key = "exam_admit_card") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                ExamAdmitSpecCell(
                                    label = bi("Date", "التاريخ"),
                                    value = exam.date,
                                    modifier = Modifier.weight(1f)
                                )
                                ExamAdmitSpecCell(
                                    label = bi("Start time", "وقت البدء"),
                                    value = exam.time,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                            ) {
                                ExamAdmitSpecCell(
                                    label = bi("Duration", "المدة"),
                                    value = bi("${exam.durationMinutes} min", "${exam.durationMinutes} دقيقة"),
                                    modifier = Modifier.weight(1f)
                                )
                                if (exam.seatNumber.isNotBlank()) {
                                    ExamAdmitSpecCell(
                                        label = bi("Assigned seat", "رقم المقعد"),
                                        value = exam.seatNumber,
                                        highlight = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(CampusSpacing.md))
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
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = exam.hall,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isArabic) exam.buildingAr else exam.buildingEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Exam Rules & Instructions (Frosted Glass Container)
                    item(key = "exam_rules_card") {
                        GlassContainer(
                            title = bi("Exam rules & instructions", "تعليمات وقواعد الامتحان"),
                            intensity = GlassIntensity.Regular
                        ) {
                            val instrText = (if (isArabic) exam.instructionsAr else exam.instructionsEn).trim()
                            if (instrText.isNotBlank()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Gavel,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = instrText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = glass.textPrimary
                                    )
                                }
                                Spacer(modifier = Modifier.height(CampusSpacing.md))
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Badge,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = bi(
                                        "Official SGU Student ID (${uiState.currentUser.universityId}) required at gate check-in.",
                                        "بطاقة الطالب الجامعية (${uiState.currentUser.universityId}) مطلوبة عند الدخول."
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = glass.textSecondary
                                )
                            }
                        }
                    }

                    // Reminder Toggle Card (Frosted Glass Card)
                    item(key = "exam_reminder_toggle") {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            intensity = GlassIntensity.Regular
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi("Exam reminder", "تذكير الامتحان"),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = glass.textPrimary
                                    )
                                    Text(
                                        text = bi(
                                            "Exam notifications are managed via your Notification Preferences.",
                                            "تُدار تنبيهات الامتحانات عبر تفضيلات الإشعارات."
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = glass.textSecondary
                                    )
                                }
                                Switch(
                                    checked = exam.reminderEnabled,
                                    enabled = false,
                                    onCheckedChange = null
                                )
                            }
                        }
                    }

                    item(key = "exam_detail_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                        ) {
                            CampusOutlinedButton(
                                text = bi("Exam alerts", "تنبيهات الامتحانات"),
                                onClick = { appState.navigateTo(CampusRoute.ExamNotifications) },
                                modifier = Modifier.weight(1f)
                            )
                            CampusPrimaryButton(
                                text = bi("Open course", "فتح المقرر"),
                                onClick = { appState.navigateTo(CampusRoute.CourseDetail(exam.courseId)) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamAdmitSpecCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val glass = GlassTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = glass.textSecondary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) MaterialTheme.colorScheme.primary else glass.textPrimary
        )
    }
}

@Composable
fun ExamNotificationsScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: NotificationsViewModel = viewModel()
) {
    val isArabic = uiState.isArabic

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Exam notifications", "تنبيهات الامتحانات"),
                subtitle = bi("Seating, hall updates & examiner rules", "المقاعد وتحديثات القاعات وتعليمات المراقبين"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            isLoading = uiState.isLoading && uiState.data.examNotifications.isEmpty(),
            isOffline = uiState.isOffline && uiState.data.examNotifications.isEmpty(),
            errorMessage = if (uiState.data.examNotifications.isEmpty()) {
                if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            } else null,
            isEmpty = uiState.data.examNotifications.isEmpty(),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No exam alerts", "لا توجد تنبيهات امتحانات"),
            emptyDescription = bi("Seating notices and schedule updates will appear here.", "ستظهر إشعارات المقاعد وتعديلات الجداول هنا."),
            onRetry = { appState.refreshCurrentScreen() }
        ) {
            if (uiState.data.examNotifications.isEmpty()) {
                EmptyStateView(
                    title = bi("All clear", "لا توجد تنبيهات حالياً"),
                    description = bi("No exam schedule changes or urgent hall notices.", "لا توجد تغييرات في جدول الامتحانات حالياً."),
                    icon = Icons.AutoMirrored.Filled.EventNote,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    items(uiState.data.examNotifications, key = { it.id }) { alert ->
                        ExamNotificationCard(
                            notification = alert,
                            isArabic = isArabic,
                            onClick = {
                                communicationViewModel.markNotificationRead(alert.id)
                                appState.navigateTo(CampusRoute.ExamDetail(alert.examId))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExamNotificationCard(
    notification: ExamNotification,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
    if (!notification.isRead) {
        GlassCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            intensity = GlassIntensity.Hero,
            accentGlow = CyanAccent
        ) {
            ExamNotificationCardBody(
                notification = notification,
                isArabic = isArabic,
                titleColor = glass.textPrimary,
                bodyColor = glass.textSecondary
            )
        }
    } else {
        CampusCard(
            modifier = Modifier.fillMaxWidth(),
            variant = CampusCardVariant.Outlined,
            onClick = onClick
        ) {
            ExamNotificationCardBody(
                notification = notification,
                isArabic = isArabic,
                titleColor = MaterialTheme.colorScheme.onSurface,
                bodyColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ExamNotificationCardBody(
    notification: ExamNotification,
    isArabic: Boolean,
    titleColor: Color,
    bodyColor: Color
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
            CampusTagChip(text = notification.courseCode)
            if (notification.isUrgent) {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.PriorityHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = bi("Urgent", "عاجل"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
            if (!notification.isRead) {
                StatusBadge(
                    status = CampusStatus.Published,
                    label = bi("New", "جديد")
                )
            }
        }
        Text(
            text = notification.timestamp,
            style = MaterialTheme.typography.labelSmall,
            color = bodyColor
        )
    }
    Spacer(modifier = Modifier.height(CampusSpacing.sm))
    Text(
        text = if (isArabic) notification.titleAr else notification.titleEn,
        style = MaterialTheme.typography.titleSmall,
        color = titleColor
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = if (isArabic) notification.messageAr else notification.messageEn,
        style = MaterialTheme.typography.bodySmall,
        color = bodyColor
    )
}
