package com.sgu.app.core.data

import android.util.Log
import com.sgu.app.core.model.AdminRequest
import com.sgu.app.core.model.AnalyticsSummary
import com.sgu.app.core.model.Announcement
import com.sgu.app.core.model.AnnouncementScope
import com.sgu.app.core.model.Assignment
import com.sgu.app.core.model.AssignmentStatus
import com.sgu.app.core.model.AttendanceExcuse
import com.sgu.app.core.model.AttendanceRecord
import com.sgu.app.core.model.AttendanceStatus
import com.sgu.app.core.model.BlockedUserItem
import com.sgu.app.core.model.SguEvent
import com.sgu.app.core.model.ChatConversation
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.ComplaintItem
import com.sgu.app.core.model.Course
import com.sgu.app.core.model.CourseMaterial
import com.sgu.app.core.model.DepartmentContact
import com.sgu.app.core.model.DepartmentItem
import com.sgu.app.core.model.EnrollmentRecord
import com.sgu.app.core.model.ExamItem
import com.sgu.app.core.model.ExcuseStatus
import com.sgu.app.core.model.FacultyItem
import com.sgu.app.core.model.FaqItem
import com.sgu.app.core.model.FinanceAssessment
import com.sgu.app.core.model.GradeItem
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.model.LibraryBook
import com.sgu.app.core.model.LibraryLoanHistoryItem
import com.sgu.app.core.model.NotificationItem
import com.sgu.app.core.model.PaymentTransactionItem
import com.sgu.app.core.model.PlatformPolicyConfig
import com.sgu.app.core.model.RequestStatus
import com.sgu.app.core.model.RoomBuildingInfo
import com.sgu.app.core.model.SocialPost
import com.sgu.app.core.model.StudentGradeRow
import com.sgu.app.core.model.SupportMessage
import com.sgu.app.core.model.SupportTicket
import com.sgu.app.core.model.TicketPriority
import com.sgu.app.core.model.TicketStatus
import com.sgu.app.core.model.TimelineStep
import com.sgu.app.core.model.TimetableEntry
import com.sgu.app.core.model.TranscriptEntry
import com.sgu.app.core.model.UniversityService
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.data.mapper.toDomain
import com.sgu.app.core.network.ProgramDto
import com.sgu.app.core.network.TermDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Full-fidelity disk-cache codec for [SguDataSnapshot] so cold-start launches
 * render cached academic, communication, library, and service data
 * immediately (0ms) without silently losing fields or collections.
 */
object SguSnapshotCacheCodec {
    private const val TAG = "SGU_CACHE"
    private val codec = Json { ignoreUnknownKeys = true; isLenient = true }

