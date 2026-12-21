package com.sgu.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Tune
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
    // Module A – Authentication
    // ------------------------------------------------------------------------
    data object Splash : SguRoute
    data object Welcome : SguRoute
    data object Login : SguRoute
    data object Register : SguRoute

    // ------------------------------------------------------------------------
    // Module B – Role Home Dashboards & Global Entry Points
    // ------------------------------------------------------------------------
    data object StudentHome : SguRoute
    data object InstructorHome : SguRoute
    data object AdminDashboard : SguRoute
    data object RoleManage : SguRoute

    // ------------------------------------------------------------------------
    // Module C – Profile, Settings & Security
    // ------------------------------------------------------------------------
    data object Profile : SguRoute
    data object EditProfile : SguRoute

    // ------------------------------------------------------------------------
    // Module D – Student Courses & Materials
    // ------------------------------------------------------------------------
    data object CoursesList : SguRoute
    data object MyCourses : SguRoute
    data class CourseDetail(val courseId: String) : SguRoute

    // ------------------------------------------------------------------------
    // Module E – Student Grades
    // ------------------------------------------------------------------------
    data object GradesOverview : SguRoute
    data class GradesCategoryDetail(val categoryKey: String) : SguRoute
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
    data class AnnouncementEditor(val announcementId: String? = null) : SguRoute

    // ------------------------------------------------------------------------
    // Module H – Campus Events
    // ------------------------------------------------------------------------
    data object EventsList : SguRoute
    data class EventDetail(val eventId: String) : SguRoute
    data class EventEditor(val eventId: String? = null) : SguRoute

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
}

/**
 * Every role gets a 3-tab navigation bar: Student (Home, Academics, Profile);
 * non-student roles (Workspace, Home, Profile).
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

object SguRbac {

    fun canAccessRoute(role: UserRole, route: SguRoute): Boolean = when (route) {
        // Public / Auth routes
        SguRoute.Splash,
        SguRoute.Welcome,
        SguRoute.Login,
        SguRoute.Register -> true

        // Personal account & campus read-only info (all roles)
        SguRoute.Profile,
        SguRoute.EditProfile,
        SguRoute.NotificationsCenter,
        SguRoute.AnnouncementsFeed,
        is SguRoute.AnnouncementDetail,
        SguRoute.EventsList,
        is SguRoute.EventDetail -> true

        // Authoring routes (Instructor / Admin only)
        is SguRoute.AnnouncementEditor,
        is SguRoute.EventEditor -> role != UserRole.STUDENT

        // Student-only routes
        SguRoute.StudentHome,
        SguRoute.GradesOverview,
        is SguRoute.GradesCategoryDetail,
        is SguRoute.CourseGradesDetail -> role == UserRole.STUDENT

        // Academic courses & timetable (Student, Instructor, Admin)
        SguRoute.CoursesList,
        SguRoute.MyCourses,
        is SguRoute.CourseDetail,
        SguRoute.Timetable -> true

        // Role-specific dashboards & operational workspaces
        SguRoute.InstructorHome -> role == UserRole.TEACHING_ASSISTANT
        SguRoute.AdminDashboard -> role == UserRole.ADMIN
        SguRoute.RoleManage -> role != UserRole.STUDENT
    }

    fun isAuthRoute(route: SguRoute): Boolean = when (route) {
        SguRoute.Splash,
        SguRoute.Welcome,
        SguRoute.Login,
        SguRoute.Register -> true
        else -> false
    }
}
