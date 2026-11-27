package com.example.sgumobile.data

import com.example.sgumobile.model.*
import com.example.sgumobile.network.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs

/**
 * Pure mapping functions translating live Campus Hub API DTOs into SGU domain models.
 *
 * Handles:
 * - Nullable backend fields and fallback defaults.
 * - Both ISO-8601 (`2026-11-27T17:56:49Z`) and MySQL (`2026-11-27 17:56:49`) timestamps.
 * - Single-language backend strings (mapped to both En and Ar properties).
 * - Role slug normalization (`student`, `instructor`, `admin`, `academic_affairs`, etc.).
 * - Live `/sync/delta` entities (`enrollments`, `timetable_events`, `assignments`, `announcements`, `notifications`).
 */
object BackendMapper {

    // -----------------------------------------------------------------------
    // Role & Status Mappers
    // -----------------------------------------------------------------------

    fun mapRoleSlug(slug: String?): UserRole {
        return when (slug?.trim()?.lowercase()) {
            "student" -> UserRole.STUDENT
            "instructor", "teaching_assistant", "ta", "lecturer", "faculty" -> UserRole.TEACHING_ASSISTANT
            "admin", "super_admin", "administrator", "system_admin", "university_admin" -> UserRole.ADMIN
            "academic_affairs", "staff_academic_affairs", "registrar" -> UserRole.STAFF_ACADEMIC_AFFAIRS
            "student_affairs", "staff_student_affairs" -> UserRole.STAFF_STUDENT_AFFAIRS
            "dept_head", "department_head", "staff_dept_head", "head" -> UserRole.STAFF_DEPT_HEAD
            "support_agent", "support", "staff_support", "helpdesk" -> UserRole.STAFF_SUPPORT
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

    fun mapUser(dto: AuthMeDto, totalRequiredCredits: Int = 0): User {
        val primaryRole = selectPrimaryRole(dto.roles)
        val role = mapRoleSlug(primaryRole?.slug)
        val institutionName = dto.institution?.name?.takeIf { it.isNotBlank() }.orEmpty()
        val deptName = primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()

        return User(
            id = dto.effectiveId,
            nameEn = dto.name,
            nameAr = dto.name,
            email = dto.email,
            role = role,
            universityId = dto.public_id ?: dto.effectiveId,
            facultyEn = institutionName,
            facultyAr = institutionName,
            departmentEn = deptName.ifBlank { role.displayNameEn },
            departmentAr = deptName.ifBlank { role.displayNameAr },
            avatarInitials = initialsFromName(dto.name),
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            totalRequiredCredits = totalRequiredCredits,
            isActive = dto.status.equals("active", ignoreCase = true),
        )
    }

    fun mapUser(dto: AuthLoginUserDto, role: UserRole = UserRole.STUDENT): User {
        return User(
            id = dto.effectiveId,
            nameEn = dto.name,
            nameAr = dto.name,
            email = dto.email,
            role = role,
            universityId = dto.public_id ?: dto.effectiveId,
            facultyEn = "",
            facultyAr = "",
            departmentEn = role.displayNameEn,
            departmentAr = role.displayNameAr,
            avatarInitials = initialsFromName(dto.name),
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            totalRequiredCredits = 0,
            isActive = dto.status.equals("active", ignoreCase = true),
        )
    }

    fun mapDirectoryUser(dto: DirectoryUserDto, institutionName: String = ""): User {
        val primaryRole = selectPrimaryRole(dto.roles)
        val role = mapRoleSlug(primaryRole?.slug)
        val deptName = primaryRole?.name?.takeIf { it.isNotBlank() }.orEmpty()

        return User(
            id = dto.effectiveId,
            nameEn = dto.name.ifBlank { dto.email },
            nameAr = dto.name.ifBlank { dto.email },
            email = dto.email,
            role = role,
            universityId = dto.public_id ?: dto.effectiveId,
            facultyEn = institutionName,
            facultyAr = institutionName,
            departmentEn = deptName.ifBlank { role.displayNameEn },
            departmentAr = deptName.ifBlank { role.displayNameAr },
            avatarInitials = initialsFromName(dto.name.ifBlank { dto.email }),
            phone = dto.phone?.takeIf { it.isNotBlank() }.orEmpty(),
            totalRequiredCredits = 0,
            isActive = dto.status.equals("active", ignoreCase = true),
        )
    }

    private fun selectPrimaryRole(roles: List<AuthRoleDto>): AuthRoleDto? {
        if (roles.isEmpty()) return null
        val priority = listOf(
            "admin", "super_admin", "academic_affairs", "dept_head",
            "student_affairs", "support_agent", "instructor", "teaching_assistant", "student"
        )
        return roles.minByOrNull { role ->
            val idx = priority.indexOf(role.slug.trim().lowercase())
            if (idx >= 0) idx else Int.MAX_VALUE
        } ?: roles.first()
    }

    // -----------------------------------------------------------------------
    // Courses, Offerings & Enrollments
    // -----------------------------------------------------------------------

    fun mapCourse(
        dto: CourseDto,
        offerings: List<CourseOfferingDto> = emptyList(),
        enrolledOfferingIds: Set<String> = emptySet(),
        departmentsById: Map<String, DepartmentDto> = emptyMap(),
        termsById: Map<String, TermDto> = emptyMap(),
    ): Course {
        val matchingOfferings = offerings.filter { offering ->
            offering.course_id == dto.id || offering.course_id == dto.public_id
        }
        val primaryOffering = matchingOfferings.firstOrNull()
        val isEnrolled = matchingOfferings.any { offering ->
            offering.id in enrolledOfferingIds || offering.effectiveId in enrolledOfferingIds
        }
        val deptName = dto.department_id?.let { departmentsById[it]?.name }?.takeIf { it.isNotBlank() }.orEmpty()
        val termName = primaryOffering?.term_id?.let { termsById[it]?.name }?.takeIf { it.isNotBlank() }.orEmpty()

        return Course(
            id = dto.effectiveId,
            code = dto.code.ifBlank { dto.effectiveId },
            nameEn = dto.title.ifBlank { dto.code },
            nameAr = dto.title.ifBlank { dto.code },
            credits = dto.credits,
            instructorEn = "",
            instructorAr = "",
            departmentEn = deptName,
            departmentAr = deptName,
            semesterEn = termName,
            semesterAr = termName,
            enrolledCount = primaryOffering?.enrolled_count ?: 0,
            capacity = primaryOffering?.capacity ?: 0,
            progress = 0f,
            isEnrolled = isEnrolled,
            offeringId = primaryOffering?.effectiveId.orEmpty(),
        )
    }

    fun mapEnrollment(
        dto: EnrollmentDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
        currentUser: User? = null,
        termsById: Map<String, TermDto> = emptyMap(),
    ): EnrollmentRecord {
        val offering = dto.course_offering_id?.let { offeringsById[it] }
        val course = offering?.course_id?.let { coursesById[it] }
            ?: dto.course_offering_id?.let { coursesById[it] }

        val courseId = course?.effectiveId ?: dto.course_offering_id ?: dto.effectiveId
        val courseCode = course?.code?.takeIf { it.isNotBlank() } ?: dto.course_offering_id.orEmpty()
        val courseTitle = course?.title?.takeIf { it.isNotBlank() }.orEmpty()
        val statusRaw = dto.status?.takeIf { it.isNotBlank() }.orEmpty()
        val termName = offering?.term_id?.let { termsById[it]?.name }.orEmpty()

        return EnrollmentRecord(
            id = dto.effectiveId,
            courseId = courseId,
            courseCode = courseCode,
            courseNameEn = courseTitle,
            courseNameAr = courseTitle,
            studentId = dto.student_id ?: currentUser?.universityId.orEmpty(),
            studentNameEn = currentUser?.nameEn.orEmpty(),
            studentNameAr = currentUser?.nameAr.orEmpty(),
            semesterEn = termName,
            semesterAr = termName,
            credits = course?.credits ?: 0,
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
            updatedAt = formatTimestamp(dto.published_at ?: dto.updated_at ?: dto.created_at),
            studentId = dto.student_id ?: currentUser?.universityId.orEmpty(),
            studentNameEn = currentUser?.nameEn.orEmpty(),
            studentNameAr = currentUser?.nameAr.orEmpty(),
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
            maxScore = dto.max_score?.toInt()?.takeIf { it > 0 } ?: 100,
        )
    }

    fun mapAttendance(
        dto: AttendanceRecordDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
        enrollmentsById: Map<String, EnrollmentDto> = emptyMap(),
        currentUser: User? = null,
    ): AttendanceRecord {
        val enrollment = dto.enrollment_id?.let { enrollmentsById[it] }
        val offering = enrollment?.course_offering_id?.let { offeringsById[it] }
        val course = offering?.course_id?.let { coursesById[it] }
        val status = mapAttendanceStatus(dto.status)
        val present = dto.present_count ?: if (status == AttendanceStatus.PRESENT || status == AttendanceStatus.EXCUSED) 1 else 0
        val absent = dto.absent_count ?: if (status == AttendanceStatus.ABSENT) 1 else 0
        val total = (present + absent).coerceAtLeast(1)
        val resolvedId = dto.public_id ?: dto.id ?: fallbackId("att", dto.enrollment_id, dto.recorded_at)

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
            studentId = dto.student_id ?: currentUser?.universityId.orEmpty(),
            studentNameEn = currentUser?.nameEn.orEmpty(),
            studentNameAr = currentUser?.nameAr.orEmpty(),
        )
    }

    // -----------------------------------------------------------------------
    // Timetable & Exams
    // -----------------------------------------------------------------------

    fun mapTimetableEntry(
        dto: ClassSessionDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    ): TimetableEntry {
        val offering = dto.course_offering_id?.let { offeringsById[it] }
        val course = offering?.course_id?.let { coursesById[it] }
            ?: dto.course_offering_id?.let { coursesById[it] }

        val dayIndex = ((dto.day_of_week ?: 0).coerceIn(0, 6))
        val (dayEn, dayAr) = dayOfWeekLabels(dayIndex)
        val roomLabel = extractJsonLabel(dto.room, "code", "room_code", "name", "title").orEmpty()
        val buildingLabel = extractJsonLabel(dto.room, "building", "building_name").orEmpty()
        val instructorLabel = extractJsonLabel(dto.instructor, "name", "full_name", "title").orEmpty()
        val title = dto.title?.takeIf { it.isNotBlank() } ?: course?.title.orEmpty()
        val resolvedId = dto.public_id ?: dto.id ?: fallbackId("cls", dto.course_offering_id, dto.starts_at)

        return TimetableEntry(
            id = resolvedId,
            courseId = course?.effectiveId ?: dto.course_offering_id.orEmpty(),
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
            typeEn = "",
            typeAr = "",
            instructorEn = instructorLabel,
            instructorAr = instructorLabel,
            dayIndex = dayIndex,
        )
    }

    fun mapExamItem(
        dto: ExamSessionDto,
        coursesById: Map<String, CourseDto> = emptyMap(),
        offeringsById: Map<String, CourseOfferingDto> = emptyMap(),
    ): ExamItem {
        val offering = dto.course_offering_id?.let { offeringsById[it] }
        val course = offering?.course_id?.let { coursesById[it] }
            ?: dto.course_offering_id?.let { coursesById[it] }
        val examType = dto.exam_type?.takeIf { it.isNotBlank() }.orEmpty()
        val hall = extractJsonLabel(dto.room, "code", "room_code", "name", "title").orEmpty()
        val building = extractJsonLabel(dto.room, "building", "building_name").orEmpty()
        val resolvedId = dto.public_id ?: dto.id ?: fallbackId("exam", dto.title ?: examType, dto.starts_at)

        return ExamItem(
            id = resolvedId,
            courseId = course?.effectiveId ?: dto.course_offering_id.orEmpty(),
            courseCode = course?.code?.takeIf { it.isNotBlank() }.orEmpty(),
            courseNameEn = dto.title?.takeIf { it.isNotBlank() } ?: course?.title.orEmpty(),
            courseNameAr = dto.title?.takeIf { it.isNotBlank() } ?: course?.title.orEmpty(),
            examTypeEn = formatStatusLabel(examType),
            examTypeAr = formatStatusLabel(examType),
            date = extractDate(dto.starts_at),
            time = extractTime(dto.starts_at),
            durationMinutes = 0,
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
        val isPinned = dto.priority.equals("urgent", ignoreCase = true) ||
            dto.priority.equals("high", ignoreCase = true) ||
            dto.priority.equals("pinned", ignoreCase = true)

        return Announcement(
            id = resolvedId,
            titleEn = dto.title,
            titleAr = dto.title,
            bodyEn = dto.body,
            bodyAr = dto.body,
            scope = AnnouncementScope.UNIVERSITY,
            authorEn = authorLabel,
            authorAr = authorUser?.nameAr ?: authorLabel,
            authorRole = authorUser?.role ?: UserRole.ADMIN,
            timestamp = formatTimestamp(dto.published_at ?: dto.created_at ?: dto.updated_at),
            isPinned = isPinned,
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
            isRegistered = false,
            capacity = dto.capacity ?: 0,
        )
    }

    fun mapLibraryBook(dto: LibraryBookDto): LibraryBook {
        val author = dto.author?.takeIf { it.isNotBlank() }.orEmpty()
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
            shelfLocation = "",
            copiesAvailable = dto.available_copies,
            totalCopies = dto.total_copies.coerceAtLeast(dto.available_copies),
        )
    }

    fun mapCommunityPost(dto: CommunityPostDto, usersById: Map<String, User> = emptyMap()): SocialPost {
        val authorUser = dto.author_id?.let { usersById[it] }
        val authorLabel = authorUser?.nameEn ?: dto.author_id?.let { "#$it" }.orEmpty()
        val body = dto.content?.takeIf { it.isNotBlank() }.orEmpty()
        return SocialPost(
            id = dto.effectiveId,
            authorNameEn = authorLabel,
            authorNameAr = authorUser?.nameAr ?: authorLabel,
            authorRole = authorUser?.role ?: UserRole.STUDENT,
            authorAvatarInitials = initialsFromName(authorLabel),
            contentEn = body,
            contentAr = body,
            timestamp = formatTimestamp(dto.created_at),
            likesCount = dto.likes_count,
            commentsCount = dto.comments_count,
            isLiked = false,
            authorId = dto.author_id.orEmpty(),
        )
    }

    fun mapChatMessage(
        dto: ChatMessageDto,
        conversationId: String,
        currentUser: User? = null,
        usersById: Map<String, User> = emptyMap(),
    ): ChatMessage {
        val senderId = dto.sender_id.orEmpty()
        val sender = usersById[senderId]
        val text = dto.body.ifBlank { dto.content.orEmpty() }
        val isFromMe = currentUser != null && senderId.isNotBlank() && senderId == currentUser.id
        return ChatMessage(
            id = dto.public_id ?: dto.id ?: fallbackId("msg", text, dto.created_at),
            conversationId = dto.conversation_id ?: conversationId,
            senderId = senderId,
            senderNameEn = sender?.nameEn ?: if (isFromMe) currentUser.nameEn else "",
            senderNameAr = sender?.nameAr ?: if (isFromMe) currentUser.nameAr else "",
            textEn = text,
            textAr = text,
            timestamp = formatTimestamp(dto.created_at),
            isFromMe = isFromMe,
            isRead = !dto.read_at.isNullOrBlank(),
        )
    }

    fun mapConversation(dto: ConversationDto, usersById: Map<String, User> = emptyMap()): ChatConversation {
        val participant = dto.participant_id?.let { usersById[it] }
        val name = dto.participant_name ?: dto.title ?: participant?.nameEn.orEmpty()
        return ChatConversation(
            id = dto.effectiveId,
            participantNameEn = name,
            participantNameAr = participant?.nameAr ?: name,
            participantRole = dto.participant_role?.let { mapRoleSlug(it) } ?: participant?.role ?: UserRole.STUDENT,
            lastMessageEn = dto.last_message.orEmpty(),
            lastMessageAr = dto.last_message.orEmpty(),
            timestamp = formatTimestamp(dto.updated_at),
            unreadCount = dto.unread_count,
            isOnline = false,
            avatarInitials = initialsFromName(name),
            isGroup = dto.is_group,
            participantId = dto.participant_id ?: dto.effectiveId,
        )
    }

    fun mapDeviceToSession(dto: DeviceDto, currentDeviceUuid: String? = null): ActiveSession {
        val id = dto.public_id ?: dto.id ?: dto.device_uuid.orEmpty()
        val name = dto.device_name?.takeIf { it.isNotBlank() } ?: dto.platform?.uppercase().orEmpty()
        return ActiveSession(
            id = id,
            deviceNameEn = name,
            deviceNameAr = name,
            osVersion = dto.platform.orEmpty(),
            locationEn = "",
            locationAr = "",
            ipAddress = "",
            lastActiveEn = formatTimestamp(dto.last_active_at ?: dto.created_at),
            lastActiveAr = formatTimestamp(dto.last_active_at ?: dto.created_at),
            isCurrent = !currentDeviceUuid.isNullOrBlank() && dto.device_uuid == currentDeviceUuid,
        )
    }

    fun mapAuditLog(dto: AuditLogDto): AuditLogEntry {
        return AuditLogEntry(
            id = dto.id ?: fallbackId("aud", dto.action, dto.created_at),
            actionEn = dto.action.orEmpty(),
            actionAr = dto.action.orEmpty(),
            actorNameEn = dto.actor_name.orEmpty(),
            actorNameAr = dto.actor_name.orEmpty(),
            actorRole = mapRoleSlug(dto.actor_role),
            targetEn = dto.target.orEmpty(),
            targetAr = dto.target.orEmpty(),
            timestamp = formatTimestamp(dto.created_at),
            ipAddress = dto.ip_address.orEmpty(),
            severity = dto.severity.orEmpty(),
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
            requesterNameEn = currentUser?.nameEn.orEmpty(),
            requesterNameAr = currentUser?.nameAr.orEmpty(),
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

    fun mapServiceRequest(dto: ServiceRequestDto, currentUser: User? = null): AdminRequest {
        val status = when (dto.status?.trim()?.lowercase()) {
            "in_review", "processing" -> RequestStatus.IN_REVIEW
            "info_requested" -> RequestStatus.INFO_REQUESTED
            "approved" -> RequestStatus.APPROVED
            "rejected" -> RequestStatus.REJECTED
            "completed" -> RequestStatus.COMPLETED
            else -> RequestStatus.PENDING
        }
        val ts = formatTimestamp(dto.created_at)
        val title = dto.title?.takeIf { it.isNotBlank() }.orEmpty()
        return AdminRequest(
            id = dto.effectiveId,
            titleEn = title,
            titleAr = title,
            typeEn = "",
            typeAr = "",
            requesterNameEn = currentUser?.nameEn.orEmpty(),
            requesterNameAr = currentUser?.nameAr.orEmpty(),
            requesterId = currentUser?.id.orEmpty(),
            status = status,
            createdAt = ts,
            updatedAt = formatTimestamp(dto.updated_at).ifBlank { ts },
            descriptionEn = dto.notes.orEmpty(),
            descriptionAr = dto.notes.orEmpty(),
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
            headNameEn = "",
            headNameAr = "",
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

    fun formatTimestamp(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        // Normalize ISO-8601 (`2026-11-27T17:56:49Z` or `.000000Z`) and MySQL (`2026-11-27 17:56:49`)
        val cleaned = trimmed
            .replace("T", " ")
            .substringBefore(".")
            .removeSuffix("Z")
            .trim()
        return if (cleaned.length >= 16) cleaned.substring(0, 16) else cleaned
    }

    fun extractDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val normalized = raw.trim().replace("T", " ")
        return normalized.substringBefore(" ").take(10)
    }

    fun extractTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val normalized = raw.trim().replace("T", " ")
        val timePart = normalized.substringAfter(" ", "")
        return if (timePart.length >= 5) timePart.substring(0, 5) else timePart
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
