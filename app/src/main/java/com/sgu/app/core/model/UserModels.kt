package com.sgu.app.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Serializable
enum class UserRole(
    val displayNameEn: String,
    val displayNameAr: String
) {
    STUDENT("Student", "طالب"),
    TEACHING_ASSISTANT("Instructor", "عضو هيئة تدريس"),
    ADMIN("System Admin", "مدير النظام");

    fun displayName(isArabic: Boolean): String = if (isArabic) displayNameAr else displayNameEn
}

/** Non-student roles that may publish / edit official announcements. */
val UserRole.canPostOfficialAnnouncements: Boolean
    get() = this == UserRole.TEACHING_ASSISTANT || this == UserRole.ADMIN

/** Non-student roles that may create, update and delete campus events. */
val UserRole.canManageEvents: Boolean
    get() = this == UserRole.TEACHING_ASSISTANT || this == UserRole.ADMIN

/** Non-student roles that may upload course materials. */
val UserRole.canManageCourseMaterials: Boolean
    get() = this == UserRole.TEACHING_ASSISTANT || this == UserRole.ADMIN

/** Non-student roles that may enter and update course grades. */
val UserRole.canEnterGrades: Boolean
    get() = this == UserRole.TEACHING_ASSISTANT || this == UserRole.ADMIN

@Immutable
@Serializable
data class User(
    val id: String,
    val nameEn: String,
    val nameAr: String,
    val email: String,
    val role: UserRole,
    val universityId: String,
    val facultyEn: String,
    val facultyAr: String,
    val departmentEn: String,
    val departmentAr: String,
    val avatarInitials: String,
    val academicLevelEn: String? = null,
    val academicLevelAr: String? = null,
    val gpa: Double? = null,
    val phone: String = "",
    val bioEn: String = "",
    val bioAr: String = "",
    val isActive: Boolean = true,
    val advisorNameEn: String? = null,
    val advisorNameAr: String? = null,
    val completedCredits: Int = 0,
    val totalRequiredCredits: Int = 0,
    val officeLocationEn: String? = null,
    val officeLocationAr: String? = null,
    val officeHoursEn: String? = null,
    val officeHoursAr: String? = null,
    val avatarRes: Int? = null,
    val avatarLocalPath: String? = null,
    val avatarMediaId: String? = null,
    val avatarUrl: String? = null,
    val preferredLocale: String = "en",
    val timezone: String = "UTC",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
    val facultyId: String = "",
    val departmentId: String = "",
    val employeeNumericId: String = "",
    val standing: String? = null
) {
    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun displayDepartment(isArabic: Boolean): String = if (isArabic) departmentAr else departmentEn

    companion object {
        fun empty(): User = User(
            id = "",
            nameEn = "",
            nameAr = "",
            email = "",
            role = UserRole.STUDENT,
            universityId = "",
            facultyEn = "",
            facultyAr = "",
            departmentEn = "",
            departmentAr = "",
            avatarInitials = "",
            isActive = false
        )
    }
}
