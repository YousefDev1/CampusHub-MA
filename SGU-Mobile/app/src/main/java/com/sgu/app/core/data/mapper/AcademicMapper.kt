package com.sgu.app.core.data

import com.sgu.app.core.model.*
import com.sgu.app.core.data.mapper.MapperUtils.dayOfWeekLabels
import com.sgu.app.core.data.mapper.MapperUtils.extractJsonLabel
import com.sgu.app.core.data.mapper.MapperUtils.extractTime
import com.sgu.app.core.data.mapper.MapperUtils.fallbackId
import com.sgu.app.core.data.mapper.MapperUtils.formatStatusLabel
import com.sgu.app.core.data.mapper.MapperUtils.formatTimestamp
import com.sgu.app.core.data.mapper.MapperUtils.mapEnrollmentStatusAr
import com.sgu.app.core.data.mapper.MapperUtils.sanitizeDisplayLabel
import com.sgu.app.core.network.*
import kotlin.math.roundToInt


fun SguBackendMapper.mapCourse(
    dto: CourseDto,
    offerings: List<CourseOfferingDto> = emptyList(),
    enrolledOfferingIds: Set<String> = emptySet(),
    departmentsById: Map<String, DepartmentDto> = emptyMap(),
    termsById: Map<String, TermDto> = emptyMap(),
    isSingleCourseCatalog: Boolean = false,
    hasAnyActiveEnrollment: Boolean = false,
    courseNumericId: String? = null,
    offeringNumericIdsByOfferingId: Map<String, String> = emptyMap(),
    classSessions: List<ClassSessionDto> = emptyList(),
    sectionToOfferingId: Map<String, String> = emptyMap(),
    currentTermId: String? = null,
): Course {
    val directOfferings = offerings.filter { offering ->
        offering.course_id == dto.id ||
            offering.course_id == dto.public_id ||
            (!courseNumericId.isNullOrBlank() && offering.course_id == courseNumericId)
    }
    val primaryOffering = directOfferings.firstOrNull { offering ->
        offering.status.equals("open", ignoreCase = true) &&
            (currentTermId.isNullOrBlank() || offering.term_id == currentTermId)
    } ?: directOfferings.firstOrNull { offering ->
        offering.status.equals("open", ignoreCase = true)
    } ?: directOfferings.firstOrNull()

    val isEnrolled = directOfferings.any { offering ->
        val numericOffId = offeringNumericIdsByOfferingId[offering.effectiveId]
        offering.id in enrolledOfferingIds ||
            offering.effectiveId in enrolledOfferingIds ||
            (numericOffId != null && numericOffId in enrolledOfferingIds)
    }

    val offeringMatchKeys = buildSet {
        directOfferings.forEach { offering ->
            add(offering.id)
            add(offering.effectiveId)
            offeringNumericIdsByOfferingId[offering.effectiveId]?.let { add(it) }
        }
    }
    val offeringSessions = if (offeringMatchKeys.isEmpty() || classSessions.isEmpty()) {
        emptyList()
    } else {
        classSessions.filter { session ->
            val resolvedOfferingKey = session.course_offering_id
                ?: session.course_section_id?.let { sectionToOfferingId[it] }
            resolvedOfferingKey != null && resolvedOfferingKey in offeringMatchKeys
        }
    }
    val instructorName = offeringSessions
        .map { resolveClassSessionInstructor(it) }
        .firstOrNull { it.isNotBlank() }
        .orEmpty()
    val (scheduleEn, scheduleAr) = buildCourseScheduleSummary(offeringSessions)

    val matchedDept = dto.department_id?.let { departmentsById[it] }
    val deptName = dto.department_name?.takeIf { it.isNotBlank() }
        ?: matchedDept?.name?.takeIf { it.isNotBlank() }.orEmpty()
    val facultyId = dto.faculty_id?.takeIf { it.isNotBlank() }
        ?: matchedDept?.faculty_id.orEmpty()
    val facultyCode = dto.faculty_code?.takeIf { it.isNotBlank() }.orEmpty()
    val facultyName = dto.faculty_name?.takeIf { it.isNotBlank() }.orEmpty()
    val termName = primaryOffering?.term_id?.let { termsById[it]?.name }?.takeIf { it.isNotBlank() }.orEmpty()

    return Course(
        id = dto.effectiveId,
        code = sanitizeDisplayLabel(dto.code),
        nameEn = dto.title.ifBlank { sanitizeDisplayLabel(dto.code) },
        nameAr = dto.title.ifBlank { sanitizeDisplayLabel(dto.code) },
        credits = dto.credits.roundToInt(),
        instructorEn = instructorName,
        instructorAr = instructorName,
        departmentEn = deptName,
        departmentAr = deptName,
        semesterEn = termName,
        semesterAr = termName,
        enrolledCount = primaryOffering?.enrolled_count ?: 0,
        capacity = primaryOffering?.capacity ?: 0,
        progress = 0f,
        isEnrolled = isEnrolled,
        scheduleSummaryEn = scheduleEn,
        scheduleSummaryAr = scheduleAr,
        offeringId = primaryOffering?.effectiveId ?: dto.primary_offering_id.orEmpty(),
        numericId = courseNumericId?.takeIf { it.isNotBlank() } ?: dto.id,
        institutionNumericId = dto.institution_id.orEmpty(),
        departmentId = dto.department_id.orEmpty(),
        facultyId = facultyId,
        facultyCode = facultyCode,
        facultyNameEn = facultyName,
        facultyNameAr = facultyName,
        isArchived = dto.is_archived || !dto.deleted_at.isNullOrBlank(),
    )
}

