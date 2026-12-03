package com.sgu.app.ui.screens.library

import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.feature.communication.LibraryViewModel

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalLibrary
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.state.CampusAppState
import com.sgu.app.ui.components.cards.CampusCard
import com.sgu.app.ui.components.cards.CampusCardVariant
import com.sgu.app.ui.components.feedback.CampusConfirmationDialog
import com.sgu.app.ui.components.buttons.CampusOutlinedButton
import com.sgu.app.ui.components.buttons.CampusPrimaryButton
import com.sgu.app.ui.components.buttons.CampusSecondaryButton
import com.sgu.app.ui.components.navigation.CampusTopBar
import com.sgu.app.ui.components.feedback.EmptyStateView
import com.sgu.app.ui.components.glass.GlassCard
import com.sgu.app.ui.components.glass.GlassContainer
import com.sgu.app.ui.components.glass.GlassHeroBackdropCard
import com.sgu.app.ui.components.cards.SguMeshStyle
import com.sgu.app.ui.theme.CampusSpacing
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.CyanAccent
import com.sgu.app.ui.theme.GlassIntensity
import com.sgu.app.ui.theme.GlassShapes
import com.sgu.app.ui.theme.GlassTheme
import com.sgu.app.ui.theme.bi

@Composable
fun BookDetailScreen(
    bookId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier,
    communicationViewModel: LibraryViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val isArabic = uiState.isArabic
    val book = uiState.data.libraryBooks.firstOrNull { it.id == bookId }

    var showReturnDialog by rememberSaveable { mutableStateOf(false) }

    val bannerText = if (isArabic) uiState.lastBannerMessageAr else uiState.lastBannerMessageEn

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Book details", "تفاصيل الكتاب"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة")
            )
        }
    ) { innerPadding ->
        if (book == null) {
            EmptyStateView(
                icon = Icons.Filled.LocalLibrary,
                title = bi("Book not found", "الكتاب غير متاح"),
                description = bi(
                    "Return to the library catalog to browse available titles.",
                    "عد إلى فهرس المكتبة لتصفح العناوين المتاحة."
                ),
                actionLabel = bi("Back to catalog", "العودة للفهرس"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                if (!bannerText.isNullOrBlank()) {
                    LibraryInlineBanner(
                        message = bannerText,
                        dismissDescription = bi("Dismiss message", "إغلاق الرسالة"),
                        onDismiss = { appState.clearBannerMessage() },
                        isError = uiState.isBannerError
                    )
                }

                // Editorial Book Cover Spine Card
                val glass = GlassTheme.colors
                val coverInk = glass.textOnGradient
                GlassHeroBackdropCard(
                    modifier = Modifier.fillMaxWidth(),
                    meshStyle = SguMeshStyle.RoyalBlue,
                    shape = GlassShapes.hero,
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .fillMaxHeight()
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.extraLarge,
                                    color = Color(0x9908142E),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f))
                                ) {
                                    Text(
                                        text = bi(book.categoryEn, book.categoryAr),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = coverInk,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                BookAvailabilityPill(book = book)
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = bi(book.titleEn, book.titleAr),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = coverInk
                            )

                            Text(
                                text = bi(book.authorEn, book.authorAr),
                                style = MaterialTheme.typography.bodyMedium,
                                color = coverInk
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${book.edition} · ${book.publisher}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = coverInk
                                )
                                Text(
                                    text = book.shelfLocation,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = CyanAccent
                                )
                            }
                        }
                    }
                }

                // Availability & Interactive Actions
                GlassContainer(
                    title = bi("Availability & borrowing", "التوافر والاستعارة"),
                    subtitle = bi(
                        "${book.copiesAvailable} of ${book.totalCopies} physical copies on shelf ${book.shelfLocation}",
                        "${book.copiesAvailable} من ${book.totalCopies} نسخ ورقية متوفرة على الرف ${book.shelfLocation}"
                    ),
                    intensity = GlassIntensity.Hero
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (book.borrowedByMe && !book.dueDate.isNullOrBlank()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = CampusTheme.extendedColors.infoContainer,
                                contentColor = CampusTheme.extendedColors.onInfoContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${bi("Currently borrowed by you · Due", "الكتاب بحوزتك حالياً · موعد الإرجاع")} ${book.dueDate}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        if (book.borrowedByMe) {
                            CampusPrimaryButton(
                                text = bi("Return book", "إرجاع الكتاب"),
                                onClick = { showReturnDialog = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (book.isAvailable) {
                            CampusPrimaryButton(
                                text = bi("Borrow book (14 days)", "استعارة الكتاب (١٤ يوماً)"),
                                onClick = {
                                    communicationViewModel.borrowBook(book.id)
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            CampusOutlinedButton(
                                text = if (book.isReserved) {
                                    bi("Cancel reservation", "إلغاء الحجز")
                                } else {
                                    bi("Reserve for pickup", "حجز للاستلام")
                                },
                                onClick = { communicationViewModel.reserveBook(book.id) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (book.isReserved) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = bi(
                                    "All copies are currently checked out. Reserve a copy to join the pickup queue.",
                                    "جميع النسخ مستعارة حالياً. يمكنك حجز نسخة للانضمام لقائمة الانتظار."
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            CampusSecondaryButton(
                                text = if (book.isReserved) {
                                    bi("Cancel reservation", "إلغاء الحجز")
                                } else {
                                    bi("Reserve when available", "حجز عند التوفر")
                                },
                                onClick = { communicationViewModel.reserveBook(book.id) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (book.isReserved) Icons.Filled.BookmarkAdded else Icons.Filled.Bookmark,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Metadata
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.Regular
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BookMetaLine(
                            icon = Icons.Filled.QrCode2,
                            label = "ISBN",
                            value = book.isbn.ifBlank { "—" }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BookMetaLine(
                            icon = Icons.Filled.LocationOn,
                            label = bi("Shelf location", "موقع الرف"),
                            value = book.shelfLocation.ifBlank { bi("Central Library", "المكتبة المركزية") }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BookMetaLine(
                            icon = Icons.Filled.LocalLibrary,
                            label = bi("Publisher & edition", "الناشر والطبعة"),
                            value = listOf(book.publisher, book.edition)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .ifBlank { "—" }
                        )
                    }
                }

                // Synopsis
                if (book.descriptionEn.isNotBlank()) {
                    GlassContainer(
                        title = bi("About this book", "نبذة عن الكتاب")
                    ) {
                        Text(
                            text = bi(book.descriptionEn, book.descriptionAr.ifBlank { book.descriptionEn }),
                            style = MaterialTheme.typography.bodyLarge,
                            color = GlassTheme.colors.textPrimary
                        )
                    }
                }

                // Borrowing Policy
                GlassContainer(
                    title = bi("Borrowing policy", "سياسة الاستعارة")
                ) {
                    Text(
                        text = bi(
                            "Borrow and return transactions sync with your active library account.",
                            "تتم مزامنة عمليات الاستعارة والإرجاع مباشرة مع حساب المكتبة الجامعية."
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GlassTheme.colors.textSecondary
                    )
                }

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }

    if (showReturnDialog && book != null) {
        CampusConfirmationDialog(
            title = bi("Return \"${book.titleEn}\"?", "إرجاع \"${book.titleAr}\"؟"),
            message = bi(
                "This marks the book as returned to Central Library shelf ${book.shelfLocation} and frees one borrowing slot.",
                "سيتم تسجيل إرجاع الكتاب إلى رف المكتبة ${book.shelfLocation} وإتاحة رصيد استعارة جديد."
            ),
            confirmLabel = bi("Return book", "إرجاع الكتاب"),
            dismissLabel = bi("Cancel", "إلغاء"),
            onConfirm = {
                communicationViewModel.returnBook(book.id)
                showReturnDialog = false
            },
            onDismiss = { showReturnDialog = false }
        )
    }
}

@Composable
private fun BookMetaLine(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
