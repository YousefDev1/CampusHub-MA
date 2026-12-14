package com.sgu.app.core.network

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

// ---------------------------------------------------------------------------
// Auth (`/auth/*`)
// ---------------------------------------------------------------------------

@Serializable
data class LoginRequest(
    val user_code: String? = null,
    val email: String? = null,
    val password: String,
    val device_id: String? = null,
    val device_name: String? = null,
) {
    companion object {
        private val USER_CODE_REGEX = Regex("""^[A-Za-z0-9_-]{4,16}$""")

        fun isUserCode(identifier: String): Boolean {
            val clean = identifier.trim()
            return !clean.contains("@") && USER_CODE_REGEX.matches(clean)
        }

        fun fromIdentifier(
            identifier: String,
            password: String,
            deviceName: String? = null,
            deviceId: String? = null,
        ): LoginRequest {
            val clean = identifier.trim()
            return if (isUserCode(clean)) {
                LoginRequest(
                    user_code = clean,
                    email = null,
                    password = password,
                    device_id = deviceId,
                    device_name = deviceName,
                )
            } else {
                LoginRequest(
                    user_code = null,
                    email = clean,
                    password = password,
                    device_id = deviceId,
                    device_name = deviceName,
                )
            }
        }
    }
}

@Serializable
data class RefreshRequest(
    val refresh_token: String,
)

@Serializable
data class AuthLoginUserDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val user_code: String? = null,
    val name: String,
    val name_ar: String? = null,
    val email: String,
    val phone: String? = null,
    val avatar_media_id: String? = null,
    val bio: String? = null,
    val bio_ar: String? = null,
    val preferred_locale: String? = null,
    val timezone: String? = null,
    val status: String? = null,
    val two_factor_enabled: Boolean = false,
    val privacy_settings: JsonElement? = null,
    val institution_id: FlexibleId? = null,
    val last_login_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class LoginResponseData(
    val user: AuthLoginUserDto? = null,
    val access_token: String? = null,
    val refresh_token: String? = null,
    val token_type: String = "Bearer",
    val expires_in: Int = 900,
    val two_factor_required: Boolean = false,
    val challenge_token: String? = null,
    val temp_token: String? = null,
    val user_id: String? = null,
    val message: String? = null,
) {
    val effectiveChallengeToken: String? get() = challenge_token ?: temp_token
}

@Serializable
data class TwoFactorLoginRequest(
    val challenge_token: String,
    val code: String,
    val device_id: String? = null,
    val device_name: String? = null,
)

@Serializable
data class RefreshResponseData(
    val access_token: String,
    val refresh_token: String,
    val token_type: String = "Bearer",
    val expires_in: Int = 900,
)

@Serializable
data class InstitutionDto(
    val id: FlexibleId,
    val name: String,
    val code: String? = null,
    val status: String? = null,
    val timezone: String? = null,
    val default_locale: String? = null,
    val settings: JsonElement? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
)

@Serializable
data class AuthRoleDto(
    val id: FlexibleId,
    val slug: String,
    val name: String,
    val scope_level: String? = null,
    val is_system: Boolean = false,
)

@Serializable
data class AcademicProfileDto(
    val student_id: FlexibleId? = null,
    val university_id: String? = null,
    val academic_level: String? = null,
    val gpa: FlexibleDouble? = null,
    val completed_credits: FlexibleInt? = null,
    val total_required_credits: FlexibleInt? = null,
    val advisor_name: String? = null,
    val faculty_name: String? = null,
    val department_name: String? = null,
    val program_name: String? = null,
    val standing: String? = null,
)

object PhpAcademicProfileSerializer : PhpNullableObjectSerializer<AcademicProfileDto>(AcademicProfileDto.serializer())

@Serializable
data class AuthMeDto(
    val id: FlexibleId,
    val public_id: String? = null,
    val user_code: String? = null,
    val name: String,
    val name_ar: String? = null,
    val email: String,
    val phone: String? = null,
    val avatar_media_id: String? = null,
    val bio: String? = null,
    val bio_ar: String? = null,
    val preferred_locale: String? = null,
    val timezone: String? = null,
    val status: String? = null,
    val two_factor_enabled: Boolean = false,
    val privacy_settings: JsonElement? = null,
    val institution: InstitutionDto? = null,
    val roles: List<AuthRoleDto> = emptyList(),
    val student_id: FlexibleId? = null,
    val university_id: String? = null,
    val academic_level: String? = null,
    val gpa: NullableFlexibleDouble = null,
    val completed_credits: NullableFlexibleInt = null,
    val total_required_credits: NullableFlexibleInt = null,
    val advisor_name: String? = null,
    val faculty_name: String? = null,
    val department_name: String? = null,
    val program_name: String? = null,
    val standing: String? = null,
    @Serializable(with = PhpAcademicProfileSerializer::class)
    val academic_profile: AcademicProfileDto? = null,
    val last_login_at: String? = null,
    val created_at: String? = null,
    val updated_at: String? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class RegisterRequest(
    val name: String,
    val name_ar: String? = null,
    val email: String,
    val password: String,
    val phone: String? = null,
    val institution_id: Int? = null,
    val faculty_id: String? = null,
    val department_id: String? = null,
    val university_id: String? = null,
)

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class VerifyOtpRequest(val email: String, val otp: String)

@Serializable
data class VerifyOtpResponseData(
    val reset_token: String? = null,
    val message: String? = null,
)

@Serializable
data class ResetPasswordRequest(
    val reset_token: String,
    val password: String,
)

@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val name_ar: String? = null,
    val phone: String? = null,
    val bio: String? = null,
    val bio_ar: String? = null,
    val preferred_locale: String? = null,
    val timezone: String? = null,
    val avatar_media_id: String? = null,
)

@Serializable
data class ChangePasswordRequest(
    val current_password: String,
    val new_password: String,
)

@Serializable
data class DeactivateAccountRequest(val password: String)

@Serializable
data class UpdatePrivacyRequest(val privacy_settings: JsonObject)

@Serializable
data class AuthSessionDto(
    val session_id: FlexibleId = "",
    val device_id: FlexibleId? = null,
    val device_uuid: String? = null,
    val device_public_id: String? = null,
    val ip_address: String? = null,
    val last_active_at: String? = null,
    val expires_at: String? = null,
    val is_current: Boolean? = null,
    val device_name: String? = null,
    val os_version: String? = null,
    val location: String? = null,
)

@Serializable
data class TwoFactorStatusDto(
    val two_factor_enabled: Boolean = false,
    val has_secret: Boolean = false,
)

@Serializable
data class TwoFactorSetupDto(
    val secret: String = "",
    val otpauth_uri: String = "",
    val status: String = "",
)

@Serializable
data class TwoFactorVerifyRequest(val code: String)

@Serializable
data class TwoFactorDisableRequest(val password: String)

@Serializable
data class TwoFactorResponseDto(
    val two_factor_enabled: Boolean = false,
    val message: String? = null,
)

// ---------------------------------------------------------------------------
// Devices (`/devices`)
// ---------------------------------------------------------------------------

@Serializable
data class DeviceDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
    val device_uuid: String? = null,
    val platform: String? = null,
    val device_name: String? = null,
    val push_token: String? = null,
    val is_active: Boolean = true,
    val last_seen_at: String? = null,
    val last_used_at: String? = null,
    val last_active_at: String? = null,
    val created_at: String? = null,
)

@Serializable
data class RegisterDeviceRequest(
    val device_uuid: String,
    val platform: String = "android",
    val push_token: String,
    val device_name: String? = null,
)
