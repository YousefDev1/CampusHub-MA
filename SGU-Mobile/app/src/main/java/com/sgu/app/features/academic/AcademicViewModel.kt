package com.sgu.app.features.academic

import androidx.compose.runtime.Immutable
import androidx.lifecycle.*
import com.sgu.app.core.common.*
import com.sgu.app.core.data.*
import com.sgu.app.core.model.*
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class AcademicUiState(
    val isMutating: Boolean = false,
    val isOffline: Boolean = false,
    val bannerMessageEn: String? = null,
    val bannerMessageAr: String? = null,
    val isBannerError: Boolean = false,
    val loadingCourseDetailIds: Set<String> = emptySet(),
    val rosterByCourse: Map<String, List<GradeRosterEntry>> = emptyMap(),
    val loadingRosterCourseIds: Set<String> = emptySet(),
)

@Immutable
data class GradeRosterEntry(
    val studentId: String,
    val nameEn: String,
    val nameAr: String,
    val enrollmentId: String,
    val studentNumber: String = "",
    val email: String = "",
)

/**
 * Authoritative feature ViewModel for Academic mutations.
 */
@HiltViewModel
class AcademicViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val executor = GuardedMutationExecutor()

    private val _uiState = MutableStateFlow(
        AcademicUiState(isOffline = userSessionStore.state.value.isOffline)
    )
    val uiState: StateFlow<AcademicUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        AcademicUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update {
            it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
        }
        userSessionStore.postBanner(en, ar, isError)
    }

    fun loadCourseDetailsIfNeeded(courseId: String) {
        if (isOffline()) return
        val course = snapshotStore.current().courses.firstOrNull { it.id == courseId } ?: return
        val isStudent = userSessionStore.state.value.currentUser.role == UserRole.STUDENT
        if (isStudent && !course.isEnrolled) return
        val offeringId = course.offeringId.ifBlank { course.id }
        executor.launch(
            scope = viewModelScope,
            actionKey = "load_course_detail_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {},
            onDuplicate = {},
        ) { opGeneration ->
            _uiState.update { it.copy(loadingCourseDetailIds = it.loadingCourseDetailIds + courseId) }
            try {
                when (val materialsRes = syncService!!.getCourseMaterials(offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val loadedMaterials = materialsRes.data
                        snapshotStore.update { data ->
                            val normalized = loadedMaterials.map {
                                if (it.courseId.isBlank() || it.courseId == offeringId) it.copy(courseId = courseId) else it
                            }
                            data.copy(
                                courseMaterials = normalized + data.courseMaterials.filterNot { it.courseId == courseId },
                            )
                        }
                    }
                    else -> Unit
                }
            } finally {
                _uiState.update { it.copy(loadingCourseDetailIds = it.loadingCourseDetailIds - courseId) }
            }
        }
    }

    private fun setOfflineBanner() {
        setBanner(
            en = "No internet connection. Check your network and try again.",
            ar = "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private fun resolveInstitutionNumericId(): String {
        val snap = snapshotStore.current()
        return snap.institutionNumericId
            .ifBlank { userSessionStore.state.value.currentUser.institutionNumericId }
            .ifBlank { snap.institutionId }
    }

    private fun resolveStudentNumericId(): String {
        val user = userSessionStore.state.value.currentUser
        val snap = snapshotStore.current()
        return user.studentNumericId
            .ifBlank { snap.studentNumericId }
            .ifBlank { user.id }
    }

    private fun formatIsoToLocalTimestamp(raw: String?): String = SguTimeFormatters.formatIsoToLocalTimestamp(raw)

    private fun formatNowLocalTimestamp(): String = SguTimeFormatters.formatNowLocalTimestamp()

    fun enrollInCourse(courseId: String) {
        val target = snapshotStore.current().courses.firstOrNull { it.id == courseId } ?: return
        if (target.isEnrolled) return
        val offeringId = target.offeringId.takeIf { it.isNotBlank() }
        if (offeringId == null) {
            setBanner("No open offering is available for this course.", "لا توجد شعبة مفتوحة للتسجيل في هذا المقرر حالياً.", isError = true)
            return
        }
        val instId = target.institutionNumericId.ifBlank { resolveInstitutionNumericId() }
        val studentId = resolveStudentNumericId()
        executor.launch(
            scope = viewModelScope,
            actionKey = "enroll_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.enrollInCourse(instId, studentId, offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(
                                courses = data.courses.map {
                                    if (it.id == courseId) it.copy(isEnrolled = true, enrolledCount = it.enrolledCount + 1) else it
                                },
                                enrollmentRecords = listOf(created) + data.enrollmentRecords,
                            )
                        }
                        setBanner("Course added to your schedule.", "تم تسجيل المقرر في جدولك.")
                        loadCourseDetailsIfNeeded(courseId)
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun fetchCourseMaterialDownloadUrl(courseId: String, materialId: String, onResult: (String?) -> Unit) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "mat_dl_$materialId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onResult(null) },
            onDuplicate = { onResult(null) },
        ) { opGeneration ->
            when (val res = syncService!!.getCourseMaterialDownloadUrl(courseId, materialId)) {
                is ApiResult.Success -> onResult(res.data)
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onResult(null)
                }
            }
        }
    }

    /**
     * Adds a course material: either uploads a file to R2 ([bytes]) or registers an external
     * link ([linkUrl]). When [linkUrl] is provided the file upload step is skipped.
     * Restricted to Instructor / Admin via [canManageCourseMaterials].
     */
    fun uploadCourseMaterial(
        courseId: String,
        title: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        linkUrl: String? = null,
        onComplete: (Boolean) -> Unit,
    ) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canManageCourseMaterials) {
            setBanner(
                "You do not have permission to upload course materials.",
                "لا تملك صلاحية رفع المحتوى الدراسي.",
                isError = true,
            )
            onComplete(false)
            return
        }
        val cleanLink = linkUrl?.trim()?.takeIf { it.isNotBlank() }
        val cleanTitle = title.trim().ifBlank { cleanLink ?: fileName }
        val course = snapshotStore.current().courses.firstOrNull { it.id == courseId }
        val offeringId = course?.offeringId?.takeIf { it.isNotBlank() } ?: courseId
        executor.launch(
            scope = viewModelScope,
            actionKey = "upload_material_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                val mediaId = if (cleanLink == null) {
                    val mediaRes = syncService!!.uploadMediaToR2(fileName, mimeType, bytes, "materials")
                    when (mediaRes) {
                        is ApiResult.Success -> mediaRes.data.effectiveMediaId
                        else -> {
                            if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(mediaRes)
                            onComplete(false)
                            return@launch
                        }
                    }
                } else null
                when (val res = syncService!!.createCourseMaterial(
                    courseOrOfferingId = offeringId,
                    title = cleanTitle,
                    mediaFileId = mediaId,
                    offeringId = offeringId,
                    externalUrl = cleanLink,
                )) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val created = res.data
                        val normalized = if (created.courseId.isBlank() || created.courseId == offeringId) {
                            created.copy(courseId = courseId, courseOfferingId = offeringId)
                        } else {
                            created
                        }
                        snapshotStore.update { data ->
                            data.copy(
                                courseMaterials = listOf(normalized) +
                                    data.courseMaterials.filterNot { it.id == normalized.id },
                            )
                        }
                        if (cleanLink == null) {
                            setBanner("Material uploaded successfully.", "تم رفع المحتوى بنجاح.")
                        } else {
                            setBanner("Link added successfully.", "تمت إضافة الرابط بنجاح.")
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    /**
     * Loads (and caches) the offering roster so the instructor grade-entry UI
     * can resolve `enrollment_id` for each student.
     */
    fun loadOfferingRoster(courseId: String, force: Boolean = false) {
        if (isOffline()) return
        if (!force && _uiState.value.rosterByCourse.containsKey(courseId)) return
        val course = snapshotStore.current().courses.firstOrNull { it.id == courseId } ?: return
        val offeringId = course.offeringId.takeIf { it.isNotBlank() } ?: course.id
        executor.launch(
            scope = viewModelScope,
            actionKey = "roster_$courseId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = {},
            onDuplicate = {},
        ) { opGeneration ->
            _uiState.update { it.copy(loadingRosterCourseIds = it.loadingRosterCourseIds + courseId) }
            try {
                when (val res = syncService!!.getOfferingRoster(offeringId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val entries = res.data
                            .map { entry ->
                                GradeRosterEntry(
                                    studentId = entry.effectiveStudentId,
                                    nameEn = entry.name,
                                    nameAr = entry.name_ar?.takeIf { it.isNotBlank() } ?: entry.name,
                                    enrollmentId = entry.effectiveEnrollmentId,
                                    studentNumber = entry.student_number?.takeIf { it.isNotBlank() }
                                        ?: entry.university_id?.takeIf { it.isNotBlank() }.orEmpty(),
                                    email = entry.email.orEmpty(),
                                )
                            }
                            .filter { it.studentId.isNotBlank() }
                        _uiState.update {
                            it.copy(rosterByCourse = it.rosterByCourse + (courseId to entries))
                        }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(loadingRosterCourseIds = it.loadingRosterCourseIds - courseId) }
            }
        }
    }

    /**
     * Records or updates a student's grade (as Draft or immediately Published).
     * Restricted to Instructor / Admin via [canEnterGrades].
     */
    fun createGrade(
        courseId: String,
        studentId: String,
        numericScore: Double? = null,
        publishNow: Boolean = false,
        courseworkScore: Double? = null,
        finalScore: Double? = null,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canEnterGrades) {
            setBanner(
                "You do not have permission to enter grades.",
                "لا تملك صلاحية إدخال الدرجات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        val course = snapshotStore.current().courses.firstOrNull { it.id == courseId }
        if (course == null) {
            onComplete(false)
            return
        }
        val offeringId = course.offeringId.takeIf { it.isNotBlank() } ?: course.id
        val rosterEntry = _uiState.value.rosterByCourse[courseId]?.firstOrNull { it.studentId == studentId }
        val enrollmentId = rosterEntry?.enrollmentId?.takeIf { it.isNotBlank() }
            ?: snapshotStore.current().enrollmentRecords
                .firstOrNull { it.studentId == studentId && it.courseId == courseId }?.id
        val cwClamped = courseworkScore?.coerceIn(0.0, 40.0)
        // Only admins may send final_score; instructors are restricted to coursework (0–40)
        val fnClamped = if (actor.role == com.sgu.app.core.model.UserRole.ADMIN) {
            finalScore?.coerceIn(0.0, 60.0)
        } else {
            null
        }
        val existingRow = snapshotStore.current().studentGradeRows.firstOrNull {
            it.courseId == courseId && it.studentId == studentId
        }
        val effectiveFinal = fnClamped ?: existingRow?.finalScore ?: 0.0
        val clampedTotal = when {
            cwClamped != null -> (cwClamped + effectiveFinal).coerceIn(0.0, 100.0)
            numericScore != null -> numericScore.coerceIn(0.0, 100.0)
            else -> effectiveFinal.coerceIn(0.0, 100.0)
        }
        val letter = SguRepository.scoreToLetterGrade(clampedTotal)
        val points = SguRepository.letterToGradePoints(letter)
        val targetStatus = if (publishNow) "published" else "draft"
        executor.launch(
            scope = viewModelScope,
            actionKey = "create_grade_${courseId}_$studentId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createGrade(
                    enrollmentId = enrollmentId,
                    courseOfferingId = offeringId,
                    studentId = studentId,
                    numericScore = if (fnClamped != null) clampedTotal else null,
                    letterGrade = if (fnClamped != null) letter else null,
                    gradePoints = if (fnClamped != null) points else null,
                    status = targetStatus,
                    courseworkScore = cwClamped,
                    finalScore = fnClamped,
                )) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val dto = res.data
                        val resolvedStatus = SguBackendMapper.mapGradeStatus(dto.status ?: targetStatus)
                        val assessmentEn = dto.component_type?.takeIf { it.isNotBlank() } ?: course.nameEn
                        val savedCw = dto.coursework_score ?: cwClamped ?: existingRow?.courseworkScore ?: 0.0
                        val savedFn = dto.final_score ?: effectiveFinal
                        val savedTotal = dto.total_score ?: dto.numeric_score ?: (savedCw + savedFn).coerceIn(0.0, 100.0)
                        val savedLetter = dto.letter_grade?.takeIf { it.isNotBlank() }
                            ?: SguRepository.scoreToLetterGrade(savedTotal)
                        val row = StudentGradeRow(
                            id = dto.effectiveId,
                            courseId = courseId,
                            courseCode = course.code,
                            studentId = studentId,
                            studentNameEn = dto.student_name?.takeIf { it.isNotBlank() }
                                ?: rosterEntry?.nameEn.orEmpty(),
                            studentNameAr = dto.student_name_ar?.takeIf { it.isNotBlank() }
                                ?: rosterEntry?.nameAr
                                ?: dto.student_name?.takeIf { it.isNotBlank() }
                                ?: rosterEntry?.nameEn.orEmpty(),
                            assessmentNameEn = assessmentEn,
                            assessmentNameAr = assessmentEn,
                            midtermScore = 0.0,
                            courseworkScore = savedCw,
                            finalScore = savedFn,
                            totalScore = savedTotal,
                            maxScore = 100.0,
                            letterGrade = savedLetter,
                            status = resolvedStatus,
                            lastModifiedByEn = actor.nameEn,
                            lastModifiedByAr = actor.nameAr,
                            updatedAt = formatNowLocalTimestamp(),
                        )
                        snapshotStore.update { data ->
                            data.copy(
                                studentGradeRows = listOf(row) +
                                    data.studentGradeRows.filterNot {
                                        it.id == row.id ||
                                            (it.courseId == courseId && it.studentId == studentId)
                                    },
                            )
                        }
                        if (resolvedStatus == GradeStatus.PUBLISHED) {
                            setBanner("Coursework grade saved and published.", "تم حفظ درجة أعمال السنة ونشرها للطالب.")
                        } else {
                            setBanner("Coursework grade saved as draft.", "تم حفظ درجة أعمال السنة كمسودة.")
                        }
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    /**
     * Publishes an existing draft grade so it becomes visible to the student.
     */
    fun publishGrade(
        gradeId: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canEnterGrades) {
            setBanner(
                "You do not have permission to publish grades.",
                "لا تملك صلاحية نشر الدرجات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "publish_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.publishGrade(gradeId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(
                                studentGradeRows = data.studentGradeRows.map { row ->
                                    if (row.id == gradeId) {
                                        row.copy(
                                            status = GradeStatus.PUBLISHED,
                                            updatedAt = formatNowLocalTimestamp(),
                                        )
                                    } else {
                                        row
                                    }
                                },
                            )
                        }
                        setBanner("Grade published to student.", "تم نشر الدرجة للطالب بنجاح.")
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    /**
     * Unpublishes a published grade back to draft so it is hidden from the student.
     */
    fun unpublishGrade(
        gradeId: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        val actor = userSessionStore.state.value.currentUser
        if (!actor.role.canEnterGrades) {
            setBanner(
                "You do not have permission to unpublish grades.",
                "لا تملك صلاحية إلغاء نشر الدرجات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "unpublish_grade_$gradeId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.unpublishGrade(gradeId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(
                                studentGradeRows = data.studentGradeRows.map { row ->
                                    if (row.id == gradeId) {
                                        row.copy(
                                            status = GradeStatus.DRAFT,
                                            updatedAt = formatNowLocalTimestamp(),
                                        )
                                    } else {
                                        row
                                    }
                                },
                            )
                        }
                        setBanner("Grade unpublished and moved to draft.", "تم إلغاء نشر الدرجة وتحويلها لمسودة.")
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    // -----------------------------------------------------------------------
    // Timetable CRUD (Admin)
    // -----------------------------------------------------------------------

    fun createTimetableSlot(
        courseId: String,
        roomId: String,
        instructorId: String?,
        dayOfWeek: Int,
        startsAt: String,
        endsAt: String,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "create_tt_${courseId}_${dayOfWeek}_$startsAt",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false, "Offline") },
            onDuplicate = { onComplete(false, null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.createTimetableSlot(courseId, roomId, instructorId, dayOfWeek, startsAt, endsAt)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val created = res.data
                        snapshotStore.update { data ->
                            data.copy(timetable = listOf(created) + data.timetable.filterNot { it.id == created.id })
                        }
                        setBanner("Class session scheduled.", "تمت إضافة موعد المحاضرة بنجاح.")
                        onComplete(true, null)
                    }
                    else -> {
                        val err = SguErrorFormatter.formatFailure(res)?.first
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false, err)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun updateTimetableSlot(
        sessionId: String,
        courseId: String?,
        roomId: String?,
        instructorId: String?,
        dayOfWeek: Int?,
        startsAt: String?,
        endsAt: String?,
        onComplete: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "update_tt_$sessionId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false, "Offline") },
            onDuplicate = { onComplete(false, null) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.updateTimetableSlot(sessionId, courseId, roomId, instructorId, dayOfWeek, startsAt, endsAt)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        val updated = res.data
                        snapshotStore.update { data ->
                            data.copy(timetable = data.timetable.map { if (it.id == sessionId) updated else it })
                        }
                        setBanner("Class session updated.", "تم تحديث موعد المحاضرة بنجاح.")
                        onComplete(true, null)
                    }
                    else -> {
                        val err = SguErrorFormatter.formatFailure(res)?.first
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false, err)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun deleteTimetableSlot(
        sessionId: String,
        onComplete: (Boolean) -> Unit = {},
    ) {
        executor.launch(
            scope = viewModelScope,
            actionKey = "delete_tt_$sessionId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = { setOfflineBanner(); onComplete(false) },
            onDuplicate = { onComplete(false) },
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.deleteTimetableSlot(sessionId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
                        snapshotStore.update { data ->
                            data.copy(timetable = data.timetable.filterNot { it.id == sessionId })
                        }
                        setBanner("Class session removed.", "تم حذف موعد المحاضرة.")
                        onComplete(true)
                    }
                    else -> {
                        if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                        onComplete(false)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }
}
