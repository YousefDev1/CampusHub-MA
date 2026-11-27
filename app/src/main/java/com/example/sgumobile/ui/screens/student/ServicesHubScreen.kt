package com.example.sgumobile.ui.screens.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.state.CampusUiState
import com.example.sgumobile.ui.components.CampusStateScaffold
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.GlassIconButton
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CyanAccent
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassShapes
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GlassTypography
import com.example.sgumobile.ui.theme.bi

private data class HubServiceDestination(
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val icon: ImageVector,
    val route: CampusRoute,
    val badgeCount: Int = 0
)

@Composable
fun ServicesHubScreen(
    uiState: CampusUiState,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val activeRequestsCount = uiState.data.adminRequests.count { it.requesterId == uiState.currentUser.universityId }
    val borrowedBooksCount = uiState.data.libraryBooks.count { it.borrowedByMe }
    val registeredEventsCount = uiState.data.campusEvents.count { it.isRegistered }

    val adminGroup = listOf(
        HubServiceDestination(
            "University services", "الخدمات الجامعية",
            "Enrollment certificates, transcripts, smart IDs", "شهادات القيد وبيانات الدرجات والبطاقات",
            Icons.Default.RoomService, CampusRoute.ServiceCatalog
        ),
        HubServiceDestination(
            "My requests", "طلباتي الإدارية",
            "Track approval status and timelines", "متابعة حالة الطلبات والجدول الزمني",
            Icons.AutoMirrored.Filled.Assignment, CampusRoute.MyRequests, activeRequestsCount
        ),
        HubServiceDestination(
            "Support center", "مركز الدعم الفني",
            "IT helpdesk, Wi-Fi guides, and FAQs", "تذاكر الدعم والإنترنت والأسئلة الشائعة",
            Icons.Default.SupportAgent, CampusRoute.SupportHome
        ),
        HubServiceDestination(
            "Complaints & feedback", "الشكاوى والمقترحات",
            "Submit confidential campus reports", "تقديم الشكاوى السرية ومتابعتها",
            Icons.Default.ReportProblem, CampusRoute.ComplaintsList
        ),
        HubServiceDestination(
            "Department directory", "دليل الأقسام والمكاتب",
            "Campus offices, contacts, and hours", "عناوين المكاتب وساعات العمل الرسمية",
            Icons.Default.Contacts, CampusRoute.DepartmentDirectory
        )
    )

    val academicGroup = listOf(
        HubServiceDestination(
            "Timetable & calendar", "الجدول الدراسي والتقويم",
            "Weekly, daily, and monthly schedule", "العرض الأسبوعي واليومي والشهري",
            Icons.Default.CalendarMonth, CampusRoute.Timetable
        ),
        HubServiceDestination(
            "Room & building directory", "دليل القاعات والمباني",
            "Halls, labs, capacities, and directions", "القاعات والمعامل والسعة والاتجاهات",
            Icons.Default.Apartment, CampusRoute.RoomDirectory
        ),
        HubServiceDestination(
            "Exams schedule", "جدول الامتحانات",
            "Exam dates, halls, seats, and alerts", "المواعيد والقاعات وأرقام المقاعد والتنبيهات",
            Icons.Default.Quiz, CampusRoute.ExamsSchedule, uiState.data.examNotifications.count { !it.isRead }
        ),
        HubServiceDestination(
            "Attendance records", "سجل الحضور والغياب",
            "Per-course attendance history and rates", "سجل الجلسات ونسب الحضور لكل مقرر",
            Icons.AutoMirrored.Filled.FactCheck, CampusRoute.AttendanceOverview
        ),
        HubServiceDestination(
            "Grades & transcript", "الدرجات والسجل الأكاديمي",
            "Published grades, GPA, and credit progress", "الدرجات المنشورة والمعدل والساعات المعتمدة",
            Icons.Default.Grade, CampusRoute.GradesOverview
        ),
        HubServiceDestination(
            "Course registration", "تسجيل المقررات",
            "Add, drop, and review enrollment history", "إضافة وحذف المقررات وسجل التسجيل",
            Icons.Default.HowToReg, CampusRoute.CourseRegistration
        )
    )

    val campusLifeGroup = listOf(
        HubServiceDestination(
            "Digital library", "المكتبة الرقمية",
            "Catalog search, loans, and shelf locations", "البحث في الكتب والاستعارة ومواقع الأرفف",
            Icons.AutoMirrored.Filled.MenuBook, CampusRoute.LibraryCatalog, borrowedBooksCount
        ),
        HubServiceDestination(
            "Campus events", "فعاليات الجامعة",
            "Workshops, career fairs, and digital passes", "ورش العمل ومعارض التوظيف والتذاكر الرقمية",
            Icons.Default.Event, CampusRoute.EventsList, registeredEventsCount
        ),
        HubServiceDestination(
            "Messages & chat", "الرسائل والمحادثات",
            "Direct chats with TAs, offices, and peers", "المحادثات مع المعيدين والمكاتب والزملاء",
            Icons.AutoMirrored.Filled.Chat, CampusRoute.ChatList, uiState.unreadMessagesCount
        ),
        HubServiceDestination(
            "Official announcements", "الإعلانات الرسمية",
            "University, faculty, and course notices", "أخبار الجامعة والكليات والمقررات",
            Icons.Default.Campaign, CampusRoute.AnnouncementsFeed
        ),
        HubServiceDestination(
            "Academic transcript", "بيان الدرجات",
            "Semester history and GPA calculator", "تفاصيل الفصول السابقة وحاسبة المعدل",
            Icons.Default.Description, CampusRoute.TranscriptView
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Services hub", "مركز الخدمات"),
                subtitle = bi("El Saleheya El Gadida University", "جامعة الصالحية الجديدة"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Back", "رجوع"),
                actions = {
                    GlassIconButton(
                        onClick = { appState.navigateTo(CampusRoute.GlobalSearch) },
                        icon = Icons.Default.Search,
                        contentDescription = bi("Search services", "البحث في الخدمات")
                    )
                }
            )
        }
    ) { innerPadding ->
        CampusStateScaffold(
            simulationMode = uiState.simulationMode,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            emptyTitle = bi("No services available", "لا توجد خدمات متاحة"),
            emptyDescription = bi("University services will appear here once configured.", "ستظهر الخدمات الجامعية هنا بمجرد تفعيلها."),
            onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) }
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    horizontal = CampusSpacing.screenHorizontal,
                    vertical = CampusSpacing.lg
                ),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.xl)
            ) {
                item(key = "hub_summary_metrics") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                    ) {
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.MyRequests) },
                            intensity = GlassIntensity.Hero,
                            accentGlow = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = bi("Active requests", "طلبات نشطة"),
                                style = MaterialTheme.typography.labelMedium,
                                color = GlassTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = activeRequestsCount.toString(),
                                style = GlassTypography.metricValue.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = bi("Student Affairs", "شؤون الطلاب"),
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassTheme.colors.textSecondary
                            )
                        }
                        GlassCard(
                            onClick = { appState.navigateTo(CampusRoute.MyBorrowedBooks) },
                            intensity = GlassIntensity.Hero,
                            accentGlow = CyanAccent,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = bi("Borrowed books", "كتب مستعارة"),
                                style = MaterialTheme.typography.labelMedium,
                                color = GlassTheme.colors.textSecondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = borrowedBooksCount.toString(),
                                style = GlassTypography.metricValue.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = bi("Central Library", "المكتبة المركزية"),
                                style = MaterialTheme.typography.bodySmall,
                                color = GlassTheme.colors.textSecondary
                            )
                        }
                    }
                }

                item(key = "hub_group_admin") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Administrative & support", "الخدمات الإدارية والدعم"),
                        subtitle = bi("Requests, helpdesk & university offices", "الطلبات والدعم الفني ومكاتب الجامعة"),
                        items = adminGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
                }

                item(key = "hub_group_academic") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Academic & schedule", "الأكاديميات والجدول"),
                        subtitle = bi("Timetable, rooms, exams, grades & registration", "الجدول والقاعات والامتحانات والدرجات والتسجيل"),
                        items = academicGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
                }

                item(key = "hub_group_campus") {
                    ServiceHubGroupCard(
                        sectionTitle = bi("Campus life & communication", "الحياة الجامعية والتواصل"),
                        subtitle = bi("Library, events, messages & official notices", "المكتبة والفعاليات والرسائل والإعلانات"),
                        items = campusLifeGroup,
                        onSelect = { appState.navigateTo(it) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ServiceHubGroupCard(
    sectionTitle: String,
    subtitle: String,
    items: List<HubServiceDestination>,
    onSelect: (CampusRoute) -> Unit
) {
    GlassContainer(
        title = sectionTitle,
        subtitle = subtitle,
        intensity = GlassIntensity.Regular
    ) {
        items.forEachIndexed { index, destination ->
            Surface(
                onClick = { onSelect(destination.route) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 56.dp),
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = CampusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                ) {
                    Surface(
                        modifier = Modifier.size(40.dp),
                        shape = GlassShapes.iconContainer,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bi(destination.titleEn, destination.titleAr),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = GlassTheme.colors.textPrimary
                        )
                        Text(
                            text = bi(destination.subtitleEn, destination.subtitleAr),
                            style = MaterialTheme.typography.bodySmall,
                            color = GlassTheme.colors.textSecondary
                        )
                    }
                    if (destination.badgeCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = destination.badgeCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = GlassTheme.colors.textSecondary
                    )
                }
            }
            if (index < items.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}