internal fun SguBackendMapper.resolveClassSessionInstructor(dto: ClassSessionDto): String =
    dto.instructor_name?.takeIf { it.isNotBlank() }
        ?: extractJsonLabel(dto.instructor, "name", "full_name", "title").orEmpty()

internal fun SguBackendMapper.buildCourseScheduleSummary(sessions: List<ClassSessionDto>): Pair<String, String> {
    if (sessions.isEmpty()) return "" to ""
    val parts = sessions.mapNotNull { session ->
        val start = extractTime(session.starts_at)
        val end = extractTime(session.ends_at)
        if (start.isBlank()) return@mapNotNull null
        val dayIndex = (session.day_of_week ?: 0).coerceIn(0, 6)
        val (dayEn, dayAr) = dayOfWeekLabels(dayIndex)
        val timeRange = if (end.isNotBlank()) "$start–$end" else start
        "${dayEn.take(3)} $timeRange" to "$dayAr $timeRange"
    }.distinct().take(2)
    if (parts.isEmpty()) return "" to ""
    return parts.joinToString(" · ") { it.first } to parts.joinToString(" · ") { it.second }
}

fun SguBackendMapper.mapCourseMaterial(dto: CourseMaterialDto, courseId: String): CourseMaterial {
    val resolvedUrl = dto.download_url?.takeIf { it.isNotBlank() } ?: dto.external_url.orEmpty()
    val isLink = dto.external_url?.isNotBlank() == true && dto.media_file_id.isNullOrBlank()
    val formattedSize = dto.size_bytes?.takeIf { it > 0 }?.let { bytes ->
        when {
            bytes >= 1_048_576L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> "${(bytes / 1_024L).coerceAtLeast(1)} KB"
            else -> "$bytes B"
        }
    }.orEmpty()
    return CourseMaterial(
        id = dto.id,
        courseId = courseId,
        titleEn = dto.title,
        titleAr = dto.title,
        typeEn = when {
            !dto.is_published -> "Draft"
            isLink -> "Link"
            else -> dto.file_name?.substringAfterLast('.', "")?.uppercase()?.takeIf { it.length in 2..5 } ?: "File"
        },
        typeAr = when {
            !dto.is_published -> "Draft"
            isLink -> "Link"
            else -> dto.file_name?.substringAfterLast('.', "")?.uppercase()?.takeIf { it.length in 2..5 } ?: "File"
        },
        fileSize = formattedSize,
        uploadedAt = formatTimestamp(dto.created_at),
        uploadedByEn = dto.file_name.orEmpty(),
        uploadedByAr = dto.file_name.orEmpty(),
        weekNumber = 1,
        isDownloaded = false,
        downloadUrl = resolvedUrl,
        mediaFileId = dto.media_file_id.orEmpty(),
        courseOfferingId = dto.course_offering_id.orEmpty(),
    )
}

