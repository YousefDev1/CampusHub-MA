package com.sgu.app.ui.screens.student

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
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
import com.sgu.app.model.TimetableEntry
import com.sgu.app.navigation.CampusRoute
import com.sgu.app.state.CampusAppState
import com.sgu.app.state.CampusUiState
import com.sgu.app.ui.components.feedback.GlassAccentLabel
import com.sgu.app.ui.components.feedback.SectionAccentBar
import com.sgu.app.ui.components.cards.CampusAvatar
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.feedback.CampusTagChip
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.feedback.ErrorStateView
import com.sgu.app.ui.components.glass.GlassBottomSheet
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.glass.GlassIconButton
import com.sgu.app.ui.components.feedback.OfflineBanner
import com.sgu.app.ui.components.feedback.SalheyaLoopingLoader
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.components.feedback.SkeletonBox
import com.sgu.app.ui.components.feedback.SkeletonCardList
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.LocalBottomBarHeight
import com.sgu.app.ui.theme.bi
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private data class QuickShortcutItem(
    val labelEn: String,
    val labelAr: String,
    val icon: ImageVector,
    val route: CampusRoute,
    val badgeCount: Int = 0
)

@Composable
fun StudentDashboardScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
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
            uiState.isLoading -> {
                DashboardLoadingSkeleton()
            }
            uiState.isOffline && uiState.data.courses.isEmpty() && uiState.data.timetable.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(CampusSpacing.screenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    com.sgu.app.ui.components.feedback.OfflineStateView(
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
                        start = CampusSpacing.screenHorizontal,
                        end = CampusSpacing.screenHorizontal,
                        top = CampusSpacing.md,
                        bottom = CampusSpacing.xxxl
                    ),
                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.xl)
                ) {
                    if (uiState.isOffline) {
                        item(key = "offline_banner") {
                            Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                OfflineBanner(
                                    message = bi(
                                        "Offline mode · Unable to reach server.",
                                        "وضع عدم الاتصال · تعذر الوصول إلى الخادم."
                                    )
                                )
                                CampusOutlinedButton(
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
                            onProfileClick = { appState.navigateTo(CampusRoute.Profile) },
                            onSearchClick = { appState.navigateTo(CampusRoute.GlobalSearch) },
                            onServicesHubClick = { appState.navigateTo(CampusRoute.NotificationsCenter) }
                        )
                    }

                    // 2. Signature Hero Card — GPA & Credit Hours Progress (Skeleton while initial loading)
                    item(key = "gpa_credits_hero") {
                        val isHeroInitialLoading = (uiState.isLoading || uiState.isSyncing) &&
                            user.gpa == null &&
                            user.completedCredits == 0 &&
                            uiState.data.timetable.isEmpty()
                        if (isHeroInitialLoading) {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                intensity = GlassIntensity.Regular,
                                shape = GlassShapes.card,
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
                                onGradesClick = { appState.navigateTo(CampusRoute.GradesOverview) },
                                onTranscriptClick = { appState.navigateTo(CampusRoute.GradesOverview) }
                            )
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
                                    onAction = { appState.navigateTo(CampusRoute.Timetable) }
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
        GlassBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = bi("Lecture details", "تفاصيل المحاضرة")
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CampusTagChip(text = entry.courseCode)
                CampusTagChip(
                    text = if (isArabic) entry.typeAr else entry.typeEn,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.sm))
            Text(
                text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                style = MaterialTheme.typography.titleMedium,
                color = GlassTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(CampusSpacing.md))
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
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                LectureDetailMetaRow(
                    icon = Icons.Default.LocationOn,
                    label = locLabel
                )
            }
            val instrName = (if (isArabic) entry.instructorAr else entry.instructorEn).trim()
            if (instrName.isNotBlank()) {
                Spacer(modifier = Modifier.height(CampusSpacing.sm))
                LectureDetailMetaRow(
                    icon = Icons.Default.School,
                    label = instrName
                )
            }
            Spacer(modifier = Modifier.height(CampusSpacing.lg))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
            ) {
                CampusOutlinedButton(
                    text = bi("Room info", "تفاصيل القاعة"),
                    onClick = {
                        selectedLecture = null
                        val room = uiState.data.roomsAndBuildings.firstOrNull {
                            it.roomCode.equals(entry.room, ignoreCase = true)
                        }
                        if (room != null) {
                            appState.navigateTo(CampusRoute.RoomDetail(room.id))
                        } else {
                            appState.navigateTo(CampusRoute.RoomDirectory)
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                CampusPrimaryButton(
                    text = bi("Open course", "فتح المقرر"),
                    onClick = {
                        selectedLecture = null
                        appState.navigateTo(CampusRoute.CourseDetail(entry.courseId))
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
    onProfileClick: () -> Unit,
    onSearchClick: () -> Unit,
    onServicesHubClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .background(Color.White, CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center
        ) {
            CampusAvatar(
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
                color = GlassTheme.colors.textSecondary
            )
            Text(
                text = userName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = GlassTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = bi("ID $universityId · $semesterLabel", "الرقم $universityId · $semesterLabel"),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = GlassTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CampusSpacing.xs)) {
            GlassIconButton(
                onClick = onSearchClick,
                icon = Icons.Default.Search,
                contentDescription = bi("Global search", "البحث الشامل"),
                tint = GlassTheme.colors.textPrimary
            )
            GlassIconButton(
                onClick = onServicesHubClick,
                icon = Icons.Default.Notifications,
                contentDescription = bi("Services hub", "مركز الخدمات"),
                tint = GlassTheme.colors.textPrimary
            )
        }
    }
}

/**
 * Compact Academic GPA & Credit Hours card matching the Home surface identity.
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
    val glass = GlassTheme.colors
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

    GlassCard(
        onClick = onGradesClick,
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        shape = GlassShapes.card,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(38.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = bi("Cumulative GPA", "المعدل التراكمي"),
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textSecondary
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "\u200E/ 4.00\u200E",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = glass.textSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = bi(
                        "$safeCompleted/$totalRequiredCredits hrs",
                        "$safeCompleted/$totalRequiredCredits ساعة"
                    ),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = glass.textPrimary
                )
                Text(
                    text = "$creditPercent% · ${bi("Completed", "مُنجز")}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = glass.textSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun QuickAccessSection(
    unreadMessages: Int,
    onNavigate: (CampusRoute) -> Unit
) {
    val monoInk = GlassTheme.colors.textPrimary
    val shortcuts = listOf(
        QuickShortcutItem("Timetable", "الجدول", Icons.Default.CalendarMonth, CampusRoute.Timetable),
        QuickShortcutItem("Attendance", "الحضور", Icons.Default.CheckCircle, CampusRoute.AttendanceOverview),
        QuickShortcutItem("Messages", "الرسائل", Icons.AutoMirrored.Filled.Chat, CampusRoute.ChatList, unreadMessages),
        QuickShortcutItem("New request", "طلب جديد", Icons.Default.Add, CampusRoute.ServiceCatalog)
    )

    Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
        DashboardSectionHeader(title = bi("Quick access", "الوصول السريع"), actionLabel = "", onAction = {})
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            intensity = GlassIntensity.Regular,
            shape = GlassShapes.card,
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
                            modifier = Modifier.size(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = monoInk,
                                modifier = Modifier.size(24.dp)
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
                            color = monoInk,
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

@Composable
private fun TodayLectureRowCard(
    entry: TimetableEntry,
    isArabic: Boolean,
    showDayLabel: Boolean = false,
    onClick: () -> Unit
) {
    val glass = GlassTheme.colors
    val dayLabel = if (showDayLabel) {
        (if (isArabic) entry.dayOfWeekAr else entry.dayOfWeekEn.take(3)).trim()
    } else ""
    val typeLabel = (if (isArabic) entry.typeAr else entry.typeEn).trim()
    val roomLabel = entry.room.trim().ifBlank {
        (if (isArabic) entry.buildingAr else entry.buildingEn).trim()
    }
    val metaLine = listOf(dayLabel, entry.courseCode.trim(), typeLabel, roomLabel)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        intensity = GlassIntensity.Regular,
        shape = GlassShapes.card,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Column(
                modifier = Modifier.width(56.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = entry.startTime,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = glass.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = entry.endTime,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = glass.textSecondary,
                    maxLines = 1
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (isArabic) entry.courseNameAr else entry.courseNameEn,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = glass.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (metaLine.isNotBlank()) {
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = glass.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = glass.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun DashboardSectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SectionAccentBar(color = MaterialTheme.colorScheme.primary)
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = GlassTheme.colors.textPrimary
            )
        }
        TextButton(
            onClick = onAction,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LectureDetailMetaRow(
    icon: ImageVector,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = GlassTheme.colors.textSecondary
        )
    }
}

@Composable
private fun DashboardLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(CampusSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            SalheyaLoopingLoader(size = 112.dp)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
        ) {
            SkeletonBox(modifier = Modifier.size(48.dp), height = 48.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.5f), height = 18.dp)
                SkeletonBox(modifier = Modifier.fillMaxWidth(0.35f), height = 14.dp)
            }
        }
        SkeletonBox(modifier = Modifier.fillMaxWidth(), height = 148.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
        ) {
            repeat(4) {
                SkeletonBox(modifier = Modifier.weight(1f), height = 72.dp)
            }
        }
        SkeletonCardList(count = 3)
    }
}

internal fun calendarDayToSguIndex(calendarDayOfWeek: Int): Int = when (calendarDayOfWeek) {
    java.util.Calendar.SATURDAY -> 0
    java.util.Calendar.SUNDAY -> 1
    java.util.Calendar.MONDAY -> 2
    java.util.Calendar.TUESDAY -> 3
    java.util.Calendar.WEDNESDAY -> 4
    java.util.Calendar.THURSDAY -> 5
    java.util.Calendar.FRIDAY -> 6
    else -> 0
}

internal fun parseMinutesOfDay(time: String): Int {
    val parts = time.trim().split(":")
    val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
    return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
}

/**
 * Selects the next upcoming classes from [timetable] relative to [nowDayIndex] (0=Sat..6=Fri)
 * and [nowMinutesOfDay] (0..1439).
 *
 * - If today still has classes whose endTime > nowMinutesOfDay, returns those sorted by startTime
 *   with `hasRemainingToday = true`.
 * - Otherwise, wraps around the weekly cycle starting from tomorrow (dayOffset 1..7) and returns
 *   the nearest upcoming classes sorted by dayOffset then startTime, with `hasRemainingToday = false`.
 */
internal fun resolveUpcomingClasses(
    timetable: List<TimetableEntry>,
    nowDayIndex: Int,
    nowMinutesOfDay: Int,
    limit: Int = 2
): Pair<List<TimetableEntry>, Boolean> {
    if (timetable.isEmpty()) return emptyList<TimetableEntry>() to false

    val todayRemaining = timetable
        .filter { entry ->
            entry.dayIndex == nowDayIndex && parseMinutesOfDay(entry.endTime) > nowMinutesOfDay
        }
        .sortedBy { parseMinutesOfDay(it.startTime) }

    if (todayRemaining.isNotEmpty()) {
        return todayRemaining.take(limit) to true
    }

    val upcoming = timetable
        .sortedWith(
            compareBy<TimetableEntry> { entry ->
                val diff = (entry.dayIndex - nowDayIndex + 7) % 7
                if (diff == 0) 7 else diff
            }.thenBy { parseMinutesOfDay(it.startTime) }
        )
        .take(limit)

    return upcoming to false
}
