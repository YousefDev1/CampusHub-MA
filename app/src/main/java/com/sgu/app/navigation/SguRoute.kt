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

    // ------------------------------------------------------------------------
    // Module C – Profile, Settings & Security
    // ------------------------------------------------------------------------
    data object Profile : SguRoute
    data object EditProfile : SguRoute
    data object AccountSettings : SguRoute
    data object PrivacySettings : SguRoute
    data object SecuritySettings : SguRoute
    data object ActiveSessions : SguRoute
    data object LanguageAppearance : SguRoute

    // ------------------------------------------------------------------------
    // Module D – Student Courses & Materials
    // ------------------------------------------------------------------------
    data object CoursesList : SguRoute
    data class CourseDetail(val courseId: String) : SguRoute
    data class CourseMaterials(val courseId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module E – Student Grades
    // ------------------------------------------------------------------------
    data object GradesOverview : SguRoute
    data class CourseGradesDetail(val courseId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module F – Timetable
    // ------------------------------------------------------------------------
    data object Timetable : SguRoute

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

        // Personal account & campus read-only info (all roles)
        SguRoute.Profile,
        SguRoute.EditProfile,
        SguRoute.AccountSettings,
        SguRoute.PrivacySettings,
        SguRoute.SecuritySettings,
        SguRoute.ActiveSessions,
        SguRoute.LanguageAppearance,
        SguRoute.NotificationsCenter,
        SguRoute.AnnouncementsFeed,
        is SguRoute.AnnouncementDetail,
        SguRoute.EventsList,
        is SguRoute.EventDetail -> true

        // Student-only routes
        SguRoute.StudentHome,
        is SguRoute.CourseMaterials,
        SguRoute.GradesOverview,
        is SguRoute.CourseGradesDetail -> role == UserRole.STUDENT

        // Academic courses & timetable (Student + Academic roles)
        SguRoute.CoursesList,
        is SguRoute.CourseDetail,
        SguRoute.Timetable ->
            role == UserRole.STUDENT ||
                role == UserRole.TEACHING_ASSISTANT ||
                role == UserRole.STAFF_DEPT_HEAD ||
                role == UserRole.STAFF_ACADEMIC_AFFAIRS ||
                role == UserRole.ADMIN

        // Role-specific dashboards & View-Only operational workspaces
        SguRoute.InstructorHome -> role == UserRole.TEACHING_ASSISTANT
        SguRoute.StaffHome -> role.isStaff
        SguRoute.AdminHome, SguRoute.AdminDashboard -> role == UserRole.ADMIN
        SguRoute.RoleManage -> role != UserRole.STUDENT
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