fun SguBackendMapper.mapEnrollment(
    dto: EnrollmentDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    currentUser: User? = null,
    termsById: Map<String, TermDto> = emptyMap(),
    usersById: Map<String, User> = emptyMap(),
): EnrollmentRecord {
    val offering = dto.course_offering_id?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
        ?: dto.course_offering_id?.let { coursesById[it] }

    val courseId = dto.course_id?.takeIf { it.isNotBlank() }
        ?: course?.effectiveId
        ?: dto.course_offering_id
        ?: dto.effectiveId
    val courseCode = sanitizeDisplayLabel(dto.course_code)
        .ifBlank { sanitizeDisplayLabel(course?.code) }
    val courseTitle = sanitizeDisplayLabel(dto.course_name)
        .ifBlank { course?.title?.takeIf { it.isNotBlank() }.orEmpty() }
    val statusRaw = dto.status?.takeIf { it.isNotBlank() }.orEmpty()
    val termName = offering?.term_id?.let { termsById[it]?.name }.orEmpty()
    val resolvedStudent = resolveStudentIdentity(
        rawStudentId = dto.student_id,
        currentUser = currentUser,
        usersById = usersById,
        dtoStudentName = dto.student_name,
        dtoStudentNameAr = dto.student_name_ar,
        dtoStudentNumber = dto.student_number,
    )

    return EnrollmentRecord(
        id = dto.effectiveId,
        courseId = courseId,
        courseCode = courseCode,
        courseNameEn = courseTitle,
        courseNameAr = courseTitle,
        studentId = resolvedStudent.studentId,
        studentNameEn = resolvedStudent.nameEn,
        studentNameAr = resolvedStudent.nameAr,
        semesterEn = termName,
        semesterAr = termName,
        credits = course?.credits?.roundToInt() ?: 0,
        statusEn = formatStatusLabel(statusRaw),
        statusAr = mapEnrollmentStatusAr(statusRaw),
        enrolledAt = formatTimestamp(dto.enrolled_at ?: dto.created_at),
        hasGrades = dto.has_grades,
    )
}

// -----------------------------------------------------------------------
// Grades, Assignments & Attendance
// -----------------------------------------------------------------------

