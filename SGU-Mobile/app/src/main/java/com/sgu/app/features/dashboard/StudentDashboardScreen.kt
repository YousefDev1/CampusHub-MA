package com.sgu.app.features.dashboard

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.sgu.app.core.designsystem.components.*
import com.sgu.app.core.designsystem.theme.*
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.*
import java.util.Locale

private data class QuickAccessCardItem(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val route: SguRoute,
)

@Composable
fun StudentDashboardScreen(
    uiState: SguUiState,
    appState: SguAppState,
    modifier: Modifier = Modifier,
) {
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
            limit = 2,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        when {
            uiState.isLoading || (
                uiState.isInitialOrRouteLoading &&
                    uiState.data.courses.isEmpty() &&
                    uiState.data.timetable.isEmpty()
                ) -> {
                Box(modifier = Modifier.fillMaxSize())
            }
            uiState.isOffline && uiState.data.courses.isEmpty() && uiState.data.timetable.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(SguSpacing.screenHorizontal),
                    contentAlignment = Alignment.Center,
                ) {
                    OfflineStateView(
                        title = "Unable to sync dashboard",
                        description = uiState.screenErrorEn
                            ?: "A connection interruption prevented Campus Hub from syncing your academic summary.",
                        retryLabel = "Try again",
                        onRetry = { appState.refreshCurrentScreen() },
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
                        bottom = SguSpacing.xxxl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(SguSpacing.lg),
                ) {
                    if (uiState.isOffline) {
                        item(key = "offline_banner") {
                            Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                OfflineBanner(message = "Offline mode · Unable to reach server.")
                                SguOutlinedButton(
                                    text = "Reconnect now",
                                    onClick = { appState.refreshCurrentScreen() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // 1. Identity Header + Notifications Bell
                    item(key = "identity_header") {
                        StudentIdentityHeader(
                            userName = user.displayName(false),
                            avatarInitials = user.avatarInitials,
                            avatarRes = user.avatarRes,
                            avatarPath = user.avatarLocalPath,
                            avatarUrl = user.avatarUrl,
                            universityId = user.universityId,
                            semesterLabel = uiState.data.currentTermLabel.ifBlank { "Current Term" },
                            unreadNotifications = uiState.unreadNotificationsCount,
                            onProfileClick = { appState.selectBottomTab(SguRoute.Profile) },
                            onNotificationsClick = { appState.navigateTo(SguRoute.NotificationsCenter) },
                        )
                    }

                    // 2. Academic Overview Card — Clean GPA & Credit Hours (No Progress Bar)
                    item(key = "gpa_credits_hero") {
                        AcademicOverviewHeroCard(
                            gpa = user.gpa,
                            completedCredits = user.completedCredits,
                            totalRequiredCredits = user.totalRequiredCredits,
                            onGradesClick = { appState.navigateTo(SguRoute.GradesOverview) },
                        )
                    }

                    // 3. Quick Access for secondary student features (Grades & Events)
                    item(key = "quick_shortcuts") {
                        QuickAccessSection(
                            gpa = user.gpa,
                            gradesCount = uiState.data.grades.size,
                            eventsCount = uiState.data.events.size,
                            onNavigate = { appState.navigateTo(it) },
                        )
                    }

                    // 4. Today's Schedule (compact preview — max 2 classes)
                    if (todaySchedule.isNotEmpty()) {
                        item(key = "today_schedule") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                DashboardSectionHeader(
                                    title = if (hasClassesToday) "Today's schedule" else "Upcoming classes",
                                    actionLabel = "Full schedule",
                                    onAction = { appState.selectBottomTab(SguRoute.Timetable) },
                                )
                                todaySchedule.forEach { slot ->
                                    TodayLectureRowCard(
                                        entry = slot,
                                        showDayLabel = !hasClassesToday,
                                        onClick = { selectedLecture = slot },
                                    )
                                }
                            }
                        }
                    }

                    item(key = "bottom_nav_spacer") {
                        Spacer(
                            modifier = Modifier
                                .height(LocalBottomBarHeight.current)
                                .navigationBarsPadding(),
                        )
                    }
                }
            }
        }
    }

    selectedLecture?.let { entry ->
        SguBottomSheet(
            onDismissRequest = { selectedLecture = null },
            title = "Lecture details",
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SguTagChip(text = entry.courseCode)
                SguTagChip(
                    text = entry.typeEn,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.sm))
            Text(
                text = entry.courseNameEn,
                style = MaterialTheme.typography.titleMedium,
                color = SguSurfaceTheme.colors.textPrimary,
            )
            Spacer(modifier = Modifier.height(SguSpacing.md))
            LectureDetailMetaRow(
                icon = Icons.Default.Schedule,
                label = "${entry.dayOfWeekEn} · ${entry.startTime} – ${entry.endTime}",
            )
            val locRoom = entry.room.trim()
            val locBldg = entry.buildingEn.trim()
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
                    label = locLabel,
                )
            }
            val instrName = entry.instructorEn.trim()
            if (instrName.isNotBlank()) {
                Spacer(modifier = Modifier.height(SguSpacing.sm))
                LectureDetailMetaRow(
                    icon = Icons.Default.School,
                    label = instrName,
                )
            }
            Spacer(modifier = Modifier.height(SguSpacing.lg))
            SguPrimaryButton(
                text = "Open course",
                onClick = {
                    selectedLecture = null
                    appState.navigateTo(SguRoute.CourseDetail(entry.courseId))
                },
                modifier = Modifier.fillMaxWidth(),
            )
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
    onNotificationsClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SguSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .background(Color.White, CircleShape)
                .clip(CircleShape)
                .clickable(onClick = onProfileClick),
            contentAlignment = Alignment.Center,
        ) {
            SguAvatar(
                initials = avatarInitials,
                size = 46.dp,
                isOnline = false,
                avatarRes = avatarRes,
                avatarPath = avatarPath,
                avatarUrl = avatarUrl,
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = userName,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitleText = if (universityId.isNotBlank()) {
                "ID $universityId · $semesterLabel"
            } else {
                semesterLabel
            }
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = SguSurfaceTheme.colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            SguIconButton(
                onClick = onNotificationsClick,
                icon = Icons.Rounded.Notifications,
                contentDescription = "Notifications",
                shape = CircleShape,
            )
            if (unreadNotifications > 0) {
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.error,
                ) {
                    Text(
                        text = if (unreadNotifications > 99) "99+" else unreadNotifications.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

/**
 * Clean Academic GPA & Credit Hours summary card (no progress bar).
 */
@Composable
private fun AcademicOverviewHeroCard(
    gpa: Double?,
    completedCredits: Int,
    totalRequiredCredits: Int,
    onGradesClick: () -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val safeTotal = totalRequiredCredits.coerceAtLeast(1)
    val safeCompleted = completedCredits.coerceIn(0, safeTotal)
    val standingLabel = gpa?.let {
        when {
            it >= 3.5 -> "Excellent"
            it >= 3.0 -> "Very Good"
            it >= 2.5 -> "Good"
            it >= 2.0 -> "Pass"
            else -> "Monitor"
        }
    }

    SguCard(
        onClick = onGradesClick,
        modifier = Modifier.fillMaxWidth(),
        tone = SguSurfaceTone.Regular,
        shape = SguSurfaceShapes.card,
        contentPadding = PaddingValues(0.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(surfaceColors.iconAccent),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.School,
                        contentDescription = null,
                        tint = surfaceColors.iconAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Cumulative GPA",
                        style = MaterialTheme.typography.labelMedium,
                        color = surfaceColors.textSecondary,
                    )
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = gpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 30.sp,
                            lineHeight = 32.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                        ),
                        color = surfaceColors.iconAccent,
                    )
                    Text(
                        text = "/ 4.00",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = surfaceColors.textSecondary,
                        modifier = Modifier.padding(bottom = 3.dp),
                    )
                    if (!standingLabel.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .padding(bottom = 3.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(surfaceColors.iconAccent.copy(alpha = 0.10f))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = standingLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = surfaceColors.iconAccent,
                                maxLines = 1,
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
                    .background(surfaceColors.hairlineBorder),
            )

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Credit hours",
                    style = MaterialTheme.typography.labelSmall,
                    color = surfaceColors.textSecondary,
                )
                Text(
                    text = "$safeCompleted / $totalRequiredCredits",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = surfaceColors.textPrimary,
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = surfaceColors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun QuickAccessSection(
    gpa: Double?,
    gradesCount: Int,
    eventsCount: Int,
    onNavigate: (SguRoute) -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    val gradesSubtitle = when {
        gradesCount > 0 -> "$gradesCount course results"
        gpa != null -> "GPA ${String.format(Locale.US, "%.2f", gpa)} · Transcript"
        else -> "Coursework & finals"
    }
    val eventsSubtitle = if (eventsCount > 0) "$eventsCount campus events · RSVP" else "Browse & RSVP"

    val shortcuts = listOf(
        QuickAccessCardItem(
            title = "Grades",
            subtitle = gradesSubtitle,
            icon = Icons.Rounded.Grade,
            tint = Color(0xFF2563EB),
            route = SguRoute.GradesOverview,
        ),
        QuickAccessCardItem(
            title = "Campus Events",
            subtitle = eventsSubtitle,
            icon = Icons.Rounded.Event,
            tint = Color(0xFF0D9488),
            route = SguRoute.EventsList,
        ),
    )

    Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
        SguSectionHeader(title = "Quick Access")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm),
        ) {
            shortcuts.forEach { item ->
                SguCard(
                    onClick = { onNavigate(item.route) },
                    modifier = Modifier.weight(1f),
                    tone = SguSurfaceTone.Regular,
                    shape = SguSurfaceShapes.card,
                    contentPadding = PaddingValues(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(item.tint.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = null,
                            tint = item.tint,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = surfaceColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
