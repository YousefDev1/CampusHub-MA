package com.sgu.app.features.announcements

import androidx.compose.runtime.Immutable
import com.sgu.app.core.common.*
import com.sgu.app.core.data.*
import com.sgu.app.core.data.mapper.MapperUtils
import com.sgu.app.core.model.*
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@Immutable
data class AnnouncementsUiState(
    override val isMutating: Boolean = false,
    override val isOffline: Boolean = false,
    val announcementsPage: Int = 1,
    val announcementsHasMore: Boolean = true,
    val isLoadingMoreAnnouncements: Boolean = false,
    val selectedCourseId: String? = null,
    override val bannerMessageEn: String? = null,
    override val bannerMessageAr: String? = null,
    override val isBannerError: Boolean = false,
) : SguFeatureUiState<AnnouncementsUiState> {
    override fun reset(isOffline: Boolean) = AnnouncementsUiState(isOffline = isOffline)
    override fun withOffline(isOffline: Boolean) = copy(isOffline = isOffline)
    override fun withBanner(en: String?, ar: String?, isError: Boolean) =
        copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError)
    override fun withMutating(isMutating: Boolean) = copy(isMutating = isMutating)
}

@HiltViewModel
class AnnouncementsViewModel @Inject constructor(
    syncService: SguRemoteSyncService?,
    snapshotStore: SguSnapshotStore,
    userSessionStore: UserSessionStore = UserSessionStore(),
) : SguFeatureViewModel<AnnouncementsUiState>(
    syncService = syncService,
    snapshotStore = snapshotStore,
    userSessionStore = userSessionStore,
    initialState = AnnouncementsUiState(isOffline = userSessionStore.state.value.isOffline),
) {

    fun syncAnnouncementsPagination(hasMore: Boolean) {
        _uiState.update { it.copy(announcementsPage = 1, announcementsHasMore = hasMore) }
    }

    /**
     * Restricts the announcement feed to a single course. Passing `null` clears
     * the filter. Resets pagination so the next fetch starts from page 1.
     */
    fun selectCourseFilter(courseId: String?) {
        _uiState.update {
            it.copy(
                selectedCourseId = courseId,
                announcementsPage = 1,
                announcementsHasMore = true,
            )
        }
    }

    /**
     * Backend filter value for the selected course: the course-offering id when
     * known, otherwise the course id. `null` when no course filter is active.
     */
    private fun apiCourseIdFilter(): String? {
        val id = _uiState.value.selectedCourseId ?: return null
        val course = snapshotStore.current().courses.firstOrNull { it.id == id }
        return course?.offeringId?.takeIf { it.isNotBlank() } ?: id
    }

    fun markAnnouncementRead(announcementId: String) {
        launchGuardedAction(actionKey = "read_ann_$announcementId", showLoading = false) { service, opGeneration ->
            when (val res = service.markAnnouncementRead(announcementId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) it.copy(isRead = true) else it
                            }
                        )
                    }
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    fun loadMoreAnnouncements() {
        val state = _uiState.value
        val nextPage = state.announcementsPage + 1
        executePagination(
            actionKey = "paginate_announcements",
            isLoading = state.isLoadingMoreAnnouncements,
            hasMore = state.announcementsHasMore,
            setLoading = { s, loading -> s.copy(isLoadingMoreAnnouncements = loading) },
            fetch = { it.getAnnouncementsPage(page = nextPage, perPage = 25, courseId = apiCourseIdFilter()) },
            reduceData = { data, (items, _) ->
                data.copy(announcements = MapperUtils.upsertById(data.announcements, items) { it.id })
            },
            applySuccess = { s, (_, hasMore) ->
                s.copy(announcementsPage = nextPage, announcementsHasMore = hasMore, isLoadingMoreAnnouncements = false)
            },
        )
    }

    // -----------------------------------------------------------------------
    // Authoring (Instructor / Admin)
    // -----------------------------------------------------------------------

    fun createAnnouncement(
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        courseId: String?,
        priority: String,
        facultyId: String? = null,
        departmentId: String? = null,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!currentRoleCanAuthor()) {
            setBanner(
                en = "You do not have permission to publish announcements.",
                ar = "لا تملك صلاحية نشر الإعلانات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        val resolvedOfferingId = courseId?.takeIf { it.isNotBlank() }?.let { cid ->
            snapshotStore.current().courses.firstOrNull { it.id == cid }?.offeringId?.takeIf { it.isNotBlank() } ?: cid
        }
        launchGuardedAction(actionKey = "create_announcement") { service, opGeneration ->
            when (val res = service.createAndPublishAnnouncement(
                title = titleEn.ifBlank { titleAr },
                body = bodyEn.ifBlank { bodyAr },
                priority = priority,
                publishImmediately = true,
                titleAr = titleAr.takeIf { it.isNotBlank() },
                bodyAr = bodyAr.takeIf { it.isNotBlank() },
                scope = scope.apiValue,
                courseOfferingId = resolvedOfferingId,
                facultyId = facultyId?.takeIf { it.isNotBlank() },
                departmentId = departmentId?.takeIf { it.isNotBlank() },
            )) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Announcement published.",
                        bannerAr = "تم نشر الإعلان.",
                    ) { data ->
                        data.copy(announcements = MapperUtils.upsertById(data.announcements, listOf(res.data), prependNew = true) { it.id })
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun editAnnouncement(
        announcementId: String,
        titleEn: String,
        titleAr: String,
        bodyEn: String,
        bodyAr: String,
        scope: AnnouncementScope,
        onComplete: (Boolean) -> Unit,
    ) {
        if (!currentRoleCanAuthor()) {
            setBanner(
                en = "You do not have permission to edit announcements.",
                ar = "لا تملك صلاحية تعديل الإعلانات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        launchGuardedAction(actionKey = "edit_announcement_$announcementId") { service, opGeneration ->
            when (val res = service.editAnnouncement(
                id = announcementId,
                title = titleEn.ifBlank { titleAr },
                body = bodyEn.ifBlank { bodyAr },
                priority = null,
                titleAr = titleAr.takeIf { it.isNotBlank() },
                bodyAr = bodyAr.takeIf { it.isNotBlank() },
                scope = scope.apiValue,
            )) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Announcement updated.",
                        bannerAr = "تم تحديث الإعلان.",
                    ) { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) res.data else it
                            }
                        )
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun deleteAnnouncement(announcementId: String, onComplete: (Boolean) -> Unit = {}) {
        if (!currentRoleCanAuthor()) {
            setBanner(
                en = "You do not have permission to delete announcements.",
                ar = "لا تملك صلاحية حذف الإعلانات.",
                isError = true,
            )
            onComplete(false)
            return
        }
        launchGuardedAction(actionKey = "delete_announcement_$announcementId") { service, opGeneration ->
            when (val res = service.deleteAnnouncement(announcementId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    updateDataSnapshot(
                        bannerEn = "Announcement deleted.",
                        bannerAr = "تم حذف الإعلان.",
                    ) { data ->
                        data.copy(announcements = data.announcements.filterNot { it.id == announcementId })
                    }
                    onComplete(true)
                }
                else -> {
                    if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    onComplete(false)
                }
            }
        }
    }

    fun togglePinAnnouncement(announcementId: String) {
        if (!currentRoleCanAuthor()) {
            setBanner(
                en = "You do not have permission to pin announcements.",
                ar = "لا تملك صلاحية تثبيت الإعلانات.",
                isError = true,
            )
            return
        }
        launchGuardedAction(actionKey = "pin_announcement_$announcementId", showLoading = false) { service, opGeneration ->
            when (val res = service.togglePinAnnouncement(announcementId)) {
                is ApiResult.Success -> {
                    if (userSessionStore.currentGeneration() != opGeneration) return@launchGuardedAction
                    val pinned = res.data.is_pinned
                    updateDataSnapshot { data ->
                        data.copy(
                            announcements = data.announcements.map {
                                if (it.id == announcementId) it.copy(isPinned = pinned) else it
                            }
                        )
                    }
                }
                else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
            }
        }
    }

    private fun currentRoleCanAuthor(): Boolean =
        userSessionStore.state.value.currentUser.role.canPostOfficialAnnouncements

    private val AnnouncementScope.apiValue: String
        get() = when (this) {
            AnnouncementScope.UNIVERSITY -> "university"
            AnnouncementScope.FACULTY -> "faculty"
            AnnouncementScope.DEPARTMENT -> "department"
            AnnouncementScope.COURSE -> "course"
        }
}
