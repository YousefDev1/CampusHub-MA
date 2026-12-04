package com.sgu.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.sgu.app.model.UserRole

/**
 * Typed navigation contract for SGU Mobile.
 * Student keeps the complete campus system; non-student roles use lightweight
 * KPI dashboards + simple CRUD management ([RoleManage]).
 */
sealed interface SguRoute {

    // ------------------------------------------------------------------------
    // Module A – Onboarding & Authentication
    // ------------------------------------------------------------------------
    data object Splash : SguRoute
    data object Onboarding : SguRoute
    data object Welcome : SguRoute
    data object Login : SguRoute
    data object UniversityIdLogin : SguRoute
    data object Register : SguRoute
    data object ForgotPassword : SguRoute
    data object OtpVerification : SguRoute
    data object ResetPassword : SguRoute
    data object RoleSelection : SguRoute
    data object AccountPending : SguRoute

    // ------------------------------------------------------------------------
    // Module B – Role Home Dashboards & Global Entry Points
    // ------------------------------------------------------------------------
    data object StudentHome : SguRoute
    data object InstructorHome : SguRoute
    data object AdminHome : SguRoute
    data object AdminDashboard : SguRoute
    data object StaffHome : SguRoute
    data object RoleManage : SguRoute
    data object GlobalSearch : SguRoute
    data object ServicesHub : SguRoute

    // ------------------------------------------------------------------------
    // Module C – Profile, Settings & Security
    // ------------------------------------------------------------------------
    data object Profile : SguRoute
    data object EditProfile : SguRoute
    data object AcademicProfile : SguRoute
    data object PersonalDossier : SguRoute
    data object AccountSettings : SguRoute
    data object NotificationSettings : SguRoute
    data object PrivacySettings : SguRoute
    data object SecuritySettings : SguRoute
    data object ActiveSessions : SguRoute
    data object LanguageAppearance : SguRoute
    data object HelpAbout : SguRoute

    // ------------------------------------------------------------------------
    // Module D – Student Courses, Assignments & Attendance
    // ------------------------------------------------------------------------
    data object CoursesList : SguRoute
    data class CourseDetail(val courseId: String) : SguRoute
    data class CourseMaterials(val courseId: String) : SguRoute
    data class CourseAssignments(val courseId: String) : SguRoute
    data class AssignmentDetail(val assignmentId: String) : SguRoute
    data object CourseRegistration : SguRoute
    data object AttendanceOverview : SguRoute

    // ------------------------------------------------------------------------
    // Module E – Student Grades & GPA
    // ------------------------------------------------------------------------
    data object GradesOverview : SguRoute
    data class CourseGradesDetail(val courseId: String) : SguRoute
    data object TranscriptView : SguRoute
    data object GpaCalculator : SguRoute
    data object InstructorFeedbackList : SguRoute

    // ------------------------------------------------------------------------
    // Module F – Timetable, Campus Directory & Exams
    // ------------------------------------------------------------------------
    data object Timetable : SguRoute
    data object RoomDirectory : SguRoute
    data class RoomDetail(val roomId: String) : SguRoute
    data object ExamsSchedule : SguRoute
    data class ExamDetail(val examId: String) : SguRoute
    data object ExamNotifications : SguRoute

    // ------------------------------------------------------------------------
    // Module G – Announcements & News
    // ------------------------------------------------------------------------
    data object AnnouncementsFeed : SguRoute
    data class AnnouncementDetail(val announcementId: String) : SguRoute
    data class CreateAnnouncement(val editAnnouncementId: String? = null) : SguRoute

