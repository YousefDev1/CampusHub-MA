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
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == serverUser.id) serverUser else it })
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = serverUser,
                        data = snap,
                        lastBannerMessageEn = "Profile saved on server.",
                        lastBannerMessageAr = "تم حفظ الملف الشخصي على الخادم.",
                        isBannerError = false
                    )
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
                val updatedUser = profileRes.data.copy(
                    gpa = profileRes.data.gpa ?: current.gpa,
                    completedCredits = if (profileRes.data.completedCredits > 0) profileRes.data.completedCredits else current.completedCredits,
                    totalRequiredCredits = if (profileRes.data.totalRequiredCredits > 0) profileRes.data.totalRequiredCredits else current.totalRequiredCredits,
                    avatarLocalPath = localPath,
                    avatarUrl = resolvedAvatarUrl,
                    institutionNumericId = current.institutionNumericId,
                    studentNumericId = current.studentNumericId
                )
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == updatedUser.id) updatedUser else it })
                }
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUser = updatedUser,
                        data = snap,
                        lastBannerMessageEn = "Profile photo uploaded and saved.",
                        lastBannerMessageAr = "تم رفع صورة البروفايل وحفظها.",
                        isBannerError = false
                    )
                }
                onComplete(true)
            }
            else -> {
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
        val userEmail = _uiState.value.currentUser.email
        when (val res = service.changePassword(currentPassword, newPassword)) {
            is ApiResult.Success -> {
                // Backend revokes all tokens on password change; obtain a fresh session automatically.
                val relogin = if (userEmail.isNotBlank()) {
                    service.login(userEmail, newPassword, sessionDeviceId, "SGU Mobile Android")
                } else {
                    null
                }
                if (relogin is ApiResult.Success) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            lastBannerMessageEn = "Password updated successfully.",
                            lastBannerMessageAr = "تم تحديث كلمة المرور بنجاح.",
                            isBannerError = false
                        )
                    }
                } else {
                    logout(allDevices = false)
                    setBanner(
                        en = "Password updated. Please sign in with your new password.",
                        ar = "تم تحديث كلمة المرور. يرجى تسجيل الدخول بكلمة المرور الجديدة.",
                        isError = false
                    )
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
    viewModelScope.launch {
        val res = service.updateNotificationPreferences(
            channel = "push",
            category = "academic",
            isEnabled = preferences.academicUpdates,
            quietHoursStart = if (preferences.quietHoursEnabled) "22:00:00" else null,
            quietHoursEnd = if (preferences.quietHoursEnabled) "07:00:00" else null
        )
        when (res) {
            is ApiResult.Success -> _uiState.update {
                it.copy(
                    notificationPreferences = preferences,
                    lastBannerMessageEn = "Notification preferences updated.",
                    lastBannerMessageAr = "تم تحديث تفضيلات الإشعارات.",
                    isBannerError = false
                )
            }
            else -> handleBackendFailure(res)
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

internal fun CampusAppState.execConfirmTwoFactorSetup(code: String, onComplete: (Boolean) -> Unit) {
    val service = requireBackendService() ?: run {
        onComplete(false)
        return
    }
    viewModelScope.launch {
        when (val res = service.verifyTwoFactor(code.trim())) {
            is ApiResult.Success -> {
                val updated = _uiState.value.currentUser.copy(twoFactorEnabled = true)
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                }
                _uiState.update {
                    it.copy(
                        currentUser = updated,
                        data = snap,
                        pendingTwoFactorSetup = null,
                        lastBannerMessageEn = "Two-factor verification enabled.",
                        lastBannerMessageAr = "تم تفعيل التحقق بخطوتين.",
                        isBannerError = false
                    )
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
                val snap = repository.update { data ->
                    data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
                }
                _uiState.update {
                    it.copy(
                        currentUser = updated,
                        data = snap,
                        pendingTwoFactorSetup = null,
                        lastBannerMessageEn = "Two-factor verification disabled.",
                        lastBannerMessageAr = "تم إيقاف التحقق بخطوتين.",
                        isBannerError = false
                    )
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
    viewModelScope.launch {
        when (val res = service.requestDataExport()) {
            is ApiResult.Success -> setBanner(
                "Personal data export generated by server.",
                "تم تجهيز ملف تصدير البيانات من الخادم."
            )
            else -> handleBackendFailure(res)
        }
    }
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
    viewModelScope.launch {
        val primaryRes = service.revokeDevice(sessionId)
        val finalRes = if (primaryRes is ApiResult.HttpError && primaryRes.statusCode == 404) {
            service.revokeSession(sessionId)
        } else {
            primaryRes
        }
        when (finalRes) {
            is ApiResult.Success -> {
                val snap = repository.update { data ->
                    data.copy(activeSessions = data.activeSessions.filterNot { it.id == sessionId && !it.isCurrent })
                }
                _uiState.update {
                    it.copy(
                        data = snap,
                        lastBannerMessageEn = "Session signed out.",
                        lastBannerMessageAr = "تم إنهاء الجلسة.",
                        isBannerError = false
                    )
                }
            }
            else -> handleBackendFailure(finalRes)
        }
    }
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
            val snap = repository.update { data ->
                data.copy(activeSessions = data.activeSessions.filterNot { it.id in revokedIds })
            }
            _uiState.update { it.copy(data = snap) }
        }
        if (lastError != null) {
            handleBackendFailure(lastError)
        } else {
            setBanner("Signed out of all other devices.", "تم تسجيل الخروج من جميع الأجهزة الأخرى.")
        }
    }
}
