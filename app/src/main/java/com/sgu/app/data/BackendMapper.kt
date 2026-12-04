package com.sgu.app.data

import com.sgu.app.data.mapper.MapperUtils
import com.sgu.app.model.*
import com.sgu.app.network.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure mapping functions translating live Campus Hub API (`api/v1`) DTOs into SGU domain models.
 */
object BackendMapper {

    // -----------------------------------------------------------------------
    // Role & Status Mappers (13 Backend System Roles)
    // -----------------------------------------------------------------------

    fun mapRoleSlug(slug: String?): UserRole {
        return when (slug?.trim()?.lowercase()) {
            "student" -> UserRole.STUDENT
            "instructor", "teaching_assistant", "ta", "lecturer", "faculty",
            "professor", "assistant_professor", "associate_professor", "doctor" -> UserRole.TEACHING_ASSISTANT
            "admin", "super_admin", "administrator", "system_admin",
            "university_admin", "campus_admin", "faculty_admin",
            "dean", "faculty_dean", "dean_of_faculty" -> UserRole.ADMIN
            "academic_affairs", "staff_academic_affairs", "registrar",
            "academic_advisor", "finance_officer", "finance", "finance_staff" -> UserRole.STAFF_ACADEMIC_AFFAIRS
            "student_affairs", "student_affairs_staff", "staff_student_affairs" -> UserRole.STAFF_STUDENT_AFFAIRS
            "dept_head", "department_head", "staff_dept_head", "head", "head_of_department" -> UserRole.STAFF_DEPT_HEAD
            "support_agent", "support", "staff_support", "helpdesk",
            "it_support", "technical_support", "it_staff" -> UserRole.STAFF_SUPPORT
            else -> UserRole.STUDENT
        }
    }

    fun mapGradeStatus(status: String?): GradeStatus {
        return when (status?.trim()?.lowercase()) {
            "draft" -> GradeStatus.DRAFT
            "submitted", "pending_approval" -> GradeStatus.SUBMITTED
            "approved" -> GradeStatus.APPROVED
            "published", "final" -> GradeStatus.PUBLISHED
            else -> GradeStatus.DRAFT
        }
    }

    fun mapAssignmentStatus(status: String?): AssignmentStatus {
        return when (status?.trim()?.lowercase()) {
            "submitted", "completed", "turned_in" -> AssignmentStatus.SUBMITTED
            "graded", "evaluated" -> AssignmentStatus.GRADED
            "late", "overdue" -> AssignmentStatus.LATE
            else -> AssignmentStatus.PENDING
        }
    }

    fun mapAttendanceStatus(status: String?): AttendanceStatus {
        return when (status?.trim()?.lowercase()) {
            "present", "attended" -> AttendanceStatus.PRESENT
            "absent", "missed" -> AttendanceStatus.ABSENT
            "excused" -> AttendanceStatus.EXCUSED
            "late", "tardy" -> AttendanceStatus.LATE
            else -> AttendanceStatus.ABSENT
        }
    }

    // -----------------------------------------------------------------------
    // User & Auth
    // -----------------------------------------------------------------------

    fun mapUser(
        dto: AuthMeDto,
        totalRequiredCredits: Int = 0,
        institutionNumericId: String = "",
        studentNumericId: String = "",
    ): User {
        val primaryRole = selectPrimaryRole(dto.roles)
        val role = mapRoleSlug(primaryRole?.slug)
        val ap = dto.academic_profile
        val institutionName = dto.institution?.name?.takeIf { it.isNotBlank() }.orEmpty()
        val facultyName = (dto.faculty_name ?: ap?.faculty_name)?.takeIf { it.isNotBlank() } ?: institutionName
        val deptName = (dto.department_name ?: ap?.department_name)?.takeIf { it.isNotBlank() }
            ?: primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()
        val nameAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: dto.name
        val bio = dto.bio.orEmpty()
        val resolvedUniversityId = (dto.university_id ?: ap?.university_id)?.takeIf { it.isNotBlank() }
            ?: dto.user_code?.takeIf { it.isNotBlank() }
            ?: dto.public_id
            ?: dto.effectiveId
        val resolvedStudentNumId = (dto.student_id ?: ap?.student_id)?.takeIf { it.isNotBlank() }
            ?: studentNumericId
        val resolvedAcademicLevel = (dto.academic_level ?: ap?.academic_level)?.takeIf { it.isNotBlank() }
        val resolvedAdvisor = (dto.advisor_name ?: ap?.advisor_name)?.takeIf { it.isNotBlank() }
        val resolvedGpa = dto.gpa ?: ap?.gpa
        val resolvedCompletedCredits = dto.completed_credits ?: ap?.completed_credits ?: 0
        val resolvedRequiredCredits = (dto.total_required_credits ?: ap?.total_required_credits)
            ?.takeIf { it > 0 } ?: totalRequiredCredits

        return User(
            id = dto.effectiveId,
            nameEn = dto.name,
            nameAr = nameAr,
            email = dto.email,
            role = role,
            universityId = resolvedUniversityId,
            facultyEn = facultyName,
            facultyAr = facultyName,
            departmentEn = deptName.ifBlank { role.displayNameEn },
            departmentAr = deptName.ifBlank { role.displayNameAr },
            avatarInitials = initialsFromName(dto.name),
            academicLevelEn = resolvedAcademicLevel,
            academicLevelAr = resolvedAcademicLevel,
            gpa = resolvedGpa,
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            bioEn = bio,
            bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
            advisorNameEn = resolvedAdvisor,
            advisorNameAr = resolvedAdvisor,
            completedCredits = resolvedCompletedCredits,
            totalRequiredCredits = resolvedRequiredCredits,
            isActive = dto.status.equals("active", ignoreCase = true),
            twoFactorEnabled = dto.two_factor_enabled,
            avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
            preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
            timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
            institutionNumericId = institutionNumericId,
            studentNumericId = resolvedStudentNumId,
        )
    }

    fun mapUser(dto: AuthLoginUserDto, role: UserRole = UserRole.STUDENT): User {
        val nameAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: dto.name
        val bio = dto.bio.orEmpty()
        return User(
            id = dto.effectiveId,
            nameEn = dto.name,
            nameAr = nameAr,
            email = dto.email,
            role = role,
            universityId = dto.user_code?.takeIf { it.isNotBlank() } ?: dto.public_id ?: dto.effectiveId,
            facultyEn = "",
            facultyAr = "",
            departmentEn = role.displayNameEn,
            departmentAr = role.displayNameAr,
            avatarInitials = initialsFromName(dto.name),
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            bioEn = bio,
            bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
            totalRequiredCredits = 0,
            isActive = dto.status.equals("active", ignoreCase = true),
            twoFactorEnabled = dto.two_factor_enabled,
            avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
            preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
            timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
            institutionNumericId = dto.institution_id.orEmpty(),
        )
    }

