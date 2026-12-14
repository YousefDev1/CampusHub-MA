package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.getMediaDownloadUrl
import com.sgu.app.core.model.NotificationPreferences
import com.sgu.app.core.model.PrivacySettings
import com.sgu.app.core.model.User
import com.sgu.app.core.network.ApiResult
import com.sgu.app.navigation.SguRbac
import com.sgu.app.navigation.SguRoute
import com.sgu.app.navigation.homeRouteForRole
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * Session lifecycle helpers extracted from auth UI flows:
 * onboarding completion, session restoration, logout, 2FA local session reset, and expiry handling.
 */
fun SguAppState.completeOnboarding() {
    appPreferences.setHasCompletedOnboarding(true)
    _uiState.update {
        it.copy(
            hasCompletedOnboarding = true,
            currentRoute = SguRoute.Welcome,
            backStack = listOf(SguRoute.Welcome)
        )
    }
}

fun SguAppState.logout(allDevices: Boolean = false) {
    val oldAvatarPath = _uiState.value.currentUser.avatarLocalPath
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    sessionLoadedRouteKeys.clear()
    persistCachedUser(null)
    persistCachedSnapshot(null)
    syncService?.clearCache()
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    if (!oldAvatarPath.isNullOrBlank()) {
        runCatching { File(oldAvatarPath).delete() }
    }
    val service = syncService
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                data = SguDataSnapshot(),
                notificationsPage = 1,
                notificationsHasMore = true,
                syncWarnings = emptyList(),
                screenErrorEn = null,
                screenErrorAr = null,
                pendingResetToken = "",
                pendingTwoFactorSetup = null,
                pendingTwoFactorChallengeToken = null,
                authError = null,
                currentRoute = SguRoute.Welcome,
                backStack = listOf(SguRoute.Welcome),
                permissionDeniedRoute = null
            )
        }
    }
    if (service != null) {
        val deviceIdToUnregister = sessionDeviceId
        val prevLogout = pendingLogoutJob
        pendingLogoutJob = viewModelScope.launch {
            prevLogout?.join()
            runCatching { service.logout(allDevices, devicePublicId = deviceIdToUnregister) }
        }
    }
}

internal fun SguAppState.clearLocalSessionForTwoFactorChallenge(challengeToken: String) {
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    sessionLoadedRouteKeys.clear()
    persistCachedUser(null)
    persistCachedSnapshot(null)
    syncService?.clearSessionTokens()
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                data = SguDataSnapshot(),
                pendingTwoFactorChallengeToken = challengeToken,
                pendingTwoFactorSetup = null,
                authError = null,
                currentRoute = SguRoute.Login,
                backStack = listOf(SguRoute.Welcome, SguRoute.Login),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Password updated. Enter your 2FA code to sign in.",
                lastBannerMessageAr = "تم تحديث كلمة المرور. أدخل رمز التحقق الثنائي لإتمام الدخول.",
                isBannerError = false
            )
        }
    }
}

