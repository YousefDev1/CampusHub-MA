package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.getMediaDownloadUrl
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
 * splash completion, session restoration, logout, 2FA local session reset, and expiry handling.
 */
fun SguAppState.finishSplash() {
    _uiState.update {
        it.copy(
            currentRoute = SguRoute.Welcome,
            backStack = listOf(SguRoute.Welcome)
        )
    }
}

fun SguAppState.logout(allDevices: Boolean = false) {
    val oldAvatarPath = _uiState.value.currentUser.avatarLocalPath
    resetLocalAuthState()
    if (!oldAvatarPath.isNullOrBlank()) {
        runCatching { File(oldAvatarPath).delete() }
    }
    val service = syncService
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
    resetLocalAuthState(
        clearTokens = true,
        challengeToken = challengeToken,
        route = SguRoute.Login,
        backStack = listOf(SguRoute.Welcome, SguRoute.Login),
        bannerEn = "Password updated. Enter your 2FA code to sign in.",
        bannerAr = "تم تحديث كلمة المرور. أدخل رمز التحقق الثنائي لإتمام الدخول.",
    )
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
        when (val result = service.restoreSession()) {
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
                persistCachedUser(userWithAvatar, expectedGeneration = opGeneration)
                userSessionStore.update {
                    it.copy(
                        isAuthenticated = true,
                        currentUser = userWithAvatar,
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
                            currentUser = userWithAvatar,
                            data = mergedSnap,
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
                    val current = _uiState.value
                    val onSplash = current.currentRoute == SguRoute.Splash
                    resetLocalAuthState(
                        route = if (onSplash) SguRoute.Welcome else current.currentRoute,
                        backStack = if (onSplash) listOf(SguRoute.Welcome) else current.backStack,
                    )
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
    resetLocalAuthState(
        bannerEn = "Your session expired. Please sign in again.",
        bannerAr = "انتهت صلاحية الجلسة. يرجى تسجيل الدخول مرة أخرى.",
        bannerIsError = true,
    )
}

private fun SguAppState.resetLocalAuthState(
    clearTokens: Boolean = false,
    challengeToken: String? = null,
    route: SguRoute = SguRoute.Welcome,
    backStack: List<SguRoute> = listOf(SguRoute.Welcome),
    bannerEn: String? = null,
    bannerAr: String? = null,
    bannerIsError: Boolean = false,
) {
    userSessionStore.incrementGeneration()
    inFlightActionKeys.clear()
    activeMutationCount.set(0)
    activeSyncCount.set(0)
    sessionLoadedRouteKeys.clear()
    persistCachedUser(null)
    persistCachedSnapshot(null)
    if (clearTokens) syncService?.clearSessionTokens() else syncService?.clearCache()
    userSessionStore.update {
        it.copy(
            isAuthenticated = false,
            currentUser = User.empty(),
        )
    }
    synchronized(snapshotLock) {
        repository.clear()
        _uiState.update { state ->
            state.copy(
                isAuthenticated = false,
                isLoading = false,
                isRestoringSession = false,
                isSyncing = false,
                isManualRefreshing = false,
                currentUser = User.empty(),
                data = SguDataSnapshot(),
                notificationsPage = 1,
                notificationsHasMore = true,
                syncWarnings = emptyList(),
                screenErrorEn = null,
                screenErrorAr = null,
                pendingTwoFactorChallengeToken = challengeToken,
                authError = null,
                currentRoute = route,
                backStack = backStack,
                permissionDeniedRoute = null,
                lastBannerMessageEn = bannerEn ?: state.lastBannerMessageEn,
                lastBannerMessageAr = bannerAr ?: state.lastBannerMessageAr,
                isBannerError = if (bannerEn != null) bannerIsError else state.isBannerError,
            )
        }
    }
}