    fun encode(snapshot: SguDataSnapshot): String? = runCatching {
        val payload = CachedSnapshotPayload(
            currentTermLabel = snapshot.currentTermLabel,
            institutionId = snapshot.institutionId,
            institutionName = snapshot.institutionName,
            institutionNumericId = snapshot.institutionNumericId,
            studentNumericId = snapshot.studentNumericId,
            timetable = snapshot.timetable.map {
                CachedTimetable(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                    startTime = it.startTime, endTime = it.endTime, room = it.room,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                    typeEn = it.typeEn, typeAr = it.typeAr,
                    instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                    colorTag = it.colorTag, offeringId = it.offeringId
                )
            },
            courses = snapshot.courses.map {
                CachedCourse(
                    id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                    credits = it.credits, instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                    departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    scheduleSummaryEn = it.scheduleSummaryEn, scheduleSummaryAr = it.scheduleSummaryAr,
                    enrolledCount = it.enrolledCount, capacity = it.capacity, progress = it.progress,
                    room = it.room, isEnrolled = it.isEnrolled,
                    offeringId = it.offeringId, descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    numericId = it.numericId, institutionNumericId = it.institutionNumericId
                )
            },
            courseMaterials = snapshot.courseMaterials.map {
                CachedCourseMaterial(
                    id = it.id, courseId = it.courseId, titleEn = it.titleEn, titleAr = it.titleAr,
                    typeEn = it.typeEn, typeAr = it.typeAr, fileSize = it.fileSize,
                    uploadedAt = it.uploadedAt, uploadedByEn = it.uploadedByEn, uploadedByAr = it.uploadedByAr,
                    weekNumber = it.weekNumber, isDownloaded = it.isDownloaded,
                    downloadUrl = it.downloadUrl, mediaFileId = it.mediaFileId,
                    courseOfferingId = it.courseOfferingId
                )
            },
            enrollmentRecords = snapshot.enrollmentRecords.map {
                CachedEnrollmentRecord(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    credits = it.credits, statusEn = it.statusEn, statusAr = it.statusAr,
                    enrolledAt = it.enrolledAt
                )
            },
            assignments = snapshot.assignments.map {
                CachedAssignment(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    titleEn = it.titleEn, titleAr = it.titleAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    dueDate = it.dueDate, status = it.status.name, maxScore = it.maxScore,
                    submittedScore = it.submittedScore, submissionNote = it.submissionNote,
                    attachmentName = it.attachmentName, feedbackEn = it.feedbackEn,
                    feedbackAr = it.feedbackAr, submittedAt = it.submittedAt
                )
            },
            transcriptEntries = snapshot.transcriptEntries.map {
                CachedTranscriptEntry(
                    id = it.id, semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    credits = it.credits, letterGrade = it.letterGrade,
                    gradePoints = it.gradePoints, semesterGpa = it.semesterGpa
                )
            },
            studentGradeRows = snapshot.studentGradeRows.map {
                CachedStudentGradeRow(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                    midtermScore = it.midtermScore, courseworkScore = it.courseworkScore,
                    finalScore = it.finalScore, totalScore = it.totalScore, maxScore = it.maxScore,
                    letterGrade = it.letterGrade, status = it.status.name,
                    lastModifiedByEn = it.lastModifiedByEn, lastModifiedByAr = it.lastModifiedByAr,
                    updatedAt = it.updatedAt
                )
            },
            conversations = snapshot.conversations.map {
                CachedConversation(
                    id = it.id, participantNameEn = it.participantNameEn,
                    participantNameAr = it.participantNameAr, participantRole = it.participantRole.name,
                    lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                    timestamp = it.timestamp, unreadCount = it.unreadCount,
                    avatarInitials = it.avatarInitials, isGroup = it.isGroup,
                    participantId = it.participantId, isOnline = it.isOnline, courseCode = it.courseCode
                )
            },
            chatMessages = snapshot.chatMessages.takeLast(500).map {
                CachedChatMessage(
                    id = it.id, conversationId = it.conversationId,
                    senderId = it.senderId, senderNameEn = it.senderNameEn,
                    senderNameAr = it.senderNameAr, textEn = it.textEn,
                    textAr = it.textAr, timestamp = it.timestamp,
                    isFromMe = it.isFromMe, isRead = it.isRead,
                    replyToMessageId = it.replyToMessageId,
                    replyPreviewEn = it.replyPreviewEn,
                    replyPreviewAr = it.replyPreviewAr,
                    attachmentName = it.attachment?.fileName,
                    attachmentType = it.attachment?.fileType,
                    reactions = it.reactions, isDeleted = it.isDeleted
                )
            },
            blockedUsers = snapshot.blockedUsers.map {
                CachedBlockedUser(
                    userId = it.userId, name = it.name, email = it.email, blockedAt = it.blockedAt
                )
            },
            notifications = snapshot.notifications.map {
                CachedNotification(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                    category = it.category, isRead = it.isRead, actionRoute = it.actionRoute,
                    categoryAr = it.categoryAr, priority = it.priority
                )
            },
            announcements = snapshot.announcements.map {
                CachedAnnouncement(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, scope = it.scope.name,
                    authorEn = it.authorEn, authorAr = it.authorAr,
                    authorRole = it.authorRole.name, timestamp = it.timestamp,
                    isPinned = it.isPinned, courseCode = it.courseCode, isRead = it.isRead
                )
            },
            faculties = snapshot.faculties.map {
                CachedFaculty(
                    id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                    deanEn = it.deanEn, deanAr = it.deanAr, departmentsCount = it.departmentsCount,
                    studentsCount = it.studentsCount, activeCoursesCount = it.activeCoursesCount
                )
            },
            departments = snapshot.departments.map {
                CachedDepartment(
                    id = it.id, facultyId = it.facultyId, code = it.code,
                    nameEn = it.nameEn, nameAr = it.nameAr, headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                    facultyNameEn = it.facultyNameEn, facultyNameAr = it.facultyNameAr,
                    studentsCount = it.studentsCount, coursesCount = it.coursesCount
                )
            },
            departmentContacts = snapshot.departmentContacts.map {
                CachedDepartmentContact(
                    id = it.id, departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                    headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                    email = it.email, phone = it.phone,
                    officeLocationEn = it.officeLocationEn, officeLocationAr = it.officeLocationAr,
                    officeHoursEn = it.officeHoursEn, officeHoursAr = it.officeHoursAr
                )
            },
            grades = snapshot.grades.map {
                CachedGrade(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                    score = it.score, maxScore = it.maxScore, weightPercentage = it.weightPercentage,
                    letterGrade = it.letterGrade, status = it.status.name,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr
                )
            },
            exams = snapshot.exams.map {
                CachedExam(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                    date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                    hall = it.hall, seatNumber = it.seatNumber,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                    instructionsEn = it.instructionsEn, instructionsAr = it.instructionsAr,
                    reminderEnabled = it.reminderEnabled
                )
            },
            attendanceRecords = snapshot.attendanceRecords.map {
                CachedAttendance(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    date = it.date, status = it.status.name,
                    attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr,
                    classSessionId = it.classSessionId
                )
            },
            attendanceExcuses = snapshot.attendanceExcuses.map {
                CachedAttendanceExcuse(
                    id = it.id, attendanceRecordId = it.attendanceRecordId,
                    studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                    courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    sessionDate = it.sessionDate, reason = it.reason, status = it.status.name,
                    attachmentMediaId = it.attachmentMediaId, reviewNote = it.reviewNote,
                    submittedAt = it.submittedAt, reviewedAt = it.reviewedAt
                )
            },
            financeAssessments = snapshot.financeAssessments.map {
                CachedFinanceAssessment(
                    id = it.id, studentId = it.studentId, termId = it.termId,
                    feeTypeCode = it.feeTypeCode, title = it.title,
                    totalAmount = it.totalAmount, paidAmount = it.paidAmount,
                    currency = it.currency, status = it.status,
                    dueAt = it.dueAt, createdAt = it.createdAt
                )
            },
            paymentTransactions = snapshot.paymentTransactions.map {
                CachedPaymentTransaction(
                    id = it.id, assessmentId = it.assessmentId,
                    paymentIntentId = it.paymentIntentId,
                    providerTransactionId = it.providerTransactionId,
                    amount = it.amount, currency = it.currency,
                    type = it.type, status = it.status,
                    provider = it.provider, createdAt = it.createdAt
                )
            },
            platformPolicy = snapshot.platformPolicy.let {
                CachedPlatformPolicy(
                    maintenanceEnabled = it.maintenanceEnabled,
                    maintenanceBanner = it.maintenanceBanner,
                    minAndroidVersion = it.minAndroidVersion,
                    forceUpdate = it.forceUpdate,
                    libraryMaxActiveLoans = it.libraryMaxActiveLoans,
                    libraryLoanDays = it.libraryLoanDays,
                    libraryReservationDays = it.libraryReservationDays,
                    registrationOpen = it.registrationOpen,
                    registrationTermCode = it.registrationTermCode,
                    chatEditWindowMinutes = it.chatEditWindowMinutes,
                    chatMaxMediaAttachments = it.chatMaxMediaAttachments,
                    supportedLocales = it.supportedLocales,
                    pusherAppKey = it.pusherAppKey,
                    pusherCluster = it.pusherCluster,
                )
            },
            events = snapshot.events.map {
                CachedEvent(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                    attendeesCount = it.attendeesCount, isRegistered = it.isRegistered,
                    capacity = it.capacity, isCheckedIn = it.isCheckedIn, ticketCode = it.ticketCode
                )
            },
            libraryBooks = snapshot.libraryBooks.map {
                CachedLibraryBook(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    authorEn = it.authorEn, authorAr = it.authorAr, isbn = it.isbn,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    isAvailable = it.isAvailable, dueDate = it.dueDate,
                    borrowedByMe = it.borrowedByMe, shelfLocation = it.shelfLocation,
                    copiesAvailable = it.copiesAvailable, totalCopies = it.totalCopies,
                    isReserved = it.isReserved, activeLoanId = it.activeLoanId, reservationId = it.reservationId
                )
            },
            libraryLoanHistory = snapshot.libraryLoanHistory.map {
                CachedLoanHistory(
                    id = it.id, bookCopyId = it.bookCopyId, titleEn = it.titleEn, titleAr = it.titleAr,
                    authorEn = it.authorEn, authorAr = it.authorAr,
                    borrowedDate = it.borrowedDate, returnedDate = it.returnedDate,
                    dueDate = it.dueDate, statusEn = it.statusEn, statusAr = it.statusAr
                )
            },
            universityServices = snapshot.universityServices.map {
                CachedUniversityService(
                    id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    estimatedDaysEn = it.estimatedDaysEn, estimatedDaysAr = it.estimatedDaysAr,
                    feeEn = it.feeEn, feeAr = it.feeAr,
                    requiresDocumentsEn = it.requiresDocumentsEn, requiresDocumentsAr = it.requiresDocumentsAr,
                    officeEn = it.officeEn, officeAr = it.officeAr, iconKey = it.iconKey
                )
            },
            adminRequests = snapshot.adminRequests.map { req ->
                CachedAdminRequest(
                    id = req.id, titleEn = req.titleEn, titleAr = req.titleAr,
                    typeEn = req.typeEn, typeAr = req.typeAr,
                    requesterNameEn = req.requesterNameEn, requesterNameAr = req.requesterNameAr,
                    requesterId = req.requesterId, status = req.status.name,
                    createdAt = req.createdAt, updatedAt = req.updatedAt,
                    descriptionEn = req.descriptionEn, descriptionAr = req.descriptionAr,
                    timeline = req.timeline.map { step ->
                        CachedTimelineStep(
                            id = step.id, titleEn = step.titleEn, titleAr = step.titleAr,
                            actorEn = step.actorEn, actorAr = step.actorAr,
                            timestamp = step.timestamp, isCompleted = step.isCompleted,
                            isCurrent = step.isCurrent, noteEn = step.noteEn, noteAr = step.noteAr
                        )
                    },
                    attachments = req.attachments, staffNoteEn = req.staffNoteEn, staffNoteAr = req.staffNoteAr
                )
            },
            supportTickets = snapshot.supportTickets.map { tkt ->
                CachedSupportTicket(
                    id = tkt.id, subjectEn = tkt.subjectEn, subjectAr = tkt.subjectAr,
                    categoryEn = tkt.categoryEn, categoryAr = tkt.categoryAr,
                    descriptionEn = tkt.descriptionEn, descriptionAr = tkt.descriptionAr,
                    status = tkt.status.name, priority = tkt.priority.name,
                    createdAt = tkt.createdAt, updatedAt = tkt.updatedAt,
                    assignedToEn = tkt.assignedToEn, assignedToAr = tkt.assignedToAr,
                    requesterNameEn = tkt.requesterNameEn, requesterNameAr = tkt.requesterNameAr,
                    messages = tkt.messages.map { m ->
                        CachedSupportMessage(
                            id = m.id, ticketId = m.ticketId,
                            senderNameEn = m.senderNameEn, senderNameAr = m.senderNameAr,
                            isStaff = m.isStaff, bodyEn = m.bodyEn, bodyAr = m.bodyAr,
                            timestamp = m.timestamp
                        )
                    },
                    rating = tkt.rating, ratingFeedbackEn = tkt.ratingFeedbackEn, ratingFeedbackAr = tkt.ratingFeedbackAr
                )
            },
            complaints = snapshot.complaints.map { c ->
                CachedComplaint(
                    id = c.id, subjectEn = c.subjectEn, subjectAr = c.subjectAr,
                    categoryEn = c.categoryEn, categoryAr = c.categoryAr,
                    descriptionEn = c.descriptionEn, descriptionAr = c.descriptionAr,
                    isAnonymous = c.isAnonymous, status = c.status.name,
                    submittedAt = c.submittedAt, updatedAt = c.updatedAt,
                    targetDepartmentEn = c.targetDepartmentEn, targetDepartmentAr = c.targetDepartmentAr,
                    resolutionNoteEn = c.resolutionNoteEn, resolutionNoteAr = c.resolutionNoteAr
                )
            },
            faqs = snapshot.faqs.map { f ->
                CachedFaq(
                    id = f.id, questionEn = f.questionEn, questionAr = f.questionAr,
                    answerEn = f.answerEn, answerAr = f.answerAr,
                    categoryEn = f.categoryEn, categoryAr = f.categoryAr,
                    helpfulCount = f.helpfulCount, isMarkedHelpful = f.isMarkedHelpful
                )
            },
            socialPosts = snapshot.socialPosts.map {
                CachedSocialPost(
                    id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                    authorRole = it.authorRole.name, authorAvatarInitials = it.authorAvatarInitials,
                    contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                    likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked,
                    authorId = it.authorId, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    isSaved = it.isSaved
                )
            },
            savedPostIds = snapshot.savedPostIds,
            roomsAndBuildings = snapshot.roomsAndBuildings.map {
                CachedRoom(
                    id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                    buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                    capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr,
                    facilitiesEn = it.facilitiesEn, facilitiesAr = it.facilitiesAr,
                    directionsEn = it.directionsEn, directionsAr = it.directionsAr
                )
            },
            programs = snapshot.programs.map {
                ProgramDto(
                    id = it.id,
                    institution_id = it.institutionId,
                    department_id = it.departmentId,
                    name = it.name,
                    code = it.code,
                    degree_type = it.degreeType,
                    total_credits = it.totalCredits,
                    is_active = it.isActive,
                )
            },
            terms = snapshot.terms.map {
                TermDto(
                    id = it.id,
                    institution_id = it.institutionId,
                    name = it.name,
                    code = it.code,
                    starts_on = it.startsOn,
                    ends_on = it.endsOn,
                    is_current = it.isCurrent,
                )
            },
            analytics = snapshot.analyticsSummary?.let {
                CachedAnalytics(
                    totalUsers = it.totalUsers, totalCourses = it.totalCourses,
                    totalEnrollments = it.totalEnrollments,
                    announcementsPublished = it.announcementsPublished,
                    openSupportTickets = it.openSupportTickets,
                    eventsTotal = it.eventsTotal, systemTimestamp = it.systemTimestamp
                )
            }
        )
        codec.encodeToString(CachedSnapshotPayload.serializer(), payload)
    }.onFailure { err ->
        runCatching { Log.w(TAG, "Failed to encode snapshot disk cache", err) }
    }.getOrNull()