    fun mapDirectoryUser(dto: DirectoryUserDto, institutionName: String = ""): User {
        val primaryRole = selectPrimaryRole(dto.roles)
        val role = mapRoleSlug(primaryRole?.slug)
        val deptName = primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()
        val displayEn = dto.name.ifBlank { dto.email }
        val displayAr = dto.name_ar?.takeIf { it.isNotBlank() } ?: displayEn
        val bio = dto.bio.orEmpty()

        return User(
            id = dto.effectiveId,
            nameEn = displayEn,
            nameAr = displayAr,
            email = dto.email,
            role = role,
            universityId = dto.public_id ?: dto.effectiveId,
            facultyEn = institutionName,
            facultyAr = institutionName,
            departmentEn = deptName.ifBlank { role.displayNameEn },
            departmentAr = deptName.ifBlank { role.displayNameAr },
            avatarInitials = initialsFromName(displayEn),
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            bioEn = bio,
            bioAr = dto.bio_ar?.takeIf { it.isNotBlank() } ?: bio,
            totalRequiredCredits = 0,
            isActive = dto.status.equals("active", ignoreCase = true),
            twoFactorEnabled = dto.two_factor_enabled,
            avatarMediaId = dto.avatar_media_id?.takeIf { it.isNotBlank() },
            preferredLocale = dto.preferred_locale?.takeIf { it.isNotBlank() } ?: "en",
            timezone = dto.timezone?.takeIf { it.isNotBlank() } ?: "UTC",
        )
    }

    private fun selectPrimaryRole(roles: List<AuthRoleDto>): AuthRoleDto? {
        if (roles.isEmpty()) return null
        val priority = listOf(
            "super_admin", "university_admin", "campus_admin", "faculty_admin", "admin",
            "academic_affairs", "registrar", "department_head", "dept_head",
            "student_affairs_staff", "student_affairs", "finance_officer",
            "support_agent", "academic_advisor", "instructor", "teaching_assistant", "student"
        )
        return roles.minByOrNull { role ->
            val idx = priority.indexOf(role.slug.trim().lowercase())
            if (idx >= 0) idx else Int.MAX_VALUE
        } ?: roles.first()
    }

    // -----------------------------------------------------------------------
    // Courses, Offerings, Materials & Enrollments
    // -----------------------------------------------------------------------

