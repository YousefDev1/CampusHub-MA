package com.sgu.app.core.data

import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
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

    val deptName = dto.department_id?.let { departmentsById[it]?.name }?.takeIf { it.isNotBlank() }.orEmpty()
    val termName = primaryOffering?.term_id?.let { termsById[it]?.name }?.takeIf { it.isNotBlank() }.orEmpty()

    return Course(
        id = dto.effectiveId,
        code = dto.code.ifBlank { dto.effectiveId },
        nameEn = dto.title.ifBlank { dto.code },
        nameAr = dto.title.ifBlank { dto.code },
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
        offeringId = primaryOffering?.effectiveId.orEmpty(),
        numericId = courseNumericId?.takeIf { it.isNotBlank() } ?: dto.id,
        institutionNumericId = dto.institution_id.orEmpty(),
        departmentNumericId = dto.department_id.orEmpty(),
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
    return CourseMaterial(
        id = dto.id,
        courseId = courseId,
        titleEn = dto.title,
        titleAr = dto.title,
        typeEn = if (dto.is_published) "File" else "Draft",
        typeAr = if (dto.is_published) "ملف" else "مسودة",
        fileSize = "",
        uploadedAt = formatTimestamp(dto.created_at),
        uploadedByEn = "",
        uploadedByAr = "",
        weekNumber = 1,
        isDownloaded = false,
        downloadUrl = dto.download_url.orEmpty(),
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

    val courseId = course?.effectiveId ?: dto.course_offering_id ?: dto.effectiveId
    val courseCode = course?.code?.takeIf { it.isNotBlank() } ?: dto.course_offering_id.orEmpty()
    val courseTitle = course?.title?.takeIf { it.isNotBlank() }.orEmpty()
    val statusRaw = dto.status?.takeIf { it.isNotBlank() }.orEmpty()
    val termName = offering?.term_id?.let { termsById[it]?.name }.orEmpty()
    val resolvedStudent = resolveStudentIdentity(
        rawStudentId = dto.student_id,
        currentUser = currentUser,
        usersById = usersById,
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

    val score = dto.numeric_score ?: dto.total_score ?: 0.0
    val resolvedMaxScore = dto.max_score?.takeIf { it > 0.0 } ?: 100.0
    val resolvedWeight = (dto.weight_percentage ?: dto.weight)?.roundToInt()?.coerceIn(0, 100) ?: 0
    val pct = if (resolvedMaxScore > 0.0) (score / resolvedMaxScore) * 100.0 else score
    val letter = dto.letter_grade?.takeIf { it.isNotBlank() }
        ?: SguRepository.scoreToLetterGrade(pct)
    val assessmentLabel = dto.component_type?.takeIf { it.isNotBlank() }?.let { formatStatusLabel(it) }
        ?: course?.title?.takeIf { it.isNotBlank() }.orEmpty()
    val termName = offering?.term_id?.let { termsById[it]?.name }.orEmpty()
    val resolvedStudent = resolveStudentIdentity(
        rawStudentId = dto.student_id?.takeIf { it.isNotBlank() } ?: enrollment?.student_id,
        currentUser = currentUser,
        usersById = usersById,
    )

    return GradeItem(
        id = dto.effectiveId,
        courseId = course?.effectiveId ?: offeringId ?: dto.effectiveId,
        courseCode = course?.code?.takeIf { it.isNotBlank() } ?: offeringId.orEmpty(),
        courseNameEn = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
        courseNameAr = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
        assessmentNameEn = assessmentLabel,
        assessmentNameAr = assessmentLabel,
        score = score,
        maxScore = resolvedMaxScore,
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
        courseworkScore = 0.0,
        finalScore = grade.score,
        totalScore = grade.score,
        maxScore = grade.maxScore,
        letterGrade = grade.letterGrade,
        status = grade.status,
        lastModifiedByEn = "",
        lastModifiedByAr = "",
        updatedAt = grade.updatedAt,
    )
}

fun SguBackendMapper.mapAssignment(
    dto: AssignmentDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
): Assignment {
    val offering = dto.course_offering_id?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
        ?: dto.course_offering_id?.let { coursesById[it] }
    val resolvedId = dto.public_id ?: dto.id ?: fallbackId("asg", dto.title, dto.due_at)

    return Assignment(
        id = resolvedId,
        courseId = course?.effectiveId ?: dto.course_offering_id.orEmpty(),
        courseCode = course?.code?.takeIf { it.isNotBlank() } ?: dto.course_offering_id.orEmpty(),
        titleEn = dto.title,
        titleAr = dto.title,
        descriptionEn = dto.description.orEmpty(),
        descriptionAr = dto.description.orEmpty(),
        dueDate = formatTimestamp(dto.due_at ?: dto.created_at),
        status = mapAssignmentStatus(dto.status),
        maxScore = dto.max_score?.roundToInt()?.takeIf { it > 0 } ?: 100,
    )
}

fun SguBackendMapper.mapAttendance(
    dto: AttendanceRecordDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    enrollmentsById: Map<String, EnrollmentDto> = emptyMap(),
    currentUser: User? = null,
    usersById: Map<String, User> = emptyMap(),
): AttendanceRecord {
    val enrollment = dto.enrollment_id?.let { enrollmentsById[it] }
    val offering = enrollment?.course_offering_id?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
    val status = mapAttendanceStatus(dto.status)
    val present = dto.present_count ?: if (status == AttendanceStatus.PRESENT || status == AttendanceStatus.EXCUSED) 1 else 0
    val absent = dto.absent_count ?: if (status == AttendanceStatus.ABSENT) 1 else 0
    val total = (present + absent).coerceAtLeast(1)
    val resolvedId = dto.public_id ?: dto.id ?: fallbackId("att", dto.enrollment_id, dto.recorded_at)
    val resolvedStudent = resolveStudentIdentity(
        rawStudentId = dto.student_id?.takeIf { it.isNotBlank() } ?: enrollment?.student_id,
        currentUser = currentUser,
        usersById = usersById,
    )

    return AttendanceRecord(
        id = resolvedId,
        courseId = course?.effectiveId ?: offering?.effectiveId ?: dto.enrollment_id.orEmpty(),
        courseCode = course?.code?.takeIf { it.isNotBlank() }.orEmpty(),
        courseNameEn = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
        courseNameAr = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
        date = extractDate(dto.recorded_at ?: dto.created_at),
        status = status,
        attendedSessions = present,
        totalSessions = total,
        studentId = resolvedStudent.studentId,
        studentNameEn = resolvedStudent.nameEn,
        studentNameAr = resolvedStudent.nameAr,
        classSessionId = dto.class_session_id.orEmpty(),
    )
}

fun SguBackendMapper.mapAttendanceExcuse(
    dto: AttendanceExcuseDto,
    usersById: Map<String, User> = emptyMap(),
): AttendanceExcuse {
    val student = dto.student_id?.let { usersById[it] }
    val status = when (dto.status.trim().lowercase()) {
        "approved" -> ExcuseStatus.APPROVED
        "rejected" -> ExcuseStatus.REJECTED
        else -> ExcuseStatus.PENDING
    }
    return AttendanceExcuse(
        id = dto.effectiveId,
        attendanceRecordId = dto.attendance_record_id.orEmpty(),
        studentId = dto.student_id.orEmpty(),
        studentNameEn = dto.student_name?.takeIf { it.isNotBlank() } ?: student?.nameEn.orEmpty(),
        studentNameAr = dto.student_name_ar?.takeIf { it.isNotBlank() }
            ?: student?.nameAr
            ?: dto.student_name.orEmpty(),
        courseCode = dto.course_code.orEmpty(),
        courseNameEn = dto.course_title.orEmpty(),
        courseNameAr = dto.course_title.orEmpty(),
        sessionDate = extractDate(dto.session_date ?: dto.created_at),
        reason = dto.reason,
        status = status,
        attachmentMediaId = dto.attachment_media_id?.takeIf { it.isNotBlank() },
        reviewNote = dto.review_note?.takeIf { it.isNotBlank() },
        submittedAt = formatTimestamp(dto.created_at),
        reviewedAt = dto.reviewed_at?.takeIf { it.isNotBlank() }?.let { formatTimestamp(it) },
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
    val typeAr = if (isLab) "معمل" else "محاضرة"

    return TimetableEntry(
        id = resolvedId,
        courseId = course?.effectiveId ?: resolvedOfferingKey.orEmpty(),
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
    )
}

fun SguBackendMapper.mapTranscriptEntry(grade: GradeItem, credits: Int, gradePoints: Double = SguRepository.letterToGradePoints(grade.letterGrade)): TranscriptEntry {
    return TranscriptEntry(
        id = grade.id,
        semesterEn = grade.semesterEn.ifBlank { "Current Term" },
        semesterAr = grade.semesterAr.ifBlank { "الفصل الحالي" },
        courseCode = grade.courseCode,
        courseNameEn = grade.courseNameEn.ifBlank { grade.courseCode },
        courseNameAr = grade.courseNameAr.ifBlank { grade.courseCode },
        credits = credits.coerceAtLeast(1),
        letterGrade = grade.letterGrade,
        gradePoints = gradePoints,
        semesterGpa = gradePoints,
    )
}

fun SguBackendMapper.mapExamItem(
    dto: ExamSessionDto,
    coursesById: Map<String, CourseDto> = emptyMap(),
    offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    roomsById: Map<String, RoomDto> = emptyMap(),
): ExamItem {
    val offering = dto.course_offering_id?.let { offeringsById[it] }
    val course = offering?.course_id?.let { coursesById[it] }
        ?: dto.course_offering_id?.let { coursesById[it] }
    val examType = dto.exam_type?.takeIf { it.isNotBlank() }.orEmpty()
    val matchedRoom = dto.room_id?.let { roomsById[it] }
    val hall = dto.room_code?.takeIf { it.isNotBlank() }
        ?: extractJsonLabel(dto.room, "code", "room_code", "name", "title")
        ?: matchedRoom?.code.orEmpty()
    val building = dto.building?.takeIf { it.isNotBlank() }
        ?: extractJsonLabel(dto.room, "building", "building_name")
        ?: matchedRoom?.building.orEmpty()
    val resolvedTitle = dto.course_title?.takeIf { it.isNotBlank() }
        ?: dto.title?.takeIf { it.isNotBlank() }
        ?: course?.title.orEmpty()
    val resolvedCode = dto.course_code?.takeIf { it.isNotBlank() }
        ?: course?.code?.takeIf { it.isNotBlank() }.orEmpty()
    val resolvedId = dto.public_id ?: dto.id ?: fallbackId("exam", resolvedTitle.ifBlank { examType }, dto.starts_at)
    val duration = MapperUtils.computeDurationMinutes(dto.starts_at, dto.ends_at)

    return ExamItem(
        id = resolvedId,
        courseId = course?.effectiveId ?: dto.course_offering_public_id ?: dto.course_offering_id.orEmpty(),
        courseCode = resolvedCode,
        courseNameEn = resolvedTitle,
        courseNameAr = resolvedTitle,
        examTypeEn = formatStatusLabel(examType),
        examTypeAr = formatStatusLabel(examType),
        date = extractDate(dto.starts_at),
        time = extractTime(dto.starts_at),
        durationMinutes = duration,
        hall = hall,
        seatNumber = dto.seat_number?.takeIf { it.isNotBlank() }.orEmpty(),
        buildingEn = building,
        buildingAr = building,
    )
}

// -----------------------------------------------------------------------
// Announcements, Events, Library, Community & Notifications
// -----------------------------------------------------------------------