fun SguBackendMapper.mapGrade(
    dto: GradeDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    enrollmentsById: Map<String, EnrollmentDto> = emptyMap(),
    currentUser: User? = null,
    termsById: Map<String, TermDto> = emptyMap(),
    usersById: Map<String, User> = emptyMap(),
): GradeItem {
    val enrollment = dto.enrollment_id?.let { enrollmentsById[it] }
    val offeringId = dto.course_offering_id ?: enrollment?.course_offering_id
    val offering = offeringId?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
        ?: offeringId?.let { coursesById[it] }

    val coursework = dto.coursework_score ?: 0.0
    val finalExam = dto.final_score ?: 0.0
    val score = dto.numeric_score ?: dto.total_score ?: (coursework + finalExam)
    val resolvedMaxScore = dto.max_score?.takeIf { it > 0.0 } ?: 100.0
    val resolvedWeight = (dto.weight_percentage ?: dto.weight)?.roundToInt()?.coerceIn(0, 100) ?: 0
    val pct = if (resolvedMaxScore > 0.0) (score / resolvedMaxScore) * 100.0 else score
    val letter = dto.letter_grade?.takeIf { it.isNotBlank() }
        ?: SguRepository.scoreToLetterGrade(pct)
    val assessmentLabel = dto.component_type?.takeIf { it.isNotBlank() }?.let { formatStatusLabel(it) }
        ?: sanitizeDisplayLabel(dto.course_name).ifBlank { course?.title?.takeIf { it.isNotBlank() }.orEmpty() }
    val termName = sanitizeDisplayLabel(dto.term_name)
        .ifBlank { offering?.term_id?.let { termsById[it]?.name }.orEmpty() }
    val resolvedStudent = resolveStudentIdentity(
        rawStudentId = dto.student_id?.takeIf { it.isNotBlank() } ?: enrollment?.student_id,
        currentUser = currentUser,
        usersById = usersById,
        dtoStudentName = dto.student_name,
        dtoStudentNameAr = dto.student_name_ar,
        dtoStudentNumber = dto.student_number,
    )
    val resolvedCourseCode = sanitizeDisplayLabel(dto.course_code)
        .ifBlank { sanitizeDisplayLabel(course?.code) }
    val resolvedCourseTitle = sanitizeDisplayLabel(dto.course_name)
        .ifBlank { course?.title?.takeIf { it.isNotBlank() }.orEmpty() }

    return GradeItem(
        id = dto.effectiveId,
        courseId = course?.effectiveId ?: offeringId ?: dto.effectiveId,
        courseCode = resolvedCourseCode,
        courseNameEn = resolvedCourseTitle,
        courseNameAr = resolvedCourseTitle,
        assessmentNameEn = assessmentLabel,
        assessmentNameAr = assessmentLabel,
        score = score,
        maxScore = resolvedMaxScore,
        courseworkScore = coursework,
        finalScore = finalExam,
        weightPercentage = resolvedWeight,
        letterGrade = letter,
        status = mapGradeStatus(dto.status),
        semesterEn = termName,
        semesterAr = termName,
        feedbackEn = (dto.feedback ?: dto.reason).orEmpty(),
        feedbackAr = (dto.feedback ?: dto.reason).orEmpty(),
        updatedAt = formatTimestamp(dto.published_at ?: dto.updated_at ?: dto.created_at),
        studentId = resolvedStudent.studentId,
        studentNameEn = resolvedStudent.nameEn,
        studentNameAr = resolvedStudent.nameAr,
    )
}

fun SguBackendMapper.mapStudentGradeRow(
    dto: GradeDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    enrollmentsById: Map<String, EnrollmentDto> = emptyMap(),
    currentUser: User? = null,
    termsById: Map<String, TermDto> = emptyMap(),
    usersById: Map<String, User> = emptyMap(),
): StudentGradeRow {
    val grade = mapGrade(
        dto = dto,
        coursesById = coursesById,
        offeringsById = offeringsById,
        enrollmentsById = enrollmentsById,
        currentUser = currentUser,
        termsById = termsById,
        usersById = usersById,
    )
    return StudentGradeRow(
        id = grade.id,
        courseId = grade.courseId,
        courseCode = grade.courseCode,
        studentId = grade.studentId,
        studentNameEn = grade.studentNameEn,
        studentNameAr = grade.studentNameAr,
        assessmentNameEn = grade.assessmentNameEn,
        assessmentNameAr = grade.assessmentNameAr,
        midtermScore = 0.0,
        courseworkScore = grade.courseworkScore,
        finalScore = if (grade.finalScore > 0.0 || grade.courseworkScore > 0.0) grade.finalScore else grade.score,
        totalScore = grade.score,
        maxScore = grade.maxScore,
        letterGrade = grade.letterGrade,
        status = grade.status,
        lastModifiedByEn = "",
        lastModifiedByAr = "",
        updatedAt = grade.updatedAt,
    )
}

// -----------------------------------------------------------------------
// Timetable & Exams
// -----------------------------------------------------------------------