    fun mapCourse(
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
            institutionNumericId = dto.institution_id.orEmpty(),
            departmentNumericId = dto.department_id.orEmpty(),
        )
    }

    private fun resolveClassSessionInstructor(dto: ClassSessionDto): String =
        dto.instructor_name?.takeIf { it.isNotBlank() }
            ?: extractJsonLabel(dto.instructor, "name", "full_name", "title").orEmpty()

    private fun buildCourseScheduleSummary(sessions: List<ClassSessionDto>): Pair<String, String> {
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

    fun mapCourseMaterial(dto: CourseMaterialDto, courseId: String): CourseMaterial {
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

    fun mapEnrollment(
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

    fun mapGrade(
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
        val letter = dto.letter_grade?.takeIf { it.isNotBlank() }
            ?: CampusRepository.scoreToLetterGrade(score)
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
            assessmentNameEn = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
            assessmentNameAr = course?.title?.takeIf { it.isNotBlank() }.orEmpty(),
            score = score,
            maxScore = 100.0,
            weightPercentage = 100,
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

    fun mapStudentGradeRow(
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

    fun mapAssignment(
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

    fun mapAttendance(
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

    // -----------------------------------------------------------------------
    // Timetable & Exams
    // -----------------------------------------------------------------------

    fun mapTimetableEntry(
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
            courseCode = course?.code?.takeIf { it.isNotBlank() }.orEmpty(),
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
        )
    }

    fun mapTranscriptEntry(grade: GradeItem, credits: Int, gradePoints: Double = CampusRepository.letterToGradePoints(grade.letterGrade)): TranscriptEntry {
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

    fun mapExamItem(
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

    fun mapAnnouncement(dto: AnnouncementDto, usersById: Map<String, User> = emptyMap()): Announcement {
        val resolvedId = dto.effectiveId ?: fallbackId("ann", dto.title, dto.created_at)
        val authorUser = dto.author_id?.let { usersById[it] }
        val authorLabel = authorUser?.nameEn ?: dto.author_id?.let { "#$it" }.orEmpty()
        val mappedScope = when (dto.scope?.trim()?.lowercase()) {
            "faculty" -> AnnouncementScope.FACULTY
            "department" -> AnnouncementScope.DEPARTMENT
            "course" -> AnnouncementScope.COURSE
            else -> AnnouncementScope.UNIVERSITY
        }

        return Announcement(
            id = resolvedId,
            titleEn = dto.title,
            titleAr = dto.title_ar?.takeIf { it.isNotBlank() } ?: dto.title,
            bodyEn = dto.body,
            bodyAr = dto.body_ar?.takeIf { it.isNotBlank() } ?: dto.body,
            scope = mappedScope,
            courseCode = dto.course_code?.takeIf { it.isNotBlank() } ?: dto.course_offering_id?.takeIf { it.isNotBlank() },
            authorEn = authorLabel,
            authorAr = authorUser?.nameAr ?: authorLabel,
            authorRole = authorUser?.role ?: UserRole.ADMIN,
            timestamp = formatTimestamp(dto.published_at ?: dto.created_at ?: dto.updated_at),
            isPinned = dto.is_pinned,
            isRead = dto.is_read ?: false,
        )
    }

    fun mapEvent(dto: EventDto): CampusEvent {
        val resolvedId = dto.effectiveId ?: fallbackId("evt", dto.title, dto.starts_at)
        val startDate = extractDate(dto.starts_at)
        val startTime = extractTime(dto.starts_at)
        val endTime = extractTime(dto.ends_at)
        val timeRange = when {
            startTime.isNotBlank() && endTime.isNotBlank() -> "$startTime - $endTime"
            startTime.isNotBlank() -> startTime
            else -> ""
        }
        val location = dto.location?.takeIf { it.isNotBlank() }.orEmpty()

        return CampusEvent(
            id = resolvedId,
            titleEn = dto.title,
            titleAr = dto.title,
            descriptionEn = dto.description.orEmpty(),
            descriptionAr = dto.description.orEmpty(),
            date = startDate,
            time = timeRange,
            locationEn = location,
            locationAr = location,
            categoryEn = "",
            categoryAr = "",
            organizerEn = "",
            organizerAr = "",
            attendeesCount = dto.registered_count,
            isRegistered = dto.is_registered,
            capacity = dto.capacity ?: 0,
            isCheckedIn = dto.is_checked_in,
            ticketCode = dto.my_registration_id.orEmpty(),
        )
    }

    fun mapLibraryBook(
        dto: LibraryBookDto,
        activeLoan: LibraryLoanDto? = null,
        reservation: LibraryReservationDto? = null,
    ): LibraryBook {
        val authorFromArray = dto.authors.firstNotNullOfOrNull { el ->
            extractJsonLabel(el, "name", "full_name", "title")
        }
        val author = dto.author?.takeIf { it.isNotBlank() } ?: authorFromArray.orEmpty()
        val category = dto.category?.takeIf { it.isNotBlank() }.orEmpty()

        return LibraryBook(
            id = dto.effectiveId,
            titleEn = dto.title,
            titleAr = dto.title,
            authorEn = author,
            authorAr = author,
            isbn = dto.isbn.orEmpty(),
            categoryEn = category,
            categoryAr = category,
            isAvailable = dto.available_copies > 0,
            dueDate = activeLoan?.due_at?.let { extractDate(it) },
            borrowedByMe = activeLoan != null,
            shelfLocation = "",
            copiesAvailable = dto.available_copies,
            totalCopies = dto.total_copies.coerceAtLeast(dto.available_copies),
            isReserved = reservation != null && reservation.status.equals("reserved", ignoreCase = true),
            activeLoanId = activeLoan?.effectiveId,
            reservationId = reservation?.effectiveId,
        )
    }

    fun mapLibraryLoanHistory(
        dto: LibraryLoanDto,
        booksById: Map<String, LibraryBookDto> = emptyMap(),
    ): LibraryLoanHistoryItem {
        val book = dto.book ?: dto.book_id?.let { booksById[it] }
        val title = dto.book_title?.takeIf { it.isNotBlank() } ?: book?.title.orEmpty()
        val author = book?.author ?: book?.authors?.firstNotNullOfOrNull {
            extractJsonLabel(it, "name", "full_name")
        }.orEmpty()
        val statusRaw = dto.status?.trim()?.lowercase().orEmpty()
        val (statusEn, statusAr) = when (statusRaw) {
            "returned" -> "Returned" to "تم الإرجاع"
            "overdue" -> "Overdue" to "متأخر"
            else -> "Borrowed" to "مستعار"
        }
        return LibraryLoanHistoryItem(
            id = dto.effectiveId ?: fallbackId("loan", dto.book_copy_id, dto.borrowed_at),
            bookCopyId = dto.book_copy_id.orEmpty(),
            titleEn = title,
            titleAr = title,
            authorEn = author,
            authorAr = author,
            borrowedDate = extractDate(dto.borrowed_at ?: dto.created_at),
            returnedDate = extractDate(dto.returned_at),
            dueDate = extractDate(dto.due_at),
            statusEn = statusEn,
            statusAr = statusAr,
        )
    }

    fun mapCommunityPost(
        dto: CommunityPostDto,
        usersById: Map<String, User> = emptyMap(),
        savedPostIds: Set<String> = emptySet(),
    ): SocialPost {
        val postId = dto.effectiveId
        val authorUser = dto.author_id?.let { usersById[it] }
        val authorLabel = dto.author?.name?.takeIf { it.isNotBlank() }
            ?: authorUser?.nameEn
            ?: dto.author_id?.let { "#$it" }.orEmpty()
        val authorLabelAr = dto.author?.name_ar?.takeIf { it.isNotBlank() }
            ?: authorUser?.nameAr
            ?: authorLabel
        val authorRole = dto.author?.role?.let { mapRoleSlug(it) }
            ?: authorUser?.role
            ?: UserRole.STUDENT
        val text = dto.content?.takeIf { it.isNotBlank() } ?: dto.body.orEmpty()
        val tags = extractHashtags(text)
        val (categoryEn, categoryAr) = inferCommunityCategory(tags)
        return SocialPost(
            id = postId,
            authorNameEn = authorLabel,
            authorNameAr = authorLabelAr,
            authorRole = authorRole,
            authorAvatarInitials = initialsFromName(authorLabel),
            contentEn = text,
            contentAr = text,
            timestamp = formatTimestamp(dto.created_at),
            likesCount = dto.likes_count,
            commentsCount = dto.comments_count,
            isLiked = dto.is_liked,
            tags = tags,
            authorId = dto.author?.id ?: dto.author_id.orEmpty(),
            categoryEn = categoryEn,
            categoryAr = categoryAr,
            isSaved = dto.is_saved || (postId in savedPostIds),
        )
    }

    fun mapPostComment(dto: SocialCommentDto, usersById: Map<String, User> = emptyMap()): PostComment {
        val author = dto.author_id?.let { usersById[it] }
        val nameEn = dto.author?.name?.takeIf { it.isNotBlank() }
            ?: author?.nameEn
            ?: dto.author_id?.let { "#$it" }.orEmpty()
        val nameAr = dto.author?.name_ar?.takeIf { it.isNotBlank() }
            ?: author?.nameAr
            ?: nameEn
        val role = dto.author?.role?.let { mapRoleSlug(it) }
            ?: author?.role
            ?: UserRole.STUDENT
        return PostComment(
            id = dto.id,
            postId = dto.post_id.orEmpty(),
            authorNameEn = nameEn,
            authorNameAr = nameAr,
            authorRole = role,
            authorAvatarInitials = initialsFromName(nameEn),
            textEn = dto.body,
            textAr = dto.body,
            timestamp = formatTimestamp(dto.created_at),
        )
    }

    fun mapStudentGroup(dto: SocialGroupDto, joinedIds: Set<String> = emptySet()): StudentGroup {
        return StudentGroup(
            id = dto.id,
            nameEn = dto.name,
            nameAr = dto.name,
            descriptionEn = "",
            descriptionAr = "",
            membersCount = 0,
            isJoined = dto.id in joinedIds,
            categoryEn = if (dto.is_private) "Private" else "Public",
            categoryAr = if (dto.is_private) "خاصة" else "عامة",
            slug = dto.slug.orEmpty(),
        )
    }

    fun mapUniversityClub(dto: SocialGroupDto, joinedIds: Set<String> = emptySet()): UniversityClub {
        return UniversityClub(
            id = dto.id,
            nameEn = dto.name,
            nameAr = dto.name,
            descriptionEn = "",
            descriptionAr = "",
            presidentEn = "",
            presidentAr = "",
            membersCount = 0,
            isMember = dto.id in joinedIds,
            categoryEn = if (dto.is_private) "Private Club" else "Campus Club",
            categoryAr = if (dto.is_private) "نادي خاص" else "نادي طلابي",
            meetingScheduleEn = "",
            meetingScheduleAr = "",
        )
    }

    fun mapChatMessage(
        dto: ChatMessageDto,
        conversationId: String,
        currentUser: User? = null,
        usersById: Map<String, User> = emptyMap(),
    ): ChatMessage {
        val senderId = dto.sender_id?.takeIf { it.isNotBlank() } ?: dto.sender?.id.orEmpty()
        val sender = usersById[senderId]
        val text = if (dto.is_deleted) "" else dto.body?.takeIf { it.isNotBlank() } ?: dto.content.orEmpty()
        val isFromMe = currentUser != null && (
            (senderId.isNotBlank() && senderId.equals(currentUser.id, ignoreCase = true)) ||
            (!dto.sender?.email.isNullOrBlank() && dto.sender.email.equals(currentUser.email, ignoreCase = true))
        )
        val senderName = dto.sender?.name?.takeIf { it.isNotBlank() }
            ?: sender?.nameEn
            ?: if (isFromMe) currentUser.nameEn else ""
        val senderNameAr = sender?.nameAr
            ?: dto.sender?.name?.takeIf { it.isNotBlank() }
            ?: if (isFromMe) currentUser.nameAr else ""
        val firstAttachment = dto.attachments.firstOrNull()?.let { att ->
            ChatAttachment(
                id = att.effectiveMediaId,
                fileName = att.original_name ?: "attachment",
                fileType = att.mime_type?.substringAfter('/')?.uppercase() ?: "FILE",
                fileSize = att.size_bytes?.let { "${(it / 1024).coerceAtLeast(1)} KB" }.orEmpty(),
                mimeType = att.mime_type ?: "application/octet-stream",
                previewUrl = att.download_url?.takeIf { it.isNotBlank() } ?: att.url?.takeIf { it.isNotBlank() },
            )
        }
        val replyPreview = dto.reply_to?.body?.takeIf { it.isNotBlank() }
        return ChatMessage(
            id = dto.public_id ?: dto.id ?: fallbackId("msg", text, dto.sent_at ?: dto.created_at),
            conversationId = dto.conversation_id ?: conversationId,
            senderId = senderId,
            senderNameEn = senderName,
            senderNameAr = senderNameAr,
            textEn = text,
            textAr = text,
            timestamp = formatTimestamp(dto.sent_at ?: dto.created_at),
            isFromMe = isFromMe,
            isRead = !dto.read_at.isNullOrBlank() || dto.is_read == true,
            replyToMessageId = dto.reply_to_message_id ?: dto.reply_to?.id,
            replyPreviewEn = replyPreview,
            replyPreviewAr = replyPreview,
            reactions = dto.reactions.map { it.emoji }.filter { it.isNotBlank() }.distinct(),
            attachment = firstAttachment,
            isDeleted = dto.is_deleted,
        )
    }

    fun mapConversation(
        dto: ConversationDto,
        usersById: Map<String, User> = emptyMap(),
        currentUserId: String? = null,
    ): ChatConversation {
        val otherMember = dto.members.firstOrNull { member ->
            !currentUserId.isNullOrBlank() &&
                member.user_id != currentUserId &&
                member.id != currentUserId
        } ?: dto.members.firstOrNull()
        val participantKey = dto.participant_id ?: otherMember?.user_id
        val participant = participantKey?.let { usersById[it] }
        val isGroup = dto.is_group || dto.type.equals("group", ignoreCase = true)
        val name = if (isGroup) {
            dto.title?.takeIf { it.isNotBlank() }
                ?: dto.participant_name?.takeIf { it.isNotBlank() }
                ?: otherMember?.name.orEmpty()
        } else {
            dto.participant_name?.takeIf { it.isNotBlank() }
                ?: otherMember?.name?.takeIf { it.isNotBlank() }
                ?: participant?.nameEn?.takeIf { it.isNotBlank() }
                ?: dto.title.orEmpty()
        }
        val lastMessageText = extractJsonLabel(dto.last_message, "body", "content", "text").orEmpty()

        return ChatConversation(
            id = dto.effectiveId,
            participantNameEn = name,
            participantNameAr = participant?.nameAr ?: name,
            participantRole = dto.participant_role?.let { mapRoleSlug(it) } ?: participant?.role ?: UserRole.STUDENT,
            lastMessageEn = lastMessageText,
            lastMessageAr = lastMessageText,
            timestamp = formatTimestamp(dto.updated_at),
            unreadCount = dto.unread_count.coerceAtLeast(0),
            isOnline = false,
            avatarInitials = initialsFromName(name),
            isGroup = isGroup,
            participantId = participantKey ?: dto.effectiveId,
        )
    }

    private fun formatPlatformName(raw: String?): String = when (raw?.trim()?.lowercase()) {
        null, "" -> ""
        "android" -> "Android"
        "ios" -> "iOS"
        "web" -> "Web"
        "macos" -> "macOS"
        "windows" -> "Windows"
        else -> raw.trim().replaceFirstChar { it.uppercaseChar() }
    }

    fun mapDeviceToSession(dto: DeviceDto, currentDeviceUuid: String? = null): ActiveSession {
        val id = dto.public_id?.takeIf { it.isNotBlank() }
            ?: dto.id?.takeIf { it.isNotBlank() }
            ?: dto.device_uuid.orEmpty()
        val platform = formatPlatformName(dto.platform)
        val name = dto.device_name?.takeIf { it.isNotBlank() }
            ?: platform.takeIf { it.isNotBlank() }
            ?: "Android Device"
        val ts = formatTimestamp(dto.last_seen_at ?: dto.last_used_at ?: dto.last_active_at ?: dto.created_at)
        return ActiveSession(
            id = id,
            deviceNameEn = name,
            deviceNameAr = name,
            osVersion = platform,
            locationEn = "",
            locationAr = "",
            ipAddress = "",
            lastActiveEn = ts,
            lastActiveAr = ts,
            isCurrent = !currentDeviceUuid.isNullOrBlank() && dto.device_uuid == currentDeviceUuid,
        )
    }

    fun mapAuthSession(dto: AuthSessionDto, currentDeviceUuid: String? = null): ActiveSession {
        val nameEn = dto.device_name?.takeIf { it.isNotBlank() }
            ?: dto.device_id?.takeIf { it.isNotBlank() }
            ?: "Mobile Session"
        val nameAr = dto.device_name?.takeIf { it.isNotBlank() }
            ?: dto.device_id?.takeIf { it.isNotBlank() }
            ?: "جلسة موبايل"
        val ts = formatTimestamp(dto.last_active_at)
        return ActiveSession(
            id = dto.session_id,
            deviceNameEn = nameEn,
            deviceNameAr = nameAr,
            osVersion = formatPlatformName(dto.os_version),
            locationEn = dto.location.orEmpty(),
            locationAr = dto.location.orEmpty(),
            ipAddress = dto.ip_address.orEmpty(),
            lastActiveEn = ts,
            lastActiveAr = ts,
            isCurrent = dto.is_current == true || (!currentDeviceUuid.isNullOrBlank() && dto.device_id == currentDeviceUuid),
        )
    }

    fun mergeActiveSessions(
        devices: List<DeviceDto>,
        authSessions: List<AuthSessionDto>,
        currentDeviceUuid: String? = null,
    ): List<ActiveSession> {
        val authByDeviceId = authSessions
            .filter { !it.device_id.isNullOrBlank() }
            .associateBy { it.device_id!!.trim() }
        val coveredDeviceIds = mutableSetOf<String>()
        val result = mutableListOf<ActiveSession>()

        devices.filter { it.is_active }.forEach { device ->
            val mapped = mapDeviceToSession(device, currentDeviceUuid)
            val uuid = device.device_uuid?.trim().orEmpty()
            val matchingAuth = uuid.takeIf { it.isNotBlank() }?.let { authByDeviceId[it] }
            if (uuid.isNotBlank()) coveredDeviceIds.add(uuid)
            val enriched = if (matchingAuth != null) {
                val authTs = formatTimestamp(matchingAuth.last_active_at)
                mapped.copy(
                    ipAddress = mapped.ipAddress.ifBlank { matchingAuth.ip_address.orEmpty() },
                    locationEn = mapped.locationEn.ifBlank { matchingAuth.location.orEmpty() },
                    locationAr = mapped.locationAr.ifBlank { matchingAuth.location.orEmpty() },
                    lastActiveEn = mapped.lastActiveEn.ifBlank { authTs },
                    lastActiveAr = mapped.lastActiveAr.ifBlank { authTs },
                    isCurrent = mapped.isCurrent || matchingAuth.is_current == true,
                )
            } else {
                mapped
            }
            if (enriched.id.isNotBlank()) {
                result.add(enriched)
            }
        }

        authSessions.forEach { auth ->
            val devId = auth.device_id?.trim().orEmpty()
            if (devId.isBlank() || devId !in coveredDeviceIds) {
                val mappedAuth = mapAuthSession(auth, currentDeviceUuid)
                if (mappedAuth.id.isNotBlank()) {
                    result.add(mappedAuth)
                }
            }
        }

        return result
            .distinctBy { it.id }
            .sortedWith(compareByDescending<ActiveSession> { it.isCurrent })
    }

    fun mapAuditLog(dto: AuditLogDto): AuditLogEntry {
        val targetLabel = dto.target?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(dto.subject_type, dto.subject_id)
                .filter { it.isNotBlank() }
                .joinToString(":")
        return AuditLogEntry(
            id = dto.effectiveId ?: fallbackId("aud", dto.action, dto.created_at),
            actionEn = dto.action.orEmpty(),
            actionAr = dto.action.orEmpty(),
            actorNameEn = dto.actor_name ?: dto.actor_id?.let { "User #$it" }.orEmpty(),
            actorNameAr = dto.actor_name ?: dto.actor_id?.let { "مستخدم #$it" }.orEmpty(),
            actorRole = mapRoleSlug(dto.actor_role),
            targetEn = targetLabel,
            targetAr = targetLabel,
            timestamp = formatTimestamp(dto.created_at),
            ipAddress = dto.ip_address.orEmpty(),
            severity = dto.severity.orEmpty(),
        )
    }

    fun mapServiceCatalogue(dto: ServiceCatalogueDto): UniversityService {
        val feeLabelEn = if (dto.fee_amount <= 0.0) "Free" else "${dto.fee_amount.roundToInt()} EGP"
        val feeLabelAr = if (dto.fee_amount <= 0.0) "مجاني" else "${dto.fee_amount.roundToInt()} ج.م"
        return UniversityService(
            id = dto.id,
            nameEn = dto.name,
            nameAr = dto.name,
            categoryEn = dto.code,
            categoryAr = dto.code,
            descriptionEn = "",
            descriptionAr = "",
            estimatedDaysEn = "",
            estimatedDaysAr = "",
            feeEn = feeLabelEn,
            feeAr = feeLabelAr,
            requiresDocumentsEn = emptyList(),
            requiresDocumentsAr = emptyList(),
            officeEn = "",
            officeAr = "",
        )
    }

    fun mapFaq(dto: FaqDto): FaqItem {
        val cat = dto.category?.takeIf { it.isNotBlank() } ?: "General"
        return FaqItem(
            id = dto.id,
            questionEn = dto.question,
            questionAr = dto.question,
            answerEn = dto.answer,
            answerAr = dto.answer,
            categoryEn = formatStatusLabel(cat),
            categoryAr = formatStatusLabel(cat),
        )
    }

    fun mapSupportTicket(dto: SupportTicketDto, currentUser: User? = null): SupportTicket {
        val cat = dto.category?.takeIf { it.isNotBlank() }.orEmpty()
        val desc = dto.description.orEmpty()
        val status = when (dto.status?.trim()?.lowercase()) {
            "in_progress", "assigned" -> TicketStatus.IN_PROGRESS
            "resolved" -> TicketStatus.RESOLVED
            "closed" -> TicketStatus.CLOSED
            else -> TicketStatus.OPEN
        }
        val priority = when (dto.priority?.trim()?.lowercase()) {
            "low" -> TicketPriority.LOW
            "high" -> TicketPriority.HIGH
            "urgent", "critical" -> TicketPriority.URGENT
            else -> TicketPriority.MEDIUM
        }
        val ts = formatTimestamp(dto.created_at)
        val isStudentViewer = currentUser?.role == UserRole.STUDENT
        return SupportTicket(
            id = dto.effectiveId,
            subjectEn = dto.subject,
            subjectAr = dto.subject,
            categoryEn = formatStatusLabel(cat),
            categoryAr = formatStatusLabel(cat),
            descriptionEn = desc,
            descriptionAr = desc,
            status = status,
            priority = priority,
            createdAt = ts,
            updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
            assignedToEn = "",
            assignedToAr = "",
            requesterNameEn = if (isStudentViewer) currentUser.nameEn else "",
            requesterNameAr = if (isStudentViewer) currentUser.nameAr else "",
        )
    }

    fun mapSupportTicketDetail(
        detail: SupportTicketDetailData,
        usersById: Map<String, User> = emptyMap(),
        currentUser: User? = null,
    ): SupportTicket {
        val base = mapSupportTicket(detail.ticket, currentUser)
        val mappedMessages = detail.messages.map { msg ->
            val sender = msg.user_id?.let { usersById[it] }
            val senderName = sender?.nameEn ?: msg.user_id?.let { "#$it" }.orEmpty()
            SupportMessage(
                id = msg.id,
                ticketId = detail.ticket.effectiveId,
                senderNameEn = senderName,
                senderNameAr = sender?.nameAr ?: senderName,
                isStaff = msg.is_staff,
                bodyEn = msg.body,
                bodyAr = msg.body,
                timestamp = formatTimestamp(msg.created_at),
            )
        }
        val inferredRequester = if (base.requesterNameEn.isBlank()) {
            detail.messages
                .firstOrNull { !it.is_staff && !it.user_id.isNullOrBlank() }
                ?.user_id
                ?.let { usersById[it] }
        } else {
            null
        }
        return base.copy(
            requesterNameEn = inferredRequester?.nameEn ?: base.requesterNameEn,
            requesterNameAr = inferredRequester?.nameAr ?: base.requesterNameAr,
            messages = mappedMessages,
        )
    }

    fun mapComplaint(dto: ComplaintDto): ComplaintItem {
        val cat = dto.category?.takeIf { it.isNotBlank() }.orEmpty()
        val desc = dto.description.orEmpty()
        val status = when (dto.status?.trim()?.lowercase()) {
            "in_review", "investigating" -> RequestStatus.IN_REVIEW
            "approved", "resolved" -> RequestStatus.APPROVED
            "rejected", "dismissed" -> RequestStatus.REJECTED
            "completed", "closed" -> RequestStatus.COMPLETED
            else -> RequestStatus.PENDING
        }
        val ts = formatTimestamp(dto.created_at)
        return ComplaintItem(
            id = dto.effectiveId,
            subjectEn = dto.subject,
            subjectAr = dto.subject,
            categoryEn = formatStatusLabel(cat),
            categoryAr = formatStatusLabel(cat),
            descriptionEn = desc,
            descriptionAr = desc,
            isAnonymous = dto.is_anonymous,
            status = status,
            submittedAt = ts,
            updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
            targetDepartmentEn = "",
            targetDepartmentAr = "",
            resolutionNoteEn = dto.resolution_note,
            resolutionNoteAr = dto.resolution_note,
        )
    }

    fun mapServiceRequest(
        dto: ServiceRequestDto,
        currentUser: User? = null,
        serviceCatalogueById: Map<String, ServiceCatalogueDto> = emptyMap(),
        usersById: Map<String, User> = emptyMap(),
    ): AdminRequest {
        val status = when (dto.status?.trim()?.lowercase()) {
            "in_review", "processing" -> RequestStatus.IN_REVIEW
            "info_requested", "payment_pending" -> RequestStatus.INFO_REQUESTED
            "approved" -> RequestStatus.APPROVED
            "rejected" -> RequestStatus.REJECTED
            "completed" -> RequestStatus.COMPLETED
            else -> RequestStatus.PENDING
        }
        val catalogue = dto.service_catalogue_id?.let { serviceCatalogueById[it] }
        val ts = formatTimestamp(dto.submitted_at ?: dto.created_at)
        val title = dto.title?.takeIf { it.isNotBlank() }
            ?: dto.service_name?.takeIf { it.isNotBlank() }
            ?: catalogue?.name?.takeIf { it.isNotBlank() }
            ?: "Service Request"
        val typeLabel = dto.service_name?.takeIf { it.isNotBlank() }
            ?: catalogue?.code?.takeIf { it.isNotBlank() }?.let { formatStatusLabel(it) }.orEmpty()
        val payloadObj = dto.payload as? JsonObject
        val description = dto.notes?.takeIf { it.isNotBlank() }
            ?: dto.staff_note?.takeIf { it.isNotBlank() }
            ?: MapperUtils.formatPayloadSummary(payloadObj)
        val payloadRequesterId = MapperUtils.extractJsonLabel(
            payloadObj,
            "requester_id",
            "student_id",
            "user_id",
        )
        val payloadRequesterName = MapperUtils.extractJsonLabel(
            payloadObj,
            "requester_name",
            "student_name",
            "user_name",
        )
        val payloadRequesterNameAr = MapperUtils.extractJsonLabel(
            payloadObj,
            "requester_name_ar",
            "student_name_ar",
        )
        val matchedUser = payloadRequesterId?.let { usersById[it] }
        val isStudentViewer = currentUser?.role == UserRole.STUDENT
        val resolvedRequesterId = payloadRequesterId
            ?: if (isStudentViewer) currentUser.id else ""
        val resolvedRequesterNameEn = payloadRequesterName
            ?: matchedUser?.nameEn
            ?: if (isStudentViewer) currentUser.nameEn else ""
        val resolvedRequesterNameAr = payloadRequesterNameAr
            ?: matchedUser?.nameAr
            ?: payloadRequesterName
            ?: if (isStudentViewer) currentUser.nameAr else ""
        return AdminRequest(
            id = dto.effectiveId,
            titleEn = title,
            titleAr = title,
            typeEn = typeLabel,
            typeAr = typeLabel,
            requesterNameEn = resolvedRequesterNameEn,
            requesterNameAr = resolvedRequesterNameAr,
            requesterId = resolvedRequesterId,
            status = status,
            createdAt = ts,
            updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
            descriptionEn = description,
            descriptionAr = description,
            timeline = emptyList(),
        )
    }

    fun mapFaculty(dto: FacultyDto): FacultyItem {
        return FacultyItem(
            id = dto.id,
            code = dto.code,
            nameEn = dto.name,
            nameAr = dto.name,
            deanEn = "",
            deanAr = "",
            departmentsCount = 0,
            studentsCount = 0,
            activeCoursesCount = 0,
        )
    }

    fun mapDepartment(dto: DepartmentDto, facultiesById: Map<String, FacultyDto> = emptyMap()): DepartmentItem {
        val facName = dto.faculty_id?.let { facultiesById[it]?.name }.orEmpty()
        return DepartmentItem(
            id = dto.id,
            facultyId = dto.faculty_id.orEmpty(),
            code = dto.code,
            nameEn = dto.name,
            nameAr = dto.name,
            headNameEn = dto.head_name.orEmpty(),
            headNameAr = dto.head_name.orEmpty(),
            facultyNameEn = facName,
            facultyNameAr = facName,
            studentsCount = 0,
            coursesCount = 0,
        )
    }

    fun mapRoom(dto: RoomDto): RoomBuildingInfo {
        val building = dto.building?.takeIf { it.isNotBlank() }.orEmpty()
        val roomTypeLabel = dto.room_type?.let { formatStatusLabel(it) }.orEmpty()
        return RoomBuildingInfo(
            id = dto.id,
            roomCode = dto.code,
            buildingEn = building,
            buildingAr = building,
            floorEn = "",
            floorAr = "",
            capacity = dto.capacity,
            typeEn = roomTypeLabel,
            typeAr = roomTypeLabel,
            facilitiesEn = dto.room_type?.let { listOf(roomTypeLabel) } ?: emptyList(),
            facilitiesAr = emptyList(),
            directionsEn = building,
            directionsAr = building,
        )
    }

    fun mapPrivacySettings(json: JsonObject?): PrivacySettings {
        if (json == null || json.isEmpty()) return PrivacySettings()
        fun boolOf(key: String, default: Boolean): Boolean =
            (json[key] as? JsonPrimitive)?.booleanOrNull ?: default
        return PrivacySettings(
            showProfileToStudents = boolOf("show_profile_to_students", true),
            showEmail = boolOf("show_email", true),
            showPhone = boolOf("show_phone", false),
            allowDirectMessages = boolOf("allow_direct_messages", true),
            showOnlineStatus = boolOf("show_online_status", true),
            shareAcademicBadges = boolOf("share_academic_badges", true),
        )
    }

    fun mapNotificationPreferences(rows: List<NotificationPreferenceRowDto>): NotificationPreferences {
        if (rows.isEmpty()) return NotificationPreferences()
        fun enabledFor(category: String, default: Boolean): Boolean {
            val row = rows.firstOrNull {
                it.channel.equals("push", ignoreCase = true) && it.category.equals(category, ignoreCase = true)
            } ?: rows.firstOrNull { it.category.equals(category, ignoreCase = true) }
                ?: return default
            return row.push_enabled ?: row.is_enabled
        }
        val emailRow = rows.firstOrNull { it.channel.equals("email", ignoreCase = true) }
            ?: rows.firstOrNull { it.email_enabled != null }
        val quietRow = rows.firstOrNull { !it.quiet_hours_start.isNullOrBlank() && !it.quiet_hours_end.isNullOrBlank() }
        return NotificationPreferences(
            academicUpdates = enabledFor("academic", true),
            gradePublished = enabledFor("grades", enabledFor("academic", true)),
            attendanceAlerts = enabledFor("attendance", true),
            announcements = enabledFor("announcements", true),
            chatMessages = enabledFor("messages", enabledFor("chat", true)),
            campusEvents = enabledFor("events", true),
            serviceRequests = enabledFor("services", true),
            socialActivity = enabledFor("social", enabledFor("community", false)),
            emailDigest = emailRow?.email_enabled ?: emailRow?.is_enabled ?: true,
            quietHoursEnabled = quietRow != null,
        )
    }

    fun mapNotification(dto: NotificationDto): NotificationItem {
        val resolvedId = dto.effectiveId ?: fallbackId("notif", dto.title, dto.created_at)
        val category = dto.type?.takeIf { it.isNotBlank() }.orEmpty()

        return NotificationItem(
            id = resolvedId,
            titleEn = dto.title,
            titleAr = dto.title,
            bodyEn = dto.body,
            bodyAr = dto.body,
            timestamp = formatTimestamp(dto.created_at),
            category = category,
            isRead = !dto.read_at.isNullOrBlank(),
            categoryAr = category,
        )
    }

    fun mapRoleMatrix(matrix: List<RoleMatrixDto>): List<RolePermissionItem> {
        return matrix.map { roleDto ->
            val role = mapRoleSlug(roleDto.slug)
            val perms = roleDto.permissions.map { it.slug.lowercase() }
            val moduleNames = roleDto.permissions.mapNotNull { it.module }.distinct()
            val moduleLabel = if (moduleNames.isEmpty()) {
                roleDto.scope_level?.let { formatStatusLabel(it) } ?: "System"
            } else {
                moduleNames.joinToString(", ") { formatStatusLabel(it) }
            }
            RolePermissionItem(
                id = roleDto.id,
                role = role,
                moduleEn = "${roleDto.name} ($moduleLabel)",
                moduleAr = "${role.displayNameAr} ($moduleLabel)",
                canView = perms.isEmpty() || perms.any { it.contains("view") || it.contains("read") || it.contains("list") },
                canCreate = perms.any { it.contains("create") || it.contains("store") || it.contains("manage") },
                canEdit = perms.any { it.contains("edit") || it.contains("update") || it.contains("manage") },
                canApprove = perms.any { it.contains("approve") || it.contains("publish") || it.contains("manage") },
                canDelete = perms.any { it.contains("delete") || it.contains("destroy") || it.contains("manage") },
            )
        }
    }

    fun mapAnalytics(dto: AnalyticsDto): AnalyticsSummary {
        return AnalyticsSummary(
            totalUsers = dto.total_users,
            totalCourses = dto.total_courses,
            totalEnrollments = dto.total_enrollments,
            announcementsPublished = dto.announcements_published,
            openSupportTickets = dto.open_support_tickets,
            eventsTotal = dto.events_total,
            systemTimestamp = formatTimestamp(dto.system_timestamp),
        )
    }

    fun mapSystemSetting(dto: SystemSettingDto): SystemSettingItem {
        val rawValue = (dto.value ?: dto.value_json)?.toString().orEmpty()
        return SystemSettingItem(
            id = dto.id,
            key = dto.key,
            valueJson = rawValue,
            isPublic = dto.is_public,
            updatedAt = formatTimestamp(dto.updated_at),
        )
    }

    fun mapBlockedUser(dto: UserBlockDto): BlockedUserItem {
        return BlockedUserItem(
            userId = dto.user_id ?: dto.id.orEmpty(),
            name = dto.name,
            email = dto.email.orEmpty(),
            blockedAt = formatTimestamp(dto.blocked_at),
        )
    }

    fun mapPaymentTransaction(dto: PaymentTransactionDto): PaymentTransactionItem {
        val amt = dto.amount ?: ((dto.amount_cents ?: 0L) / 100.0)
        return PaymentTransactionItem(
            id = dto.public_id ?: dto.id,
            assessmentId = (dto.assessment_id ?: dto.student_fee_assessment_id).orEmpty(),
            amount = amt,
            currency = dto.currency ?: "EGP",
            status = dto.status.orEmpty(),
            provider = dto.provider.orEmpty(),
            createdAt = formatTimestamp(dto.created_at),
        )
    }

    // -----------------------------------------------------------------------
    // Delta Sync Merge Helper
    // -----------------------------------------------------------------------

    fun mergeDeltaEntities(
        current: CampusDataSnapshot,
        delta: DeltaSyncEntitiesDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
        currentUser: User? = null,
    ): CampusDataSnapshot {
        val mergedEnrollments = upsertById(
            current.enrollmentRecords,
            delta.enrollments.map { mapEnrollment(it, coursesById, offeringsById, currentUser) },
        ) { it.id }

        val mergedTimetable = upsertById(
            current.timetable,
            delta.timetable_events.map { mapTimetableEntry(it, coursesById, offeringsById) },
        ) { it.id }

        val mergedAssignments = upsertById(
            current.assignments,
            delta.assignments.map { mapAssignment(it, coursesById, offeringsById) },
        ) { it.id }

        val mergedAnnouncements = upsertById(
            current.announcements,
            delta.announcements.map { mapAnnouncement(it) },
            prependNew = true,
        ) { it.id }

        val mergedNotifications = upsertById(
            current.notifications,
            delta.notifications.map { mapNotification(it) },
            prependNew = true,
        ) { it.id }

        return current.copy(
            enrollmentRecords = mergedEnrollments,
            timetable = mergedTimetable,
            assignments = mergedAssignments,
            announcements = mergedAnnouncements,
            notifications = mergedNotifications,
        )
    }

    // -----------------------------------------------------------------------
    // Internal Formatting & Lookup Helpers
    // -----------------------------------------------------------------------

    fun <T> upsertById(
        existing: List<T>,
        incoming: List<T>,
        prependNew: Boolean = false,
        idSelector: (T) -> String,
    ): List<T> {
        if (incoming.isEmpty()) return existing
        val incomingById = incoming.associateBy(idSelector)
        val existingIds = existing.mapTo(HashSet()) { idSelector(it) }
        val updatedExisting = existing.map { item -> incomingById[idSelector(item)] ?: item }
        val brandNew = incoming.filter { idSelector(it) !in existingIds }
        return if (prependNew) brandNew + updatedExisting else updatedExisting + brandNew
    }

    fun formatTimestamp(raw: String?): String = MapperUtils.formatTimestamp(raw)

    fun extractDate(raw: String?): String = MapperUtils.extractDate(raw)

    fun extractTime(raw: String?): String = MapperUtils.extractTime(raw)

    private data class ResolvedStudentIdentity(
        val studentId: String,
        val nameEn: String,
        val nameAr: String,
    )

    private fun resolveStudentIdentity(
        rawStudentId: String?,
        currentUser: User?,
        usersById: Map<String, User>,
    ): ResolvedStudentIdentity {
        val cleanId = rawStudentId?.takeIf { it.isNotBlank() }
        val matchedUser = cleanId?.let { usersById[it] }
        val matchesCurrentUser = currentUser != null && (
            (cleanId != null && (
                cleanId == currentUser.id ||
                    cleanId == currentUser.studentNumericId ||
                    cleanId == currentUser.universityId
                )) ||
                (cleanId == null && currentUser.role == UserRole.STUDENT)
            )
        val studentId = cleanId
            ?: if (currentUser?.role == UserRole.STUDENT) currentUser.universityId else ""
        val nameEn = matchedUser?.nameEn
            ?: if (matchesCurrentUser) currentUser.nameEn else cleanId?.let { "Student #$it" }.orEmpty()
        val nameAr = matchedUser?.nameAr
            ?: if (matchesCurrentUser) currentUser.nameAr else cleanId?.let { "طالب #$it" }.orEmpty()
        return ResolvedStudentIdentity(studentId = studentId, nameEn = nameEn, nameAr = nameAr)
    }

    private val HASHTAG_REGEX = Regex("""#([A-Za-z0-9_\u0600-\u06FF]+)""")

    private fun extractHashtags(content: String): List<String> {
        if (content.isBlank()) return emptyList()
        return HASHTAG_REGEX.findAll(content)
            .map { it.groupValues[1] }
            .filter { it.isNotBlank() }
            .distinct()
            .toList()
    }

    private fun inferCommunityCategory(tags: List<String>): Pair<String, String> {
        if (tags.isEmpty()) return "" to ""
        val lower = tags.map { it.lowercase() }
        return when {
            lower.any { it.contains("research") || it.contains("ai") || it.contains("paper") } ->
                "Research" to "الأبحاث"
            lower.any { it.contains("study") || it.contains("exam") || it.contains("officehours") } ->
                "Study tips" to "نصائح الدراسة"
            lower.any { it.contains("project") || it.contains("cs") || it.contains("android") || it.contains("kotlin") } ->
                "Projects" to "المشاريع"
            lower.any { it.contains("campus") || it.contains("club") || it.contains("event") } ->
                "Campus life" to "الحياة الجامعية"
            else -> "" to ""
        }
    }

    private fun extractJsonLabel(element: JsonElement?, vararg keys: String): String? {
        if (element == null) return null
        return when (element) {
            is JsonPrimitive -> element.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonObject -> keys.firstNotNullOfOrNull { key ->
                (element[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            }
            else -> null
        }
    }

    private fun initialsFromName(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> ""
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    private fun formatStatusLabel(raw: String): String {
        return raw.trim()
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.lowercase().replaceFirstChar { it.uppercase() }
            }
    }

    private fun mapEnrollmentStatusAr(status: String): String {
        return when (status.trim().lowercase()) {
            "enrolled", "active" -> "مسجل"
            "waitlisted" -> "قائمة انتظار"
            "dropped", "withdrawn" -> "منسحب"
            "completed", "passed" -> "مكتمل"
            "pending" -> "قيد الانتظار"
            else -> status
        }
    }

    private fun dayOfWeekLabels(dayIndex: Int): Pair<String, String> = when (dayIndex) {
        0 -> "Saturday" to "السبت"
        1 -> "Sunday" to "الأحد"
        2 -> "Monday" to "الاثنين"
        3 -> "Tuesday" to "الثلاثاء"
        4 -> "Wednesday" to "الأربعاء"
        5 -> "Thursday" to "الخميس"
        6 -> "Friday" to "الجمعة"
        else -> "Saturday" to "السبت"
    }

    private fun fallbackId(prefix: String, part1: String?, part2: String?): String {
        val hash = abs("${part1.orEmpty()}|${part2.orEmpty()}".hashCode())
        return "$prefix-$hash"
    }
}
