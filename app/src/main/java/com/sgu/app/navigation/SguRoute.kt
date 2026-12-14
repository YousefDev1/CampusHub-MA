package com.sgu.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.graphics.vector.ImageVector
import com.sgu.app.core.model.UserRole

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
    data object InstructorAttendance : SguRoute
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

    // ------------------------------------------------------------------------
    // Module H – Campus Events
    // ------------------------------------------------------------------------
    data object EventsList : SguRoute
    data class EventDetail(val eventId: String) : SguRoute
    data class EventTicket(val eventId: String) : SguRoute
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
    // Module L – Student Community
    // ------------------------------------------------------------------------
    data object CommunityFeed : SguRoute
    data object CreatePost : SguRoute
    data class PostDetail(val postId: String) : SguRoute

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

    // ------------------------------------------------------------------------
    // Module O – Tuition & Finance
    // ------------------------------------------------------------------------
    data object FinanceHub : SguRoute
    data object FinanceTransactions : SguRoute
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
    UserRole.STAFF_SUPPORT,
    UserRole.STAFF_FINANCE,
    UserRole.STAFF_GENERAL -> SguRoute.StaffHome
}

/**
 * Student gets the full 5-tab navigation bar; non-student roles get a clean
 * 3-tab navigation bar (View-Only Workspace, Home KPIs, Profile).
 */
fun bottomNavTabsForRole(role: UserRole): List<SguNavTab> = when (role) {
    UserRole.STUDENT -> listOf(
        SguNavTab(SguRoute.StudentHome, "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home, showBadge = true),
        SguNavTab(SguRoute.CoursesList, "Academics", "الدراسة", Icons.Filled.School, Icons.Outlined.School),
        SguNavTab(SguRoute.ServicesHub, "Services", "الخدمات", Icons.Filled.Tune, Icons.Outlined.Tune, showBadge = true),
        SguNavTab(SguRoute.CommunityFeed, "Community", "المجتمع", Icons.Filled.Groups, Icons.Outlined.Groups),
        SguNavTab(SguRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
    else -> listOf(
        SguNavTab(SguRoute.RoleManage, "Workspace", "الإدارة", Icons.Filled.Tune, Icons.Outlined.Tune),
        SguNavTab(homeRouteForRole(role), "Home", "الرئيسية", Icons.Filled.Home, Icons.Outlined.Home),
        SguNavTab(SguRoute.Profile, "Profile", "حسابي", Icons.Filled.Person, Icons.Outlined.Person)
    )
}

/**
 * Fine-grained action-level RBAC permissions enforced before privileged mutations.
 */
enum class SguPermission {
    MANAGE_ATTENDANCE,
    MANAGE_PERSONAL_FINANCE,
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

        // Personal account, messaging & campus read-only info (all roles)
        SguRoute.Profile,
        SguRoute.EditProfile,
        SguRoute.AccountSettings,
        SguRoute.NotificationSettings,
        SguRoute.PrivacySettings,
        SguRoute.SecuritySettings,
        SguRoute.ActiveSessions,
        SguRoute.LanguageAppearance,
        SguRoute.HelpAbout,
        SguRoute.NotificationsCenter,
        SguRoute.ChatList,
        is SguRoute.ChatRoom,
        SguRoute.NewConversation,
        is SguRoute.SharedMedia,
        SguRoute.GlobalSearch,
        SguRoute.AnnouncementsFeed,
        is SguRoute.AnnouncementDetail,
        SguRoute.RoomDirectory,
        is SguRoute.RoomDetail,
        SguRoute.DepartmentDirectory,
        SguRoute.EventsList,
        is SguRoute.EventDetail,
        SguRoute.LibraryCatalog,
        is SguRoute.BookDetail -> true

        // Student-only routes
        SguRoute.StudentHome,
        SguRoute.ServicesHub,
        SguRoute.AcademicProfile,
        SguRoute.PersonalDossier,
        is SguRoute.CourseMaterials,
        is SguRoute.CourseAssignments,
        is SguRoute.AssignmentDetail,
        SguRoute.CourseRegistration,
        SguRoute.AttendanceOverview,
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail,
        SguRoute.TranscriptView,
        SguRoute.GpaCalculator,
        SguRoute.InstructorFeedbackList,
        SguRoute.ExamsSchedule,
        is SguRoute.ExamDetail,
        SguRoute.ExamNotifications,
        is SguRoute.EventTicket,
        is SguRoute.EventFeedbackScreen,
        SguRoute.ServiceCatalog,
        is SguRoute.ServiceDetail,
        is SguRoute.SubmitServiceRequest,
        SguRoute.SupportHome,
        SguRoute.FaqList,
        SguRoute.CreateTicket,
        SguRoute.SubmitComplaint,
        SguRoute.CommunityFeed,
        SguRoute.CreatePost,
        is SguRoute.PostDetail,
        SguRoute.MyBorrowedBooks -> role == UserRole.STUDENT

        // Finance (Student owns personal finance; Finance Officer / Admin view-only)
        SguRoute.FinanceHub,
        SguRoute.FinanceTransactions ->
            role == UserRole.STUDENT || role == UserRole.STAFF_FINANCE || role == UserRole.ADMIN

        // Academic courses & timetable (Student + Academic roles)
        SguRoute.CoursesList,
        is SguRoute.CourseDetail,
        SguRoute.Timetable ->
            role == UserRole.STUDENT ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.STAFF_DEPT_HEAD ||
                role == UserRole.STAFF_ACADEMIC_AFFAIRS ||
                role == UserRole.ADMIN

        // Instructor Attendance & Excuse Review (TA/Instructor only)
        SguRoute.InstructorAttendance -> role == UserRole.TEACHING_ASSISTANT

        // Role-specific dashboards & View-Only operational workspaces
        SguRoute.InstructorHome -> role == UserRole.TEACHING_ASSISTANT
        SguRoute.StaffHome -> role.isStaff
        SguRoute.AdminHome, SguRoute.AdminDashboard -> role == UserRole.ADMIN
        SguRoute.RoleManage -> role != UserRole.STUDENT

        // Shared Request / Support / Complaint views (Student creates; Staff/Admin View-Only)
        SguRoute.MyRequests,
        is SguRoute.RequestDetail -> role == UserRole.STUDENT || role.isStaff || role == UserRole.ADMIN
        SguRoute.SupportTickets,
        is SguRoute.TicketDetail ->
            role == UserRole.STUDENT ||
                role == UserRole.STAFF_SUPPORT ||
                role == UserRole.STAFF_GENERAL ||
                role == UserRole.ADMIN
        SguRoute.ComplaintsList ->
            role == UserRole.STUDENT ||
                role == UserRole.STAFF_STUDENT_AFFAIRS ||
                role == UserRole.STAFF_SUPPORT ||
                role == UserRole.STAFF_GENERAL ||
                role == UserRole.ADMIN
    }

    fun canPerform(role: UserRole, permission: SguPermission): Boolean = when (permission) {
        SguPermission.MANAGE_ATTENDANCE -> role == UserRole.TEACHING_ASSISTANT
        SguPermission.MANAGE_PERSONAL_FINANCE -> role == UserRole.STUDENT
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
