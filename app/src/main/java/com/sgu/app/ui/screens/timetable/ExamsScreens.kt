package com.sgu.app.ui.screens.timetable

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.NotificationsViewModel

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
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PriorityHigh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.model.ExamNotification
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.ui.components.buttons.SguOutlinedButton
import com.sgu.app.ui.components.buttons.SguPrimaryButton
import com.sgu.app.ui.components.cards.SguSurfaceCard
import com.sgu.app.ui.components.cards.SguCardVariant
import com.sgu.app.ui.components.cards.SguBannerStyle
import com.sgu.app.ui.components.feedback.SguStateScaffold
import com.sgu.app.ui.components.feedback.SguStatus
import com.sgu.app.ui.components.feedback.SguTagChip
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.components.surfaces.SguSectionContainer
import com.sgu.app.ui.components.surfaces.SguBannerCard
import com.sgu.app.ui.components.navigation.SguTopBar
import com.sgu.app.ui.theme.SguSpacing
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceShapes
import com.sgu.app.ui.theme.SguSurfaceTheme
import com.sgu.app.ui.theme.OnCyanBrand
import com.sgu.app.ui.theme.bi

@Composable
fun ExamsScheduleScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") communicationViewModel: NotificationsViewModel = viewModel()
) {
    TimetableScreen(
        uiState = uiState,
        appState = appState,
        modifier = modifier,
        initialTab = ScheduleTab.EXAMS
    )
}

@Composable
fun ExamDetailScreen(
    examId: String,
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") communicationViewModel: NotificationsViewModel = viewModel()
) {
    val isArabic = uiState.isArabic
    val glass = SguSurfaceTheme.colors
    val exam = remember(uiState.data.exams, examId) {
        uiState.data.exams.firstOrNull { it.id == examId }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Exam details", "تفاصيل الامتحان"),
                subtitle = exam?.courseCode,
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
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
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
                ) {
                    // Digital Exam Admit Header (True Haze Backdrop Glass + Seat Badge)
                    item(key = "exam_admit_header") {
                        SguBannerCard(
                            modifier = Modifier.fillMaxWidth(),
                            bannerStyle = SguBannerStyle.RoyalBlue,
                            shape = SguSurfaceShapes.hero,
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
                                        shape = SguSurfaceShapes.pill,
                                        color = Color(0x9908142E),
                                        shadowElevation = 0.dp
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
                                        shape = SguSurfaceShapes.pill,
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
                            Spacer(modifier = Modifier.height(SguSpacing.md))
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
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Hero,
                            accentGlow = CyanAccent
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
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
                            Spacer(modifier = Modifier.height(SguSpacing.md))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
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
                            Spacer(modifier = Modifier.height(SguSpacing.md))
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
                        SguSectionContainer(
                            title = bi("Exam rules & instructions", "تعليمات وقواعد الامتحان"),
                            tone = SguSurfaceTone.Regular
                        ) {
                            val instrText = (if (isArabic) exam.instructionsAr else exam.instructionsEn).trim()
                            if (instrText.isNotBlank()) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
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
                                Spacer(modifier = Modifier.height(SguSpacing.md))
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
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
                        SguCard(
                            modifier = Modifier.fillMaxWidth(),
                            tone = SguSurfaceTone.Regular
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
                            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                        ) {
                            SguOutlinedButton(
                                text = bi("Exam alerts", "تنبيهات الامتحانات"),
                                onClick = { appState.navigateTo(SguRoute.ExamNotifications) },
                                modifier = Modifier.weight(1f)
                            )
                            SguPrimaryButton(
                                text = bi("Open course", "فتح المقرر"),
                                onClick = { appState.navigateTo(SguRoute.CourseDetail(exam.courseId)) },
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
    val glass = SguSurfaceTheme.colors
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
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: NotificationsViewModel = viewModel()
) {
    val isArabic = uiState.isArabic

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Exam notifications", "تنبيهات الامتحانات"),
                subtitle = bi("Seating, hall updates & examiner rules", "المقاعد وتحديثات القاعات وتعليمات المراقبين"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع")
            )
        }
    ) { innerPadding ->
        SguStateScaffold(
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
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.lg
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                ) {
                    items(uiState.data.examNotifications, key = { it.id }) { alert ->
                        ExamNotificationCard(
                            notification = alert,
                            isArabic = isArabic,
                            onClick = {
                                communicationViewModel.markNotificationRead(alert.id)
                                appState.navigateTo(SguRoute.ExamDetail(alert.examId))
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
    val glass = SguSurfaceTheme.colors
    if (!notification.isRead) {
        SguCard(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Hero,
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
        SguSurfaceCard(
            modifier = Modifier.fillMaxWidth(),
            variant = SguCardVariant.Elevated,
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
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SguTagChip(text = notification.courseCode)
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
                    status = SguStatus.Published,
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
    Spacer(modifier = Modifier.height(SguSpacing.sm))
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
