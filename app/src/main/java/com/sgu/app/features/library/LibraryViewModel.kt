package com.sgu.app.features.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sgu.app.core.common.GuardedMutationExecutor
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

    private val executor = GuardedMutationExecutor()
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

    private fun isOffline(): Boolean =
        syncService == null || userSessionStore.state.value.isOffline || !syncService.isNetworkAvailable()

    private fun setBanner(en: String, ar: String, isError: Boolean = false) {
        _uiState.update { it.copy(bannerMessageEn = en, bannerMessageAr = ar, isBannerError = isError) }
        userSessionStore.postBanner(en, ar, isError)
    }

    private fun setOfflineBanner() {
        setBanner(
            en = if (syncService == null) "Backend service unavailable." else "No internet connection. Check your network and try again.",
            ar = if (syncService == null) "خدمة الخادم غير متاحة." else "لا يوجد اتصال بالإنترنت. تحقق من الشبكة وحاول مرة أخرى.",
            isError = true,
        )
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
        val snap = snapshotStore.current()
        val book = snap.libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.isAvailable || book.borrowedByMe) return
        val maxLoans = snap.platformPolicy.libraryMaxActiveLoans
        val activeLoansCount = snap.libraryBooks.count { it.borrowedByMe }
        if (activeLoansCount >= maxLoans) {
            setBanner(
                en = "Borrowing limit reached ($maxLoans active loans).",
                ar = "وصلت للحد الأقصى للاستعارة ($maxLoans كتب مستعارة).",
                isError = true,
            )
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "borrow_book_$bookId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.borrowBook(bookId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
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
                                            activeLoanId = loan.effectiveId,
                                        )
                                    } else it
                                }
                            )
                        }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun returnBook(bookId: String) {
        val book = snapshotStore.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        if (!book.borrowedByMe) return
        val loanId = book.activeLoanId?.takeIf { it.isNotBlank() }
        if (loanId == null) {
            setBanner(
                en = "Loan record not found. Pull down to refresh and try again.",
                ar = "تعذر العثور على سجل الاستعارة. اسحب للأسفل للتحديث وحاول مرة أخرى.",
                isError = true,
            )
            return
        }
        executor.launch(
            scope = viewModelScope,
            actionKey = "return_book_$bookId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                when (val res = syncService!!.returnBook(loanId)) {
                    is ApiResult.Success -> {
                        if (userSessionStore.currentGeneration() != opGeneration) return@launch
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
                                            activeLoanId = null,
                                        )
                                    } else it
                                }
                            )
                        }
                    }
                    else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }

    fun reserveBook(bookId: String) {
        val book = snapshotStore.current().libraryBooks.firstOrNull { it.id == bookId } ?: return
        executor.launch(
            scope = viewModelScope,
            actionKey = "reserve_book_$bookId",
            isOffline = ::isOffline,
            currentGeneration = userSessionStore::currentGeneration,
            onOffline = ::setOfflineBanner,
        ) { opGeneration ->
            _uiState.update { it.copy(isMutating = true) }
            try {
                if (book.isReserved && !book.reservationId.isNullOrBlank()) {
                    when (val res = syncService!!.cancelReservation(book.reservationId)) {
                        is ApiResult.Success -> {
                            if (userSessionStore.currentGeneration() != opGeneration) return@launch
                            updateDataSnapshot(
                                bannerEn = "Cancelled reservation for \"${book.titleEn}\".",
                                bannerAr = "تم إلغاء حجز \"${book.titleAr}\".",
                            ) { data ->
                                data.copy(
                                    libraryBooks = data.libraryBooks.map {
                                        if (it.id == bookId) it.copy(isReserved = false, reservationId = null) else it
                                    }
                                )
                            }
                        }
                        else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    }
                } else {
                    when (val res = syncService!!.reserveBook(bookId)) {
                        is ApiResult.Success -> {
                            if (userSessionStore.currentGeneration() != opGeneration) return@launch
                            val resId = res.data.effectiveId
                            updateDataSnapshot(
                                bannerEn = "Reserved \"${book.titleEn}\".",
                                bannerAr = "تم حجز \"${book.titleAr}\".",
                            ) { data ->
                                data.copy(
                                    libraryBooks = data.libraryBooks.map {
                                        if (it.id == bookId) it.copy(isReserved = true, reservationId = resId) else it
                                    }
                                )
                            }
                        }
                        else -> if (userSessionStore.currentGeneration() == opGeneration) handleBackendFailure(res)
                    }
                }
            } finally {
                _uiState.update { it.copy(isMutating = false) }
            }
        }
    }
}
