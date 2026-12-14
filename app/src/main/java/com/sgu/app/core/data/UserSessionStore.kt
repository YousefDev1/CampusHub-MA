package com.sgu.app.core.data

import com.sgu.app.core.model.NotificationPreferences
import com.sgu.app.core.model.PrivacySettings
import com.sgu.app.core.model.User
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.network.AppPreferencesStorage
import com.sgu.app.core.network.TwoFactorSetupDto
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

data class UserSessionSnapshot(
    val isAuthenticated: Boolean = false,
    val currentUser: User = User.empty(),
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val pendingTwoFactorSetup: TwoFactorSetupDto? = null,
    val isOffline: Boolean = false,
    val authGeneration: Long = 0L,
)

sealed interface SessionLifecycleSignal {
    val authGeneration: Long

    data class RequireTwoFactorChallenge(
        val challengeToken: String,
        override val authGeneration: Long,
    ) : SessionLifecycleSignal

    data class RequestLogout(
        val allDevices: Boolean = false,
        val bannerEn: String? = null,
        val bannerAr: String? = null,
        val isError: Boolean = false,
        override val authGeneration: Long,
    ) : SessionLifecycleSignal

    data class RefreshFullSnapshot(
        val user: User,
        val snapshot: SguDataSnapshot,
        val privacySettings: PrivacySettings,
        val notificationPreferences: NotificationPreferences,
        val syncWarnings: List<String>,
        val navigateToHome: Boolean = false,
        override val authGeneration: Long,
    ) : SessionLifecycleSignal

    data class UserBanner(
        val messageEn: String,
        val messageAr: String,
        val isError: Boolean,
        override val authGeneration: Long,
    ) : SessionLifecycleSignal
}

/**
 * Single authoritative reactive store for authenticated user identity, profile preferences,
 * privacy settings, cached user persistence lock, and session generation ownership.
 * Shared by [com.sgu.app.state.SguAppState] and [com.sgu.app.features.profile.ProfileViewModel].
 */
