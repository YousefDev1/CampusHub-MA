package com.sgu.app.core.model

import androidx.compose.runtime.Immutable

enum class AnnouncementScope(
    val labelEn: String,
    val labelAr: String
) {
    UNIVERSITY("University", "الجامعة"),
    FACULTY("Faculty", "الكلية"),
    DEPARTMENT("Department", "القسم"),
    COURSE("Course", "المقرر")
}

@Immutable
data class Announcement(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val bodyEn: String,
    val bodyAr: String,
    val scope: AnnouncementScope,
    val authorEn: String,
    val authorAr: String,
    val authorRole: UserRole,
    val timestamp: String,
    val isPinned: Boolean = false,
    val courseCode: String? = null,
    val facultyEn: String? = null,
    val facultyAr: String? = null,
    val departmentEn: String? = null,
    val departmentAr: String? = null,
    val isRead: Boolean = false,
    val attachmentName: String? = null
)

data class SguEvent(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val descriptionEn: String,
    val descriptionAr: String,
    val date: String,
    val time: String,
    val locationEn: String,
    val locationAr: String,
    val categoryEn: String,
    val categoryAr: String,
    val organizerEn: String,
    val organizerAr: String,
    val attendeesCount: Int,
    val isRegistered: Boolean,
    val capacity: Int = 0,
    val isCheckedIn: Boolean = false,
    val ticketCode: String = "",
    val agendaEn: List<String> = emptyList(),
    val agendaAr: List<String> = emptyList(),
    val isFeatured: Boolean = false
)

data class EventFeedback(
    val id: String,
    val eventId: String,
    val authorNameEn: String,
    val authorNameAr: String,
    val rating: Int,
    val commentEn: String,
    val commentAr: String,
    val timestamp: String
)

data class DepartmentContact(
    val id: String,
    val departmentEn: String,
    val departmentAr: String,
    val headNameEn: String,
    val headNameAr: String,
    val email: String,
    val phone: String,
    val officeLocationEn: String,
    val officeLocationAr: String,
    val officeHoursEn: String,
    val officeHoursAr: String,
    val facultyEn: String,
    val facultyAr: String
)
