package com.sgu.app.features.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import com.sgu.app.state.SguUiState
import com.sgu.app.core.designsystem.components.feedback.SguSectionAccentBar
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.cards.SguSectionHeader
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.surfaces.SguBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguBannerCard
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.SguLoopingLoader
import com.sgu.app.core.designsystem.components.cards.SguBannerStyle
import com.sgu.app.core.designsystem.components.feedback.SkeletonBox
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.LocalBottomBarHeight
import com.sgu.app.core.designsystem.theme.bi
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class QuickShortcutItem(
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector,
    val route: SguRoute,
    val badgeCount: Int = 0
)

@Composable
fun StudentDashboardScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier
) {
    val isArabic = uiState.isArabic
    val user = uiState.currentUser
    var selectedLecture by remember { mutableStateOf<TimetableEntry?>(null) }

    val (todaySchedule, hasClassesToday) = remember(uiState.data.timetable) {
        val cal = java.util.Calendar.getInstance()
        val todayIndex = calendarDayToSguIndex(cal.get(java.util.Calendar.DAY_OF_WEEK))
        val nowMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        resolveUpcomingClasses(
            timetable = uiState.data.timetable,
            nowDayIndex = todayIndex,
            nowMinutesOfDay = nowMinutes,
            limit = 2
        )
    }

    Box(modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        when {
            uiState.isLoading || (
                uiState.isInitialOrRouteLoading &&
                    uiState.data.courses.isEmpty() &&
                    uiState.data.timetable.isEmpty() &&
                    uiState.data.assignments.isEmpty()
                ) -> {
                DashboardLoadingSkeleton()
            }
            uiState.isOffline && uiState.data.courses.isEmpty() && uiState.data.timetable.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(SguSpacing.screenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    com.sgu.app.core.designsystem.components.feedback.OfflineStateView(
                        title = bi("Unable to sync dashboard", "تعذر مزامنة الصفحة الرئيسية"),
                        description = uiState.screenErrorEn ?: bi(
                            "A connection interruption prevented SGU from syncing your academic summary.",
                            "حال انقطاع الاتصال دون مزامنة ملخصك الأكاديمي. حاول مرة أخرى."
                        ),
                        retryLabel = bi("Try again", "إعادة المحاولة"),
                        onRetry = { appState.refreshCurrentScreen() }
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = SguSpacing.screenHorizontal,
                        end = SguSpacing.screenHorizontal,
                        top = SguSpacing.md,
                        bottom = SguSpacing.xxxl
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.xl)
                ) {
                    if (uiState.isOffline) {
                        item(key = "offline_banner") {
                            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                OfflineBanner(
                                    message = bi(
                                        "Offline mode · Unable to reach server.",
                                        "وضع عدم الاتصال · تعذر الوصول إلى الخادم."
                                    )
                                )
                                SguOutlinedButton(
                                    text = bi("Reconnect now", "إعادة الاتصال"),
                                    onClick = { appState.refreshCurrentScreen() },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // 1. Top Identity Header
                    item(key = "identity_header") {
                        StudentIdentityHeader(
                            userName = user.displayName(isArabic),
                            avatarInitials = user.avatarInitials,
                            avatarRes = user.avatarRes,
                            avatarPath = user.avatarLocalPath,
                            avatarUrl = user.avatarUrl,
                            universityId = user.universityId,
                            semesterLabel = uiState.data.currentTermLabel.ifBlank { bi("Current Term", "الفصل الحالي") },
                            unreadNotifications = uiState.unreadNotificationsCount,
                            onProfileClick = { appState.navigateTo(SguRoute.Profile) },
                            onSearchClick = { appState.navigateTo(SguRoute.GlobalSearch) },
                            onServicesHubClick = { appState.navigateTo(SguRoute.NotificationsCenter) }
                        )
                    }

                    // 2. Signature Hero Card — GPA & Credit Hours Progress (Skeleton while initial loading)
                    item(key = "gpa_credits_hero") {
                        val isHeroInitialLoading = (uiState.isLoading || uiState.isSyncing) &&
                            user.gpa == null &&
                            user.completedCredits == 0 &&
                            uiState.data.timetable.isEmpty()
                        if (isHeroInitialLoading) {
                            SguCard(
                                modifier = Modifier.fillMaxWidth(),
                                tone = SguSurfaceTone.Regular,
                                shape = SguSurfaceShapes.card,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(0.55f), height = 26.dp)
                                    SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 4.dp)
                                }
                            }
                        } else {
                            AcademicOverviewHeroCard(
                                gpa = user.gpa,
                                completedCredits = user.completedCredits,
                                totalRequiredCredits = user.totalRequiredCredits,
                                semesterLabel = uiState.data.currentTermLabel,
                                onGradesClick = { appState.navigateTo(SguRoute.GradesOverview) },
                                onTranscriptClick = { appState.navigateTo(SguRoute.TranscriptView) }
                            )
                        }
                    }

                    val totalRemainingDue = uiState.data.financeAssessments.sumOf { it.remainingAmount }
                    val financeCurrency = uiState.data.financeAssessments.firstOrNull()?.currency ?: "EGP"
                    if (totalRemainingDue > 0.0) {
                        item(key = "finance_balance_strip") {
                            SguCard(
                                modifier = Modifier.fillMaxWidth(),
                                tone = SguSurfaceTone.Regular,
                                shape = SguSurfaceShapes.card,
                                onClick = { appState.navigateTo(SguRoute.FinanceHub) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = bi("Tuition Balance Due", "الرصيد المستحق للمصروفات"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.2f %s", totalRemainingDue, financeCurrency),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    Text(
                                        text = bi("Pay now", "ادفع الآن"),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    // 3. Essential Quick Access (single clean row)
                    item(key = "quick_shortcuts") {
                        QuickAccessSection(
                            unreadMessages = uiState.unreadMessagesCount,
                            onNavigate = { appState.navigateTo(it) }
                        )
                    }

                    // 4. Today's Schedule (compact preview — max 2 classes)
                    if (todaySchedule.isNotEmpty()) {
                        item(key = "today_schedule") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DashboardSectionHeader(
                                    title = if (hasClassesToday) bi("Today's schedule", "جدول اليوم") else bi("Upcoming classes", "المحاضرات القادمة"),
                                    actionLabel = bi("Timetable", "الجدول"),
                                    onAction = { appState.navigateTo(SguRoute.Timetable) }
                                )
                                todaySchedule.forEach { slot ->
                                    TodayLectureRowCard(
                                        entry = slot,
                                        isArabic = isArabic,
                                        showDayLabel = !hasClassesToday,
                                        onClick = { selectedLecture = slot }
                                    )
                                }
                            }
                        }
                    }

                    val pendingAssignments = uiState.data.assignments
                        .filter { it.status == AssignmentStatus.PENDING || it.status == AssignmentStatus.LATE }
                        .take(2)
                    if (pendingAssignments.isNotEmpty()) {
                        item(key = "pending_deadlines") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DashboardSectionHeader(
                                    title = bi("Pending deadlines", "الواجبات والمهام القادمة"),
                                    actionLabel = bi("Courses", "المقررات"),
                                    onAction = { appState.navigateTo(SguRoute.CoursesList) }
                                )
                                pendingAssignments.forEach { task ->
                                    SguCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        tone = SguSurfaceTone.Regular,
                                        shape = SguSurfaceShapes.card,
                                        onClick = { appState.navigateTo(SguRoute.AssignmentDetail(task.id)) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                                contentDescription = null,
                                                tint = if (task.status == AssignmentStatus.LATE) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    SguSurfaceTheme.colors.iconAccent
                                                },
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${task.courseCode} · ${if (isArabic) task.titleAr else task.titleEn}",
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = SguSurfaceTheme.colors.textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = bi("Due ${task.dueDate}", "الموعد ${task.dueDate}"),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = if (task.status == AssignmentStatus.LATE) {
                                                        MaterialTheme.colorScheme.error
                                                    } else {
                                                        SguSurfaceTheme.colors.textSecondary
                                                    }
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = SguSurfaceTheme.colors.textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "bottom_nav_spacer") {
                        Spacer(
                            modifier = Modifier
                                .height(LocalBottomBarHeight.current)
                                .navigationBarsPadding()
                        )
                    }
                }
            }
        }
    }

    // Lecture Details Quick Sheet (Frosted Glass Bottom Sheet)
    selectedLecture?.let { entry ->
        SguBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = bi("Lecture details", "تفاصيل المحاضرة")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SguTagChip(text = entry.courseCode)
                SguTagChip(
                    text = if (isArabic) entry.typeAr else entry.typeEn,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                style = MaterialTheme.typography.titleMedium,
                color = SguSurfaceTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            LectureDetailMetaRow(
                icon = Icons.Default.Schedule,
                label = bi(
                    "${entry.dayOfWeekEn} · ${entry.startTime} – ${entry.endTime}",
                    "${entry.dayOfWeekAr} · ${entry.startTime} – ${entry.endTime}"
                )
            )
            val locRoom = entry.room.trim()
            val locBldg = (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
            val locLabel = when {
                locRoom.isBlank() -> locBldg
                locBldg.isBlank() || locRoom.equals(locBldg, ignoreCase = true) || locRoom.contains(locBldg, ignoreCase = true) -> locRoom
                locBldg.contains(locRoom, ignoreCase = true) -> locBldg
                else -> "$locRoom · $locBldg"
            }
            if (locLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                LectureDetailMetaRow(
                    icon = Icons.Default.LocationOn,
                    label = locLabel
                )
            }
            val instrName = (if (isArabic) entry.instructorAr else entry.instructorEn).trim()
            if (instrName.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                LectureDetailMetaRow(
                    icon = Icons.Default.School,
                    label = instrName
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
            ) {
                SguOutlinedButton(
                    text = bi("Room info", "تفاصيل القاعة"),
                    onClick = {
                        selectedLecture = null
                        val room = uiState.data.roomsAndBuildings.firstOrNull {
                            it.roomCode.equals(entry.room, ignoreCase = true)
                        }
                        if (room != null) {
                            appState.navigateTo(SguRoute.RoomDetail(room.id))
                        } else {
                            appState.navigateTo(SguRoute.RoomDirectory)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                SguPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedLecture = null
                        appState.navigateTo(SguRoute.CourseDetail(entry.courseId))
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StudentIdentityHeader(
    userName: String,
    avatarInitials: String,
    avatarRes: Int?,
    avatarPath: String? = null,
    avatarUrl: String? = null,
    universityId: String,
    semesterLabel: String,
    unreadNotifications: Int = 0,
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onServicesHubClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .background(Color.White, CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            SguAvatar(
                initials = avatarInitials,
                size = 46.dp,
                isOnline = false,
                avatarRes = avatarRes,
                avatarPath = avatarPath,
                avatarUrl = avatarUrl
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bi("Welcome back,", "مرحباً بعودتك،"),
                style = MaterialTheme.typography.labelMedium,
                color = SguSurfaceTheme.colors.textSecondary
            )
            Text(
                text = userName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bi("ID $universityId · $semesterLabel", "الرقم $universityId · $semesterLabel"),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = SguSurfaceTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs)) {
            SguIconButton(
                onClick = onSearchClick,
                icon = Icons.Rounded.Search,
                contentDescription = bi("Global search", "البحث الشامل"),
                shape = CircleShape
            )
            Box {
                SguIconButton(
                    onClick = onServicesHubClick,
                    icon = Icons.Rounded.Notifications,
                    contentDescription = bi("Notifications", "الإشعارات"),
                    shape = CircleShape
                )
                if (unreadNotifications > 0) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error
                    ) {
                        Text(
                            text = if (unreadNotifications > 99) "99+" else unreadNotifications.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onError,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Refined Academic GPA & Credit Hours card matching the Home surface identity.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
private fun AcademicOverviewHeroCard(
    gpa: Double?,
    completedCredits: Int,
    totalRequiredCredits: Int,
    semesterLabel: String,
    onGradesClick: () -> Unit,
    onTranscriptClick: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val safeTotal = totalRequiredCredits.coerceAtLeast(1)
    val safeCompleted = completedCredits.coerceIn(0, safeTotal)
    val rawProgress = if (totalRequiredCredits > 0) {
        (safeCompleted.toFloat() / totalRequiredCredits.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "degreeProgressBar"
    )
    val creditPercent = (rawProgress * 100).toInt()
    val standingLabel = gpa?.let {
        when {
            it >= 3.5 -> bi("Excellent", "امتياز")
            it >= 3.0 -> bi("Very Good", "جيد جداً")
            it >= 2.5 -> bi("Good", "جيد")
            it >= 2.0 -> bi("Pass", "مقبول")
            else -> bi("Monitor", "متابعة")
        }
    }

    SguCard(
        onClick = onGradesClick,
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.card,
        contentPadding = PaddingValues(0.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(surfaceColors.iconAccent)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.School,
                            contentDescription = null,
                            tint = surfaceColors.iconAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = bi("Cumulative GPA", "المعدل التراكمي"),
                            style = MaterialTheme.typography.labelSmall,
                            color = surfaceColors.textSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = 30.sp,
                                lineHeight = 32.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = surfaceColors.iconAccent
                        )
                        Text(
                            text = "\u200E/ 4.00\u200E",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = surfaceColors.textSecondary,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                        if (!standingLabel.isNullOrBlank()) {
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 3.dp)
                                    .background(surfaceColors.iconAccent.copy(alpha = 0.10f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = standingLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = surfaceColors.iconAccent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(surfaceColors.hairlineBorder)
                )

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = bi("Credit hours", "الساعات"),
                        style = MaterialTheme.typography.labelSmall,
                        color = surfaceColors.textSecondary
                    )
                    Text(
                        text = "$safeCompleted / $totalRequiredCredits",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = surfaceColors.textPrimary
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = surfaceColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(surfaceColors.iconAccent.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(surfaceColors.iconAccent, Color(0xFF60A5FA))
                            )
                        )
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bi("Degree progress", "تقدم التخرج"),
                    style = MaterialTheme.typography.labelSmall,
                    color = surfaceColors.textSecondary
                )
                Text(
                    text = "$creditPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = surfaceColors.iconAccent
                )
            }
        }
    }
}

@Composable
private fun QuickAccessSection(
    unreadMessages: Int,
    onNavigate: (SguRoute) -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val shortcuts = listOf(
        QuickShortcutItem("Timetable", "الجدول", Icons.Default.CalendarMonth, SguRoute.Timetable),
        QuickShortcutItem("Attendance", "الحضور", Icons.Default.CheckCircle, SguRoute.AttendanceOverview),
        QuickShortcutItem("Messages", "الرسائل", Icons.AutoMirrored.Filled.Chat, SguRoute.ChatList, unreadMessages),
        QuickShortcutItem("New request", "طلب جديد", Icons.Default.Add, SguRoute.ServiceCatalog)
    )

    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
        DashboardSectionHeader(
            title = bi("Quick access", "الوصول السريع"),
            actionLabel = bi("All services", "كل الخدمات"),
            onAction = { onNavigate(SguRoute.ServicesHub) }
        )
        SguCard(
            modifier = Modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Regular,
            shape = SguSurfaceShapes.card,
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                shortcuts.forEach { item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 56.dp)
                            .clip(RectangleShape)
                            .clickable { onNavigate(item.route) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(surfaceColors.iconAccent.copy(alpha = 0.09f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(21.dp)
                            )
                            if (item.badgeCount > 0) {
                                Surface(
                                    modifier = Modifier.align(Alignment.TopEnd),
                                    shape = RectangleShape,
                                    color = MaterialTheme.colorScheme.error
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = bi(item.labelEn, item.labelAr),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = surfaceColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
