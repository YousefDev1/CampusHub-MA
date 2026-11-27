package com.example.sgumobile.ui.screens.library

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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.sgumobile.model.LibraryBook
import com.example.sgumobile.model.UiSimulationMode
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusCard
import com.example.sgumobile.ui.components.CampusCardVariant
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusMetricCard
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusPullToRefreshBox
import com.example.sgumobile.ui.components.CampusSearchBar
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTabBar
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.ErrorStateView
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.OfflineBanner
import com.example.sgumobile.ui.components.OfflineStateView
import com.example.sgumobile.ui.components.SkeletonCardList
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.CyanAccentContainerDark
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.NavyPrimary
import com.example.sgumobile.ui.theme.NavyPrimaryLight
import com.example.sgumobile.ui.theme.OnNavyPrimaryLight
import com.example.sgumobile.ui.theme.RoyalSecondary
import com.example.sgumobile.ui.theme.bi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PastBorrowRecord(
    val id: String,
    val titleEn: String,
    val titleAr: String,
    val authorEn: String,
    val authorAr: String,
    val borrowedDate: String,
    val returnedDate: String,
    val statusEn: String,
    val statusAr: String
)

private val sampleBorrowHistory = listOf(
    PastBorrowRecord(
        id = "hist-1",
        titleEn = "Introduction to Algorithms (4th Ed.)",
        titleAr = "مقدمة في الخوارزميات (الطبعة الرابعة)",
        authorEn = "Thomas H. Cormen et al.",
        authorAr = "توماس كورمن وآخرون",
        borrowedDate = "Oct 04, 2026",
        returnedDate = "Oct 17, 2026",
        statusEn = "Returned on time",
        statusAr = "أُعيد في الموعد"
    ),
    PastBorrowRecord(
        id = "hist-2",
        titleEn = "Operating Systems: Three Easy Pieces",
        titleAr = "نظم التشغيل: ثلاثة أجزاء ميسرة",
        authorEn = "Remzi & Andrea Arpaci-Dusseau",
        authorAr = "رمزي وأندريا أرباسي",
        borrowedDate = "Sep 15, 2026",
        returnedDate = "Sep 28, 2026",
        statusEn = "Returned on time",
        statusAr = "أُعيد في الموعد"
    )
)

