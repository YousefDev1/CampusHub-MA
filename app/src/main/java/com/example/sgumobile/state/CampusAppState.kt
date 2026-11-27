package com.example.sgumobile.state

import androidx.lifecycle.ViewModel
import com.example.sgumobile.data.CampusDataSnapshot
import com.example.sgumobile.data.CampusRepository
import com.example.sgumobile.model.*
import com.example.sgumobile.navigation.CampusRbac
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.navigation.homeRouteForRole
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

/**
 * Full reactive UI state for SGU across Modules A–P.
 */
data class CampusUiState(
    val isAuthenticated: Boolean = false,
    val hasCompletedOnboarding: Boolean = true,
    val currentUser: User = CampusRepository().demoUserForRole(UserRole.STUDENT),
    val currentRoute: CampusRoute = CampusRoute.Splash,
    val backStack: List<CampusRoute> = listOf(CampusRoute.Splash),
    val permissionDeniedRoute: CampusRoute? = null,
    val isDarkTheme: Boolean = false,
    val isArabic: Boolean = false,
    val simulationMode: UiSimulationMode = UiSimulationMode.NORMAL,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val privacySettings: PrivacySettings = PrivacySettings(),
    val data: CampusDataSnapshot = CampusDataSnapshot(),
    val pendingResetEmail: String = "",
    val lastBannerMessageEn: String? = null,
    val lastBannerMessageAr: String? = null
) {
    val unreadNotificationsCount: Int
        get() = data.notifications.count { !it.isRead }

    val unreadMessagesCount: Int
        get() = data.conversations.sumOf { it.unreadCount }

    /**
     * Students only see PUBLISHED grades; academic staff / TAs / Admin see all grades.
     */
    val visibleGradesForCurrentUser: List<GradeItem>
        get() = if (currentUser.role == UserRole.STUDENT) {
            data.grades.filter { it.status == GradeStatus.PUBLISHED }
        } else {
            data.grades
        }
}

/**
 * Single source of truth reactive state holder (ViewModel) for SGU.
 * Pure-JVM friendly (no Android Context required) so unit tests run directly on JUnit.
 */
