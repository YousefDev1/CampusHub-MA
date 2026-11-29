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
sealed interface CampusRoute {

    // ------------------------------------------------------------------------
    // Module A – Onboarding & Authentication
    // ------------------------------------------------------------------------
    data object Splash : CampusRoute
    data object Onboarding : CampusRoute
    data object Welcome : CampusRoute
    data object Login : CampusRoute
    data object UniversityIdLogin : CampusRoute
    data object Register : CampusRoute
    data object ForgotPassword : CampusRoute
    data object OtpVerification : CampusRoute
    data object ResetPassword : CampusRoute
    data object RoleSelection : CampusRoute
    data object AccountPending : CampusRoute

    // ------------------------------------------------------------------------
    // Module B – Role Home Dashboards & Global Entry Points
    // ------------------------------------------------------------------------
    data object StudentHome : CampusRoute
    data object InstructorHome : CampusRoute
    data object AdminHome : CampusRoute
    data object AdminDashboard : CampusRoute
    data object StaffHome : CampusRoute
    data object RoleManage : CampusRoute
    data object GlobalSearch : CampusRoute
    data object ServicesHub : CampusRoute

    // ------------------------------------------------------------------------
    // Module C – Profile, Settings & Security
    // ------------------------------------------------------------------------
    data object Profile : CampusRoute
    data object EditProfile : CampusRoute
    data object AcademicProfile : CampusRoute
    data object PersonalDossier : CampusRoute
    data object AccountSettings : CampusRoute
    data object NotificationSettings : CampusRoute
    data object PrivacySettings : CampusRoute
    data object SecuritySettings : CampusRoute
    data object ActiveSessions : CampusRoute
    data object LanguageAppearance : CampusRoute
    data object HelpAbout : CampusRoute

    // ------------------------------------------------------------------------
    // Module D – Student Courses, Assignments & Attendance
    // ------------------------------------------------------------------------
    data object CoursesList : CampusRoute
    data class CourseDetail(val courseId: String) : CampusRoute
    data class CourseMaterials(val courseId: String) : CampusRoute
    data class CourseAssignments(val courseId: String) : CampusRoute
    data class AssignmentDetail(val assignmentId: String) : CampusRoute
    data object CourseRegistration : CampusRoute
    data object AttendanceOverview : CampusRoute

    // ------------------------------------------------------------------------
    // Module E – Student Grades & GPA
    // ------------------------------------------------------------------------
    data object GradesOverview : CampusRoute
    data class CourseGradesDetail(val courseId: String) : CampusRoute
    data object TranscriptView : CampusRoute
    data object GpaCalculator : CampusRoute
    data object InstructorFeedbackList : CampusRoute

    // ------------------------------------------------------------------------
    // Module F – Timetable, Campus Directory & Exams
    // ------------------------------------------------------------------------
    data object Timetable : CampusRoute
    data object RoomDirectory : CampusRoute
    data class RoomDetail(val roomId: String) : CampusRoute
    data object ExamsSchedule : CampusRoute
    data class ExamDetail(val examId: String) : CampusRoute
    data object ExamNotifications : CampusRoute

    // ------------------------------------------------------------------------
    // Module G – Announcements & News
    // ------------------------------------------------------------------------
    data object AnnouncementsFeed : CampusRoute
    data class AnnouncementDetail(val announcementId: String) : CampusRoute
    data class CreateAnnouncement(val editAnnouncementId: String? = null) : CampusRoute

    // ------------------------------------------------------------------------
    // Module H – Campus Events
    // ------------------------------------------------------------------------
    data object EventsList : CampusRoute
    data class EventDetail(val eventId: String) : CampusRoute
    data class EventTicket(val eventId: String) : CampusRoute
    data class EventCheckIn(val eventId: String) : CampusRoute
    data class EventFeedbackScreen(val eventId: String) : CampusRoute

    // ------------------------------------------------------------------------
    // Module I – Messaging & Direct Chat
    // ------------------------------------------------------------------------
    data object ChatList : CampusRoute
    data class ChatRoom(val conversationId: String) : CampusRoute
    data object NewConversation : CampusRoute
    data class SharedMedia(val conversationId: String) : CampusRoute

    // ------------------------------------------------------------------------
    // Module J – University Services & Administrative Requests
    // ------------------------------------------------------------------------
    data object ServiceCatalog : CampusRoute
    data class ServiceDetail(val serviceId: String) : CampusRoute
    data class SubmitServiceRequest(val serviceId: String? = null) : CampusRoute
    data object MyRequests : CampusRoute
    data class RequestDetail(val requestId: String) : CampusRoute
    data class StaffRequestReview(val requestId: String) : CampusRoute
    data object DepartmentDirectory : CampusRoute

    // ------------------------------------------------------------------------
    // Module K – Complaints & Campus IT Support
    // ------------------------------------------------------------------------
    data object SupportHome : CampusRoute
    data object FaqList : CampusRoute
    data object SupportTickets : CampusRoute
    data class TicketDetail(val ticketId: String) : CampusRoute
    data object CreateTicket : CampusRoute
    data object ComplaintsList : CampusRoute
    data object SubmitComplaint : CampusRoute

    // ------------------------------------------------------------------------
    // Module L – Student Community, Groups & Clubs
    // ------------------------------------------------------------------------
    data object CommunityFeed : CampusRoute
    data object CreatePost : CampusRoute
    data class PostDetail(val postId: String) : CampusRoute
    data object StudentGroups : CampusRoute
    data class GroupDetail(val groupId: String) : CampusRoute
    data object UniversityClubs : CampusRoute
    data class ClubDetail(val clubId: String) : CampusRoute

