package com.sgu.app.state

import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.model.*
import com.sgu.app.core.network.TwoFactorSetupDto
import com.sgu.app.navigation.SguRoute

/**
 * Full reactive UI state for SGU across Modules A–P.
 * Starts empty and unauthenticated; populated strictly from backend responses.
 */
data class SguUiState(
    val isAuthenticated: Boolean = false,
    val hasCompletedOnboarding: Boolean = true,
    val currentUser: User = User.empty(),
    val currentRoute: SguRoute = SguRoute.Splash,
    val backStack: List<SguRoute> = listOf(SguRoute.Splash),
    val permissionDeniedRoute: SguRoute? = null,
    val isDarkTheme: Boolean = false,
    val isArabic: Boolean = false,
    val simulationMode: UiSimulationMode = UiSimulationMode.NORMAL,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val data: SguDataSnapshot = SguDataSnapshot(),
    val pendingResetEmail: String = "",
    val pendingResetOtp: String = "",
    val pendingResetToken: String = "",
    val pendingTwoFactorSetup: TwoFactorSetupDto? = null,
    val lastBannerMessageEn: String? = null,
    val lastBannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val pendingTwoFactorChallengeToken: String? = null,
    val notificationsPage: Int = 1,
    val notificationsHasMore: Boolean = true,
    val isLoadingMoreNotifications: Boolean = false,
    val usersPage: Int = 1,
    val usersHasMore: Boolean = true,
    val isLoadingMoreUsers: Boolean = false,
    val announcementsPage: Int = 1,
    val announcementsHasMore: Boolean = true,
    val isLoadingMoreAnnouncements: Boolean = false,
    val isOffline: Boolean = false,
    val screenErrorEn: String? = null,
    val screenErrorAr: String? = null,
    val syncWarnings: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isRestoringSession: Boolean = false,
    val isSyncing: Boolean = false,
    val isManualRefreshing: Boolean = false,
    val authError: String? = null
) {
    val unreadNotificationsCount: Int
        get() = data.notifications.count { !it.isRead }

    val unreadMessagesCount: Int
        get() = data.conversations.sumOf { it.unreadCount.coerceAtLeast(0) }

    /**
     * True while authentication restore, global load, or online route sync is active.
     * Combine with an empty data predicate so screens show animated shimmer skeletons
     * instead of flashing empty-state placeholders during initial fetch.
     */
    val isInitialOrRouteLoading: Boolean
        get() = isLoading || isRestoringSession || (isSyncing && !isOffline)

    /**
     * Students only see PUBLISHED grades; academic staff / TAs / Admin see all grades.
     */
    val visibleGradesForCurrentUser: List<GradeItem>
        get() = if (currentUser.role == UserRole.STUDENT) {
            data.grades.filter { it.status == GradeStatus.PUBLISHED }
        } else {
            data.grades
        }
}