fun SguAppState.restoreSession() {
    val service = syncService ?: run {
        _uiState.update { it.copy(isRestoringSession = false, isLoading = false) }
        return
    }
    if (!service.hasSavedSession()) {
        _uiState.update {
            it.copy(
                isRestoringSession = false,
                isLoading = false,
                isAuthenticated = false,
                currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack
            )
        }
        return
    }
    val hasInstantSession = _uiState.value.isAuthenticated && _uiState.value.currentUser.id.isNotBlank()
    viewModelScope.launch {
        pendingLogoutJob?.join()
        val opGeneration = userSessionStore.incrementGeneration()
        _uiState.update {
            it.copy(
                isRestoringSession = !hasInstantSession,
                isLoading = !hasInstantSession,
                isSyncing = hasInstantSession,
                authError = null,
                screenErrorEn = null,
                screenErrorAr = null,
                isOffline = false
            )
        }
        when (val result = service.restoreSession(sessionDeviceId)) {
            null -> if (authSessionGeneration.get() == opGeneration) _uiState.update {
                it.copy(
                    isLoading = false,
                    isRestoringSession = false,
                    isAuthenticated = false,
                    currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                    backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack
                )
            }
            is ApiResult.Success -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val hydration = result.data
                val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                    (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                }
                val userWithAvatar = if (!avatarUrl.isNullOrBlank()) {
                    hydration.user.copy(avatarUrl = avatarUrl)
                } else {
                    hydration.user
                }
                if (authSessionGeneration.get() != opGeneration) return@launch
                appPreferences.setHasCompletedOnboarding(true)
                persistCachedUser(userWithAvatar, expectedGeneration = opGeneration)
                userSessionStore.update {
                    it.copy(
                        isAuthenticated = true,
                        currentUser = userWithAvatar,
                        privacySettings = hydration.privacySettings,
                        notificationPreferences = hydration.notificationPreferences,
                        pendingTwoFactorSetup = null,
                        isOffline = false,
                    )
                }
                val home = homeRouteForRole(userWithAvatar.role)
                val merged = updateDataSnapshot(
                    updateUi = { ui, mergedSnap ->
                        val shouldNavigateHome = ui.currentRoute == SguRoute.Splash || SguRbac.isAuthRoute(ui.currentRoute)
                        ui.copy(
                            isAuthenticated = true,
                            isSyncing = false,
                            hasCompletedOnboarding = true,
                            currentUser = userWithAvatar,
                            data = mergedSnap,
                            privacySettings = hydration.privacySettings,
                            notificationPreferences = hydration.notificationPreferences,
                            syncWarnings = hydration.syncWarnings,
                            currentRoute = if (shouldNavigateHome) home else ui.currentRoute,
                            backStack = if (shouldNavigateHome) listOf(home) else ui.backStack,
                            permissionDeniedRoute = null,
                            isLoading = false,
                            isRestoringSession = false,
                            isOffline = false,
                            screenErrorEn = null,
                            screenErrorAr = null,
                            authError = null
                        )
                    }
                ) { existing ->
                    mergePreservingLoadedData(existing, hydration.snapshot, hydration.syncWarnings)
                }
                persistCachedSnapshot(merged, expectedGeneration = opGeneration)
            }
            is ApiResult.HttpError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val unauthorized = result.statusCode == 401 || result.statusCode == 403 || result.statusCode == 422
                if (unauthorized) {
                    userSessionStore.incrementGeneration()
                    sessionLoadedRouteKeys.clear()
                    persistCachedUser(null)
                    persistCachedSnapshot(null)
                    syncService?.clearCache()
                    userSessionStore.update {
                        it.copy(
                            isAuthenticated = false,
                            currentUser = User.empty(),
                            notificationPreferences = NotificationPreferences(),
                            privacySettings = PrivacySettings(),
                            pendingTwoFactorSetup = null,
                        )
                    }
                    synchronized(snapshotLock) {
                        repository.clear()
                        _uiState.update {
                            it.copy(
                                notificationPreferences = NotificationPreferences(),
                                privacySettings = PrivacySettings(),
                                pendingTwoFactorSetup = null,
                                isLoading = false,
                                isRestoringSession = false,
                                isAuthenticated = false,
                                currentUser = User.empty(),
                                data = SguDataSnapshot(),
                                currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                                backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                                screenErrorEn = null,
                                screenErrorAr = null,
                                authError = null
                            )
                        }
                    }
                } else {
                    val safeMsg = ApiResult.sanitizeUserMessage(
                        result.message,
                        "Temporary server issue. Showing cached data."
                    )
                    _uiState.update {
                        val keepCached = hasInstantSession && it.currentUser.id.isNotBlank()
                        it.copy(
                            isLoading = false,
                            isSyncing = false,
                            isRestoringSession = false,
                            isAuthenticated = keepCached,
                            isOffline = keepCached,
                            currentRoute = if (!keepCached && it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                            backStack = if (!keepCached && it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                            screenErrorEn = safeMsg,
                            screenErrorAr = "تعذر تحديث البيانات من الخادم حالياً.",
                            authError = if (keepCached) null else safeMsg,
                            lastBannerMessageEn = safeMsg,
                            lastBannerMessageAr = "تعذر تحديث البيانات من الخادم حالياً.",
                            isBannerError = true
                        )
                    }
                }
            }
            is ApiResult.NetworkError -> {
                if (authSessionGeneration.get() != opGeneration) return@launch
                val msg = result.message.ifBlank { "Network error. Please check your connection." }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isSyncing = false,
                        isRestoringSession = false,
                        isOffline = true,
                        screenErrorEn = msg,
                        screenErrorAr = "تعذر الاتصال بالخادم.",
                        currentRoute = if (it.currentRoute == SguRoute.Splash) SguRoute.Welcome else it.currentRoute,
                        backStack = if (it.currentRoute == SguRoute.Splash) listOf(SguRoute.Welcome) else it.backStack,
                        lastBannerMessageEn = msg,
                        lastBannerMessageAr = "تعذر الاتصال بالخادم.",
                        isBannerError = true
                    )
                }
            }
        }
    }
}

fun SguAppState.onSessionExpired() {
    val current = _uiState.value
    if (!current.isAuthenticated &&
        (current.currentRoute == SguRoute.Welcome || current.currentRoute == SguRoute.Login)
    ) {
        return
    }
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    pusherChatClient.disconnect()
    syncService?.clearCache()
    persistCachedUser(null)
    sessionLoadedRouteKeys.clear()
    persistCachedSnapshot(null)
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
            notificationPreferences = NotificationPreferences(),
            privacySettings = PrivacySettings(),
            pendingTwoFactorSetup = null,
        )
    }
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                notificationPreferences = NotificationPreferences(),
                privacySettings = PrivacySettings(),
                pendingTwoFactorSetup = null,
                data = SguDataSnapshot(),
                authError = null,
                pendingTwoFactorChallengeToken = null,
                currentRoute = SguRoute.Welcome,
                backStack = listOf(SguRoute.Welcome),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Your session expired. Please sign in again.",
                lastBannerMessageAr = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى.",
                isBannerError = true
            )
        }
    }
}