    // ------------------------------------------------------------------------
    // Module H – Campus Events
    // ------------------------------------------------------------------------
    data object EventsList : SguRoute
    data class EventDetail(val eventId: String) : SguRoute
    data class EventTicket(val eventId: String) : SguRoute
    data class EventCheckIn(val eventId: String) : SguRoute
    data class EventFeedbackScreen(val eventId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module I – Messaging & Direct Chat
    // ------------------------------------------------------------------------
    data object ChatList : SguRoute
    data class ChatRoom(val conversationId: String) : SguRoute
    data object NewConversation : SguRoute
    data class SharedMedia(val conversationId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module J – University Services & Administrative Requests
    // ------------------------------------------------------------------------
    data object ServiceCatalog : SguRoute
    data class ServiceDetail(val serviceId: String) : SguRoute
    data class SubmitServiceRequest(val serviceId: String? = null) : SguRoute
    data object MyRequests : SguRoute
    data class RequestDetail(val requestId: String) : SguRoute
    data class StaffRequestReview(val requestId: String) : SguRoute
    data object DepartmentDirectory : SguRoute

    // ------------------------------------------------------------------------
    // Module K – Complaints & Campus IT Support
    // ------------------------------------------------------------------------
    data object SupportHome : SguRoute
    data object FaqList : SguRoute
    data object SupportTickets : SguRoute
    data class TicketDetail(val ticketId: String) : SguRoute
    data object CreateTicket : SguRoute
    data object ComplaintsList : SguRoute
    data object SubmitComplaint : SguRoute

    // ------------------------------------------------------------------------
    // Module L – Student Community, Groups & Clubs
    // ------------------------------------------------------------------------
    data object CommunityFeed : SguRoute
    data object CreatePost : SguRoute
    data class PostDetail(val postId: String) : SguRoute
    data object StudentGroups : SguRoute
    data class GroupDetail(val groupId: String) : SguRoute
    data object UniversityClubs : SguRoute
    data class ClubDetail(val clubId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module M – Campus Library
    // ------------------------------------------------------------------------
    data object LibraryCatalog : SguRoute
    data class BookDetail(val bookId: String) : SguRoute
    data object MyBorrowedBooks : SguRoute

    // ------------------------------------------------------------------------
    // Module N – Notifications Center
    // ------------------------------------------------------------------------
    data object NotificationsCenter : SguRoute
}

/**
 * Bottom navigation destination descriptor tailored per [UserRole].
 */
data class SguNavTab(
    val route: SguRoute,
    val labelEn: String,
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val showBadge: Boolean = false
) {
    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

/**
 * Returns the landing Home route for a given [UserRole].
 */
fun homeRouteForRole(role: UserRole): SguRoute = when (role) {
    UserRole.STUDENT -> SguRoute.StudentHome
    UserRole.TEACHING_ASSISTANT -> SguRoute.InstructorHome
    UserRole.ADMIN -> SguRoute.AdminDashboard
    UserRole.STAFF_STUDENT_AFFAIRS,
    UserRole.STAFF_ACADEMIC_AFFAIRS,
    UserRole.STAFF_DEPT_HEAD,
    UserRole.STAFF_SUPPORT -> SguRoute.StaffHome
}

/**
 * Student gets the full 5-tab navigation bar; non-student roles get a clean
 * 3-tab navigation bar (Manage CRUD, Home KPIs, Profile).
 */
fun bottomNavTabsForRole(role: UserRole): List<SguNavTab> = when (role) {
    UserRole.STUDENT -> listOf(
        SguNavTab(SguRoute.StudentHome, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        SguNavTab(SguRoute.CoursesList, "Academics", "الدراسة", Icons.Filled.School, Icons.Outlined.School),
        SguNavTab(SguRoute.ServicesHub, "Services", "الخدمات", Icons.Filled.Tune, Icons.Outlined.Tune),
        SguNavTab(SguRoute.CommunityFeed, "Community", "المجتمع", Icons.Filled.Groups, Icons.Outlined.Groups),
        SguNavTab(SguRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    else -> listOf(
        SguNavTab(SguRoute.RoleManage, "Manage", "الإدارة", Icons.Filled.Tune, Icons.Outlined.Tune),
        SguNavTab(homeRouteForRole(role), "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        SguNavTab(SguRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
}

/**
 * Fine-grained action-level RBAC permissions enforced by [SguAppState.requirePermission]
 * before any privileged server mutation is dispatched.
 */
enum class SguPermission {
    MANAGE_GRADES,
    APPROVE_GRADES,
    PUBLISH_GRADES,
    MANAGE_ATTENDANCE,
    POST_OFFICIAL_ANNOUNCEMENTS,
    CHECK_IN_EVENTS,
    MANAGE_STAFF_REQUESTS,
    MANAGE_COMPLAINTS,
    MANAGE_SUPPORT_TICKETS,
    ADMIN_GOVERNANCE,
    ADMIN_AUDIT_LOGS,
}

object SguRbac {

    fun canAccessRoute(role: UserRole, route: SguRoute): Boolean = when (route) {
        // Public / Auth routes
        SguRoute.Splash,
        SguRoute.Onboarding,
        SguRoute.Welcome,
        SguRoute.Login,
        SguRoute.UniversityIdLogin,
        SguRoute.Register,
        SguRoute.ForgotPassword,
        SguRoute.OtpVerification,
        SguRoute.ResetPassword,
        SguRoute.RoleSelection,
        SguRoute.AccountPending -> true

        // Role-specific Home screens
        SguRoute.StudentHome -> role == UserRole.STUDENT || role == UserRole.ADMIN
        SguRoute.AcademicProfile, SguRoute.PersonalDossier -> role == UserRole.STUDENT
        SguRoute.InstructorHome -> role == UserRole.TEACHING_ASSISTANT || role == UserRole.STAFF_DEPT_HEAD || role == UserRole.ADMIN
        SguRoute.StaffHome -> role.isStaff || role == UserRole.ADMIN
        SguRoute.AdminHome, SguRoute.AdminDashboard -> role == UserRole.ADMIN
        SguRoute.RoleManage -> role != UserRole.STUDENT

        // Official Announcement Authoring
        is SguRoute.CreateAnnouncement -> role.canPostOfficialAnnouncements

        // Event Organizer Check-In
        is SguRoute.EventCheckIn ->
            role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.ADMIN

        // Staff Request Review
        is SguRoute.StaffRequestReview -> role.isStaff || role == UserRole.ADMIN

        // Shared Campus Screens
        else -> true
    }

    fun canPerform(role: UserRole, permission: SguPermission): Boolean = when (permission) {
        SguPermission.MANAGE_GRADES -> role.canManageGrades
        SguPermission.APPROVE_GRADES -> role.canApproveGrades
        SguPermission.PUBLISH_GRADES -> role.canPublishGrades
        SguPermission.MANAGE_ATTENDANCE -> role.canManageGrades
        SguPermission.POST_OFFICIAL_ANNOUNCEMENTS -> role.canPostOfficialAnnouncements
        SguPermission.CHECK_IN_EVENTS ->
            role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.ADMIN
        SguPermission.MANAGE_STAFF_REQUESTS -> role.isStaff || role == UserRole.ADMIN
        SguPermission.MANAGE_COMPLAINTS -> role == UserRole.STAFF_STUDENT_AFFAIRS || role == UserRole.ADMIN
        SguPermission.MANAGE_SUPPORT_TICKETS -> role == UserRole.STAFF_SUPPORT || role == UserRole.ADMIN
        SguPermission.ADMIN_GOVERNANCE -> role == UserRole.ADMIN
        SguPermission.ADMIN_AUDIT_LOGS -> role == UserRole.ADMIN
    }

    fun isAuthRoute(route: SguRoute): Boolean = when (route) {
        SguRoute.Splash,
        SguRoute.Onboarding,
        SguRoute.Welcome,
        SguRoute.Login,
        SguRoute.UniversityIdLogin,
        SguRoute.Register,
        SguRoute.ForgotPassword,
        SguRoute.OtpVerification,
        SguRoute.ResetPassword,
        SguRoute.RoleSelection,
        SguRoute.AccountPending -> true
        else -> false
    }
}