class CampusAppState(
    private val repository: CampusRepository = CampusRepository()
) : ViewModel() {

    private val idCounter = AtomicInteger(3000)
    private fun nextId(prefix: String): String = "$prefix-${idCounter.incrementAndGet()}"

    private val _uiState = MutableStateFlow(
        CampusUiState(
            currentUser = repository.demoUserForRole(UserRole.STUDENT),
            data = repository.current()
        )
    )
    val uiState: StateFlow<CampusUiState> = _uiState.asStateFlow()

    // ========================================================================
    // RBAC & Navigation
    // ========================================================================

    fun canAccessRoute(role: UserRole, route: CampusRoute): Boolean =
        CampusRbac.canAccessRoute(role, route)

    fun navigateTo(route: CampusRoute): Boolean {
        val state = _uiState.value
        if (!CampusRbac.canAccessRoute(state.currentUser.role, route)) {
            _uiState.update {
                it.copy(
                    permissionDeniedRoute = route,
                    lastBannerMessageEn = "Access restricted for ${state.currentUser.role.displayNameEn}.",
                    lastBannerMessageAr = "الوصول مقيد لدور ${state.currentUser.role.displayNameAr}."
                )
            }
            return false
        }
        _uiState.update { current ->
            val updatedStack = if (current.currentRoute == route) {
                current.backStack
            } else {
                current.backStack + route
            }
            current.copy(
                currentRoute = route,
                backStack = updatedStack,
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun selectBottomTab(route: CampusRoute): Boolean {
        val state = _uiState.value
        if (!CampusRbac.canAccessRoute(state.currentUser.role, route)) {
            _uiState.update { it.copy(permissionDeniedRoute = route) }
            return false
        }
        _uiState.update {
            it.copy(
                currentRoute = route,
                backStack = listOf(route),
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun navigateBack(): Boolean {
        val stack = _uiState.value.backStack
        if (stack.size <= 1) return false
        val newStack = stack.dropLast(1)
        _uiState.update {
            it.copy(
                currentRoute = newStack.last(),
                backStack = newStack,
                permissionDeniedRoute = null
            )
        }
        return true
    }

    fun clearPermissionDenied() {
        _uiState.update { it.copy(permissionDeniedRoute = null) }
    }

    // ========================================================================
    // Theme, Locale & Simulation Mode
    // ========================================================================

    fun setDarkTheme(enabled: Boolean) {
        @Suppress("UNUSED_EXPRESSION")
        enabled
        _uiState.update { it.copy(isDarkTheme = false) }
    }

    fun toggleDarkTheme() {
        _uiState.update { it.copy(isDarkTheme = false) }
    }

    fun setArabic(isArabic: Boolean) {
        _uiState.update { it.copy(isArabic = isArabic) }
    }

    fun toggleLanguage() {
        _uiState.update { it.copy(isArabic = !it.isArabic) }
    }

    fun setSimulationMode(mode: UiSimulationMode) {
        _uiState.update { it.copy(simulationMode = mode) }
    }

    fun clearBannerMessage() {
        _uiState.update { it.copy(lastBannerMessageEn = null, lastBannerMessageAr = null) }
    }

    private fun setBanner(en: String, ar: String) {
        _uiState.update { it.copy(lastBannerMessageEn = en, lastBannerMessageAr = ar) }
    }

    // ========================================================================
    // Module A – Authentication & Role Switching
    // ========================================================================

    fun completeOnboarding() {
        _uiState.update {
            it.copy(
                hasCompletedOnboarding = true,
                currentRoute = CampusRoute.Welcome,
                backStack = listOf(CampusRoute.Welcome)
            )
        }
    }

    fun loginWithCredentials(identifier: String, password: String): Boolean {
        val matched = repository.authenticate(identifier, password) ?: return false
        val home = homeRouteForRole(matched.role)
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                hasCompletedOnboarding = true,
                currentUser = matched,
                currentRoute = home,
                backStack = listOf(home),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Welcome back, ${matched.nameEn}.",
                lastBannerMessageAr = "مرحباً بعودتك، ${matched.nameAr}."
            )
        }
        return true
    }

    fun loginAsRole(role: UserRole) {
        val user = repository.demoUserForRole(role)
        val home = homeRouteForRole(role)
        _uiState.update {
            it.copy(
                isAuthenticated = true,
                hasCompletedOnboarding = true,
                currentUser = user,
                currentRoute = home,
                backStack = listOf(home),
                permissionDeniedRoute = null,
                lastBannerMessageEn = "Signed in as ${user.nameEn} (${role.displayNameEn}).",
                lastBannerMessageAr = "تم تسجيل الدخول بحساب ${user.nameAr} (${role.displayNameAr})."
            )
        }
    }

    fun switchRole(role: UserRole) = loginAsRole(role)

    fun requestPasswordReset(email: String): Boolean {
        val trimmed = email.trim()
        if (!trimmed.contains("@")) return false
        _uiState.update {
            it.copy(
                pendingResetEmail = trimmed,
                currentRoute = CampusRoute.OtpVerification,
                backStack = it.backStack + CampusRoute.OtpVerification
            )
        }
        return true
    }

    fun verifyOtp(code: String): Boolean {
        if (code.trim().length < 4) return false
        _uiState.update {
            it.copy(
                currentRoute = CampusRoute.ResetPassword,
                backStack = it.backStack + CampusRoute.ResetPassword
            )
        }
        return true
    }

    fun resetPassword(newPassword: String): Boolean {
        if (newPassword.length < 6) return false
        _uiState.update {
            it.copy(
                currentRoute = CampusRoute.Login,
                backStack = listOf(CampusRoute.Welcome, CampusRoute.Login),
                lastBannerMessageEn = "Password updated. Sign in with your new credentials.",
                lastBannerMessageAr = "تم تحديث كلمة المرور. سجل الدخول ببياناتك الجديدة."
            )
        }
        return true
    }

    fun logout() {
        _uiState.update {
            it.copy(
                isAuthenticated = false,
                currentRoute = CampusRoute.Welcome,
                backStack = listOf(CampusRoute.Welcome),
                permissionDeniedRoute = null
            )
        }
    }

    // ========================================================================
    // Module C – Profile, Settings, Privacy & Active Sessions
    // ========================================================================

    fun updateProfile(
        nameEn: String,
        nameAr: String,
        phone: String,
        bioEn: String,
        bioAr: String
    ) {
        val current = _uiState.value.currentUser
        val updated = current.copy(
            nameEn = nameEn.ifBlank { current.nameEn },
            nameAr = nameAr.ifBlank { current.nameAr },
            phone = phone.ifBlank { current.phone },
            bioEn = bioEn,
            bioAr = bioAr
        )
        val snap = repository.update { data ->
            data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
        }
        _uiState.update {
            it.copy(
                currentUser = updated,
                data = snap,
                lastBannerMessageEn = "Profile saved.",
                lastBannerMessageAr = "تم حفظ الملف الشخصي."
            )
        }
    }

    fun updateNotificationPreferences(preferences: NotificationPreferences) {
        _uiState.update {
            it.copy(
                notificationPreferences = preferences,
                lastBannerMessageEn = "Notification preferences updated.",
                lastBannerMessageAr = "تم تحديث تفضيلات الإشعارات."
            )
        }
    }

    fun updatePrivacySettings(settings: PrivacySettings) {
        _uiState.update {
            it.copy(
                privacySettings = settings,
                lastBannerMessageEn = "Privacy settings saved.",
                lastBannerMessageAr = "تم حفظ إعدادات الخصوصية."
            )
        }
    }

    fun toggleTwoFactor() {
        val updated = _uiState.value.currentUser.copy(
            twoFactorEnabled = !_uiState.value.currentUser.twoFactorEnabled
        )
        val snap = repository.update { data ->
            data.copy(users = data.users.map { if (it.id == updated.id) updated else it })
        }
        _uiState.update {
            it.copy(
                currentUser = updated,
                data = snap,
                lastBannerMessageEn = if (updated.twoFactorEnabled) "Two-factor verification enabled." else "Two-factor verification turned off.",
                lastBannerMessageAr = if (updated.twoFactorEnabled) "تم تفعيل التحقق بخطوتين." else "تم إيقاف التحقق بخطوتين."
            )
        }
    }

    fun revokeSession(sessionId: String) {
        val snap = repository.update { data ->
            data.copy(activeSessions = data.activeSessions.filterNot { it.id == sessionId && !it.isCurrent })
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Session signed out.",
                lastBannerMessageAr = "تم إنهاء الجلسة."
            )
        }
    }

    fun revokeAllOtherSessions() {
        val snap = repository.update { data ->
            data.copy(activeSessions = data.activeSessions.filter { it.isCurrent })
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Signed out of all other devices.",
                lastBannerMessageAr = "تم تسجيل الخروج من جميع الأجهزة الأخرى."
            )
        }
    }

    // ========================================================================
    // Module D – Courses, Materials, Assignments & Attendance
    // ========================================================================

    fun enrollInCourse(courseId: String) {
        val user = _uiState.value.currentUser
        val snap = repository.update { data ->
            val target = data.courses.firstOrNull { it.id == courseId } ?: return@update data
            if (target.isEnrolled || target.enrolledCount >= target.capacity) return@update data
            val updatedCourses = data.courses.map {
                if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
            }
            val newRecord = EnrollmentRecord(
                id = nextId("enr"),
                courseId = target.id,
                courseCode = target.code,
                courseNameEn = target.nameEn,
                courseNameAr = target.nameAr,
                studentId = user.universityId,
                studentNameEn = user.nameEn,
                studentNameAr = user.nameAr,
                semesterEn = target.semesterEn,
                semesterAr = target.semesterAr,
                credits = target.credits,
                statusEn = "Enrolled",
                statusAr = "مسجل",
                enrolledAt = "Nov 26, 2026"
            )
            data.copy(courses = updatedCourses, enrollmentRecords = listOf(newRecord) + data.enrollmentRecords)
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Course added to your schedule.",
                lastBannerMessageAr = "تم تسجيل المقرر في جدولك."
            )
        }
    }

    fun dropCourse(courseId: String) {
        val user = _uiState.value.currentUser
        val snap = repository.update { data ->
            val updatedCourses = data.courses.map {
                if (it.id == courseId && it.isEnrolled) {
                    it.copy(isEnrolled = false, enrolledCount = (it.enrolledCount - 1).coerceAtLeast(0))
                } else it
            }
            val updatedRecords = data.enrollmentRecords.filterNot {
                it.courseId == courseId && it.studentId == user.universityId
            }
            data.copy(courses = updatedCourses, enrollmentRecords = updatedRecords)
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Course dropped.",
                lastBannerMessageAr = "تم حذف المقرر."
            )
        }
    }

    fun toggleMaterialDownloaded(materialId: String) {
        val snap = repository.update { data ->
            data.copy(
                courseMaterials = data.courseMaterials.map {
                    if (it.id == materialId) it.copy(isDownloaded = !it.isDownloaded) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun submitAssignment(assignmentId: String, note: String, attachmentName: String? = null) {
        val snap = repository.update { data ->
            data.copy(
                assignments = data.assignments.map {
                    if (it.id == assignmentId) {
                        it.copy(
                            status = AssignmentStatus.SUBMITTED,
                            submissionNote = note.ifBlank { "Submitted via SGU mobile." },
                            attachmentName = attachmentName ?: it.attachmentName ?: "submission_${assignmentId}.pdf",
                            submittedAt = "Just now"
                        )
                    } else it
                }
            )
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Assignment submitted.",
                lastBannerMessageAr = "تم تسليم الواجب بنجاح."
            )
        }
    }

    fun gradeAssignment(
        assignmentId: String,
        score: Int,
        feedbackEn: String,
        feedbackAr: String
    ): Boolean {
        if (!_uiState.value.currentUser.role.canManageGrades) return false
        val snap = repository.update { data ->
            data.copy(
                assignments = data.assignments.map {
                    if (it.id == assignmentId) {
                        it.copy(
                            status = AssignmentStatus.GRADED,
                            submittedScore = score.coerceIn(0, it.maxScore),
                            feedbackEn = feedbackEn,
                            feedbackAr = feedbackAr
                        )
                    } else it
                }
            )
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Assignment grade recorded.",
                lastBannerMessageAr = "تم رصد درجة الواجب."
            )
        }
        return true
    }

    fun markStudentAttendance(
        courseId: String,
        studentId: String,
        status: AttendanceStatus
    ): Boolean {
        if (!_uiState.value.currentUser.role.canManageGrades) return false
        val snap = repository.update { data ->
            val updatedRoster = data.courseStudents.map { student ->
                if (student.id == studentId || student.universityId == studentId) {
                    val delta = when (status) {
                        AttendanceStatus.PRESENT -> 1
                        AttendanceStatus.ABSENT -> -2
                        AttendanceStatus.LATE -> 0
                        AttendanceStatus.EXCUSED -> 0
                    }
                    student.copy(
                        attendanceStatus = status,
                        attendanceRate = (student.attendanceRate + delta).coerceIn(0, 100)
                    )
                } else student
            }
            data.copy(courseStudents = updatedRoster)
        }
        _uiState.update { it.copy(data = snap) }
        return true
    }

    fun saveAttendanceSession(
        courseId: String,
        sessionTitleEn: String,
        sessionTitleAr: String
    ): Boolean {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) return false
        val course = repository.current().courses.firstOrNull { it.id == courseId } ?: return false
        val snap = repository.update { data ->
            val studentRow = data.courseStudents.firstOrNull { it.universityId == "20230418" }
            val existing = data.attendanceRecords.firstOrNull { it.courseId == courseId }
            val newRecord = AttendanceRecord(
                id = nextId("att"),
                courseId = course.id,
                courseCode = course.code,
                courseNameEn = course.nameEn,
                courseNameAr = course.nameAr,
                date = "Nov 26, 2026",
                status = studentRow?.attendanceStatus ?: AttendanceStatus.PRESENT,
                attendedSessions = (existing?.attendedSessions ?: 10) + if (studentRow?.attendanceStatus == AttendanceStatus.ABSENT) 0 else 1,
                totalSessions = (existing?.totalSessions ?: 11) + 1,
                sessionTitleEn = sessionTitleEn.ifBlank { "Lab Session" },
                sessionTitleAr = sessionTitleAr.ifBlank { "جلسة معمل" }
            )
            data.copy(attendanceRecords = listOf(newRecord) + data.attendanceRecords)
        }
        _uiState.update { it.copy(data = snap) }
        logAudit(
            actionEn = "Saved attendance for ${course.code}",
            actionAr = "حفظ الحضور لمقرر ${course.code}",
            targetEn = sessionTitleEn.ifBlank { course.code },
            targetAr = sessionTitleAr.ifBlank { course.code }
        )
        setBanner("Attendance saved for ${course.code}.", "تم حفظ الحضور لمقرر ${course.code}.")
        return true
    }

    // ========================================================================
    // Module E – Grades Workflow (Draft -> Submitted -> Approved -> Published)
    // ========================================================================

    fun updateStudentGrade(
        gradeRowId: String,
        midtermScore: Double,
        courseworkScore: Double,
        finalScore: Double
    ): Boolean {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) return false
        val target = repository.current().studentGradeRows.firstOrNull { it.id == gradeRowId } ?: return false
        if (target.status == GradeStatus.PUBLISHED && actor.role != UserRole.ADMIN) return false

        val total = (midtermScore + courseworkScore + finalScore).coerceIn(0.0, target.maxScore)
        val letter = CampusRepository.scoreToLetterGrade((total / target.maxScore) * 100.0)
        val snap = repository.update { data ->
            data.copy(
                studentGradeRows = data.studentGradeRows.map { row ->
                    if (row.id == gradeRowId) {
                        row.copy(
                            midtermScore = midtermScore,
                            courseworkScore = courseworkScore,
                            finalScore = finalScore,
                            totalScore = total,
                            letterGrade = letter,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = "Just now"
                        )
                    } else row
                }
            )
        }
        _uiState.update {
            it.copy(
                data = snap,
                lastBannerMessageEn = "Saved draft grade ($letter) for ${target.studentNameEn}.",
                lastBannerMessageAr = "تم حفظ مسودة الدرجة ($letter) للطالب ${target.studentNameAr}."
            )
        }
        return true
    }

    fun submitGradeForApproval(gradeRowId: String): Boolean {
        val actor = _uiState.value.currentUser
        val target = repository.current().studentGradeRows.firstOrNull { it.id == gradeRowId } ?: return false
        if (!CampusRepository.canTransitionGradeStatus(actor.role, target.status, GradeStatus.SUBMITTED)) {
            return false
        }
        val snap = repository.update { data ->
            data.copy(
                studentGradeRows = data.studentGradeRows.map {
                    if (it.id == gradeRowId) {
                        it.copy(
                            status = GradeStatus.SUBMITTED,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = "Just now"
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit(
            actionEn = "Submitted grade for ${target.courseCode}",
            actionAr = "إرسال درجة مقرر ${target.courseCode} للاعتماد",
            targetEn = "${target.studentNameEn} (${target.letterGrade})",
            targetAr = "${target.studentNameAr} (${target.letterGrade})"
        )
        setBanner("Grade submitted for Department Head approval.", "تم إرسال الدرجة لاعتماد رئيس القسم.")
        return true
    }

    fun submitCourseGradesBatch(courseId: String): Int {
        val actor = _uiState.value.currentUser
        if (!actor.role.canManageGrades) return 0
        var count = 0
        val snap = repository.update { data ->
            data.copy(
                studentGradeRows = data.studentGradeRows.map { row ->
                    if (row.courseId == courseId && row.status == GradeStatus.DRAFT) {
                        count++
                        row.copy(
                            status = GradeStatus.SUBMITTED,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = "Just now"
                        )
                    } else row
                }
            )
        }
        if (count > 0) {
            _uiState.update { it.copy(data = snap) }
            logAudit("Submitted $count draft grades", "إرسال $count درجات للاعتماد", courseId, courseId)
            setBanner("Submitted $count grades for approval.", "تم إرسال $count درجات للاعتماد.")
        }
        return count
    }

    fun approveGrade(gradeRowId: String): Boolean {
        val actor = _uiState.value.currentUser
        val target = repository.current().studentGradeRows.firstOrNull { it.id == gradeRowId } ?: return false
        if (!CampusRepository.canTransitionGradeStatus(actor.role, target.status, GradeStatus.APPROVED)) {
            return false
        }
        val snap = repository.update { data ->
            data.copy(
                studentGradeRows = data.studentGradeRows.map {
                    if (it.id == gradeRowId) {
                        it.copy(
                            status = GradeStatus.APPROVED,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = "Just now"
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit(
            actionEn = "Approved grade for ${target.courseCode}",
            actionAr = "اعتماد درجة مقرر ${target.courseCode}",
            targetEn = "${target.studentNameEn} (${target.letterGrade})",
            targetAr = "${target.studentNameAr} (${target.letterGrade})"
        )
        setBanner("Grade approved and queued for publishing.", "تم اعتماد الدرجة وجاهزة للنشر.")
        return true
    }

    fun rejectGradeToDraft(gradeRowId: String, reasonEn: String, reasonAr: String): Boolean {
        val actor = _uiState.value.currentUser
        val target = repository.current().studentGradeRows.firstOrNull { it.id == gradeRowId } ?: return false
        if (!CampusRepository.canTransitionGradeStatus(actor.role, target.status, GradeStatus.DRAFT)) {
            return false
        }
        val snap = repository.update { data ->
            data.copy(
                studentGradeRows = data.studentGradeRows.map {
                    if (it.id == gradeRowId) {
                        it.copy(
                            status = GradeStatus.DRAFT,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = "Just now"
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit(
            actionEn = "Returned ${target.courseCode} grade to Draft: $reasonEn",
            actionAr = "إعادة درجة ${target.courseCode} إلى مسودة: $reasonAr",
            targetEn = target.studentNameEn,
            targetAr = target.studentNameAr,
            severity = "WARN"
        )
        setBanner("Grade returned to Draft.", "تمت إعادة الدرجة إلى مسودة.")
        return true
    }

    fun publishGrade(gradeRowId: String): Boolean {
        val actor = _uiState.value.currentUser
        val target = repository.current().studentGradeRows.firstOrNull { it.id == gradeRowId } ?: return false
        if (!CampusRepository.canTransitionGradeStatus(actor.role, target.status, GradeStatus.PUBLISHED)) {
            return false
        }
        val course = repository.current().courses.firstOrNull { it.id == target.courseId }
        val snap = repository.update { data ->
            val updatedRows = data.studentGradeRows.map {
                if (it.id == gradeRowId) {
                    it.copy(
                        status = GradeStatus.PUBLISHED,
                        lastModifiedByEn = actor.nameEn,
                        lastModifiedByAr = actor.nameAr,
                        updatedAt = "Just now"
                    )
                } else it
            }
            val publishedGrade = GradeItem(
                id = nextId("g"),
                courseId = target.courseId,
                courseCode = target.courseCode,
                courseNameEn = course?.nameEn ?: target.courseCode,
                courseNameAr = course?.nameAr ?: target.courseCode,
                assessmentNameEn = target.assessmentNameEn,
                assessmentNameAr = target.assessmentNameAr,
                score = target.totalScore,
                maxScore = target.maxScore,
                weightPercentage = 100,
                letterGrade = target.letterGrade,
                status = GradeStatus.PUBLISHED,
                semesterEn = "Fall 2026",
                semesterAr = "خريف ٢٠٢٦",
                updatedAt = "Just now",
                studentId = target.studentId,
                studentNameEn = target.studentNameEn,
                studentNameAr = target.studentNameAr,
                approvedByEn = actor.nameEn,
                approvedByAr = actor.nameAr
            )
            val newNotif = NotificationItem(
                id = nextId("n"),
                titleEn = "Grade Published: ${target.courseCode}",
                titleAr = "تم نشر درجة مقرر ${target.courseCode}",
                bodyEn = "${target.assessmentNameEn}: ${target.totalScore}/${target.maxScore} (${target.letterGrade}).",
                bodyAr = "${target.assessmentNameAr}: ${target.totalScore}/${target.maxScore} (${target.letterGrade}).",
                timestamp = "Just now",
                category = "Academic",
                categoryAr = "أكاديمي",
                isRead = false,
                actionRoute = "grades"
            )
            data.copy(
                studentGradeRows = updatedRows,
                grades = listOf(publishedGrade) + data.grades,
                notifications = listOf(newNotif) + data.notifications
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit(
            actionEn = "Published grade for ${target.courseCode}",
            actionAr = "نشر درجة مقرر ${target.courseCode}",
            targetEn = "${target.studentNameEn} (${target.letterGrade})",
            targetAr = "${target.studentNameAr} (${target.letterGrade})"
        )
        setBanner("Grade published to student record.", "تم نشر الدرجة في سجل الطالب.")
        return true
    }

    fun publishCourseGradesBatch(courseId: String): Int {
        val actor = _uiState.value.currentUser
        if (!actor.role.canPublishGrades) return 0
        val approvedIds = repository.current().studentGradeRows
            .filter { it.courseId == courseId && it.status == GradeStatus.APPROVED }
            .map { it.id }
        var published = 0
        approvedIds.forEach { if (publishGrade(it)) published++ }
        return published
    }

    // ========================================================================
    // Module F – Exams & Notifications
    // ========================================================================

    fun toggleExamReminder(examId: String) {
        val snap = repository.update { data ->
            data.copy(
                exams = data.exams.map {
                    if (it.id == examId) it.copy(reminderEnabled = !it.reminderEnabled) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun markExamNotificationRead(notificationId: String) {
        val snap = repository.update { data ->
            data.copy(
                examNotifications = data.examNotifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module G – Announcements (Create, Edit, Pin, Delete)
    // ========================================================================

    fun createAnnouncement(
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        courseCode: String? = null,
        isPinned: Boolean = false
    ): Boolean {
        val actor = _uiState.value.currentUser
        if (!actor.role.canPostOfficialAnnouncements) return false
        val item = Announcement(
            id = nextId("ann"),
            titleEn = titleEn.trim(),
            titleAr = titleAr.ifBlank { titleEn.trim() },
            bodyEn = bodyEn.trim(),
            bodyAr = bodyAr.ifBlank { bodyEn.trim() },
            scope = scope,
            authorEn = actor.nameEn,
            authorAr = actor.nameAr,
            authorRole = actor.role,
            timestamp = "Just now",
            isPinned = isPinned,
            courseCode = courseCode?.takeIf { it.isNotBlank() },
            facultyEn = if (scope == AnnouncementScope.FACULTY) actor.facultyEn else null,
            facultyAr = if (scope == AnnouncementScope.FACULTY) actor.facultyAr else null,
            departmentEn = if (scope == AnnouncementScope.DEPARTMENT) actor.departmentEn else null,
            departmentAr = if (scope == AnnouncementScope.DEPARTMENT) actor.departmentAr else null
        )
        val snap = repository.update { data ->
            data.copy(announcements = listOf(item) + data.announcements)
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Published announcement: ${item.titleEn}", "نشر إعلان: ${item.titleAr}", scope.labelEn, scope.labelAr)
        setBanner("Announcement published.", "تم نشر الإعلان.")
        return true
    }

    fun editAnnouncement(
        announcementId: String,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        isPinned: Boolean
    ): Boolean {
        if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return false
        val snap = repository.update { data ->
            data.copy(
                announcements = data.announcements.map {
                    if (it.id == announcementId) {
                        it.copy(
                            titleEn = titleEn.trim(),
                            titleAr = titleAr.ifBlank { titleEn.trim() },
                            bodyEn = bodyEn.trim(),
                            bodyAr = bodyAr.ifBlank { bodyEn.trim() },
                            scope = scope,
                            isPinned = isPinned
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Announcement updated.", "تم تحديث الإعلان.")
        return true
    }

    fun togglePinAnnouncement(announcementId: String): Boolean {
        if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return false
        val snap = repository.update { data ->
            data.copy(
                announcements = data.announcements.map {
                    if (it.id == announcementId) it.copy(isPinned = !it.isPinned) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        return true
    }

    fun deleteAnnouncement(announcementId: String): Boolean {
        if (!_uiState.value.currentUser.role.canPostOfficialAnnouncements) return false
        val snap = repository.update { data ->
            data.copy(announcements = data.announcements.filterNot { it.id == announcementId })
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Announcement deleted.", "تم حذف الإعلان.")
        return true
    }

    fun markAnnouncementRead(announcementId: String) {
        val snap = repository.update { data ->
            data.copy(
                announcements = data.announcements.map {
                    if (it.id == announcementId) it.copy(isRead = true) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module H – Campus Events (RSVP, Check-In, Feedback)
    // ========================================================================

    fun toggleEventRsvp(eventId: String) {
        var nowRegistered = false
        val snap = repository.update { data ->
            data.copy(
                campusEvents = data.campusEvents.map { ev ->
                    if (ev.id == eventId) {
                        nowRegistered = !ev.isRegistered
                        ev.copy(
                            isRegistered = nowRegistered,
                            attendeesCount = if (nowRegistered) ev.attendeesCount + 1 else (ev.attendeesCount - 1).coerceAtLeast(0)
                        )
                    } else ev
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner(
            if (nowRegistered) "RSVP confirmed. Digital pass ready." else "Registration cancelled.",
            if (nowRegistered) "تم تأكيد التسجيل والتذكرة الرقمية جاهزة." else "تم إلغاء التسجيل."
        )
    }

    fun checkInEvent(eventId: String) {
        val snap = repository.update { data ->
            data.copy(
                campusEvents = data.campusEvents.map {
                    if (it.id == eventId) it.copy(isRegistered = true, isCheckedIn = true) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Checked in to event.", "تم تسجيل الحضور للفعالية.")
    }

    fun submitEventFeedback(
        eventId: String,
        rating: Int,
        commentEn: String,
        commentAr: String
    ) {
        val user = _uiState.value.currentUser
        val feedback = EventFeedback(
            id = nextId("efb"),
            eventId = eventId,
            authorNameEn = user.nameEn,
            authorNameAr = user.nameAr,
            rating = rating.coerceIn(1, 5),
            commentEn = commentEn.trim(),
            commentAr = commentAr.ifBlank { commentEn.trim() },
            timestamp = "Just now"
        )
        val snap = repository.update { data ->
            data.copy(eventFeedbacks = listOf(feedback) + data.eventFeedbacks)
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Thank you for your event feedback.", "شكراً لمشاركة تقييمك للفعالية.")
    }

    // ========================================================================
    // Module I – Chat Messaging (Send, Reply, React, New Conversation)
    // ========================================================================

    fun sendMessage(
        conversationId: String,
        text: String,
        replyToMessageId: String? = null,
        attachment: ChatAttachment? = null
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && attachment == null) return
        val user = _uiState.value.currentUser
        val replied = replyToMessageId?.let { id ->
            repository.current().chatMessages.firstOrNull { it.id == id }
        }
        val msgText = trimmed.ifEmpty { attachment?.fileName ?: "" }
        val newMsg = ChatMessage(
            id = nextId("m"),
            conversationId = conversationId,
            senderId = user.id,
            senderNameEn = user.nameEn,
            senderNameAr = user.nameAr,
            textEn = msgText,
            textAr = msgText,
            timestamp = "Just now",
            isFromMe = true,
            isRead = true,
            replyToMessageId = replyToMessageId,
            replyPreviewEn = replied?.textEn?.take(60),
            replyPreviewAr = replied?.textAr?.take(60),
            attachment = attachment
        )
        val snap = repository.update { data ->
            val updatedConversations = data.conversations.map { conv ->
                if (conv.id == conversationId) {
                    conv.copy(
                        lastMessageEn = msgText,
                        lastMessageAr = msgText,
                        timestamp = "Just now",
                        unreadCount = 0
                    )
                } else conv
            }
            val updatedMedia = if (attachment != null) {
                listOf(
                    SharedMediaItem(
                        id = nextId("sm"),
                        conversationId = conversationId,
                        titleEn = attachment.fileName,
                        titleAr = attachment.fileName,
                        fileName = attachment.fileName,
                        fileType = attachment.fileType,
                        fileSize = attachment.fileSize,
                        senderNameEn = user.nameEn,
                        senderNameAr = user.nameAr,
                        timestamp = "Just now"
                    )
                ) + data.sharedMediaItems
            } else data.sharedMediaItems

            data.copy(
                conversations = updatedConversations,
                chatMessages = data.chatMessages + newMsg,
                sharedMediaItems = updatedMedia
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun toggleMessageReaction(messageId: String, emoji: String) {
        val snap = repository.update { data ->
            data.copy(
                chatMessages = data.chatMessages.map { msg ->
                    if (msg.id == messageId) {
                        val updated = if (emoji in msg.reactions) msg.reactions - emoji else msg.reactions + emoji
                        msg.copy(reactions = updated)
                    } else msg
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun markConversationRead(conversationId: String) {
        val snap = repository.update { data ->
            data.copy(
                conversations = data.conversations.map {
                    if (it.id == conversationId) it.copy(unreadCount = 0) else it
                },
                chatMessages = data.chatMessages.map {
                    if (it.conversationId == conversationId) it.copy(isRead = true) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun startNewConversation(targetUserId: String, initialMessage: String): String {
        val existing = repository.current().conversations.firstOrNull { it.participantId == targetUserId }
        if (existing != null) {
            if (initialMessage.isNotBlank()) sendMessage(existing.id, initialMessage)
            return existing.id
        }
        val target = repository.current().users.firstOrNull { it.id == targetUserId }
            ?: repository.demoUserForRole(UserRole.TEACHING_ASSISTANT)
        val convId = nextId("conv")
        val conv = ChatConversation(
            id = convId,
            participantNameEn = target.nameEn,
            participantNameAr = target.nameAr,
            participantRole = target.role,
            lastMessageEn = initialMessage.ifBlank { "Conversation started" },
            lastMessageAr = initialMessage.ifBlank { "بدأت المحادثة" },
            timestamp = "Just now",
            unreadCount = 0,
            isOnline = true,
            avatarInitials = target.avatarInitials,
            participantId = target.id
        )
        val snap = repository.update { data ->
            data.copy(conversations = listOf(conv) + data.conversations)
        }
        _uiState.update { it.copy(data = snap) }
        if (initialMessage.isNotBlank()) sendMessage(convId, initialMessage)
        return convId
    }

    // ========================================================================
    // Module J – University Services & Administrative Requests
    // ========================================================================

    fun submitServiceRequest(
        serviceId: String? = null,
        titleEn: String,
        titleAr: String,
        typeEn: String,
        typeAr: String,
        descriptionEn: String,
        descriptionAr: String,
        attachments: List<String> = emptyList()
    ): AdminRequest {
        val user = _uiState.value.currentUser
        val service = serviceId?.let { id -> repository.current().universityServices.firstOrNull { it.id == id } }
        val reqId = "REQ-${idCounter.incrementAndGet()}"
        val request = AdminRequest(
            id = reqId,
            titleEn = titleEn.ifBlank { service?.nameEn ?: "University Service Request" },
            titleAr = titleAr.ifBlank { service?.nameAr ?: "طلب خدمة جامعية" },
            typeEn = typeEn.ifBlank { service?.categoryEn ?: "Student Services" },
            typeAr = typeAr.ifBlank { service?.categoryAr ?: "خدمات الطلاب" },
            requesterNameEn = user.nameEn,
            requesterNameAr = user.nameAr,
            requesterId = user.universityId,
            status = RequestStatus.PENDING,
            createdAt = "Just now",
            updatedAt = "Just now",
            descriptionEn = descriptionEn.trim(),
            descriptionAr = descriptionAr.ifBlank { descriptionEn.trim() },
            assignedOfficeEn = service?.officeEn ?: "Student Affairs Directorate",
            assignedOfficeAr = service?.officeAr ?: "إدارة شؤون الطلاب",
            attachments = attachments,
            timeline = listOf(
                TimelineStep(
                    id = nextId("ts"),
                    titleEn = "Request Submitted",
                    titleAr = "تم تقديم الطلب",
                    actorEn = user.nameEn,
                    actorAr = user.nameAr,
                    timestamp = "Just now",
                    isCompleted = true,
                    isCurrent = true
                )
            )
        )
        val snap = repository.update { data ->
            data.copy(adminRequests = listOf(request) + data.adminRequests)
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Request $reqId submitted.", "تم تقديم الطلب رقم $reqId.")
        return request
    }

    fun updateRequestStatus(
        requestId: String,
        newStatus: RequestStatus,
        noteEn: String? = null,
        noteAr: String? = null
    ): Boolean {
        val actor = _uiState.value.currentUser
        if (!actor.role.isStaff && actor.role != UserRole.ADMIN) return false
        val step = TimelineStep(
            id = nextId("ts"),
            titleEn = "Status updated to ${newStatus.labelEn}",
            titleAr = "تم تحديث الحالة إلى ${newStatus.labelAr}",
            actorEn = actor.nameEn,
            actorAr = actor.nameAr,
            timestamp = "Just now",
            isCompleted = newStatus == RequestStatus.APPROVED || newStatus == RequestStatus.COMPLETED,
            isCurrent = true,
            noteEn = noteEn,
            noteAr = noteAr ?: noteEn
        )
        val snap = repository.update { data ->
            val updatedRequests = data.adminRequests.map { req ->
                if (req.id == requestId) {
                    req.copy(
                        status = newStatus,
                        updatedAt = "Just now",
                        staffNoteEn = noteEn ?: req.staffNoteEn,
                        staffNoteAr = noteAr ?: noteEn ?: req.staffNoteAr,
                        timeline = req.timeline.map { it.copy(isCurrent = false) } + step
                    )
                } else req
            }
            val notif = NotificationItem(
                id = nextId("n"),
                titleEn = "Request $requestId: ${newStatus.labelEn}",
                titleAr = "الطلب $requestId: ${newStatus.labelAr}",
                bodyEn = noteEn ?: "Updated by ${actor.nameEn}.",
                bodyAr = noteAr ?: noteEn ?: "تم التحديث بواسطة ${actor.nameAr}.",
                timestamp = "Just now",
                category = "Services",
                categoryAr = "الخدمات",
                isRead = false,
                actionRoute = "requests"
            )
            data.copy(
                adminRequests = updatedRequests,
                notifications = listOf(notif) + data.notifications
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Updated request $requestId to ${newStatus.labelEn}", "تحديث الطلب $requestId إلى ${newStatus.labelAr}", requestId, requestId)
        setBanner("Request $requestId marked as ${newStatus.labelEn}.", "تم تحديث الطلب $requestId إلى ${newStatus.labelAr}.")
        return true
    }

    fun provideRequestedInfo(
        requestId: String,
        responseEn: String,
        responseAr: String,
        attachmentName: String? = null
    ) {
        val user = _uiState.value.currentUser
        val step = TimelineStep(
            id = nextId("ts"),
            titleEn = "Additional information provided",
            titleAr = "تم إرسال البيانات المطلوبة",
            actorEn = user.nameEn,
            actorAr = user.nameAr,
            timestamp = "Just now",
            isCompleted = true,
            isCurrent = true,
            noteEn = responseEn,
            noteAr = responseAr.ifBlank { responseEn }
        )
        val snap = repository.update { data ->
            data.copy(
                adminRequests = data.adminRequests.map { req ->
                    if (req.id == requestId) {
                        req.copy(
                            status = RequestStatus.IN_REVIEW,
                            updatedAt = "Just now",
                            attachments = if (attachmentName != null) req.attachments + attachmentName else req.attachments,
                            timeline = req.timeline.map { it.copy(isCurrent = false) } + step
                        )
                    } else req
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Information sent to reviewer.", "تم إرسال البيانات للمراجع.")
    }

    // ========================================================================
    // Module K – Complaints & Campus IT Support
    // ========================================================================

    fun submitComplaint(
        subjectEn: String,
        subjectAr: String,
        categoryEn: String,
        categoryAr: String,
        descriptionEn: String,
        descriptionAr: String,
        targetDepartmentEn: String,
        targetDepartmentAr: String,
        isAnonymous: Boolean
    ): ComplaintItem {
        val item = ComplaintItem(
            id = "CMP-${idCounter.incrementAndGet()}",
            subjectEn = subjectEn.trim(),
            subjectAr = subjectAr.ifBlank { subjectEn.trim() },
            categoryEn = categoryEn,
            categoryAr = categoryAr.ifBlank { categoryEn },
            descriptionEn = descriptionEn.trim(),
            descriptionAr = descriptionAr.ifBlank { descriptionEn.trim() },
            isAnonymous = isAnonymous,
            status = RequestStatus.PENDING,
            submittedAt = "Just now",
            updatedAt = "Just now",
            targetDepartmentEn = targetDepartmentEn,
            targetDepartmentAr = targetDepartmentAr.ifBlank { targetDepartmentEn }
        )
        val snap = repository.update { data ->
            data.copy(complaints = listOf(item) + data.complaints)
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Complaint ${item.id} recorded.", "تم تسجيل الشكوى رقم ${item.id}.")
        return item
    }

    fun updateComplaintStatus(
        complaintId: String,
        status: RequestStatus,
        resolutionNoteEn: String?,
        resolutionNoteAr: String?
    ): Boolean {
        val actor = _uiState.value.currentUser
        if (!actor.role.isStaff && actor.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(
                complaints = data.complaints.map {
                    if (it.id == complaintId) {
                        it.copy(
                            status = status,
                            updatedAt = "Just now",
                            resolutionNoteEn = resolutionNoteEn,
                            resolutionNoteAr = resolutionNoteAr ?: resolutionNoteEn
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        return true
    }

    fun createSupportTicket(
        subjectEn: String,
        subjectAr: String,
        categoryEn: String,
        categoryAr: String,
        descriptionEn: String,
        descriptionAr: String,
        priority: TicketPriority
    ): SupportTicket {
        val user = _uiState.value.currentUser
        val tktId = "TKT-${idCounter.incrementAndGet()}"
        val ticket = SupportTicket(
            id = tktId,
            subjectEn = subjectEn.trim(),
            subjectAr = subjectAr.ifBlank { subjectEn.trim() },
            categoryEn = categoryEn,
            categoryAr = categoryAr.ifBlank { categoryEn },
            descriptionEn = descriptionEn.trim(),
            descriptionAr = descriptionAr.ifBlank { descriptionEn.trim() },
            status = TicketStatus.OPEN,
            priority = priority,
            createdAt = "Just now",
            updatedAt = "Just now",
            assignedToEn = "Omar Farouk",
            assignedToAr = "عمر فاروق",
            requesterNameEn = user.nameEn,
            requesterNameAr = user.nameAr,
            messages = listOf(
                SupportMessage(
                    id = nextId("smg"),
                    ticketId = tktId,
                    senderNameEn = user.nameEn,
                    senderNameAr = user.nameAr,
                    isStaff = false,
                    bodyEn = descriptionEn.trim(),
                    bodyAr = descriptionAr.ifBlank { descriptionEn.trim() },
                    timestamp = "Just now"
                )
            )
        )
        val snap = repository.update { data ->
            data.copy(supportTickets = listOf(ticket) + data.supportTickets)
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Support ticket $tktId opened.", "تم فتح تذكرة الدعم رقم $tktId.")
        return ticket
    }

    fun replyToSupportTicket(ticketId: String, messageText: String) {
        val trimmed = messageText.trim()
        if (trimmed.isEmpty()) return
        val user = _uiState.value.currentUser
        val msg = SupportMessage(
            id = nextId("smg"),
            ticketId = ticketId,
            senderNameEn = user.nameEn,
            senderNameAr = user.nameAr,
            isStaff = user.role == UserRole.STAFF_SUPPORT || user.role == UserRole.ADMIN,
            bodyEn = trimmed,
            bodyAr = trimmed,
            timestamp = "Just now"
        )
        val snap = repository.update { data ->
            data.copy(
                supportTickets = data.supportTickets.map { tkt ->
                    if (tkt.id == ticketId) {
                        tkt.copy(
                            status = if (tkt.status == TicketStatus.OPEN && msg.isStaff) TicketStatus.IN_PROGRESS else tkt.status,
                            updatedAt = "Just now",
                            messages = tkt.messages + msg
                        )
                    } else tkt
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun updateTicketStatus(ticketId: String, status: TicketStatus) {
        val snap = repository.update { data ->
            data.copy(
                supportTickets = data.supportTickets.map {
                    if (it.id == ticketId) it.copy(status = status, updatedAt = "Just now") else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Ticket $ticketId updated to ${status.labelEn}.", "تم تحديث التذكرة $ticketId إلى ${status.labelAr}.")
    }

    fun rateSupportTicket(ticketId: String, rating: Int, feedbackEn: String, feedbackAr: String) {
        val snap = repository.update { data ->
            data.copy(
                supportTickets = data.supportTickets.map {
                    if (it.id == ticketId) {
                        it.copy(
                            rating = rating.coerceIn(1, 5),
                            ratingFeedbackEn = feedbackEn,
                            ratingFeedbackAr = feedbackAr.ifBlank { feedbackEn }
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Support rating saved.", "تم حفظ تقييم الدعم الفني.")
    }

    fun toggleFaqHelpful(faqId: String) {
        val snap = repository.update { data ->
            data.copy(
                faqs = data.faqs.map { faq ->
                    if (faq.id == faqId) {
                        val next = !faq.isMarkedHelpful
                        faq.copy(
                            isMarkedHelpful = next,
                            helpfulCount = if (next) faq.helpfulCount + 1 else (faq.helpfulCount - 1).coerceAtLeast(0)
                        )
                    } else faq
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module L – Community Feed, Groups & Clubs
    // ========================================================================

    fun createSocialPost(
        contentEn: String,
        contentAr: String = contentEn,
        categoryEn: String = "Campus Life",
        categoryAr: String = "الحياة الجامعية",
        tags: List<String> = emptyList(),
        attachmentLabelEn: String? = null
    ) {
        val user = _uiState.value.currentUser
        if (contentEn.isBlank()) return
        val post = SocialPost(
            id = nextId("post"),
            authorNameEn = user.nameEn,
            authorNameAr = user.nameAr,
            authorRole = user.role,
            authorAvatarInitials = user.avatarInitials,
            contentEn = contentEn.trim(),
            contentAr = contentAr.ifBlank { contentEn.trim() },
            timestamp = "Just now",
            likesCount = 0,
            commentsCount = 0,
            isLiked = false,
            tags = tags,
            authorId = user.id,
            categoryEn = categoryEn,
            categoryAr = categoryAr,
            attachmentLabelEn = attachmentLabelEn,
            attachmentLabelAr = attachmentLabelEn
        )
        val snap = repository.update { data ->
            data.copy(socialPosts = listOf(post) + data.socialPosts)
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Post shared with campus community.", "تم نشر المنشور في مجتمع الجامعة.")
    }

    fun togglePostLike(postId: String) {
        val snap = repository.update { data ->
            data.copy(
                socialPosts = data.socialPosts.map { post ->
                    if (post.id == postId) {
                        val liked = !post.isLiked
                        post.copy(
                            isLiked = liked,
                            likesCount = if (liked) post.likesCount + 1 else (post.likesCount - 1).coerceAtLeast(0)
                        )
                    } else post
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun togglePostSave(postId: String) {
        val snap = repository.update { data ->
            data.copy(
                socialPosts = data.socialPosts.map {
                    if (it.id == postId) it.copy(isSaved = !it.isSaved) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun addPostComment(postId: String, textEn: String, textAr: String = textEn) {
        val trimmed = textEn.trim()
        if (trimmed.isEmpty()) return
        val user = _uiState.value.currentUser
        val comment = PostComment(
            id = nextId("pc"),
            postId = postId,
            authorNameEn = user.nameEn,
            authorNameAr = user.nameAr,
            authorRole = user.role,
            authorAvatarInitials = user.avatarInitials,
            textEn = trimmed,
            textAr = textAr.ifBlank { trimmed },
            timestamp = "Just now"
        )
        val snap = repository.update { data ->
            data.copy(
                socialPosts = data.socialPosts.map { post ->
                    if (post.id == postId) {
                        post.copy(
                            comments = post.comments + comment,
                            commentsCount = post.commentsCount + 1
                        )
                    } else post
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun deleteSocialPost(postId: String) {
        val snap = repository.update { data ->
            data.copy(socialPosts = data.socialPosts.filterNot { it.id == postId })
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun toggleJoinGroup(groupId: String) {
        val snap = repository.update { data ->
            data.copy(
                studentGroups = data.studentGroups.map { grp ->
                    if (grp.id == groupId) {
                        val joined = !grp.isJoined
                        grp.copy(
                            isJoined = joined,
                            membersCount = if (joined) grp.membersCount + 1 else (grp.membersCount - 1).coerceAtLeast(0)
                        )
                    } else grp
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun createGroupDiscussion(
        groupId: String,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String
    ) {
        if (titleEn.isBlank()) return
        val user = _uiState.value.currentUser
        val disc = GroupDiscussion(
            id = nextId("gd"),
            groupId = groupId,
            authorNameEn = user.nameEn,
            authorNameAr = user.nameAr,
            authorAvatarInitials = user.avatarInitials,
            titleEn = titleEn.trim(),
            titleAr = titleAr.ifBlank { titleEn.trim() },
            bodyEn = bodyEn.trim(),
            bodyAr = bodyAr.ifBlank { bodyEn.trim() },
            timestamp = "Just now"
        )
        val snap = repository.update { data ->
            data.copy(
                studentGroups = data.studentGroups.map { grp ->
                    if (grp.id == groupId) grp.copy(discussions = listOf(disc) + grp.discussions) else grp
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Discussion topic posted.", "تم نشر موضوع النقاش.")
    }

    fun toggleJoinClub(clubId: String) {
        val snap = repository.update { data ->
            data.copy(
                universityClubs = data.universityClubs.map { club ->
                    if (club.id == clubId) {
                        val joined = !club.isMember
                        club.copy(
                            isMember = joined,
                            membersCount = if (joined) club.membersCount + 1 else (club.membersCount - 1).coerceAtLeast(0)
                        )
                    } else club
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module M – Campus Library
    // ========================================================================

    fun borrowBook(bookId: String): Boolean {
        val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return false
        if (!book.isAvailable || book.borrowedByMe) return false
        val snap = repository.update { data ->
            data.copy(
                libraryBooks = data.libraryBooks.map {
                    if (it.id == bookId) {
                        val remaining = (it.copiesAvailable - 1).coerceAtLeast(0)
                        it.copy(
                            borrowedByMe = true,
                            copiesAvailable = remaining,
                            isAvailable = remaining > 0,
                            dueDate = "Dec 10, 2026"
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Borrowed \"${book.titleEn}\". Due Dec 10, 2026.", "تمت استعارة \"${book.titleAr}\".")
        return true
    }

    fun returnBook(bookId: String): Boolean {
        val book = repository.current().libraryBooks.firstOrNull { it.id == bookId } ?: return false
        if (!book.borrowedByMe) return false
        val snap = repository.update { data ->
            data.copy(
                libraryBooks = data.libraryBooks.map {
                    if (it.id == bookId) {
                        it.copy(
                            borrowedByMe = false,
                            copiesAvailable = (it.copiesAvailable + 1).coerceAtMost(it.totalCopies),
                            isAvailable = true,
                            dueDate = null
                        )
                    } else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("Returned \"${book.titleEn}\".", "تم إرجاع \"${book.titleAr}\".")
        return true
    }

    fun reserveBook(bookId: String) {
        val snap = repository.update { data ->
            data.copy(
                libraryBooks = data.libraryBooks.map {
                    if (it.id == bookId) it.copy(isReserved = !it.isReserved) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module N – Notifications Center
    // ========================================================================

    fun markNotificationRead(notificationId: String) {
        val snap = repository.update { data ->
            data.copy(
                notifications = data.notifications.map {
                    if (it.id == notificationId) it.copy(isRead = true) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
    }

    fun markAllNotificationsRead() {
        val snap = repository.update { data ->
            data.copy(notifications = data.notifications.map { it.copy(isRead = true) })
        }
        _uiState.update { it.copy(data = snap) }
        setBanner("All notifications marked as read.", "تم تحديد جميع الإشعارات كمقروءة.")
    }

    fun deleteNotification(notificationId: String) {
        val snap = repository.update { data ->
            data.copy(notifications = data.notifications.filterNot { it.id == notificationId })
        }
        _uiState.update { it.copy(data = snap) }
    }

    // ========================================================================
    // Module P – System Administration CRUD & Audit Logging
    // ========================================================================

    fun adminCreateUser(
        nameEn: String,
        nameAr: String,
        email: String,
        role: UserRole,
        universityId: String,
        facultyEn: String,
        facultyAr: String,
        departmentEn: String,
        departmentAr: String
    ): User? {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return null
        val initials = nameEn.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString("").ifBlank { "SU" }
        val created = User(
            id = nextId("u"),
            nameEn = nameEn.trim(),
            nameAr = nameAr.ifBlank { nameEn.trim() },
            email = email.trim(),
            role = role,
            universityId = universityId.ifBlank { "SGU-${idCounter.incrementAndGet()}" },
            facultyEn = facultyEn,
            facultyAr = facultyAr.ifBlank { facultyEn },
            departmentEn = departmentEn,
            departmentAr = departmentAr.ifBlank { departmentEn },
            avatarInitials = initials
        )
        val snap = repository.update { data ->
            data.copy(users = listOf(created) + data.users)
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Created user ${created.nameEn}", "إنشاء مستخدم ${created.nameAr}", role.displayNameEn, role.displayNameAr)
        setBanner("User ${created.nameEn} created.", "تم إنشاء حساب ${created.nameAr}.")
        return created
    }

    fun adminUpdateUserRole(userId: String, newRole: UserRole): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val target = repository.current().users.firstOrNull { it.id == userId } ?: return false
        val snap = repository.update { data ->
            data.copy(users = data.users.map { if (it.id == userId) it.copy(role = newRole) else it })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Changed role for ${target.nameEn} to ${newRole.displayNameEn}", "تغيير دور ${target.nameAr} إلى ${newRole.displayNameAr}", target.universityId, target.universityId, "WARN")
        return true
    }

    fun adminToggleUserActive(userId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(users = data.users.map { if (it.id == userId) it.copy(isActive = !it.isActive) else it })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Toggled user status", "تغيير حالة نشاط مستخدم", userId, userId, "WARN")
        return true
    }

    fun adminDeleteUser(userId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        if (userId == _uiState.value.currentUser.id) return false
        val snap = repository.update { data ->
            data.copy(users = data.users.filterNot { it.id == userId })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Removed user account", "حذف حساب مستخدم", userId, userId, "WARN")
        return true
    }

    fun adminCreateFaculty(
        code: String,
        nameEn: String,
        nameAr: String,
        deanEn: String,
        deanAr: String
    ): FacultyItem? {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return null
        val item = FacultyItem(
            id = nextId("fac"),
            code = code.uppercase().trim(),
            nameEn = nameEn.trim(),
            nameAr = nameAr.ifBlank { nameEn.trim() },
            deanEn = deanEn.trim(),
            deanAr = deanAr.ifBlank { deanEn.trim() },
            departmentsCount = 1,
            studentsCount = 0,
            activeCoursesCount = 0
        )
        val snap = repository.update { data ->
            data.copy(faculties = listOf(item) + data.faculties)
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Added faculty ${item.nameEn}", "إضافة كلية ${item.nameAr}", item.code, item.code)
        return item
    }

    fun adminDeleteFaculty(facultyId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(
                faculties = data.faculties.filterNot { it.id == facultyId },
                departments = data.departments.filterNot { it.facultyId == facultyId }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Removed faculty", "حذف كلية", facultyId, facultyId, "WARN")
        return true
    }

    fun adminCreateDepartment(
        facultyId: String,
        code: String,
        nameEn: String,
        nameAr: String,
        headNameEn: String,
        headNameAr: String
    ): DepartmentItem? {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return null
        val fac = repository.current().faculties.firstOrNull { it.id == facultyId }
        val item = DepartmentItem(
            id = nextId("dep"),
            facultyId = facultyId,
            code = code.uppercase().trim(),
            nameEn = nameEn.trim(),
            nameAr = nameAr.ifBlank { nameEn.trim() },
            headNameEn = headNameEn.trim(),
            headNameAr = headNameAr.ifBlank { headNameEn.trim() },
            facultyNameEn = fac?.nameEn ?: "Faculty of CS & AI",
            facultyNameAr = fac?.nameAr ?: "كلية علوم الحاسب والذكاء الاصطناعي",
            studentsCount = 0,
            coursesCount = 0
        )
        val snap = repository.update { data ->
            data.copy(
                departments = listOf(item) + data.departments,
                faculties = data.faculties.map {
                    if (it.id == facultyId) it.copy(departmentsCount = it.departmentsCount + 1) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Added department ${item.nameEn}", "إضافة قسم ${item.nameAr}", item.code, item.code)
        return item
    }

    fun adminDeleteDepartment(departmentId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(departments = data.departments.filterNot { it.id == departmentId })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Removed department", "حذف قسم", departmentId, departmentId, "WARN")
        return true
    }

    fun adminCreateCourse(
        code: String,
        nameEn: String,
        nameAr: String,
        credits: Int,
        instructorEn: String,
        instructorAr: String,
        departmentEn: String,
        departmentAr: String,
        capacity: Int
    ): Course? {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return null
        val course = Course(
            id = nextId("c"),
            code = code.uppercase().trim(),
            nameEn = nameEn.trim(),
            nameAr = nameAr.ifBlank { nameEn.trim() },
            credits = credits.coerceIn(1, 6),
            instructorEn = instructorEn.trim(),
            instructorAr = instructorAr.ifBlank { instructorEn.trim() },
            departmentEn = departmentEn,
            departmentAr = departmentAr.ifBlank { departmentEn },
            semesterEn = "Fall 2026",
            semesterAr = "خريف ٢٠٢٦",
            enrolledCount = 0,
            capacity = capacity.coerceAtLeast(10),
            progress = 0f,
            isEnrolled = false
        )
        val snap = repository.update { data ->
            data.copy(courses = listOf(course) + data.courses)
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Created course ${course.code}", "إنشاء مقرر ${course.code}", course.nameEn, course.nameAr)
        return course
    }

    fun adminDeleteCourse(courseId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(courses = data.courses.filterNot { it.id == courseId })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Deleted course", "حذف مقرر", courseId, courseId, "WARN")
        return true
    }

    fun adminCreateEnrollment(courseId: String, studentId: String): EnrollmentRecord? {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return null
        val course = repository.current().courses.firstOrNull { it.id == courseId } ?: return null
        val student = repository.current().users.firstOrNull { it.id == studentId || it.universityId == studentId } ?: return null
        val record = EnrollmentRecord(
            id = nextId("enr"),
            courseId = course.id,
            courseCode = course.code,
            courseNameEn = course.nameEn,
            courseNameAr = course.nameAr,
            studentId = student.universityId,
            studentNameEn = student.nameEn,
            studentNameAr = student.nameAr,
            semesterEn = course.semesterEn,
            semesterAr = course.semesterAr,
            credits = course.credits,
            statusEn = "Enrolled",
            statusAr = "مسجل",
            enrolledAt = "Just now"
        )
        val snap = repository.update { data ->
            data.copy(
                enrollmentRecords = listOf(record) + data.enrollmentRecords,
                courses = data.courses.map {
                    if (it.id == courseId) it.copy(enrolledCount = it.enrolledCount + 1) else it
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Enrolled ${student.nameEn} in ${course.code}", "تسجيل ${student.nameAr} في ${course.code}", record.id, record.id)
        return record
    }

    fun adminRemoveEnrollment(enrollmentId: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(enrollmentRecords = data.enrollmentRecords.filterNot { it.id == enrollmentId })
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Removed enrollment record", "حذف سجل تسجيل", enrollmentId, enrollmentId, "WARN")
        return true
    }

    fun adminToggleRolePermission(permissionId: String, field: String): Boolean {
        if (_uiState.value.currentUser.role != UserRole.ADMIN) return false
        val snap = repository.update { data ->
            data.copy(
                rolePermissions = data.rolePermissions.map { perm ->
                    if (perm.id == permissionId) {
                        when (field.lowercase()) {
                            "view" -> perm.copy(canView = !perm.canView)
                            "create" -> perm.copy(canCreate = !perm.canCreate)
                            "edit" -> perm.copy(canEdit = !perm.canEdit)
                            "approve" -> perm.copy(canApprove = !perm.canApprove)
                            "delete" -> perm.copy(canDelete = !perm.canDelete)
                            else -> perm
                        }
                    } else perm
                }
            )
        }
        _uiState.update { it.copy(data = snap) }
        logAudit("Updated RBAC permission ($field)", "تحديث صلاحية ($field)", permissionId, permissionId, "WARN")
        return true
    }

    fun logAudit(
        actionEn: String,
        actionAr: String,
        targetEn: String,
        targetAr: String,
        severity: String = "INFO"
    ) {
        val actor = _uiState.value.currentUser
        val entry = AuditLogEntry(
            id = nextId("log"),
            actionEn = actionEn,
            actionAr = actionAr,
            actorNameEn = actor.nameEn,
            actorNameAr = actor.nameAr,
            actorRole = actor.role,
            targetEn = targetEn,
            targetAr = targetAr,
            timestamp = "Just now",
            ipAddress = "10.24.42.118",
            severity = severity
        )
        val snap = repository.update { data ->
            data.copy(auditLogs = listOf(entry) + data.auditLogs)
        }
        _uiState.update { it.copy(data = snap) }
    }
}
