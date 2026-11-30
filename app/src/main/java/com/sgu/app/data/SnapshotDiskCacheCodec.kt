package com.sgu.app.data

import com.sgu.app.model.AnalyticsSummary
import com.sgu.app.model.Announcement
import com.sgu.app.model.AnnouncementScope
import com.sgu.app.model.ChatConversation
import com.sgu.app.model.ChatMessage
import com.sgu.app.model.Course
import com.sgu.app.model.FacultyItem
import com.sgu.app.model.NotificationItem
import com.sgu.app.model.TimetableEntry
import com.sgu.app.model.AttendanceRecord
import com.sgu.app.model.AttendanceStatus
import com.sgu.app.model.CampusEvent
import com.sgu.app.model.ExamItem
import com.sgu.app.model.GradeItem
import com.sgu.app.model.GradeStatus
import com.sgu.app.model.RoomBuildingInfo
import com.sgu.app.model.SocialPost
import com.sgu.app.model.UserRole
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Compact disk-cache codec for [CampusDataSnapshot] so cold-start launches
 * render Home KPIs, timetable, courses, conversations, notifications, and
 * announcements immediately (0ms) before any manual pull-to-refresh.
 */
object SnapshotDiskCacheCodec {
    private val codec = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class CachedSnapshotPayload(
        val currentTermLabel: String = "",
        val timetable: List<CachedTimetable> = emptyList(),
        val courses: List<CachedCourse> = emptyList(),
        val conversations: List<CachedConversation> = emptyList(),
        val chatMessages: List<CachedChatMessage> = emptyList(),
        val notifications: List<CachedNotification> = emptyList(),
        val announcements: List<CachedAnnouncement> = emptyList(),
        val faculties: List<CachedFaculty> = emptyList(),
        val grades: List<CachedGrade> = emptyList(),
        val exams: List<CachedExam> = emptyList(),
        val attendanceRecords: List<CachedAttendance> = emptyList(),
        val campusEvents: List<CachedEvent> = emptyList(),
        val socialPosts: List<CachedSocialPost> = emptyList(),
        val roomsAndBuildings: List<CachedRoom> = emptyList(),
        val analytics: CachedAnalytics? = null,
    )

    @Serializable
    private data class CachedTimetable(
        val id: String,
        val courseId: String,
        val courseCode: String,
        val courseNameEn: String,
        val courseNameAr: String,
        val dayIndex: Int,
        val dayOfWeekEn: String,
        val dayOfWeekAr: String,
        val startTime: String,
        val endTime: String,
        val room: String,
        val buildingEn: String,
        val buildingAr: String,
        val typeEn: String,
        val typeAr: String,
        val instructorEn: String,
        val instructorAr: String,
    )

    @Serializable
    private data class CachedCourse(
        val id: String,
        val code: String,
        val nameEn: String,
        val nameAr: String,
        val credits: Int,
        val instructorEn: String,
        val instructorAr: String,
        val departmentEn: String,
        val departmentAr: String,
        val semesterEn: String,
        val semesterAr: String,
        val scheduleSummaryEn: String,
        val scheduleSummaryAr: String,
        val enrolledCount: Int = 0,
        val capacity: Int = 0,
        val progress: Float = 0f,
        val room: String,
        val isEnrolled: Boolean,
    )

    @Serializable
    private data class CachedConversation(
        val id: String,
        val participantNameEn: String,
        val participantNameAr: String,
        val participantRole: String,
        val lastMessageEn: String,
        val lastMessageAr: String,
        val timestamp: String,
        val unreadCount: Int,
        val avatarInitials: String,
        val isGroup: Boolean,
        val participantId: String,
    )

    @Serializable
    private data class CachedChatMessage(
        val id: String,
        val conversationId: String,
        val senderId: String,
        val senderNameEn: String,
        val senderNameAr: String,
        val textEn: String,
        val textAr: String,
        val timestamp: String,
        val isFromMe: Boolean,
        val isRead: Boolean = true,
        val replyToMessageId: String? = null,
    )

    @Serializable
    private data class CachedNotification(
        val id: String,
        val titleEn: String,
        val titleAr: String,
        val bodyEn: String,
        val bodyAr: String,
        val timestamp: String,
        val category: String,
        val isRead: Boolean,
        val actionRoute: String? = null,
    )