@Composable
fun LibraryCatalogScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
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
    var isRefreshing by remember { mutableStateOf(false) }
    var pendingReturnBook by remember { mutableStateOf<LibraryBook?>(null) }
    val coroutineScope = rememberCoroutineScope()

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
            CampusTopBar(
                title = bi("Central library", "المكتبة المركزية"),
                subtitle = bi(
                    "${books.count { it.isAvailable }} titles available · ${borrowedBooks.size}/4 borrowed",
                    "${books.count { it.isAvailable }} عناوين متاحة · ${borrowedBooks.size}/٤ مستعارة"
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
            CampusTabBar(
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
                    modifier = Modifier.padding(
                        horizontal = CampusSpacing.screenHorizontal,
                        vertical = CampusSpacing.sm
                    )
                )
            }

            when (uiState.simulationMode) {
                UiSimulationMode.LOADING -> SkeletonCardList(
                    count = 4,
                    modifier = Modifier.padding(CampusSpacing.screenHorizontal)
                )
                UiSimulationMode.EMPTY -> EmptyStateView(
                    icon = Icons.Filled.LocalLibrary,
                    title = bi("Library catalog empty", "فهرس المكتبة فارغ"),
                    description = bi(
                        "Books and digital references will appear here once indexed.",
                        "ستظهر الكتب والمراجع الرقمية هنا فور فهرستها."
                    ),
                    actionLabel = bi("Reload catalog", "تحديث الفهرس"),
                    onAction = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.ERROR -> ErrorStateView(
                    title = bi("Unable to reach library catalog", "تعذر الاتصال بفهرس المكتبة"),
                    description = bi("Check your connection and try again.", "تحقق من اتصالك وأعد المحاولة."),
                    retryLabel = bi("Try again", "إعادة المحاولة"),
                    onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                    modifier = Modifier.fillMaxSize()
                )
                UiSimulationMode.OFFLINE -> Column(modifier = Modifier.fillMaxSize()) {
                    OfflineBanner(
                        message = bi(
                            "You are offline. Borrow and reserve actions require a connection.",
                            "أنت غير متصل. تتطلب الاستعارة والحجز اتصالاً بالشبكة."
                        ),
                        modifier = Modifier.padding(
                            horizontal = CampusSpacing.screenHorizontal,
                            vertical = CampusSpacing.sm
                        )
                    )
                    OfflineStateView(
                        title = bi("Library catalog offline", "فهرس المكتبة غير متصل"),
                        description = bi("Reconnect to check live shelf availability.", "أعد الاتصال للتحقق من توافر النسخ."),
                        retryLabel = bi("Reconnect", "إعادة الاتصال"),
                        onRetry = { appState.setSimulationMode(UiSimulationMode.NORMAL) },
                        modifier = Modifier.weight(1f)
                    )
                }
                UiSimulationMode.NORMAL -> {
                    CampusPullToRefreshBox(
                        isRefreshing = isRefreshing,
                        onRefresh = {
                            coroutineScope.launch {
                                isRefreshing = true
                                delay(450)
                                isRefreshing = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (selectedTab) {
                            0 -> {
                                // Catalog Tab
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
                                ) {
                                    item(key = "lib_search_filters") {
                                        Column(verticalArrangement = Arrangement.spacedBy(CampusSpacing.sm)) {
                                            CampusSearchBar(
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
                                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
                                            ) {
                                                categories.forEach { (en, ar) ->
                                                    FilterChip(
                                                        selected = selectedCategory == en,
                                                        onClick = { selectedCategory = en },
                                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = GlassTheme.colors.fillUltraThin,
                                                            labelColor = GlassTheme.colors.textPrimary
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
                                                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.sm)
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
                                                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            containerColor = GlassTheme.colors.fillUltraThin,
                                                            labelColor = GlassTheme.colors.textPrimary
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
                                                onClick = { appState.navigateTo(CampusRoute.BookDetail(book.id)) }
                                            )
                                        }
                                    }
                                }
                            }

                            1 -> {
                                // My Borrowed Books Tab
                                BorrowedBooksContent(
                                    borrowedBooks = borrowedBooks,
                                    reservedBooks = reservedBooks,
                                    onOpenBook = { appState.navigateTo(CampusRoute.BookDetail(it.id)) },
                                    onRequestReturn = { pendingReturnBook = it },
                                    onCancelReserve = { appState.reserveBook(it.id) },
                                    onBrowseCatalog = { selectedTab = 0 }
                                )
                            }

                            else -> {
                                // Borrowing History & Active Requests Tab
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
                                    verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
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
                                                onClick = { appState.navigateTo(CampusRoute.BookDetail(book.id)) }
                                            )
                                        }
                                    }

                                    item(key = "past_returns_header") {
                                        Text(
                                            text = bi("Past returned loans", "الاستعارات السابقة"),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    items(sampleBorrowHistory, key = { it.id }) { rec ->
                                        CampusCard(
                                            modifier = Modifier.fillMaxWidth(),
                                            variant = CampusCardVariant.Outlined
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.History,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.secondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "${rec.borrowedDate} – ${rec.returnedDate}",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFeatureSettings = "tnum"
                                                        ),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Surface(
                                                    shape = MaterialTheme.shapes.extraLarge,
                                                    color = CampusTheme.extendedColors.successContainer,
                                                    contentColor = CampusTheme.extendedColors.onSuccessContainer
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.CheckCircle,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(12.dp)
                                                        )
                                                        Text(
                                                            text = bi(rec.statusEn, rec.statusAr),
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = bi(rec.titleEn, rec.titleAr),
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = bi(rec.authorEn, rec.authorAr),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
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
        CampusConfirmationDialog(
            title = bi("Return library book?", "إرجاع الكتاب للمكتبة؟"),
            message = bi(
                "Confirm returning \"${target.titleEn}\" to the SGU Central Library shelf ${target.shelfLocation}.",
                "تأكيد إرجاع \"${target.titleAr}\" إلى رف المكتبة المركزية ${target.shelfLocation}."
            ),
            confirmLabel = bi("Return book", "إرجاع الكتاب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.returnBook(target.id)
                pendingReturnBook = null
            },
            onDismiss = { pendingReturnBook = null }
        )
    }
}

@Composable
fun MyBorrowedBooksScreen(
    appState: CampusAppState,
    modifier: Modifier = Modifier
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
            CampusTopBar(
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
                onOpenBook = { appState.navigateTo(CampusRoute.BookDetail(it.id)) },
                onRequestReturn = { pendingReturnBook = it },
                onCancelReserve = { appState.reserveBook(it.id) },
                onBrowseCatalog = { appState.navigateTo(CampusRoute.LibraryCatalog) }
            )
        }
    }

    pendingReturnBook?.let { target ->
        CampusConfirmationDialog(
            title = bi("Return library book?", "إرجاع الكتاب للمكتبة؟"),
            message = bi(
                "Confirm returning \"${target.titleEn}\" to shelf ${target.shelfLocation}.",
                "تأكيد إرجاع \"${target.titleAr}\" إلى الرف ${target.shelfLocation}."
            ),
            confirmLabel = bi("Return book", "إرجاع الكتاب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                appState.returnBook(target.id)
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
    onOpenBook: (LibraryBook) -> Unit,
    onRequestReturn: (LibraryBook) -> Unit,
    onCancelReserve: (LibraryBook) -> Unit,
    onBrowseCatalog: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(CampusSpacing.screenHorizontal),
        verticalArrangement = Arrangement.spacedBy(CampusSpacing.md)
    ) {
        item(key = "loan_summary") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CampusSpacing.md)
            ) {
                CampusMetricCard(
                    label = bi("Active loans", "استعارات نشطة"),
                    value = "${borrowedBooks.size}/4",
                    supportingText = bi("14-day period", "مدة ١٤ يوماً"),
                    modifier = Modifier.weight(1f)
                )
                CampusMetricCard(
                    label = bi("Reserved", "محجوزة"),
                    value = reservedBooks.size.toString(),
                    supportingText = bi("Hold queue", "قائمة الحجز"),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (borrowedBooks.isEmpty()) {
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
                CampusCard(
                    modifier = Modifier.fillMaxWidth(),
                    variant = CampusCardVariant.Outlined,
                    onClick = { onOpenBook(book) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CampusTagChip(text = book.shelfLocation)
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
                                tint = CampusTheme.extendedColors.warning,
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
                        CampusSecondaryButton(
                            text = bi("Book details", "التفاصيل"),
                            onClick = { onOpenBook(book) },
                            modifier = Modifier.weight(1f)
                        )
                        CampusOutlinedButton(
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
                GlassContainer(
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
                                CampusOutlinedButton(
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

    CampusCard(
        modifier = Modifier.fillMaxWidth(),
        variant = CampusCardVariant.Outlined,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Tactile Book Spine Emblem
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
                    CampusTagChip(text = bi(book.categoryEn, book.categoryAr))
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
    val extended = CampusTheme.extendedColors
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
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = extended.successContainer,
        contentColor = extended.onSuccessContainer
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
