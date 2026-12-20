package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

enum class UserRole(
    val displayNameEn: String,
    val displayNameAr: String
) {
    STUDENT("Student", "طالب"),
    TEACHING_ASSISTANT("Instructor", "عضو هيئة تدريس"),
    ADMIN("System Admin", "مدير النظام");

    fun displayName(isArabic: Boolean): String = if (isArabic) displayNameAr else displayNameEn

    val backendSlug: String
        get() = when (this) {
            ADMIN -> "university_admin"
            TEACHING_ASSISTANT -> "instructor"
            STUDENT -> "student"
        }
}

enum class UiSimulationMode(
    val labelEn: String,
    val labelAr: String
) {
    NORMAL("Normal", "عادي"),
    LOADING("Loading", "جارٍ التحميل"),
    EMPTY("Empty", "فارغ"),
    ERROR("Error", "خطأ"),
    OFFLINE("Offline", "غير متصل")
}

@Immutable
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
    val twoFactorEnabled: Boolean = false,
    val avatarRes: Int? = null,
    val avatarLocalPath: String? = null,
    val avatarMediaId: String? = null,
    val avatarUrl: String? = null,
    val preferredLocale: String = "en",
    val timezone: String = "UTC",
    val institutionNumericId: String = "",
    val studentNumericId: String = "",
    val standing: String? = null
) {
    fun displayName(isArabic: Boolean): String = if (isArabic) nameAr else nameEn
    fun displayFaculty(isArabic: Boolean): String = if (isArabic) facultyAr else facultyEn
    fun displayDepartment(isArabic: Boolean): String = if (isArabic) departmentAr else departmentEn
    fun displayAcademicLevel(isArabic: Boolean): String? = if (isArabic) academicLevelAr else academicLevelEn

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

data class ActiveSession(
    val id: String,
    val deviceNameEn: String,
    val deviceNameAr: String,
    val osVersion: String,
    val locationEn: String,
    val locationAr: String,
    val lastActiveEn: String,
    val lastActiveAr: String,
    val ipAddress: String,
    val isCurrent: Boolean = false,
    val devicePublicId: String? = null,
    val isPushDeviceOnly: Boolean = false
)

data class NotificationPreferences(
    val academicUpdates: Boolean = true,
    val gradePublished: Boolean = true,
    val attendanceAlerts: Boolean = true,
    val announcements: Boolean = true,
    val chatMessages: Boolean = true,
    val universityEvents: Boolean = true,
    val serviceRequests: Boolean = true,
    val socialActivity: Boolean = false,
    val emailDigest: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietHoursStart: String? = null,
    val quietHoursEnd: String? = null
)

data class PrivacySettings(
    val showProfileToStudents: Boolean = true,
    val showEmail: Boolean = true,
    val showPhone: Boolean = false,
    val allowDirectMessages: Boolean = true,
    val showOnlineStatus: Boolean = true,
    val shareAcademicBadges: Boolean = true
)