    @Serializable
    private data class CachedAnnouncement(
        val id: String,
        val titleEn: String,
        val titleAr: String,
        val bodyEn: String,
        val bodyAr: String,
        val scope: String,
        val authorEn: String,
        val authorAr: String,
        val authorRole: String,
        val timestamp: String,
        val isPinned: Boolean,
    )

    @Serializable
    private data class CachedFaculty(
        val id: String,
        val code: String,
        val nameEn: String,
        val nameAr: String,
    )

    @Serializable
    private data class CachedGrade(
        val id: String,
        val courseId: String,
        val courseCode: String,
        val courseNameEn: String,
        val courseNameAr: String,
        val assessmentNameEn: String,
        val assessmentNameAr: String,
        val score: Double,
        val maxScore: Double,
        val weightPercentage: Int,
        val letterGrade: String,
        val status: String,
        val semesterEn: String,
        val semesterAr: String,
        val updatedAt: String,
    )

    @Serializable
    private data class CachedExam(
        val id: String,
        val courseId: String,
        val courseCode: String,
        val courseNameEn: String,
        val courseNameAr: String,
        val examTypeEn: String,
        val examTypeAr: String,
        val date: String,
        val time: String,
        val durationMinutes: Int,
        val hall: String,
        val seatNumber: String,
        val buildingEn: String = "",
        val buildingAr: String = "",
    )

    @Serializable
    private data class CachedAttendance(
        val id: String,
        val courseId: String,
        val courseCode: String,
        val courseNameEn: String,
        val courseNameAr: String,
        val date: String,
        val status: String,
        val attendedSessions: Int,
        val totalSessions: Int,
        val sessionTitleEn: String = "",
        val sessionTitleAr: String = "",
    )

    @Serializable
    private data class CachedEvent(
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
    )

    @Serializable
    private data class CachedSocialPost(
        val id: String,
        val authorNameEn: String,
        val authorNameAr: String,
        val authorRole: String,
        val authorAvatarInitials: String,
        val contentEn: String,
        val contentAr: String,
        val timestamp: String,
        val likesCount: Int,
        val commentsCount: Int,
        val isLiked: Boolean,
    )

    @Serializable
    private data class CachedRoom(
        val id: String,
        val roomCode: String,
        val buildingEn: String,
        val buildingAr: String,
        val floorEn: String,
        val floorAr: String,
        val capacity: Int,
        val typeEn: String,
        val typeAr: String,
    )

    @Serializable
    private data class CachedAnalytics(
        val totalUsers: Int = 0,
        val totalCourses: Int = 0,
        val totalEnrollments: Int = 0,
        val announcementsPublished: Int = 0,
        val openSupportTickets: Int = 0,
        val eventsTotal: Int = 0,
        val systemTimestamp: String = "",
    )