@Singleton
class UserSessionStore(
    initialDeviceId: String? = null,
) {
    @Inject
    constructor() : this(initialDeviceId = null)

    @Serializable
    private data class CachedUserProfilePayload(
        val id: String,
        val nameEn: String,
        val nameAr: String,
        val email: String,
        val roleName: String,
        val universityId: String,
        val facultyEn: String,
        val facultyAr: String,
        val departmentEn: String,
        val departmentAr: String,
        val avatarInitials: String,
        val academicLevel: String = "",
        val phone: String = "",
        val advisorName: String = "",
        val preferredLocale: String = "en",
        val timezone: String = "Africa/Cairo",
        val standing: String = "",
        val bioEn: String = "",
        val bioAr: String = "",
        val gpa: Double? = null,
        val completedCredits: Int = 0,
        val totalRequiredCredits: Int = 0,
        val avatarUrl: String? = null,
        val avatarMediaId: String? = null,
        val twoFactorEnabled: Boolean = false,
        val institutionNumericId: String = "",
        val studentNumericId: String = "",
    )

    private val cachedUserJsonCodec = Json { ignoreUnknownKeys = true; isLenient = true }
    val persistLock = Any()
    val authSessionGeneration = AtomicLong(0L)

    @Volatile
    var sessionDeviceId: String = initialDeviceId?.takeIf { it.isNotBlank() } ?: "android-${UUID.randomUUID()}"
        internal set

    private val _state = MutableStateFlow(UserSessionSnapshot())
    val state: StateFlow<UserSessionSnapshot> = _state.asStateFlow()

    private val _signals = MutableSharedFlow<SessionLifecycleSignal>(extraBufferCapacity = 8)
    val signals: SharedFlow<SessionLifecycleSignal> = _signals.asSharedFlow()

    fun currentGeneration(): Long = authSessionGeneration.get()

    fun incrementGeneration(): Long {
        val next = authSessionGeneration.incrementAndGet()
        _state.update { it.copy(authGeneration = next) }
        return next
    }

    fun update(transform: (UserSessionSnapshot) -> UserSessionSnapshot) {
        _state.update { current ->
            transform(current).copy(authGeneration = authSessionGeneration.get())
        }
    }

    fun emitSignal(signal: SessionLifecycleSignal) {
        _signals.tryEmit(signal)
    }

    fun postBanner(en: String, ar: String, isError: Boolean = false) {
        _signals.tryEmit(
            SessionLifecycleSignal.UserBanner(
                messageEn = en,
                messageAr = ar,
                isError = isError,
                authGeneration = currentGeneration(),
            )
        )
    }

    fun loadCachedUser(appPreferences: AppPreferencesStorage): User? {
        val raw = appPreferences.getCachedUserJson() ?: return null
        return runCatching {
            val c = cachedUserJsonCodec.decodeFromString(CachedUserProfilePayload.serializer(), raw)
            val role = UserRole.entries.firstOrNull { it.name == c.roleName } ?: UserRole.STUDENT
            User(
                id = c.id,
                nameEn = c.nameEn,
                nameAr = c.nameAr,
                email = c.email,
                role = role,
                universityId = c.universityId,
                facultyEn = c.facultyEn,
                facultyAr = c.facultyAr,
                departmentEn = c.departmentEn,
                departmentAr = c.departmentAr,
                avatarInitials = c.avatarInitials,
                academicLevelEn = c.academicLevel,
                academicLevelAr = c.academicLevel,
                phone = c.phone,
                advisorNameEn = c.advisorName,
                advisorNameAr = c.advisorName,
                preferredLocale = c.preferredLocale,
                timezone = c.timezone,
                standing = c.standing.takeIf { it.isNotBlank() },
                bioEn = c.bioEn,
                bioAr = c.bioAr,
                gpa = c.gpa,
                completedCredits = c.completedCredits,
                totalRequiredCredits = c.totalRequiredCredits,
                avatarUrl = c.avatarUrl,
                avatarMediaId = c.avatarMediaId,
                twoFactorEnabled = c.twoFactorEnabled,
                isActive = true,
                institutionNumericId = c.institutionNumericId,
                studentNumericId = c.studentNumericId,
            )
        }.getOrNull()
    }

    fun persistCachedUser(
        appPreferences: AppPreferencesStorage,
        user: User?,
        expectedGeneration: Long? = null,
    ) {
        if (user == null || user.id.isBlank()) {
            synchronized(persistLock) {
                appPreferences.setCachedUserJson(null)
            }
            return
        }
        val payload = CachedUserProfilePayload(
            id = user.id,
            nameEn = user.nameEn,
            nameAr = user.nameAr,
            email = user.email,
            roleName = user.role.name,
            universityId = user.universityId,
            facultyEn = user.facultyEn,
            facultyAr = user.facultyAr,
            departmentEn = user.departmentEn,
            departmentAr = user.departmentAr,
            avatarInitials = user.avatarInitials,
            academicLevel = user.academicLevelEn.orEmpty(),
            phone = user.phone,
            advisorName = user.advisorNameEn.orEmpty(),
            preferredLocale = user.preferredLocale,
            timezone = user.timezone,
            standing = user.standing.orEmpty(),
            bioEn = user.bioEn,
            bioAr = user.bioAr,
            gpa = user.gpa,
            completedCredits = user.completedCredits,
            totalRequiredCredits = user.totalRequiredCredits,
            avatarUrl = user.avatarUrl,
            avatarMediaId = user.avatarMediaId,
            twoFactorEnabled = user.twoFactorEnabled,
            institutionNumericId = user.institutionNumericId,
            studentNumericId = user.studentNumericId,
        )
        runCatching {
            val encoded = cachedUserJsonCodec.encodeToString(CachedUserProfilePayload.serializer(), payload)
            synchronized(persistLock) {
                if (expectedGeneration == null || authSessionGeneration.get() == expectedGeneration) {
                    appPreferences.setCachedUserJson(encoded)
                }
            }
        }
    }
}
