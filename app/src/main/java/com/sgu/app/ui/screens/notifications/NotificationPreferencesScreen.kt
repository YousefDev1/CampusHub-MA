package com.sgu.app.ui.screens.notifications

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.MarkEmailUnread
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.profile.ProfileViewModel
import com.sgu.app.model.NotificationPreferences
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.feedback.CampusStatus
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GradientBackground
import com.sgu.app.ui.components.feedback.StatusBadge
import com.sgu.app.ui.screens.auth.CampusSwitchRow
import com.sgu.app.ui.screens.auth.GlassSettingsGroupCard
import com.sgu.app.ui.screens.auth.InlineFeedbackBanner
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.GlassBackdropVariant
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

/**
 * Module M – Notification Preferences Screen.
 * Frosted glass preference groups for Academic Announcements, Grades Published, Direct Messages,
 * Timetable & Attendance Changes, Admin Requests, Campus Events, Community Activity,
 * Quiet Hours, and Push / Email delivery channels wired to [CampusAppState.updateNotificationPreferences].
 */
@Composable
fun NotificationPreferencesScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    profileViewModel: ProfileViewModel = viewModel(),
    onBack: () -> Unit = { appState.navigateBack() }
) {
    val uiState by appState.uiState.collectAsStateWithLifecycle()
    val profileUiState by profileViewModel.uiState.collectAsStateWithLifecycle()
    val prefs = profileUiState.notificationPreferences
    val glass = GlassTheme.colors
    val bannerMsg = if (uiState.isArabic) profileUiState.bannerMessageAr else profileUiState.bannerMessageEn

    val anyPushEnabled = prefs.academicUpdates ||
        prefs.gradePublished ||
        prefs.attendanceAlerts ||
        prefs.announcements ||
        prefs.chatMessages ||
        prefs.campusEvents ||
        prefs.serviceRequests ||
        prefs.socialActivity

    fun update(transform: (NotificationPreferences) -> NotificationPreferences) {
        profileViewModel.clearBanner()
        profileViewModel.updateNotificationPreferences(transform(prefs))
    }

    GradientBackground(
        modifier = modifier.fillMaxSize(),
        variant = GlassBackdropVariant.Default
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            topBar = {
                CampusTopBar(
                    title = bi("Notification preferences", "تفضيلات الإشعارات"),
                    subtitle = bi("Delivery channels and categories", "قنوات التسليم والتصنيفات"),
                    onBack = onBack,
                    backContentDescription = bi("Go back", "العودة")
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = CampusTheme.spacing.screenHorizontal, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!bannerMsg.isNullOrBlank()) {
                    InlineFeedbackBanner(
                        message = bannerMsg,
                        isSuccess = !profileUiState.isBannerError,
                        isError = profileUiState.isBannerError
                    )
                }

                // Header summary glass card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Hero,
                    accentGlow = MaterialTheme.colorScheme.primary
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            modifier = Modifier.size(46.dp),
                            shape = GlassShapes.iconContainer,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = bi("Stay informed without noise", "تابع المستجدات دون إزعاج"),
                                style = MaterialTheme.typography.titleMedium,
                                color = glass.textPrimary
                            )
                            Text(
                                text = bi(
                                    "Choose which academic and campus updates reach your device or university email.",
                                    "اختر التحديثات الأكاديمية والجامعية التي تصلك على جهازك أو بريدك الجامعي."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = glass.textSecondary
                            )
                        }
                    }
                }

                // Delivery Channels & Quiet Hours
                GlassSettingsGroupCard(title = bi("Delivery channels and quiet hours", "قنوات التسليم وساعات الهدوء")) {
                    CampusSwitchRow(
                        title = bi("Push notifications", "الإشعارات الفورية (Push)"),
                        subtitle = bi(
                            "Deliver real-time alerts to this device for enabled campus categories.",
                            "إرسال تنبيهات فورية إلى هذا الجهاز للتصنيفات المفعّلة."
                        ),
                        icon = Icons.Default.NotificationsActive,
                        checked = anyPushEnabled,
                        onCheckedChange = { enable ->
                            update {
                                if (enable) {
                                    it.copy(
                                        academicUpdates = true,
                                        gradePublished = true,
                                        attendanceAlerts = true,
                                        announcements = true,
                                        chatMessages = true,
                                        campusEvents = true,
                                        serviceRequests = true
                                    )
                                } else {
                                    it.copy(
                                        academicUpdates = false,
                                        gradePublished = false,
                                        attendanceAlerts = false,
                                        announcements = false,
                                        chatMessages = false,
                                        campusEvents = false,
                                        serviceRequests = false,
                                        socialActivity = false
                                    )
                                }
                            }
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Email digest", "الملخص البريدي اليومي"),
                        subtitle = bi(
                            "Send a daily recap of published grades, deadlines, and request updates to ${uiState.currentUser.email}.",
                            "إرسال ملخص يومي للدرجات والمواعيد وتحديثات الطلبات إلى ${uiState.currentUser.email}."
                        ),
                        icon = Icons.Default.MarkEmailUnread,
                        checked = prefs.emailDigest,
                        onCheckedChange = { enabled -> update { it.copy(emailDigest = enabled) } }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Quiet hours", "ساعات الهدوء"),
                        subtitle = bi(
                            "Pause non-urgent notifications during quiet hours.",
                            "إيقاف الإشعارات غير العاجلة أثناء ساعات الهدوء."
                        ),
                        icon = Icons.Default.Bedtime,
                        checked = prefs.quietHoursEnabled,
                        onCheckedChange = { enabled -> update { it.copy(quietHoursEnabled = enabled) } }
                    )
                    if (prefs.quietHoursEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = bi("Quiet hours enabled", "ساعات الهدوء مفعّلة"),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            StatusBadge(
                                status = CampusStatus.Published,
                                label = bi("Scheduled", "مجدول")
                            )
                        }
                    }
                }

                // Academics & Grades
                GlassSettingsGroupCard(title = bi("Academics and schedule", "الأكاديميات والجدول الدراسي")) {
                    CampusSwitchRow(
                        title = bi("Academic announcements", "الإعلانات الأكاديمية"),
                        subtitle = bi(
                            "Receive official notices from university administration, your faculty, and enrolled courses.",
                            "استقبال الإعلانات الرسمية من إدارة الجامعة وكليتك والمقررات المسجل بها."
                        ),
                        icon = Icons.Default.Campaign,
                        checked = prefs.announcements && prefs.academicUpdates,
                        onCheckedChange = { enabled ->
                            update { it.copy(announcements = enabled, academicUpdates = enabled) }
                        }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Grades published", "نشر الدرجات"),
                        subtitle = bi(
                            "Alert immediately when Academic Affairs publishes midterm, lab, or final grades.",
                            "تنبيه فوري عند نشر الشؤون الأكاديمية لدرجات منتصف الفصل أو المعامل أو النهائي."
                        ),
                        icon = Icons.Default.Grade,
                        checked = prefs.gradePublished,
                        onCheckedChange = { enabled -> update { it.copy(gradePublished = enabled) } }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Timetable and attendance changes", "تغييرات الجدول والحضور"),
                        subtitle = bi(
                            "Notify about lecture room changes, exam hall assignments, and attendance alerts.",
                            "التنبيه عند تغيير القاعات الدراسية ومواعيد الامتحانات وإشعارات الحضور."
                        ),
                        icon = Icons.Default.CalendarMonth,
                        checked = prefs.attendanceAlerts,
                        onCheckedChange = { enabled -> update { it.copy(attendanceAlerts = enabled) } }
                    )
                }

                // Communication, Requests & Campus Life
                GlassSettingsGroupCard(title = bi("Communication and campus services", "التواصل والخدمات الجامعية")) {
                    CampusSwitchRow(
                        title = bi("Direct messages", "الرسائل المباشرة"),
                        subtitle = bi(
                            "Show notifications for new replies from instructors, TAs, and student groups.",
                            "إظهار التنبيهات للردود الجديدة من المحاضرين والمعيدين ومجموعات الدراسة."
                        ),
                        icon = Icons.Default.ChatBubble,
                        checked = prefs.chatMessages,
                        onCheckedChange = { enabled -> update { it.copy(chatMessages = enabled) } }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Admin and service requests", "الطلبات الإدارية والخدمات"),
                        subtitle = bi(
                            "Track certificate approvals, information requests, and support ticket responses.",
                            "متابعة اعتماد الشهادات وطلبات استكمال البيانات وردود الدعم الفني."
                        ),
                        icon = Icons.AutoMirrored.Filled.Assignment,
                        checked = prefs.serviceRequests,
                        onCheckedChange = { enabled -> update { it.copy(serviceRequests = enabled) } }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Campus events", "فعاليات الحرم الجامعي"),
                        subtitle = bi(
                            "Receive reminders for RSVP'd workshops, career fairs, and digital pass check-ins.",
                            "استلام تذكيرات بالورش ومعارض التوظيف والتذاكر الرقمية المسجل بها."
                        ),
                        icon = Icons.Default.Event,
                        checked = prefs.campusEvents,
                        onCheckedChange = { enabled -> update { it.copy(campusEvents = enabled) } }
                    )
                    HorizontalDivider(color = glass.borderSubtle)
                    CampusSwitchRow(
                        title = bi("Community and clubs activity", "نشاط المجتمع والأندية"),
                        subtitle = bi(
                            "Notify on replies to your community posts and new club announcements.",
                            "التنبيه عند التعليق على منشوراتك وإعلانات الأندية الجديدة."
                        ),
                        icon = Icons.Default.Forum,
                        checked = prefs.socialActivity,
                        onCheckedChange = { enabled -> update { it.copy(socialActivity = enabled) } }
                    )
                }

                CampusOutlinedButton(
                    text = bi("Restore default preferences", "استعادة الإعدادات الافتراضية"),
                    onClick = {
                        profileViewModel.clearBanner()
                        profileViewModel.updateNotificationPreferences(NotificationPreferences())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = {
                        Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                )

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
