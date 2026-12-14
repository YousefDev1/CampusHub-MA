package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

enum class RequestStatus(
    val labelEn: String,
    val labelAr: String
) {
    PENDING("Pending", "قيد الانتظار"),
    IN_REVIEW("In Review", "قيد المراجعة"),
    INFO_REQUESTED("Info Requested", "مطلوب استكمال"),
    APPROVED("Approved", "مقبول"),
    REJECTED("Rejected", "مرفوض"),
    COMPLETED("Completed", "مكتمل")
}

data class TimelineStep(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val actorEn: String,
    val actorAr: String,
    val timestamp: String,
    val isCompleted: Boolean,
    val isCurrent: Boolean = false,
    val noteEn: String? = null,
    val noteAr: String? = null
)

@Immutable
data class AdminRequest(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val typeEn: String,
    val typeAr: String,
    val requesterNameEn: String,
    val requesterNameAr: String,
    val requesterId: String,
    val status: RequestStatus,
    val createdAt: String,
    val updatedAt: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val timeline: List<TimelineStep>,
    val serviceCategoryEn: String = typeEn,
    val serviceCategoryAr: String = typeAr,
    val assignedOfficeEn: String = "",
    val assignedOfficeAr: String = "",
    val attachments: List<String> = emptyList(),
    val staffNoteEn: String? = null,
    val staffNoteAr: String? = null
)

enum class TicketStatus(
    val labelEn: String,
    val labelAr: String
) {
    OPEN("Open", "مفتوح"),
    IN_PROGRESS("In Progress", "قيد المعالجة"),
    RESOLVED("Resolved", "تم الحل"),
    CLOSED("Closed", "مغلق")
}

enum class TicketPriority(
    val labelEn: String,
    val labelAr: String
) {
    LOW("Low", "منخفضة"),
    MEDIUM("Medium", "متوسطة"),
    HIGH("High", "عالية"),
    URGENT("Urgent", "عاجلة")
}

data class SupportMessage(
    val id: String,
    val ticketId: String,
    val senderNameEn: String,
    val senderNameAr: String,
    val isStaff: Boolean,
    val bodyEn: String,
    val bodyAr: String,
    val timestamp: String
)

@Immutable
data class SupportTicket(
    val id: String,
    val subjectEn: String,
    val subjectAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val status: TicketStatus,
    val priority: TicketPriority,
    val createdAt: String,
    val updatedAt: String,
    val assignedToEn: String,
    val assignedToAr: String,
    val requesterNameEn: String,
    val requesterNameAr: String,
    val messages: List<SupportMessage> = emptyList(),
    val rating: Int? = null,
    val ratingFeedbackEn: String? = null,
    val ratingFeedbackAr: String? = null
)

data class ComplaintItem(
    val id: String,
    val subjectEn: String,
    val subjectAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val isAnonymous: Boolean,
    val status: RequestStatus,
    val submittedAt: String,
    val updatedAt: String,
    val targetDepartmentEn: String,
    val targetDepartmentAr: String,
    val resolutionNoteEn: String? = null,
    val resolutionNoteAr: String? = null
)

data class FaqItem(
    val id: String,
    val questionEn: String,
    val questionAr: String,
    val answerEn: String,
    val answerAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val helpfulCount: Int = 0,
    val isMarkedHelpful: Boolean = false
)

@Immutable
data class FacultyItem(
    val id: String,
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val deanEn: String,
    val deanAr: String,
    val departmentsCount: Int,
    val studentsCount: Int,
    val activeCoursesCount: Int
)

data class DepartmentItem(
    val id: String,
    val facultyId: String,
    val code: String,
    val nameEn: String,
    val nameAr: String,
    val headNameEn: String,
    val headNameAr: String,
    val facultyNameEn: String,
    val facultyNameAr: String,
    val studentsCount: Int,
    val coursesCount: Int
)

data class RolePermissionItem(
    val id: String,
    val role: UserRole,
    val moduleEn: String,
    val moduleAr: String,
    val canView: Boolean,
    val canCreate: Boolean,
    val canEdit: Boolean,
    val canApprove: Boolean,
    val canDelete: Boolean
)

data class SystemActivityItem(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val subtitleEn: String,
    val subtitleAr: String,
    val metricValue: String,
    val metricDelta: String,
    val category: String,
    val timestamp: String
)

data class AuditLogEntry(
    val id: String,
    val actionEn: String,
    val actionAr: String,
    val actorNameEn: String,
    val actorNameAr: String,
    val actorRole: UserRole,
    val targetEn: String,
    val targetAr: String,
    val timestamp: String,
    val ipAddress: String,
    val severity: String
)

@Immutable
data class AnalyticsSummary(
    val totalUsers: Int = 0,
    val totalCourses: Int = 0,
    val totalEnrollments: Int = 0,
    val announcementsPublished: Int = 0,
    val openSupportTickets: Int = 0,
    val eventsTotal: Int = 0,
    val systemTimestamp: String = ""
)

data class SystemSettingItem(
    val id: String,
    val key: String,
    val valueJson: String,
    val isPublic: Boolean = false,
    val updatedAt: String = ""
)

data class BlockedUserItem(
    val userId: String,
    val name: String,
    val email: String = "",
    val blockedAt: String = ""
)

@Immutable
data class PlatformPolicyConfig(
    val maintenanceEnabled: Boolean = false,
    val maintenanceBanner: String = "",
    val minAndroidVersion: String = "",
    val forceUpdate: Boolean = false,
    val libraryMaxActiveLoans: Int = 5,
    val libraryLoanDays: Int = 14,
    val libraryReservationDays: Int = 3,
    val registrationOpen: Boolean = true,
    val registrationTermCode: String = "",
    val chatEditWindowMinutes: Int = 15,
    val chatMaxMediaAttachments: Int = 10,
    val supportedLocales: List<String> = listOf("en", "ar"),
    val pusherAppKey: String? = null,
    val pusherCluster: String? = null,
)

@Immutable
data class PaginatedListState(
    val currentPage: Int = 1,
    val lastPage: Int = 1,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val nextCursor: String? = null,
)
