package com.sgu.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Grade
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.sgu.app.model.UserRole

/**
 * Typed navigation contract covering Modules A–P of SGU.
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
    data object StaffHome : CampusRoute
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
    // Module D – Courses, Assignments & Attendance
    // ------------------------------------------------------------------------
    data object CoursesList : CampusRoute
    data class CourseDetail(val courseId: String) : CampusRoute
    data class CourseMaterials(val courseId: String) : CampusRoute
    data class CourseAssignments(val courseId: String) : CampusRoute
    data class AssignmentDetail(val assignmentId: String) : CampusRoute
    data class CourseRoster(val courseId: String) : CampusRoute
    data object CourseRegistration : CampusRoute
    data object AttendanceOverview : CampusRoute
    data class MarkAttendance(val courseId: String) : CampusRoute
    data class InstructorAssignmentsMaterials(val courseId: String? = null) : CampusRoute

    // ------------------------------------------------------------------------
    // Module E – Grades, GPA & Approval Workflow
    // ------------------------------------------------------------------------
    data object GradesOverview : CampusRoute
    data class CourseGradesDetail(val courseId: String) : CampusRoute
    data object TranscriptView : CampusRoute
    data object GpaCalculator : CampusRoute
    data object InstructorFeedbackList : CampusRoute
    data object GradeManagement : CampusRoute
    data class GradeEntry(val courseId: String) : CampusRoute
    data object GradeApprovalQueue : CampusRoute
    data object GradePublishing : CampusRoute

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

    // ------------------------------------------------------------------------
    // Module O – Staff Operational Desks
    // ------------------------------------------------------------------------
    data object StudentAffairsDashboard : CampusRoute
    data object AcademicAffairsDashboard : CampusRoute
    data object DeptHeadDashboard : CampusRoute
    data object SupportAgentDashboard : CampusRoute
    data class StaffRequestReview(val requestId: String) : CampusRoute

    // ------------------------------------------------------------------------
    // Module P – System Administration & Governance
    // ------------------------------------------------------------------------
    data object AdminDashboard : CampusRoute
    data object UserManagement : CampusRoute
    data class UserDetailAdmin(val userId: String) : CampusRoute
    data object FacultyManagement : CampusRoute
    data object DepartmentManagement : CampusRoute
    data object CourseManagementAdmin : CampusRoute
    data object EnrollmentManagement : CampusRoute
    data object RolesPermissions : CampusRoute
    data object SystemAnalytics : CampusRoute
    data object AuditLogs : CampusRoute
    data object SystemSettings : CampusRoute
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
    UserRole.STAFF_STUDENT_AFFAIRS -> CampusRoute.StudentAffairsDashboard
    UserRole.STAFF_ACADEMIC_AFFAIRS -> CampusRoute.AcademicAffairsDashboard
    UserRole.STAFF_DEPT_HEAD -> CampusRoute.DeptHeadDashboard
    UserRole.STAFF_SUPPORT -> CampusRoute.SupportAgentDashboard
}

/**
 * Returns role-specific top-level bottom navigation tabs (5 items, Home always centered at index 2).
 */
