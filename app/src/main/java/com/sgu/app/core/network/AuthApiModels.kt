package com.sgu.app.core.network

import kotlinx.serialization.Serializable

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
data class LoginResponseData(
    val access_token: String? = null,
    val refresh_token: String? = null,
    val two_factor_required: Boolean = false,
    val challenge_token: String? = null,
    val temp_token: String? = null,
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
)

@Serializable
data class InstitutionDto(
    val id: FlexibleId,
    val name: String,
)

@Serializable
data class AuthRoleDto(
    val slug: String,
    val name: String,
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
    val standing: String? = null,
    @Serializable(with = PhpAcademicProfileSerializer::class)
    val academic_profile: AcademicProfileDto? = null,
) {
    val effectiveId: String get() = public_id ?: id
}

@Serializable
data class ForgotPasswordRequest(val email: String)

@Serializable
data class VerifyOtpRequest(val email: String, val otp: String)

@Serializable
data class VerifyOtpResponseData(
    val reset_token: String? = null,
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

// ---------------------------------------------------------------------------
// Devices (`/devices`)
// ---------------------------------------------------------------------------

@Serializable
data class DeviceDto(
    val id: FlexibleId? = null,
    val public_id: String? = null,
)

@Serializable
data class RegisterDeviceRequest(
    val device_uuid: String,
    val platform: String = "android",
    val push_token: String,
    val device_name: String? = null,
)
