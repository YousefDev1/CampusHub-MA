package com.sgu.app.ui.components.inputs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import com.sgu.app.model.UserRole
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.ui.components.surfaces.SguCard
import com.sgu.app.ui.theme.SguSurfaceTone
import com.sgu.app.ui.theme.SguSurfaceTheme

private data class QuickDestination(
    val route: SguRoute,
    val titleEn: String,
    val titleAr: String,
    val keywords: String,
)

private val ALL_QUICK_DESTINATIONS = listOf(
    QuickDestination(SguRoute.Timetable, "Class Timetable", "الجدول الدراسي", "schedule timetable classes lectures جدول محاضرات"),
    QuickDestination(SguRoute.GradesOverview, "Grades & Transcript", "الدرجات والسجل الأكاديمي", "grades gpa results transcript record درجات معدل سجل أكاديمي بيان درجات"),
    QuickDestination(SguRoute.CoursesList, "My Courses", "مقرراتي", "courses subjects مقررات مواد"),
    QuickDestination(SguRoute.CourseRegistration, "Course Registration", "تسجيل المقررات", "register enroll drop تسجيل حذف إضافة"),
    QuickDestination(SguRoute.ExamsSchedule, "Exam Schedule", "جدول الامتحانات", "exams finals midterms امتحانات"),
    QuickDestination(SguRoute.AttendanceOverview, "Attendance", "الحضور والغياب", "attendance absence excuse حضور غياب عذر"),
    QuickDestination(SguRoute.ServicesHub, "Services & Requests", "الخدمات والطلبات", "services hub requests خدمات طلبات"),
    QuickDestination(SguRoute.ServiceCatalog, "University Services", "الخدمات الجامعية", "services certificates requests خدمات شهادة طلب"),
    QuickDestination(SguRoute.MyRequests, "My Requests", "طلباتي", "requests tracking status طلبات متابعة"),
    QuickDestination(SguRoute.ComplaintsList, "Complaints", "الشكاوى", "complaints report شكاوى"),
    QuickDestination(SguRoute.SupportHome, "IT Support & FAQ", "الدعم الفني والأسئلة", "support help ticket faq دعم تذكرة مساعدة"),
    QuickDestination(SguRoute.LibraryCatalog, "Campus Library", "المكتبة الجامعية", "library books borrow مكتبة كتب استعارة"),
    QuickDestination(SguRoute.EventsList, "Campus Events", "الفعاليات", "events rsvp فعاليات"),
    QuickDestination(SguRoute.AnnouncementsFeed, "Announcements", "الإعلانات", "announcements news إعلانات أخبار"),
    QuickDestination(SguRoute.ChatList, "Messages & Chat", "المحادثات", "chat messages inbox محادثات رسائل"),
    QuickDestination(SguRoute.PersonalDossier, "Personal Dossier", "الملف الشخصي والتربية العسكرية", "dossier military national id تربية عسكرية ملف"),
    QuickDestination(SguRoute.SecuritySettings, "Password & 2FA", "كلمة المرور والأمان", "password security 2fa أمان كلمة مرور"),
    QuickDestination(SguRoute.PrivacySettings, "Privacy Settings", "إعدادات الخصوصية", "privacy خصوصية"),
    QuickDestination(SguRoute.NotificationSettings, "Notification Preferences", "تفضيلات الإشعارات", "notifications alerts إشعارات"),
    QuickDestination(SguRoute.LanguageAppearance, "Language & Theme", "اللغة والمظهر", "language arabic english dark theme لغة مظهر"),
)

@Composable
fun QuickRouteSearchBar(
    role: UserRole,
    isArabic: Boolean,
    onNavigate: (SguRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val surface = SguSurfaceTheme.colors
    val accessible = remember(role) {
        ALL_QUICK_DESTINATIONS.filter { SguRbac.canAccessRoute(role, it.route) }
    }
    val matches = remember(query, accessible) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else accessible.filter {
            it.titleEn.lowercase().contains(q) ||
                it.titleAr.contains(q) ||
                it.keywords.lowercase().contains(q)
        }.take(5)
    }

    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val fieldFill = if (isDark) Color(0xFF141C2E) else Color.White
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            shape = MaterialTheme.shapes.extraLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
                errorBorderColor = Color.Transparent,
                focusedContainerColor = fieldFill,
                unfocusedContainerColor = fieldFill
            ),
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = null)
                    }
                }
            },
            placeholder = {
                Text(
                    if (isArabic) "ابحث عن أي خدمة أو شاشة (الجدول، الدرجات، المصروفات...)"
                    else "Search any screen or service (Grades, Timetable, Fees...)"
                )
            },
        )
        if (matches.isNotEmpty()) {
            SguCard(modifier = Modifier.fillMaxWidth(), tone = SguSurfaceTone.Regular) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    matches.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    query = ""
                                    onNavigate(item.route)
                                }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (isArabic) item.titleAr else item.titleEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = surface.textPrimary,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = surface.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (idx < matches.lastIndex) {
                            HorizontalDivider(color = surface.borderSubtle)
                        }
                    }
                }
            }
        }
    }
}
