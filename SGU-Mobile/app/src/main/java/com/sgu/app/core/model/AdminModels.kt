package com.sgu.app.core.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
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

@Serializable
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

@Immutable
@Serializable
data class AnalyticsSummary(
    val totalUsers: Int = 0,
    val totalCourses: Int = 0,
    val totalEnrollments: Int = 0,
    val announcementsPublished: Int = 0,
    val eventsTotal: Int = 0,
    val systemTimestamp: String = ""
)