fun bottomNavTabsForRole(role: UserRole): List<CampusNavTab> = when (role) {
    UserRole.STUDENT -> listOf(
        CampusNavTab(CampusRoute.CoursesList, "Academics", "الأكاديميات", Icons.Filled.School, Icons.Outlined.School),
        CampusNavTab(CampusRoute.CommunityFeed, "Community", "المجتمع", Icons.Filled.Groups, Icons.Outlined.Groups),
        CampusNavTab(CampusRoute.StudentHome, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.NotificationsCenter, "Notifications", "الإشعارات", Icons.Filled.Notifications, Icons.Outlined.Notifications, showBadge = true),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.TEACHING_ASSISTANT -> listOf(
        CampusNavTab(CampusRoute.CoursesList, "Courses", "المقررات", Icons.Filled.School, Icons.Outlined.School),
        CampusNavTab(CampusRoute.GradeManagement, "Grades", "الدرجات", Icons.Filled.Grade, Icons.Outlined.Grade),
        CampusNavTab(CampusRoute.InstructorHome, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.ChatList, "Messages", "الرسائل", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline, showBadge = true),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.ADMIN -> listOf(
        CampusNavTab(CampusRoute.UserManagement, "Users", "المستخدمون", Icons.Filled.ManageAccounts, Icons.Outlined.ManageAccounts),
        CampusNavTab(CampusRoute.FacultyManagement, "Faculties", "الكليات", Icons.Filled.AccountBalance, Icons.Outlined.AccountBalance),
        CampusNavTab(CampusRoute.AdminDashboard, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.AuditLogs, "Audit", "السجلات", Icons.Filled.History, Icons.Outlined.History),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.STAFF_STUDENT_AFFAIRS -> listOf(
        CampusNavTab(CampusRoute.MyRequests, "Requests", "الطلبات", Icons.AutoMirrored.Filled.Assignment, Icons.AutoMirrored.Outlined.Assignment, showBadge = true),
        CampusNavTab(CampusRoute.AnnouncementsFeed, "Notices", "الإعلانات", Icons.Filled.Campaign, Icons.Outlined.Campaign),
        CampusNavTab(CampusRoute.StudentAffairsDashboard, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.ChatList, "Messages", "الرسائل", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.STAFF_ACADEMIC_AFFAIRS -> listOf(
        CampusNavTab(CampusRoute.GradePublishing, "Publish", "النشر", Icons.Filled.Grade, Icons.Outlined.Grade, showBadge = true),
        CampusNavTab(CampusRoute.AnnouncementsFeed, "Notices", "الإعلانات", Icons.Filled.Campaign, Icons.Outlined.Campaign),
        CampusNavTab(CampusRoute.AcademicAffairsDashboard, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.MyRequests, "Requests", "الطلبات", Icons.AutoMirrored.Filled.Assignment, Icons.AutoMirrored.Outlined.Assignment),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.STAFF_DEPT_HEAD -> listOf(
        CampusNavTab(CampusRoute.GradeApprovalQueue, "Approvals", "الاعتماد", Icons.Filled.Grade, Icons.Outlined.Grade, showBadge = true),
        CampusNavTab(CampusRoute.CoursesList, "Courses", "المقررات", Icons.Filled.School, Icons.Outlined.School),
        CampusNavTab(CampusRoute.DeptHeadDashboard, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.AnnouncementsFeed, "Notices", "الإعلانات", Icons.Filled.Campaign, Icons.Outlined.Campaign),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    UserRole.STAFF_SUPPORT -> listOf(
        CampusNavTab(CampusRoute.SupportTickets, "Tickets", "التذاكر", Icons.AutoMirrored.Filled.Assignment, Icons.AutoMirrored.Outlined.Assignment, showBadge = true),
        CampusNavTab(CampusRoute.AnnouncementsFeed, "Notices", "الإعلانات", Icons.Filled.Campaign, Icons.Outlined.Campaign),
        CampusNavTab(CampusRoute.SupportAgentDashboard, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        CampusNavTab(CampusRoute.ChatList, "Messages", "الرسائل", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
        CampusNavTab(CampusRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
}

/**
 * Strict Role-Based Access Control (RBAC) guard for every [CampusRoute].
 */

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
        CampusRoute.AdminHome -> role == UserRole.ADMIN

        // Instructor & Academic Management
        is CampusRoute.CourseRoster,
        is CampusRoute.MarkAttendance,
        is CampusRoute.InstructorAssignmentsMaterials,
        CampusRoute.GradeManagement,
        is CampusRoute.GradeEntry -> role.canManageGrades

        CampusRoute.GradeApprovalQueue -> role.canApproveGrades
        CampusRoute.GradePublishing -> role.canPublishGrades

        // Official Announcement Authoring
        is CampusRoute.CreateAnnouncement -> role.canPostOfficialAnnouncements

        // Event Organizer Check-In
        is CampusRoute.EventCheckIn ->
            role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.ADMIN

        // Staff Operational Dashboards (Module O)
        CampusRoute.StudentAffairsDashboard -> role == UserRole.STAFF_STUDENT_AFFAIRS || role == UserRole.ADMIN
        CampusRoute.AcademicAffairsDashboard -> role == UserRole.STAFF_ACADEMIC_AFFAIRS || role == UserRole.ADMIN
        CampusRoute.DeptHeadDashboard -> role == UserRole.STAFF_DEPT_HEAD || role == UserRole.ADMIN
        CampusRoute.SupportAgentDashboard -> role == UserRole.STAFF_SUPPORT || role == UserRole.ADMIN
        is CampusRoute.StaffRequestReview -> role.isStaff || role == UserRole.ADMIN

        // System Administration & Governance (Module P) – Admin ONLY
        CampusRoute.AdminDashboard,
        CampusRoute.UserManagement,
        is CampusRoute.UserDetailAdmin,
        CampusRoute.FacultyManagement,
        CampusRoute.DepartmentManagement,
        CampusRoute.CourseManagementAdmin,
        CampusRoute.EnrollmentManagement,
        CampusRoute.RolesPermissions,
        CampusRoute.SystemAnalytics,
        CampusRoute.AuditLogs,
        CampusRoute.SystemSettings -> role == UserRole.ADMIN

        // Shared Campus Screens (Modules B–N)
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