fun SguBackendMapper.mapTimetableEntry(
    dto: ClassSessionDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    roomsById: Map<String, RoomDto> = emptyMap(),
    sectionToOfferingId: Map<String, String> = emptyMap(),
): TimetableEntry {
    val resolvedOfferingKey = dto.course_offering_id
        ?: dto.course_section_id?.let { sectionToOfferingId[it] }
        ?: dto.course_section_id
    val offering = resolvedOfferingKey?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
        ?: resolvedOfferingKey?.let { coursesById[it] }

    val dayIndex = ((dto.day_of_week ?: 0).coerceIn(0, 6))
    val (dayEn, dayAr) = dayOfWeekLabels(dayIndex)
    val matchedRoom = dto.room_id?.let { roomsById[it] }
    val roomLabel = dto.room_code?.takeIf { it.isNotBlank() }
        ?: extractJsonLabel(dto.room, "code", "room_code", "name", "title")
        ?: matchedRoom?.code.orEmpty()
    val buildingLabel = dto.building?.takeIf { it.isNotBlank() }
        ?: extractJsonLabel(dto.room, "building", "building_name")
        ?: matchedRoom?.building.orEmpty()
    val instructorLabel = resolveClassSessionInstructor(dto)
    val title = dto.course_title?.takeIf { it.isNotBlank() }
        ?: dto.title?.takeIf { it.isNotBlank() }
        ?: course?.title.orEmpty()
    val resolvedId = dto.public_id ?: dto.id ?: fallbackId("cls", resolvedOfferingKey, dto.starts_at)
    val isLab = matchedRoom?.room_type?.contains("lab", ignoreCase = true) == true
    val typeEn = if (isLab) "Lab" else "Lecture"
    val typeAr = if (isLab) "Lab" else "Lecture"

    return TimetableEntry(
        id = resolvedId,
        courseId = dto.course_id?.takeIf { it.isNotBlank() } ?: course?.effectiveId ?: resolvedOfferingKey.orEmpty(),
        courseCode = dto.course_code?.takeIf { it.isNotBlank() }
            ?: course?.code?.takeIf { it.isNotBlank() }.orEmpty(),
        courseNameEn = title,
        courseNameAr = title,
        dayOfWeekEn = dayEn,
        dayOfWeekAr = dayAr,
        startTime = extractTime(dto.starts_at),
        endTime = extractTime(dto.ends_at),
        room = roomLabel,
        buildingEn = buildingLabel,
        buildingAr = buildingLabel,
        typeEn = typeEn,
        typeAr = typeAr,
        instructorEn = instructorLabel,
        instructorAr = instructorLabel,
        dayIndex = dayIndex,
        offeringId = offering?.effectiveId ?: resolvedOfferingKey.orEmpty(),
        facultyId = dto.faculty_id?.takeIf { it.isNotBlank() } ?: course?.faculty_id.orEmpty(),
        facultyNameEn = dto.faculty_name?.takeIf { it.isNotBlank() } ?: course?.faculty_name.orEmpty(),
        roomId = dto.room_id.orEmpty(),
        instructorId = dto.instructor_user_id?.takeIf { it.isNotBlank() } ?: dto.instructor_employee_id.orEmpty(),
        sectionId = dto.course_section_id.orEmpty(),
    )
}

fun SguBackendMapper.mapTranscriptEntry(grade: GradeItem, credits: Int, gradePoints: Double = SguRepository.letterToGradePoints(grade.letterGrade)): TranscriptEntry {
    return TranscriptEntry(
        id = grade.id,
        semesterEn = grade.semesterEn.ifBlank { "Current Term" },
        semesterAr = grade.semesterAr.ifBlank { "Current Term" },
        courseCode = grade.courseCode,
        courseNameEn = grade.courseNameEn.ifBlank { grade.courseCode },
        courseNameAr = grade.courseNameAr.ifBlank { grade.courseCode },
        credits = credits.coerceAtLeast(1),
        letterGrade = grade.letterGrade,
        gradePoints = gradePoints,
        semesterGpa = gradePoints,
    )
}

// -----------------------------------------------------------------------
// Announcements, Events, Library, Community & Notifications
// -----------------------------------------------------------------------

