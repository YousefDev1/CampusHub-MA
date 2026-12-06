package com.sgu.app.features.profile

import androidx.compose.runtime.Immutable
import com.sgu.app.core.model.ActiveSession
import com.sgu.app.core.model.NotificationPreferences
import com.sgu.app.core.model.PrivacySettings
import com.sgu.app.core.model.User
import com.sgu.app.core.network.StudentDocumentDto
import com.sgu.app.core.network.StudentPersonalDetailsDto
import com.sgu.app.core.network.TwoFactorSetupDto

/**
 * Immutable UI state for the Profile, Account, Security (2FA/Sessions), Privacy,
 * Notification Preferences, and Personal Dossier features.
 * Never holds passwords, access tokens, or refresh tokens.
 */
@Immutable
data class ProfileUiState(
    val user: User = User.empty(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val activeSessions: List<ActiveSession> = emptyList(),
    val pendingTwoFactorSetup: TwoFactorSetupDto? = null,
    val personalDetails: StudentPersonalDetailsDto? = null,
    val studentDocuments: List<StudentDocumentDto> = emptyList(),
    val isLoadingDocuments: Boolean = false,
    val isLoadingPersonalDetails: Boolean = false,
    val isSavingPersonalDetails: Boolean = false,
    val personalDetailsErrorEn: String? = null,
    val personalDetailsErrorAr: String? = null,
    val isSavingProfile: Boolean = false,
    val isUploadingAvatar: Boolean = false,
    val isChangingPassword: Boolean = false,
    val isMutatingSecurityOrAccount: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
)
