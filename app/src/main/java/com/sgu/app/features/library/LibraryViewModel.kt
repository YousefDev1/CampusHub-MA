package com.sgu.app.features.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.SguErrorFormatter
import com.sgu.app.core.data.SguBackendMapper
import com.sgu.app.core.data.SguDataSnapshot
import com.sgu.app.core.data.SguRemoteSyncService
import com.sgu.app.core.data.SguSnapshotStore
import com.sgu.app.core.data.UserSessionStore
import com.sgu.app.core.data.borrowBook
import com.sgu.app.core.data.cancelReservation
import com.sgu.app.core.data.reserveBook
import com.sgu.app.core.data.returnBook
import com.sgu.app.core.network.ApiResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val syncService: SguRemoteSyncService?,
    private val snapshotStore: SguSnapshotStore,
    private val userSessionStore: UserSessionStore = UserSessionStore(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState(isOffline = userSessionStore.state.value.isOffline))
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    @Volatile
    private var lastObservedGeneration: Long = userSessionStore.currentGeneration()

    init {
        viewModelScope.launch {
            userSessionStore.state.collect { session ->
                val generationChanged = session.authGeneration != lastObservedGeneration
                lastObservedGeneration = session.authGeneration
                _uiState.update { current ->
                    if (generationChanged || !session.isAuthenticated) {
                        LibraryUiState(isOffline = session.isOffline)
                    } else {
                        current.copy(isOffline = session.isOffline)
                    }
                }
            }
        }
    }

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError) }
        userSessionStore.postBanner(en, ar, isError)
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerMessageEn = null, bannerMessageAr = null, isBannerError = false) }
    }

    private fun handleBackendFailure(res: ApiResult<*>) {
        val (en, ar) = SguErrorFormatter.formatFailure(res) ?: return
        setBanner(en, ar, isError = true)
    }

    private inline fun updateDataSnapshot(
        bannerEn: String? = null,
        bannerAr: String? = null,
        isBannerError: Boolean = false,
        crossinline transform: (SguDataSnapshot) -> SguDataSnapshot,
    ): SguDataSnapshot {
        val snap = snapshotStore.update { transform(it) }
        if (bannerEn != null && bannerAr != null) setBanner(bannerEn, bannerAr, isBannerError)
        return snap
    }

    fun borrowBook(bookId: String) {
        val book = snapshotStore.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.isAvailable || book.borrowedByMe) return
        val service = syncService ?: return
        viewModelScope.launch {
            when (val res = service.borrowBook(bookId)) {
                is ApiResult.Success -> {
                    val loan = res.data
                    updateDataSnapshot(
                        bannerEn = "Borrowed \"${book.titleEn}\".",
                        bannerAr = "تمت استعارة \"${book.titleAr}\".",
                    ) { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) {
                                    val remaining = (it.copiesAvailable - 1).coerceAtLeast(0)
                                    it.copy(
                                        borrowedByMe = true,
                                        copiesAvailable = remaining,
                                        isAvailable = remaining > 0,
                                        dueDate = loan.due_at?.let { d -> SguBackendMapper.extractDate(d) },
                                        activeLoanId = loan.effectiveId
                                    )
                                } else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun returnBook(bookId: String) {
        val book = snapshotStore.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.borrowedByMe) return
        val service = syncService ?: return
        val loanId = book.activeLoanId ?: bookId
        viewModelScope.launch {
            when (val res = service.returnBook(loanId)) {
                is ApiResult.Success -> {
                    updateDataSnapshot(
                        bannerEn = "Returned \"${book.titleEn}\".",
                        bannerAr = "تم إرجاع \"${book.titleAr}\".",
                    ) { data ->
                        data.copy(
                            libraryBooks = data.libraryBooks.map {
                                if (it.id == bookId) {
                                    it.copy(
                                        borrowedByMe = false,
                                        copiesAvailable = (it.copiesAvailable + 1).coerceAtMost(it.totalCopies),
                                        isAvailable = true,
                                        dueDate = null,
                                        activeLoanId = null
                                    )
                                } else it
                            }
                        )
                    }
                }
                else -> handleBackendFailure(res)
            }
        }
    }

    fun reserveBook(bookId: String) {
        val book = snapshotStore.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        val service = syncService ?: return
        viewModelScope.launch {
            if (book.isReserved && !book.reservationId.isNullOrBlank()) {
                when (val res = service.cancelReservation(book.reservationId)) {
                    is ApiResult.Success -> {
                        updateDataSnapshot(
                            bannerEn = "Cancelled reservation for \"${book.titleEn}\".",
                            bannerAr = "تم إلغاء حجز \"${book.titleAr}\"."
                        ) { data ->
                            data.copy(
                                libraryBooks = data.libraryBooks.map {
                                    if (it.id == bookId) it.copy(isReserved = false, reservationId = null) else it
                                }
                            )
                        }
                    }
                    else -> handleBackendFailure(res)
                }
            } else {
                when (val res = service.reserveBook(bookId)) {
                    is ApiResult.Success -> {
                        val resId = res.data.effectiveId
                        updateDataSnapshot(
                            bannerEn = "Reserved \"${book.titleEn}\".",
                            bannerAr = "تم حجز \"${book.titleAr}\"."
                        ) { data ->
                            data.copy(
                                libraryBooks = data.libraryBooks.map {
                                    if (it.id == bookId) it.copy(isReserved = true, reservationId = resId) else it
                                }
                            )
                        }
                    }
                    else -> handleBackendFailure(res)
                }
            }
        }
    }
}