    // ------------------------------------------------------------------------
    // Module M – Campus Library
    // ------------------------------------------------------------------------
    data object LibraryCatalog : CampusRoute
    data class BookDetail(val bookId: String) : CampusRoute
    data object MyBorrowedBooks : CampusRoute

    // ------------------------------------------------------------------------
    // Module N – Notifications Center
    // ------------------------------------------------------------------------
    data object NotificationsCenter : CampusRoute
}

/**
 * Bottom navigation destination descriptor tailored per [UserRole].
 */
data class CampusNavTab(
    val route: CampusRoute,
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
fun homeRouteForRole(role: UserRole): CampusRoute = when (role) {
    UserRole.STUDENT -> CampusRoute.StudentHome
    UserRole.TEACHING_ASSISTANT -> CampusRoute.InstructorHome
    UserRole.ADMIN -> CampusRoute.AdminDashboard
    UserRole.STAFF_STUDENT_AFFAIRS,
    UserRole.STAFF_ACADEMIC_AFFAIRS,
    UserRole.STAFF_DEPT_HEAD,
    UserRole.STAFF_SUPPORT -> CampusRoute.StaffHome
}

/**
 * Student gets the full 5-tab navigation bar; non-student roles get a clean
 * 3-tab navigation bar (Manage CRUD, Home KPIs, Profile).
 */
fun bottomNavTabsForRole(role: UserRole): List<CampusNavTab> = when (role) {
    UserRole.STUDENT -> listOf(
        CampusNavTab(CampusRoute.CoursesList, "Academics", "الأكاديميات", Icons.Filled.School, Icons.Outlined.School),
        CampusNavTab(CampusRoute.CommunityFeed, "Community", "المجتمع", Icons.Filled.Groups, Icons.Outlined.Groups),
        CampusNavTab(CampusRoute.StudentHome, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.NotificationsCenter, "Notifications", "الإشعارات", Icons.Filled.Notifications, Icons.Outlined.Notifications, showBadge = true),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    else -> listOf(
        CampusNavTab(CampusRoute.RoleManage, "Manage", "الإدارة", Icons.Filled.Tune, Icons.Outlined.Tune),
        CampusNavTab(homeRouteForRole(role), "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
}

/**
 * Fine-grained action-level RBAC permissions enforced by [CampusAppState.requirePermission]
 * before any privileged server mutation is dispatched.
 */
enum class CampusPermission {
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

object CampusRbac {

    fun canAccessRoute(role: UserRole, route: CampusRoute): Boolean = when (route) {
        // Public / Auth routes
        CampusRoute.Splash,
        CampusRoute.Onboarding,
        CampusRoute.Welcome,
        CampusRoute.Login,
        CampusRoute.UniversityIdLogin,
        CampusRoute.Register,
        CampusRoute.ForgotPassword,
        CampusRoute.OtpVerification,
        CampusRoute.ResetPassword,
        CampusRoute.RoleSelection,
        CampusRoute.AccountPending -> true

        // Role-specific Home screens
        CampusRoute.StudentHome -> role == UserRole.STUDENT || role == UserRole.ADMIN
        CampusRoute.AcademicProfile, CampusRoute.PersonalDossier -> role == UserRole.STUDENT
        CampusRoute.InstructorHome -> role == UserRole.TEACHING_ASSISTANT || role == UserRole.STAFF_DEPT_HEAD || role == UserRole.ADMIN
        CampusRoute.StaffHome -> role.isStaff || role == UserRole.ADMIN
        CampusRoute.AdminHome, CampusRoute.AdminDashboard -> role == UserRole.ADMIN
        CampusRoute.RoleManage -> role != UserRole.STUDENT

        // Official Announcement Authoring
        is CampusRoute.CreateAnnouncement -> role.canPostOfficialAnnouncements

        // Event Organizer Check-In
        is CampusRoute.EventCheckIn ->
            role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.ADMIN

        // Staff Request Review
        is CampusRoute.StaffRequestReview -> role.isStaff || role == UserRole.ADMIN

        // Shared Campus Screens
        else -> true
    }

    fun canPerform(role: UserRole, permission: CampusPermission): Boolean = when (permission) {
        CampusPermission.MANAGE_GRADES -> role.canManageGrades
        CampusPermission.APPROVE_GRADES -> role.canApproveGrades
        CampusPermission.PUBLISH_GRADES -> role.canPublishGrades
        CampusPermission.MANAGE_ATTENDANCE -> role.canManageGrades
        CampusPermission.POST_OFFICIAL_ANNOUNCEMENTS -> role.canPostOfficialAnnouncements
        CampusPermission.CHECK_IN_EVENTS ->
            role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.ADMIN
        CampusPermission.MANAGE_STAFF_REQUESTS -> role.isStaff || role == UserRole.ADMIN
        CampusPermission.MANAGE_COMPLAINTS -> role == UserRole.STAFF_STUDENT_AFFAIRS || role == UserRole.ADMIN
        CampusPermission.MANAGE_SUPPORT_TICKETS -> role == UserRole.STAFF_SUPPORT || role == UserRole.ADMIN
        CampusPermission.ADMIN_GOVERNANCE -> role == UserRole.ADMIN
        CampusPermission.ADMIN_AUDIT_LOGS -> role == UserRole.ADMIN
    }

    fun isAuthRoute(route: CampusRoute): Boolean = when (route) {
        CampusRoute.Splash,
        CampusRoute.Onboarding,
        CampusRoute.Welcome,
        CampusRoute.Login,
        CampusRoute.UniversityIdLogin,
        CampusRoute.Register,
        CampusRoute.ForgotPassword,
        CampusRoute.OtpVerification,
        CampusRoute.ResetPassword,
        CampusRoute.RoleSelection,
        CampusRoute.AccountPending -> true
        else -> false
    }
}