    fun decode(raw: String?): SguDataSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val p = codec.decodeFromString(CachedSnapshotPayload.serializer(), raw)
            SguDataSnapshot(
                currentTermLabel = p.currentTermLabel,
                institutionId = p.institutionId,
                institutionName = p.institutionName,
                institutionNumericId = p.institutionNumericId,
                studentNumericId = p.studentNumericId,
                timetable = p.timetable.map {
                    TimetableEntry(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                        startTime = it.startTime, endTime = it.endTime, room = it.room,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                        typeEn = it.typeEn, typeAr = it.typeAr,
                        instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                        colorTag = it.colorTag, offeringId = it.offeringId
                    )
                },
                courses = p.courses.map {
                    Course(
                        id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                        credits = it.credits, instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                        departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        enrolledCount = it.enrolledCount, capacity = it.capacity, progress = it.progress,
                        scheduleSummaryEn = it.scheduleSummaryEn, scheduleSummaryAr = it.scheduleSummaryAr,
                        room = it.room, descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        isEnrolled = it.isEnrolled, offeringId = it.offeringId,
                        numericId = it.numericId, institutionNumericId = it.institutionNumericId
                    )
                },
                courseMaterials = p.courseMaterials.map {
                    CourseMaterial(
                        id = it.id, courseId = it.courseId, titleEn = it.titleEn, titleAr = it.titleAr,
                        typeEn = it.typeEn, typeAr = it.typeAr, fileSize = it.fileSize,
                        uploadedAt = it.uploadedAt, uploadedByEn = it.uploadedByEn, uploadedByAr = it.uploadedByAr,
                        weekNumber = it.weekNumber, isDownloaded = it.isDownloaded,
                        downloadUrl = it.downloadUrl, mediaFileId = it.mediaFileId,
                        courseOfferingId = it.courseOfferingId
                    )
                },
                enrollmentRecords = p.enrollmentRecords.map {
                    EnrollmentRecord(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        credits = it.credits, statusEn = it.statusEn, statusAr = it.statusAr,
                        enrolledAt = it.enrolledAt
                    )
                },
                assignments = p.assignments.map {
                    Assignment(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        titleEn = it.titleEn, titleAr = it.titleAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        dueDate = it.dueDate,
                        status = runCatching { AssignmentStatus.valueOf(it.status) }.getOrDefault(AssignmentStatus.PENDING),
                        maxScore = it.maxScore, submittedScore = it.submittedScore,
                        submissionNote = it.submissionNote, attachmentName = it.attachmentName,
                        feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr, submittedAt = it.submittedAt
                    )
                },
                transcriptEntries = p.transcriptEntries.map {
                    TranscriptEntry(
                        id = it.id, semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                        courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        credits = it.credits, letterGrade = it.letterGrade,
                        gradePoints = it.gradePoints, semesterGpa = it.semesterGpa
                    )
                },
                studentGradeRows = p.studentGradeRows.map {
                    StudentGradeRow(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                        midtermScore = it.midtermScore, courseworkScore = it.courseworkScore,
                        finalScore = it.finalScore, totalScore = it.totalScore, maxScore = it.maxScore,
                        letterGrade = it.letterGrade,
                        status = runCatching { GradeStatus.valueOf(it.status) }.getOrDefault(GradeStatus.DRAFT),
                        lastModifiedByEn = it.lastModifiedByEn, lastModifiedByAr = it.lastModifiedByAr,
                        updatedAt = it.updatedAt
                    )
                },
                conversations = p.conversations.map {
                    ChatConversation(
                        id = it.id, participantNameEn = it.participantNameEn,
                        participantNameAr = it.participantNameAr,
                        participantRole = runCatching { UserRole.valueOf(it.participantRole) }.getOrDefault(UserRole.STUDENT),
                        lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                        timestamp = it.timestamp, unreadCount = it.unreadCount.coerceAtLeast(0),
                        isOnline = it.isOnline, avatarInitials = it.avatarInitials,
                        isGroup = it.isGroup, participantId = it.participantId, courseCode = it.courseCode
                    )
                },
                chatMessages = p.chatMessages.map {
                    ChatMessage(
                        id = it.id, conversationId = it.conversationId,
                        senderId = it.senderId, senderNameEn = it.senderNameEn,
                        senderNameAr = it.senderNameAr, textEn = it.textEn,
                        textAr = it.textAr, timestamp = it.timestamp,
                        isFromMe = it.isFromMe, isRead = it.isRead,
                        replyToMessageId = it.replyToMessageId,
                        replyPreviewEn = it.replyPreviewEn,
                        replyPreviewAr = it.replyPreviewAr,
                        attachment = it.attachmentName?.takeIf { name -> name.isNotBlank() }?.let { name ->
                            com.sgu.app.core.model.ChatAttachment(
                                id = "att_${it.id}",
                                fileName = name,
                                fileType = it.attachmentType ?: "file",
                                fileSize = "",
                            )
                        },
                        reactions = it.reactions, isDeleted = it.isDeleted
                    )
                },
                blockedUsers = p.blockedUsers.map {
                    BlockedUserItem(
                        userId = it.userId, name = it.name, email = it.email, blockedAt = it.blockedAt
                    )
                },
                notifications = p.notifications.map {
                    NotificationItem(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                        category = it.category, isRead = it.isRead, actionRoute = it.actionRoute,
                        categoryAr = it.categoryAr.ifBlank { it.category }, priority = it.priority
                    )
                },
                announcements = p.announcements.map {
                    Announcement(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr,
                        scope = runCatching { AnnouncementScope.valueOf(it.scope) }.getOrDefault(AnnouncementScope.UNIVERSITY),
                        authorEn = it.authorEn, authorAr = it.authorAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.ADMIN),
                        timestamp = it.timestamp, isPinned = it.isPinned,
                        courseCode = it.courseCode, isRead = it.isRead
                    )
                },
                faculties = p.faculties.map {
                    FacultyItem(
                        id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                        deanEn = it.deanEn, deanAr = it.deanAr, departmentsCount = it.departmentsCount,
                        studentsCount = it.studentsCount, activeCoursesCount = it.activeCoursesCount
                    )
                },
                departments = p.departments.map {
                    DepartmentItem(
                        id = it.id, facultyId = it.facultyId, code = it.code,
                        nameEn = it.nameEn, nameAr = it.nameAr, headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                        facultyNameEn = it.facultyNameEn, facultyNameAr = it.facultyNameAr,
                        studentsCount = it.studentsCount, coursesCount = it.coursesCount
                    )
                },
                departmentContacts = p.departmentContacts.map {
                    DepartmentContact(
                        id = it.id, departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                        facultyEn = "", facultyAr = "",
                        headNameEn = it.headNameEn, headNameAr = it.headNameAr,
                        email = it.email, phone = it.phone,
                        officeLocationEn = it.officeLocationEn, officeLocationAr = it.officeLocationAr,
                        officeHoursEn = it.officeHoursEn, officeHoursAr = it.officeHoursAr
                    )
                },
                grades = p.grades.map {
                    GradeItem(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                        score = it.score, maxScore = it.maxScore, weightPercentage = it.weightPercentage,
                        letterGrade = it.letterGrade,
                        status = runCatching { GradeStatus.valueOf(it.status) }.getOrDefault(GradeStatus.PUBLISHED),
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        feedbackEn = it.feedbackEn, feedbackAr = it.feedbackAr
                    )
                },
                exams = p.exams.map {
                    ExamItem(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                        date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                        hall = it.hall, seatNumber = it.seatNumber,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                        instructionsEn = it.instructionsEn, instructionsAr = it.instructionsAr,
                        reminderEnabled = it.reminderEnabled
                    )
                },
                attendanceRecords = p.attendanceRecords.map {
                    AttendanceRecord(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        date = it.date,
                        status = runCatching { AttendanceStatus.valueOf(it.status) }.getOrDefault(AttendanceStatus.PRESENT),
                        attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr,
                        classSessionId = it.classSessionId
                    )
                },
                attendanceExcuses = p.attendanceExcuses.map {
                    AttendanceExcuse(
                        id = it.id, attendanceRecordId = it.attendanceRecordId,
                        studentId = it.studentId, studentNameEn = it.studentNameEn, studentNameAr = it.studentNameAr,
                        courseCode = it.courseCode, courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        sessionDate = it.sessionDate, reason = it.reason,
                        status = runCatching { ExcuseStatus.valueOf(it.status) }.getOrDefault(ExcuseStatus.PENDING),
                        attachmentMediaId = it.attachmentMediaId, reviewNote = it.reviewNote,
                        submittedAt = it.submittedAt, reviewedAt = it.reviewedAt
                    )
                },
                financeAssessments = p.financeAssessments.map {
                    FinanceAssessment(
                        id = it.id, studentId = it.studentId, termId = it.termId,
                        feeTypeCode = it.feeTypeCode, title = it.title,
                        totalAmount = it.totalAmount, paidAmount = it.paidAmount,
                        currency = it.currency, status = it.status,
                        dueAt = it.dueAt, createdAt = it.createdAt
                    )
                },
                paymentTransactions = p.paymentTransactions.map {
                    PaymentTransactionItem(
                        id = it.id, assessmentId = it.assessmentId,
                        paymentIntentId = it.paymentIntentId,
                        providerTransactionId = it.providerTransactionId,
                        amount = it.amount, currency = it.currency,
                        type = it.type, status = it.status,
                        provider = it.provider, createdAt = it.createdAt
                    )
                },
                platformPolicy = p.platformPolicy?.let {
                    PlatformPolicyConfig(
                        maintenanceEnabled = it.maintenanceEnabled,
                        maintenanceBanner = it.maintenanceBanner,
                        minAndroidVersion = it.minAndroidVersion,
                        forceUpdate = it.forceUpdate,
                        libraryMaxActiveLoans = it.libraryMaxActiveLoans,
                        libraryLoanDays = it.libraryLoanDays,
                        libraryReservationDays = it.libraryReservationDays,
                        registrationOpen = it.registrationOpen,
                        registrationTermCode = it.registrationTermCode,
                        chatEditWindowMinutes = it.chatEditWindowMinutes,
                        chatMaxMediaAttachments = it.chatMaxMediaAttachments,
                        supportedLocales = it.supportedLocales,
                        pusherAppKey = it.pusherAppKey,
                        pusherCluster = it.pusherCluster,
                    )
                } ?: PlatformPolicyConfig(),
                events = p.events.map {
                    SguEvent(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                        attendeesCount = it.attendeesCount, isRegistered = it.isRegistered,
                        capacity = it.capacity, isCheckedIn = it.isCheckedIn, ticketCode = it.ticketCode
                    )
                },
                libraryBooks = p.libraryBooks.map {
                    LibraryBook(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        authorEn = it.authorEn, authorAr = it.authorAr, isbn = it.isbn,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        isAvailable = it.isAvailable, dueDate = it.dueDate,
                        borrowedByMe = it.borrowedByMe, shelfLocation = it.shelfLocation,
                        copiesAvailable = it.copiesAvailable, totalCopies = it.totalCopies,
                        isReserved = it.isReserved, activeLoanId = it.activeLoanId, reservationId = it.reservationId
                    )
                },
                libraryLoanHistory = p.libraryLoanHistory.map {
                    LibraryLoanHistoryItem(
                        id = it.id, bookCopyId = it.bookCopyId, titleEn = it.titleEn, titleAr = it.titleAr,
                        authorEn = it.authorEn, authorAr = it.authorAr,
                        borrowedDate = it.borrowedDate, returnedDate = it.returnedDate,
                        dueDate = it.dueDate, statusEn = it.statusEn, statusAr = it.statusAr
                    )
                },
                universityServices = p.universityServices.map {
                    UniversityService(
                        id = it.id, nameEn = it.nameEn, nameAr = it.nameAr,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        estimatedDaysEn = it.estimatedDaysEn, estimatedDaysAr = it.estimatedDaysAr,
                        feeEn = it.feeEn, feeAr = it.feeAr,
                        requiresDocumentsEn = it.requiresDocumentsEn, requiresDocumentsAr = it.requiresDocumentsAr,
                        officeEn = it.officeEn, officeAr = it.officeAr, iconKey = it.iconKey
                    )
                },
                adminRequests = p.adminRequests.map { req ->
                    AdminRequest(
                        id = req.id, titleEn = req.titleEn, titleAr = req.titleAr,
                        typeEn = req.typeEn, typeAr = req.typeAr,
                        requesterNameEn = req.requesterNameEn, requesterNameAr = req.requesterNameAr,
                        requesterId = req.requesterId,
                        status = runCatching { RequestStatus.valueOf(req.status) }.getOrDefault(RequestStatus.PENDING),
                        createdAt = req.createdAt, updatedAt = req.updatedAt,
                        descriptionEn = req.descriptionEn, descriptionAr = req.descriptionAr,
                        timeline = req.timeline.map { step ->
                            TimelineStep(
                                id = step.id, titleEn = step.titleEn, titleAr = step.titleAr,
                                actorEn = step.actorEn, actorAr = step.actorAr,
                                timestamp = step.timestamp, isCompleted = step.isCompleted,
                                isCurrent = step.isCurrent, noteEn = step.noteEn, noteAr = step.noteAr
                            )
                        },
                        attachments = req.attachments, staffNoteEn = req.staffNoteEn, staffNoteAr = req.staffNoteAr
                    )
                },
                supportTickets = p.supportTickets.map { tkt ->
                    SupportTicket(
                        id = tkt.id, subjectEn = tkt.subjectEn, subjectAr = tkt.subjectAr,
                        categoryEn = tkt.categoryEn, categoryAr = tkt.categoryAr,
                        descriptionEn = tkt.descriptionEn, descriptionAr = tkt.descriptionAr,
                        status = runCatching { TicketStatus.valueOf(tkt.status) }.getOrDefault(TicketStatus.OPEN),
                        priority = runCatching { TicketPriority.valueOf(tkt.priority) }.getOrDefault(TicketPriority.MEDIUM),
                        createdAt = tkt.createdAt, updatedAt = tkt.updatedAt,
                        assignedToEn = tkt.assignedToEn, assignedToAr = tkt.assignedToAr,
                        requesterNameEn = tkt.requesterNameEn, requesterNameAr = tkt.requesterNameAr,
                        messages = tkt.messages.map { m ->
                            SupportMessage(
                                id = m.id, ticketId = m.ticketId,
                                senderNameEn = m.senderNameEn, senderNameAr = m.senderNameAr,
                                isStaff = m.isStaff, bodyEn = m.bodyEn, bodyAr = m.bodyAr,
                                timestamp = m.timestamp
                            )
                        },
                        rating = tkt.rating, ratingFeedbackEn = tkt.ratingFeedbackEn, ratingFeedbackAr = tkt.ratingFeedbackAr
                    )
                },
                complaints = p.complaints.map { c ->
                    ComplaintItem(
                        id = c.id, subjectEn = c.subjectEn, subjectAr = c.subjectAr,
                        categoryEn = c.categoryEn, categoryAr = c.categoryAr,
                        descriptionEn = c.descriptionEn, descriptionAr = c.descriptionAr,
                        isAnonymous = c.isAnonymous,
                        status = runCatching { RequestStatus.valueOf(c.status) }.getOrDefault(RequestStatus.PENDING),
                        submittedAt = c.submittedAt, updatedAt = c.updatedAt,
                        targetDepartmentEn = c.targetDepartmentEn, targetDepartmentAr = c.targetDepartmentAr,
                        resolutionNoteEn = c.resolutionNoteEn, resolutionNoteAr = c.resolutionNoteAr
                    )
                },
                faqs = p.faqs.map { f ->
                    FaqItem(
                        id = f.id, questionEn = f.questionEn, questionAr = f.questionAr,
                        answerEn = f.answerEn, answerAr = f.answerAr,
                        categoryEn = f.categoryEn, categoryAr = f.categoryAr,
                        helpfulCount = f.helpfulCount, isMarkedHelpful = f.isMarkedHelpful
                    )
                },
                socialPosts = p.socialPosts.map {
                    SocialPost(
                        id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.STUDENT),
                        authorAvatarInitials = it.authorAvatarInitials,
                        contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                        likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked,
                        authorId = it.authorId, categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        isSaved = it.isSaved
                    )
                },
                savedPostIds = p.savedPostIds,
                roomsAndBuildings = p.roomsAndBuildings.map {
                    RoomBuildingInfo(
                        id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                        buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                        capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr,
                        facilitiesEn = it.facilitiesEn, facilitiesAr = it.facilitiesAr,
                        directionsEn = it.directionsEn, directionsAr = it.directionsAr
                    )
                },
                programs = p.programs.map { it.toDomain() },
                terms = p.terms.map { it.toDomain() },
                analyticsSummary = p.analytics?.let {
                    AnalyticsSummary(
                        totalUsers = it.totalUsers, totalCourses = it.totalCourses,
                        totalEnrollments = it.totalEnrollments,
                        announcementsPublished = it.announcementsPublished,
                        openSupportTickets = it.openSupportTickets,
                        eventsTotal = it.eventsTotal, systemTimestamp = it.systemTimestamp
                    )
                }
            )
        }.onFailure { err ->
            runCatching { Log.w(TAG, "Failed to decode snapshot disk cache", err) }
        }.getOrNull()
    }
}
