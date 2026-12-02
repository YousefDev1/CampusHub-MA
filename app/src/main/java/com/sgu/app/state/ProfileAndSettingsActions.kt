package com.sgu.app.state

import androidx.lifecycle.viewModelScope
import com.sgu.app.data.BackendMapper
import com.sgu.app.data.CampusRepository
import com.sgu.app.model.*
import com.sgu.app.network.ApiResult
import com.sgu.app.network.AttendanceSessionRecordInput
import com.sgu.app.network.PaymentIntentDto
import com.sgu.app.network.TwoFactorSetupDto
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.util.UUID

// ========================================================================
// Module C – Profile, Settings, Privacy & Active Sessions
// ========================================================================

internal fun CampusAppState.execUpdateProfile(nameEn: String, nameAr: String, phone: String, bioEn: String, bioAr: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    val current = _uiState.value.currentUser
    val cleanName = nameEn.trim().ifBlank { current.nameEn }
    val cleanBio = bioEn.trim().ifBlank { bioAr.trim() }.takeIf { it.isNotBlank() }
    val locale = if (_uiState.value.isArabic) "ar" else "en"
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        when (
            val res = service.updateProfile(
                name = cleanName,
                nameAr = nameAr.trim().takeIf { it.isNotBlank() },
                phone = phone.trim().takeIf { it.isNotBlank() },
                bio = cleanBio,
                preferredLocale = locale,
                timezone = current.timezone.takeIf { it.isNotBlank() }
            )
        ) {
            is ApiResult.Success -> {
                val serverUser = res.data.copy(
                    bioAr = bioAr.trim().ifBlank { res.data.bioAr },
                    gpa = res.data.gpa ?: current.gpa,
                    completedCredits = if (res.data.completedCredits > 0) res.data.completedCredits else current.completedCredits,
                    totalRequiredCredits = if (res.data.totalRequiredCredits > 0) res.data.totalRequiredCredits else current.totalRequiredCredits,
                    avatarLocalPath = current.avatarLocalPath,
                    avatarUrl = current.avatarUrl,
                    institutionNumericId = current.institutionNumericId,
                    studentNumericId = current.studentNumericId
                )
                persistCachedUser(serverUser)
                updateDataSnapshot(
                    bannerEn = "Profile saved on server.",
                    bannerAr = "تم حفظ الملف الشخصي على الخادم.",
                    updateUi = { it, snap ->
                        it.copy(
                            isLoading = false,
                            currentUser = serverUser,
                            data = snap
                        )
                    }
                ) { data ->
                    data.copy(users = data.users.map { if (it.id == serverUser.id) serverUser else it })
                }
                onComplete(true)
            }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execUpdateProfileAvatar(localPath: String, bytes: ByteArray?, filename: String, mimeType: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    if (bytes == null || bytes.isEmpty()) {
        setBanner("Could not read selected image file.", "تعذر قراءة الصورة المختارة.", isError = true)
        onComplete(false)
        return
    }
    val current = _uiState.value.currentUser
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        val uploadRes = service.uploadMediaToR2(filename, mimeType, bytes, category = "avatars")
        val confirmed = when (uploadRes) {
            is ApiResult.Success -> uploadRes.data
            else -> {
                runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(uploadRes)
                onComplete(false)
                return@launch
            }
        }
        val mediaId = confirmed.effectiveMediaId.takeIf { it.isNotBlank() }
        val resolvedAvatarUrl = mediaId?.let { id ->
            (service.getMediaDownloadUrl(id) as? ApiResult.Success)?.data
        }
        when (
            val profileRes = service.updateProfile(
                name = current.nameEn,
                nameAr = current.nameAr.takeIf { it.isNotBlank() },
                phone = current.phone.takeIf { it.isNotBlank() },
                bio = current.bioEn.takeIf { it.isNotBlank() },
                avatarMediaId = mediaId
            )
        ) {
            is ApiResult.Success -> {
                val oldAvatarPath = current.avatarLocalPath
                if (!oldAvatarPath.isNullOrBlank() && oldAvatarPath != localPath) {
                    runCatching { File(oldAvatarPath).delete() }
                }
                val updatedUser = profileRes.data.copy(
                    gpa = profileRes.data.gpa ?: current.gpa,
                    completedCredits = if (profileRes.data.completedCredits > 0) profileRes.data.completedCredits else current.completedCredits,
                    totalRequiredCredits = if (profileRes.data.totalRequiredCredits > 0) profileRes.data.totalRequiredCredits else current.totalRequiredCredits,
                    avatarLocalPath = localPath,
                    avatarUrl = resolvedAvatarUrl,
                    institutionNumericId = current.institutionNumericId,
                    studentNumericId = current.studentNumericId
                )
                persistCachedUser(updatedUser)
                updateDataSnapshot(
                    bannerEn = "Profile photo uploaded and saved.",
                    bannerAr = "تم رفع صورة البروفايل وحفظها.",
                    updateUi = { it, snap ->
                        it.copy(
                            isLoading = false,
                            currentUser = updatedUser,
                            data = snap
                        )
                    }
                ) { data ->
                    data.copy(users = data.users.map { if (it.id == updatedUser.id) updatedUser else it })
                }
                onComplete(true)
            }
            else -> {
                runCatching { if (localPath.isNotBlank()) File(localPath).delete() }
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(profileRes)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execChangePassword(currentPassword: String, newPassword: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        val opGeneration = currentAuthGeneration()
        val previousUser = _uiState.value.currentUser
        val loginIdentifier = previousUser.universityId.ifBlank { previousUser.email }
        when (val res = service.changePassword(currentPassword, newPassword)) {
            is ApiResult.Success -> {
                // Backend revokes all tokens on password change; obtain a fresh session automatically.
                val relogin = if (loginIdentifier.isNotBlank()) {
                    service.login(loginIdentifier, newPassword, sessionDeviceId, "SGU Mobile Android")
                } else {
                    null
                }
                if (currentAuthGeneration() != opGeneration) {
                    onComplete(true)
                    return@launch
                }
                when {
                    relogin is ApiResult.Success -> {
                        val hydration = relogin.data
                        val avatarUrl = hydration.user.avatarMediaId?.let { mediaId ->
                            (service.getMediaDownloadUrl(mediaId) as? ApiResult.Success)?.data
                        }
                        val refreshedUser = hydration.user.copy(
                            avatarUrl = avatarUrl?.takeIf { it.isNotBlank() } ?: hydration.user.avatarUrl,
                            avatarLocalPath = previousUser.avatarLocalPath,
                        )
                        persistCachedUser(refreshedUser)
                        val merged = updateDataSnapshot(
                            bannerEn = "Password updated successfully.",
                            bannerAr = "تم تحديث كلمة المرور بنجاح.",
                            updateUi = { it, mergedSnap ->
                                it.copy(
                                    isLoading = false,
                                    isOffline = false,
                                    currentUser = refreshedUser,
                                    data = mergedSnap,
                                    privacySettings = hydration.privacySettings,
                                    notificationPreferences = hydration.notificationPreferences,
                                    syncWarnings = hydration.syncWarnings,
                                )
                            }
                        ) { existing ->
                            mergePreservingLoadedData(existing, hydration.snapshot, hydration.syncWarnings)
                        }
                        persistCachedSnapshot(merged)
                    }
                    relogin is ApiResult.HttpError && relogin.code == "TWO_FACTOR_REQUIRED" -> {
                        clearLocalSessionForTwoFactorChallenge(relogin.message)
                    }
                    else -> {
                        logout(allDevices = false)
                        setBanner(
                            en = "Password updated. Please sign in with your new password.",
                            ar = "تم تحديث كلمة المرور. يرجى تسجيل الدخول بكلمة المرور الجديدة.",
                            isError = false
                        )
                    }
                }
                onComplete(true)
            }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execUpdateNotificationPreferences(preferences: NotificationPreferences) {
    val service = requireBackendService() ?: return
    val prev = _uiState.value.notificationPreferences
    val quietStart = if (preferences.quietHoursEnabled) "22:00:00" else null
    val quietEnd = if (preferences.quietHoursEnabled) "07:00:00" else null

    val changes = buildList {
        if (prev.academicUpdates != preferences.academicUpdates) add(Triple("push", "academic", preferences.academicUpdates))
        if (prev.gradePublished != preferences.gradePublished) add(Triple("push", "grades", preferences.gradePublished))
        if (prev.attendanceAlerts != preferences.attendanceAlerts) add(Triple("push", "attendance", preferences.attendanceAlerts))
        if (prev.announcements != preferences.announcements) add(Triple("push", "announcements", preferences.announcements))
        if (prev.chatMessages != preferences.chatMessages) add(Triple("push", "messages", preferences.chatMessages))
        if (prev.campusEvents != preferences.campusEvents) add(Triple("push", "events", preferences.campusEvents))
        if (prev.serviceRequests != preferences.serviceRequests) add(Triple("push", "services", preferences.serviceRequests))
        if (prev.socialActivity != preferences.socialActivity) add(Triple("push", "social", preferences.socialActivity))
        if (prev.emailDigest != preferences.emailDigest) add(Triple("email", "digest", preferences.emailDigest))
        if (isEmpty()) add(Triple("push", "academic", preferences.academicUpdates))
    }

    viewModelScope.launch {
        var failure: ApiResult<Unit>? = null
        for ((channel, category, enabled) in changes) {
            val res = service.updateNotificationPreferences(
                channel = channel,
                category = category,
                isEnabled = enabled,
                quietHoursStart = quietStart,
                quietHoursEnd = quietEnd
            )
            if (res !is ApiResult.Success) {
                failure = res
                break
            }
        }
        if (failure == null) {
            _uiState.update {
                it.copy(
                    notificationPreferences = preferences,
                    lastBannerMessageEn = "Notification preferences saved on server.",
                    lastBannerMessageAr = "تم حفظ تفضيلات الإشعارات على الخادم.",
                    isBannerError = false
                )
            }
        } else {
            handleBackendFailure(failure)
        }
    }
}

internal fun CampusAppState.execUpdatePrivacySettings(settings: PrivacySettings) {
    val service = requireBackendService() ?: return
    val privacyObj = buildJsonObject {
        put("show_profile_to_students", settings.showProfileToStudents)
        put("show_email", settings.showEmail)
        put("show_phone", settings.showPhone)
        put("allow_direct_messages", settings.allowDirectMessages)
        put("show_online_status", settings.showOnlineStatus)
        put("share_academic_badges", settings.shareAcademicBadges)
    }
    viewModelScope.launch {
        when (val res = service.updatePrivacySettings(privacyObj)) {
            is ApiResult.Success -> _uiState.update {
                it.copy(
                    privacySettings = settings,
                    lastBannerMessageEn = "Privacy settings saved.",
                    lastBannerMessageAr = "تم حفظ إعدادات الخصوصية.",
                    isBannerError = false
                )
            }
            else -> handleBackendFailure(res)
        }
    }
}


internal fun CampusAppState.execConfirmTwoFactorSetup(code: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (val res = service.verifyTwoFactor(code.trim())) {
            is ApiResult.Success -> {
                val updated = _uiState.value.currentUser.copy(twoFactorEnabled = true)
                persistCachedUser(updated)
                updateDataSnapshot(
                    bannerEn = "Two-factor verification enabled.",
                    bannerAr = "تم تفعيل التحقق بخطوتين.",
                    updateUi = { it, snap ->
                        it.copy(
                            currentUser = updated,
                            data = snap,
                            pendingTwoFactorSetup = null
                        )
                    }
                ) { data ->
                    data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                }
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execDisableTwoFactor(password: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (val res = service.disableTwoFactor(password)) {
            is ApiResult.Success -> {
                val updated = _uiState.value.currentUser.copy(twoFactorEnabled = false)
                persistCachedUser(updated)
                updateDataSnapshot(
                    bannerEn = "Two-factor verification disabled.",
                    bannerAr = "تم إيقاف التحقق بخطوتين.",
                    updateUi = { it, snap ->
                        it.copy(
                            currentUser = updated,
                            data = snap,
                            pendingTwoFactorSetup = null
                        )
                    }
                ) { data ->
                    data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                }
                onComplete(true)
            }
            else -> {
                handleBackendFailure(res)
                onComplete(false)
            }
        }
    }
}

internal fun CampusAppState.execRequestDataExport() {
    val service = requireBackendService() ?: return
    executeMutation(
        call = { service.requestDataExport() },
        reduce = { data, _ -> data },
        successEn = "Personal data export generated by server.",
        successAr = "تم تجهيز ملف تصدير البيانات من الخادم."
    )
}

internal fun CampusAppState.execRequestAccountDeactivation(password: String) {
    val service = requireBackendService() ?: return
    if (password.isBlank()) {
        setBanner(
            en = "Enter your current password to deactivate your account.",
            ar = "أدخل كلمة المرور الحالية لتأكيد تعطيل الحساب.",
            isError = true
        )
        return
    }
    viewModelScope.launch {
        when (val res = service.requestAccountDeactivation(password)) {
            is ApiResult.Success -> {
                setBanner(
                    "Account deactivated.",
                    "تم تعطيل الحساب بنجاح."
                )
                logout()
            }
            else -> handleBackendFailure(res)
        }
    }
}

internal fun CampusAppState.execRevokeSession(sessionId: String) {
    val service = requireBackendService() ?: return
    executeMutation(
        call = {
            val primaryRes = service.revokeDevice(sessionId)
            if (primaryRes is ApiResult.HttpError && primaryRes.statusCode == 404) {
                service.revokeSession(sessionId)
            } else {
                primaryRes
            }
        },
        reduce = { data, _ ->
            data.copy(activeSessions = data.activeSessions.filterNot { it.id == sessionId && !it.isCurrent })
        },
        successEn = "Session signed out.",
        successAr = "تم إنهاء الجلسة."
    )
}

internal fun CampusAppState.execRevokeAllOtherSessions() {
    val service = requireBackendService() ?: return
    val otherSessions = _uiState.value.data.activeSessions.filterNot { it.isCurrent }
    if (otherSessions.isEmpty()) return
    viewModelScope.launch {
        var lastError: ApiResult<Unit>? = null
        val revokedIds = mutableSetOf<String>()
        for (session in otherSessions) {
            val res = service.revokeDevice(session.id).let {
                if (it is ApiResult.HttpError && it.statusCode == 404) service.revokeSession(session.id) else it
            }
            when (res) {
                is ApiResult.Success -> revokedIds += session.id
                else -> lastError = res
            }
        }
        if (revokedIds.isNotEmpty()) {
            updateDataSnapshot { data ->
                data.copy(activeSessions = data.activeSessions.filterNot { it.id in revokedIds })
            }
        }
        if (lastError != null) {
            handleBackendFailure(lastError)
        } else {
            setBanner("Signed out of all other devices.", "تم تسجيل الخروج من جميع الأجهزة الأخرى.")
        }
    }
}

internal fun CampusAppState.execInitiateTwoFactorSetup(onResult: (TwoFactorSetupDto?) -> Unit) {
    val service = requireBackendService() ?: run {
        onResult(null)
        return
    }
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
        when (val res = service.setupTwoFactor()) {
            is ApiResult.Success -> {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        pendingTwoFactorSetup = res.data,
                        lastBannerMessageEn = "Scan the authenticator URI or enter the 2FA secret, then verify a 6-digit code.",
                        lastBannerMessageAr = "امسح رمز المصادقة أو أدخل المفتاح ثم أكّد برمز من 6 أرقام.",
                        isBannerError = false
                    )
                }
                onResult(res.data)
            }
            else -> {
                _uiState.update { it.copy(isLoading = false) }
                handleBackendFailure(res)
                onResult(null)
            }
        }
    }
}