    fun encode(snapshot: CampusDataSnapshot): String? = runCatching {
        val payload = CachedSnapshotPayload(
            currentTermLabel = snapshot.currentTermLabel,
            timetable = snapshot.timetable.take(40).map {
                CachedTimetable(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                    startTime = it.startTime, endTime = it.endTime, room = it.room,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                    typeEn = it.typeEn, typeAr = it.typeAr,
                    instructorEn = it.instructorEn, instructorAr = it.instructorAr
                )
            },
            courses = snapshot.courses.take(40).map {
                CachedCourse(
                    id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                    credits = it.credits, instructorEn = it.instructorEn, instructorAr = it.instructorAr,
                    departmentEn = it.departmentEn, departmentAr = it.departmentAr,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr,
                    scheduleSummaryEn = it.scheduleSummaryEn, scheduleSummaryAr = it.scheduleSummaryAr,
                    enrolledCount = it.enrolledCount, capacity = it.capacity, progress = it.progress,
                    room = it.room, isEnrolled = it.isEnrolled
                )
            },
            conversations = snapshot.conversations.take(40).map {
                CachedConversation(
                    id = it.id, participantNameEn = it.participantNameEn,
                    participantNameAr = it.participantNameAr, participantRole = it.participantRole.name,
                    lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                    timestamp = it.timestamp, unreadCount = it.unreadCount,
                    avatarInitials = it.avatarInitials, isGroup = it.isGroup,
                    participantId = it.participantId
                )
            },
            chatMessages = snapshot.chatMessages.takeLast(150).map {
                CachedChatMessage(
                    id = it.id, conversationId = it.conversationId,
                    senderId = it.senderId, senderNameEn = it.senderNameEn,
                    senderNameAr = it.senderNameAr, textEn = it.textEn,
                    textAr = it.textAr, timestamp = it.timestamp,
                    isFromMe = it.isFromMe, isRead = it.isRead,
                    replyToMessageId = it.replyToMessageId
                )
            },
            notifications = snapshot.notifications.take(40).map {
                CachedNotification(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                    category = it.category, isRead = it.isRead, actionRoute = it.actionRoute
                )
            },
            announcements = snapshot.announcements.take(30).map {
                CachedAnnouncement(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    bodyEn = it.bodyEn, bodyAr = it.bodyAr, scope = it.scope.name,
                    authorEn = it.authorEn, authorAr = it.authorAr,
                    authorRole = it.authorRole.name, timestamp = it.timestamp,
                    isPinned = it.isPinned
                )
            },
            faculties = snapshot.faculties.take(30).map {
                CachedFaculty(id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr)
            },
            grades = snapshot.grades.take(60).map {
                CachedGrade(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    assessmentNameEn = it.assessmentNameEn, assessmentNameAr = it.assessmentNameAr,
                    score = it.score, maxScore = it.maxScore, weightPercentage = it.weightPercentage,
                    letterGrade = it.letterGrade, status = it.status.name,
                    semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt
                )
            },
            exams = snapshot.exams.take(40).map {
                CachedExam(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                    date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                    hall = it.hall, seatNumber = it.seatNumber,
                    buildingEn = it.buildingEn, buildingAr = it.buildingAr
                )
            },
            attendanceRecords = snapshot.attendanceRecords.take(60).map {
                CachedAttendance(
                    id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                    courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                    date = it.date, status = it.status.name,
                    attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                    sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr
                )
            },
            campusEvents = snapshot.campusEvents.take(40).map {
                CachedEvent(
                    id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                    descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                    date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                    categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                    organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                    attendeesCount = it.attendeesCount, isRegistered = it.isRegistered
                )
            },
            socialPosts = snapshot.socialPosts.take(30).map {
                CachedSocialPost(
                    id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                    authorRole = it.authorRole.name, authorAvatarInitials = it.authorAvatarInitials,
                    contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                    likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked
                )
            },
            roomsAndBuildings = snapshot.roomsAndBuildings.take(40).map {
                CachedRoom(
                    id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                    buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                    capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr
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
    }.getOrNull()

    fun decode(raw: String?): CampusDataSnapshot? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val p = codec.decodeFromString(CachedSnapshotPayload.serializer(), raw)
            CampusDataSnapshot(
                currentTermLabel = p.currentTermLabel,
                timetable = p.timetable.map {
                    TimetableEntry(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        dayIndex = it.dayIndex, dayOfWeekEn = it.dayOfWeekEn, dayOfWeekAr = it.dayOfWeekAr,
                        startTime = it.startTime, endTime = it.endTime, room = it.room,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr,
                        typeEn = it.typeEn, typeAr = it.typeAr,
                        instructorEn = it.instructorEn, instructorAr = it.instructorAr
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
                        room = it.room, descriptionEn = "", descriptionAr = "",
                        isEnrolled = it.isEnrolled
                    )
                },
                conversations = p.conversations.map {
                    ChatConversation(
                        id = it.id, participantNameEn = it.participantNameEn,
                        participantNameAr = it.participantNameAr,
                        participantRole = runCatching { UserRole.valueOf(it.participantRole) }.getOrDefault(UserRole.STUDENT),
                        lastMessageEn = it.lastMessageEn, lastMessageAr = it.lastMessageAr,
                        timestamp = it.timestamp, unreadCount = it.unreadCount.coerceAtLeast(0),
                        isOnline = false, avatarInitials = it.avatarInitials,
                        isGroup = it.isGroup, participantId = it.participantId
                    )
                },
                chatMessages = p.chatMessages.map {
                    ChatMessage(
                        id = it.id, conversationId = it.conversationId,
                        senderId = it.senderId, senderNameEn = it.senderNameEn,
                        senderNameAr = it.senderNameAr, textEn = it.textEn,
                        textAr = it.textAr, timestamp = it.timestamp,
                        isFromMe = it.isFromMe, isRead = it.isRead,
                        replyToMessageId = it.replyToMessageId
                    )
                },
                notifications = p.notifications.map {
                    NotificationItem(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr, timestamp = it.timestamp,
                        category = it.category, isRead = it.isRead, actionRoute = it.actionRoute
                    )
                },
                announcements = p.announcements.map {
                    Announcement(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        bodyEn = it.bodyEn, bodyAr = it.bodyAr,
                        scope = runCatching { AnnouncementScope.valueOf(it.scope) }.getOrDefault(AnnouncementScope.UNIVERSITY),
                        authorEn = it.authorEn, authorAr = it.authorAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.ADMIN),
                        timestamp = it.timestamp, isPinned = it.isPinned
                    )
                },
                faculties = p.faculties.map {
                    FacultyItem(
                        id = it.id, code = it.code, nameEn = it.nameEn, nameAr = it.nameAr,
                        deanEn = "", deanAr = "", departmentsCount = 0, studentsCount = 0, activeCoursesCount = 0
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
                        semesterEn = it.semesterEn, semesterAr = it.semesterAr, updatedAt = it.updatedAt
                    )
                },
                exams = p.exams.map {
                    ExamItem(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        examTypeEn = it.examTypeEn, examTypeAr = it.examTypeAr,
                        date = it.date, time = it.time, durationMinutes = it.durationMinutes,
                        hall = it.hall, seatNumber = it.seatNumber,
                        buildingEn = it.buildingEn, buildingAr = it.buildingAr
                    )
                },
                attendanceRecords = p.attendanceRecords.map {
                    AttendanceRecord(
                        id = it.id, courseId = it.courseId, courseCode = it.courseCode,
                        courseNameEn = it.courseNameEn, courseNameAr = it.courseNameAr,
                        date = it.date,
                        status = runCatching { AttendanceStatus.valueOf(it.status) }.getOrDefault(AttendanceStatus.PRESENT),
                        attendedSessions = it.attendedSessions, totalSessions = it.totalSessions,
                        sessionTitleEn = it.sessionTitleEn, sessionTitleAr = it.sessionTitleAr
                    )
                },
                campusEvents = p.campusEvents.map {
                    CampusEvent(
                        id = it.id, titleEn = it.titleEn, titleAr = it.titleAr,
                        descriptionEn = it.descriptionEn, descriptionAr = it.descriptionAr,
                        date = it.date, time = it.time, locationEn = it.locationEn, locationAr = it.locationAr,
                        categoryEn = it.categoryEn, categoryAr = it.categoryAr,
                        organizerEn = it.organizerEn, organizerAr = it.organizerAr,
                        attendeesCount = it.attendeesCount, isRegistered = it.isRegistered
                    )
                },
                socialPosts = p.socialPosts.map {
                    SocialPost(
                        id = it.id, authorNameEn = it.authorNameEn, authorNameAr = it.authorNameAr,
                        authorRole = runCatching { UserRole.valueOf(it.authorRole) }.getOrDefault(UserRole.STUDENT),
                        authorAvatarInitials = it.authorAvatarInitials,
                        contentEn = it.contentEn, contentAr = it.contentAr, timestamp = it.timestamp,
                        likesCount = it.likesCount, commentsCount = it.commentsCount, isLiked = it.isLiked
                    )
                },
                roomsAndBuildings = p.roomsAndBuildings.map {
                    RoomBuildingInfo(
                        id = it.id, roomCode = it.roomCode, buildingEn = it.buildingEn,
                        buildingAr = it.buildingAr, floorEn = it.floorEn, floorAr = it.floorAr,
                        capacity = it.capacity, typeEn = it.typeEn, typeAr = it.typeAr,
                        facilitiesEn = emptyList(), facilitiesAr = emptyList(),
                        directionsEn = "", directionsAr = ""
                    )
                },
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
        }.getOrNull()
    }
}
