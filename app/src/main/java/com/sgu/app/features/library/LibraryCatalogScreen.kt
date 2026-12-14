package com.sgu.app.features.library

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguOutlinedButton
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.cards.SguCardVariant
import com.sgu.app.core.designsystem.components.cards.SguMetricCard
import com.sgu.app.core.designsystem.components.cards.SguSurfaceCard
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.ErrorStateView
import com.sgu.app.core.designsystem.components.feedback.OfflineBanner
import com.sgu.app.core.designsystem.components.feedback.OfflineStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.feedback.SkeletonCardList
import com.sgu.app.core.designsystem.components.inputs.SguSearchBar
import com.sgu.app.core.designsystem.components.navigation.SguTabBar
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.theme.CyanAccentContainerDark
import com.sgu.app.core.designsystem.theme.NavyPrimary
import com.sgu.app.core.designsystem.theme.NavyPrimaryLight
import com.sgu.app.core.designsystem.theme.OnNavyPrimaryLight
import com.sgu.app.core.designsystem.theme.RoyalSecondary
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.LibraryBook
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

@Composable
fun LibraryCatalogScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    libraryViewModel: LibraryViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val books = uiState.data.libraryBooks
    val borrowedBooks = remember(books) { books.filter { it.borrowedByMe } }
    val reservedBooks = remember(books) { books.filter { it.isReserved } }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Catalog, 1 = My borrowed, 2 = History
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("ALL") }
    var availabilityFilter by rememberSaveable { mutableIntStateOf(0) } // 0 = All, 1 = Available now, 2 = Reserved
    var pendingReturnBook by remember { mutableStateOf<LibraryBook?>(null) }

    val categories = remember(books) {
        listOf("ALL" to "الكل") + books.map { it.categoryEn to it.categoryAr }.distinctBy { it.first }
    }

    val filteredCatalog = remember(books, searchQuery, selectedCategory, availabilityFilter) {
        val q = searchQuery.trim().lowercase()
        books.filter { book ->
            val matchesCat = selectedCategory == "ALL" || book.categoryEn == selectedCategory
            val matchesAvail = when (availabilityFilter) {
                1 -> book.isAvailable
                2 -> book.isReserved
                else -> true
            }
            val matchesQ = q.isEmpty() ||
                book.titleEn.lowercase().contains(q) ||
                book.titleAr.lowercase().contains(q) ||
                book.authorEn.lowercase().contains(q) ||
                book.authorAr.lowercase().contains(q) ||
                book.isbn.lowercase().contains(q) ||
                book.categoryEn.lowercase().contains(q) ||
                book.categoryAr.lowercase().contains(q) ||
                book.shelfLocation.lowercase().contains(q)
            matchesCat && matchesAvail && matchesQ
        }
    }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            val maxLoans = uiState.data.platformPolicy.libraryMaxActiveLoans
            SguTopBar(
                title = bi("Central library", "المكتبة المركزية"),
                subtitle = bi(
                    "${books.count { it.isAvailable }} titles available · ${borrowedBooks.size}/$maxLoans borrowed",
                    "${books.count { it.isAvailable }} عناوين متاحة · ${borrowedBooks.size}/$maxLoans مستعارة"
                ),
                onBack = if (uiState.backStack.size > 1) {
                    { appState.navigateBack() }
                } else null,
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SguTabBar(
                tabs = listOf(
                    bi("Catalog", "الفهرس"),
                    bi("Borrowed (${borrowedBooks.size})", "المستعارة (${borrowedBooks.size})"),
                    bi("History", "السجل")
                ),
                selectedIndex = selectedTab,
                onTabSelected = { selectedTab = it }
            )

            if (!bannerText.isNullOrBlank()) {
                LibraryInlineBanner(
                    message = bannerText,
                    dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                    onDismiss = { appState.clearBannerMessage() },
                    isError = uiState.isBannerError,
                    modifier = Modifier.padding(
                        horizontal = SguSpacing.screenHorizontal,
                        vertical = SguSpacing.sm
                    )
                )
            }

            val libError = if (isArabic) uiState.screenErrorAr else uiState.screenErrorEn
            when {
                uiState.isInitialOrRouteLoading && books.isEmpty() -> SkeletonCardList(
                    count = 4,
                    modifier = Modifier.padding(SguSpacing.screenHorizontal)
                )
                uiState.isOffline && books.isEmpty() -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi(
                            "You are offline. Reconnect to browse library availability.",
                            "أنت غير متصل. أعد الاتصال لعرض الكتب المتاحة."
                        ),
                        modifier = Modifier.padding(
                            horizontal = SguSpacing.screenHorizontal,
                            vertical = SguSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Library catalog offline", "فهرس المكتبة غير متصل"),
                        description = bi("Reconnect to check live shelf availability.", "أعد الاتصال للتحقق من توافر النسخ."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.refreshCurrentScreen() },
                        modifier = Modifier.weight(1f)
                    )
                }
                !libError.isNullOrBlank() && books.isEmpty() -> ErrorStateView(
                    title = bi("Unable to reach library catalog", "تعذر الاتصال بفهرس المكتبة"),
                    description = libError,
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.refreshCurrentScreen() },
                    modifier = Modifier.fillMaxSize()
                )
                books.isEmpty() -> EmptyStateView(
                    icon = Icons.Filled.LocalLibrary,
                    title = bi("Library catalog empty", "فهرس المكتبة فارغ"),
                    description = bi(
                        "Books and digital references will appear here once indexed.",
                        "ستظهر الكتب والمراجع الرقمية هنا فور فهرستها."
                    ),
                    actionLabel = bi("Reload catalog", "تحديث الفهرس"),
                    onAction = { appState.refreshCurrentScreen() },
                    modifier = Modifier.fillMaxSize()
                )
                else -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        when (selectedTab) {
                            0 -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                                    verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                                ) {
                                    item(key = "lib_search_filters") {
                                        Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.sm)) {
                                            SguSearchBar(
                                                query = searchQuery,
                                                onQueryChange = { searchQuery = it },
                                                placeholder = bi(
                                                    "Search title, author, ISBN, or shelf...",
                                                    "ابحث بالعنوان أو المؤلف أو ISBN أو الرف..."
                                                )
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                            ) {
                                                categories.forEach { (en, ar) ->
                                                    FilterChip(
                                                        selected = selectedCategory == en,
                                                        onClick = { selectedCategory = en },
                                                        border = null,
                                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                            labelColor = SguSurfaceTheme.colors.textPrimary
                                                        ),
                                                        label = {
                                                            Text(
                                                                text = if (en == "ALL") bi("All topics", "الكل") else bi(en, ar),
                                                                style = MaterialTheme.typography.labelMedium
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(SguSpacing.sm)
                                            ) {
                                                val availLabels = listOf(
                                                    bi("All statuses", "جميع الحالات"),
                                                    bi("Available now", "متاح الآن"),
                                                    bi("Reserved", "محجوز")
                                                )
                                                availLabels.forEachIndexed { idx, label ->
                                                    FilterChip(
                                                        selected = availabilityFilter == idx,
                                                        onClick = { availabilityFilter = idx },
                                                        border = null,
                                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = SguSurfaceTheme.colors.fillUltraThin,
                                                            labelColor = SguSurfaceTheme.colors.textPrimary
                                                        ),
                                                        label = {
                                                            Text(
                                                                text = label,
                                                                style = MaterialTheme.typography.labelMedium
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    if (filteredCatalog.isEmpty()) {
                                        item(key = "lib_empty_search") {
                                            EmptyStateView(
                                                icon = Icons.Filled.SearchOff,
                                                title = if (searchQuery.isNotBlank()) {
                                                    bi("No books for \"$searchQuery\"", "لا توجد كتب لـ \"$searchQuery\"")
                                                } else {
                                                    bi("No matching books", "لا توجد كتب مطابقة")
                                                },
                                                description = bi(
                                                    "Try another title, author, or clear your category and availability filters.",
                                                    "جرب عنواناً أو مؤلفاً آخر أو امسح عوامل التصفية."
                                                ),
                                                actionLabel = bi("Clear filters", "مسح التصفية"),
                                                onAction = {
                                                    searchQuery = ""
                                                    selectedCategory = "ALL"
                                                    availabilityFilter = 0
                                                }
                                            )
                                        }
                                    } else {
                                        items(filteredCatalog, key = { it.id }) { book ->
                                            LibraryBookCard(
                                                book = book,
                                                onClick = { appState.navigateTo(SguRoute.BookDetail(book.id)) }
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                BorrowedBooksContent(
                                    borrowedBooks = borrowedBooks,
                                    reservedBooks = reservedBooks,
                                    isLoading = uiState.isInitialOrRouteLoading,
                                    onOpenBook = { appState.navigateTo(SguRoute.BookDetail(it.id)) },
                                    onRequestReturn = { pendingReturnBook = it },
                                    onCancelReserve = { libraryViewModel.reserveBook(it.id) },
                                    onBrowseCatalog = { selectedTab = 0 }
                                )
                            }

                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(SguSpacing.screenHorizontal),
                                    verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
                                ) {
                                    if (reservedBooks.isNotEmpty()) {
                                        item(key = "active_reservations_header") {
                                            Text(
                                                text = bi(
                                                    "Active borrowing requests (${reservedBooks.size})",
                                                    "طلبات الحجز النشطة (${reservedBooks.size})"
                                                ),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        items(reservedBooks, key = { "res_${it.id}" }) { book ->
                                            LibraryBookCard(
                                                book = book,
                                                onClick = { appState.navigateTo(SguRoute.BookDetail(book.id)) }
                                            )
                                        }
                                    }

                                    item(key = "past_returns_header") {
                                        Text(
                                            text = bi(
                                                "Past returned loans (${uiState.data.libraryLoanHistory.size})",
                                                "الاستعارات السابقة (${uiState.data.libraryLoanHistory.size})"
                                            ),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    if (uiState.data.libraryLoanHistory.isEmpty() && uiState.isInitialOrRouteLoading) {
                                        item(key = "past_returns_loading") {
                                            SkeletonCardList(count = 3)
                                        }
                                    } else if (uiState.data.libraryLoanHistory.isEmpty()) {
                                        item(key = "past_returns_empty") {
                                            EmptyStateView(
                                                icon = Icons.Filled.History,
                                                title = bi("No returned loans yet", "لا توجد استعارات سابقة"),
                                                description = bi(
                                                    "Books you borrow and return will appear in your history here.",
                                                    "ستظهر الكتب التي استعرتها وأعدتها في هذا السجل."
                                                )
                                            )
                                        }
                                    } else {
                                        items(uiState.data.libraryLoanHistory, key = { "hist_${it.id}" }) { hist ->
                                            SguSurfaceCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                variant = SguCardVariant.Outlined
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        text = bi(hist.titleEn, hist.titleAr),
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (hist.authorEn.isNotBlank()) {
                                                        Text(
                                                            text = bi(hist.authorEn, hist.authorAr),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = listOfNotNull(
                                                                hist.borrowedDate.takeIf { it.isNotBlank() }?.let { bi("Borrowed: $it", "استعارة: $it") },
                                                                hist.returnedDate.takeIf { it.isNotBlank() }?.let { bi("Returned: $it", "إرجاع: $it") }
                                                            ).joinToString(" · "),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        SguTagChip(text = bi(hist.statusEn, hist.statusAr))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingReturnBook?.let { target ->
        SguConfirmationDialog(
            title = bi("Return library book?", "إرجاع الكتاب للمكتبة؟"),
            message = bi(
                "Confirm returning \"${target.titleEn}\" to the SGU Central Library shelf ${target.shelfLocation}.",
                "تأكيد إرجاع \"${target.titleAr}\" إلى رف المكتبة المركزية ${target.shelfLocation}."
            ),
            confirmLabel = bi("Return book", "إرجاع الكتاب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                libraryViewModel.returnBook(target.id)
                pendingReturnBook = null
            },
            onDismiss = { pendingReturnBook = null }
        )
    }
}

@Composable
fun MyBorrowedBooksScreen(
    appState: SguAppState,
    modifier: Modifier = Modifier,
    libraryViewModel: LibraryViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val books = uiState.data.libraryBooks
    val borrowedBooks = remember(books) { books.filter { it.borrowedByMe } }
    val reservedBooks = remember(books) { books.filter { it.isReserved } }
    var pendingReturnBook by remember { mutableStateOf<LibraryBook?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("My borrowed books", "الكتب المستعارة"),
                subtitle = bi(
                    "${borrowedBooks.size} of 4 borrowing slots used",
                    "${borrowedBooks.size} من ٤ كتب مسموح باستعارتها"
                ),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            BorrowedBooksContent(
                borrowedBooks = borrowedBooks,
                reservedBooks = reservedBooks,
                onOpenBook = { appState.navigateTo(SguRoute.BookDetail(it.id)) },
                onRequestReturn = { pendingReturnBook = it },
                onCancelReserve = { libraryViewModel.reserveBook(it.id) },
                onBrowseCatalog = { appState.navigateTo(SguRoute.LibraryCatalog) }
            )
        }
    }

    pendingReturnBook?.let { target ->
        SguConfirmationDialog(
            title = bi("Return library book?", "إرجاع الكتاب للمكتبة؟"),
            message = bi(
                "Confirm returning \"${target.titleEn}\" to shelf ${target.shelfLocation}.",
                "تأكيد إرجاع \"${target.titleAr}\" إلى الرف ${target.shelfLocation}."
            ),
            confirmLabel = bi("Return book", "إرجاع الكتاب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                libraryViewModel.returnBook(target.id)
                pendingReturnBook = null
            },
            onDismiss = { pendingReturnBook = null }
        )
    }
}

@Composable
private fun BorrowedBooksContent(
    borrowedBooks: List<LibraryBook>,
    reservedBooks: List<LibraryBook>,
    isLoading: Boolean = false,
    onOpenBook: (LibraryBook) -> Unit,
    onRequestReturn: (LibraryBook) -> Unit,
    onCancelReserve: (LibraryBook) -> Unit,
    onBrowseCatalog: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(SguSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
    ) {
        item(key = "loan_summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                SguMetricCard(
                    label = bi("Active loans", "استعارات نشطة"),
                    value = "${borrowedBooks.size}/4",
                    supportingText = bi("14-day period", "مدة ١٤ يوماً"),
                    modifier = Modifier.weight(1f)
                )
                SguMetricCard(
                    label = bi("Reserved", "محجوزة"),
                    value = reservedBooks.size.toString(),
                    supportingText = bi("Hold queue", "قائمة الحجز"),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (borrowedBooks.isEmpty() && isLoading) {
            item(key = "loading_borrowed") {
                SkeletonCardList(count = 3)
            }
        } else if (borrowedBooks.isEmpty()) {
            item(key = "empty_borrowed") {
                EmptyStateView(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    title = bi("No borrowed books", "لا توجد كتب مستعارة"),
                    description = bi(
                        "Explore the SGU Central Library catalog to borrow textbooks and research references.",
                        "تصفح فهرس المكتبة المركزية لاستعارة المراجع والكتب الدراسية."
                    ),
                    actionLabel = bi("Browse catalog", "تصفح الفهرس"),
                    onAction = onBrowseCatalog
                )
            }
        } else {
            items(borrowedBooks, key = { "loan_${it.id}" }) { book ->
                SguSurfaceCard(
                    modifier = Modifier.fillMaxWidth(),
                    variant = SguCardVariant.Outlined,
                    onClick = { onOpenBook(book) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SguTagChip(text = book.shelfLocation)
                        BookAvailabilityPill(book = book)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = bi(book.titleEn, book.titleAr),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = bi(book.authorEn, book.authorAr),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!book.dueDate.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = SguTheme.extendedColors.warning,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${bi("Due date:", "موعد الإرجاع:")} ${book.dueDate}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SguSecondaryButton(
                            text = bi("Book details", "التفاصيل"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.weight(1f)
                        )
                        SguOutlinedButton(
                            text = bi("Return book", "إرجاع الكتاب"),
                            onClick = { onRequestReturn(book) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (reservedBooks.isNotEmpty()) {
            item(key = "reserved_heading") {
                SguSectionContainer(
                    title = bi("Reserved books", "الكتب المحجوزة"),
                    subtitle = bi("Pickup holds at Central Library desk", "محجوزة للاستلام من مكتب المكتبة")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        reservedBooks.forEach { book ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bi(book.titleEn, book.titleAr),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = book.shelfLocation,
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                SguOutlinedButton(
                                    text = bi("Cancel hold", "إلغاء الحجز"),
                                    onClick = { onCancelReserve(book) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibraryBookCard(
    book: LibraryBook,
    onClick: () -> Unit
) {
    val spineColor = when (book.id.hashCode().and(3)) {
        0 -> NavyPrimary
        1 -> RoyalSecondary
        2 -> CyanAccentContainerDark
        else -> NavyPrimaryLight
    }
    val spineContentColor = OnNavyPrimaryLight
    val initials = book.titleEn
        .split(" ")
        .filter { it.length > 2 }
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .take(2)
        .joinToString("")
        .ifBlank { "BK" }

    SguSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        variant = SguCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                modifier = Modifier
                    .width(56.dp)
                    .height(82.dp),
                shape = MaterialTheme.shapes.small,
                color = spineColor,
                contentColor = spineContentColor
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.18f))
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = spineContentColor
                        )
                        Text(
                            text = book.shelfLocation.take(6),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = spineContentColor,
                            maxLines = 1
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTagChip(text = bi(book.categoryEn, book.categoryAr))
                    BookAvailabilityPill(book = book)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = bi(book.titleEn, book.titleAr),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = bi(book.authorEn, book.authorAr),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOn,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = book.shelfLocation,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = bi(
                            "${book.copiesAvailable}/${book.totalCopies} available",
                            "${book.copiesAvailable}/${book.totalCopies} متاح"
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
internal fun BookAvailabilityPill(book: LibraryBook) {
    val extended = SguTheme.extendedColors
    val bg: Color
    val fg: Color
    val icon: ImageVector
    val label: String
    when {
        book.borrowedByMe -> {
            bg = extended.infoContainer
            fg = extended.onInfoContainer
            icon = Icons.AutoMirrored.Filled.MenuBook
            label = bi("Borrowed", "مستعار لديك")
        }
        book.isReserved -> {
            bg = extended.warningContainer
            fg = extended.onWarningContainer
            icon = Icons.Filled.BookmarkAdded
            label = bi("Reserved", "محجوز")
        }
        book.isAvailable -> {
            bg = extended.successContainer
            fg = extended.onSuccessContainer
            icon = Icons.Filled.CheckCircle
            label = bi("Available", "متاح")
        }
        else -> {
            bg = extended.neutralContainer
            fg = extended.onNeutralContainer
            icon = Icons.Filled.Schedule
            label = bi("Checked out", "غير متاح")
        }
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = bg,
        contentColor = fg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
internal fun LibraryInlineBanner(
    message: String,
    dismissDescription: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false
) {
    val extended = SguTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (isError) MaterialTheme.colorScheme.errorContainer else extended.successContainer,
        contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else extended.onSuccessContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = dismissDescription
                )
            }
        }
    }
}
