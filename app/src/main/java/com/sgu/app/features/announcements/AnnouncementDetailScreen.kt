package com.sgu.app.features.announcements

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.UserRole
import com.sgu.app.core.model.canPostOfficialAnnouncements
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

/**
 * Clean, minimal Announcement Detail screen with automatic read-status sync.
 */
@Composable
fun AnnouncementDetailScreen(
    announcementId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val announcement = uiState.data.announcements.firstOrNull { it.id == announcementId }
    val surfaceColors = SguSurfaceTheme.colors
    val canAuthor = uiState.currentUser.role.canPostOfficialAnnouncements
    val isAdmin = uiState.currentUser.role == UserRole.ADMIN

    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(announcementId, announcement?.isRead) {
        if (announcement != null && !announcement.isRead) {
            announcementsViewModel.markAnnouncementRead(announcementId)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            SguTopBar(
                title = bi("Announcement", "الإعلان"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (canAuthor && announcement != null) {
                        if (isAdmin) {
                            IconButton(onClick = { announcementsViewModel.togglePinAnnouncement(announcementId) }) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = if (announcement.isPinned) {
                                        bi("Unpin", "إلغاء التثبيت")
                                    } else {
                                        bi("Pin", "تثبيت")
                                    }
                                )
                            }
                        }
                        IconButton(onClick = { appState.navigateTo(SguRoute.AnnouncementEditor(announcementId)) }) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit announcement", "تعديل الإعلان")
                            )
                        }
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = bi("Delete announcement", "حذف الإعلان")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (showDeleteDialog) {
            SguConfirmationDialog(
                title = bi("Delete announcement?", "حذف الإعلان؟"),
                message = bi(
                    "This announcement will be permanently removed.",
                    "سيتم حذف هذا الإعلان نهائياً."
                ),
                confirmLabel = bi("Delete", "حذف"),
                isDestructive = true,
                onConfirm = {
                    showDeleteDialog = false
                    announcementsViewModel.deleteAnnouncement(announcementId) { ok ->
                        if (ok) appState.navigateBack()
                    }
                },
                onDismiss = { showDeleteDialog = false }
            )
        }

        if (announcement == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (announcement == null) {
            EmptyStateView(
                title = bi("Announcement unavailable", "الإعلان غير متاح"),
                description = bi("This notice may have been removed.", "ربما تم حذف هذا الإعلان."),
                actionLabel = bi("Back", "العودة"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val extended = SguTheme.extendedColors
            val author = bi(announcement.authorEn, announcement.authorAr).trim()
            val meta = listOf(author, announcement.timestamp.trim()).filter { it.isNotBlank() }.joinToString(" · ")

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.md)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ScopePill(scope = announcement.scope, courseCode = announcement.courseCode)
                            if (announcement.isPinned) {
                                SguTagChip(
                                    text = bi("Pinned", "مثبت"),
                                    containerColor = extended.warningContainer,
                                    contentColor = extended.onWarningContainer
                                )
                            }
                            if (announcement.isRead) {
                                SguTagChip(
                                    text = bi("Read", "مقروء"),
                                    containerColor = extended.successContainer,
                                    contentColor = extended.onSuccessContainer
                                )
                            }
                        }

                        Text(
                            text = bi(announcement.titleEn, announcement.titleAr),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = surfaceColors.textPrimary
                        )

                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Text(
                            text = bi(announcement.bodyEn, announcement.bodyAr),
                            style = MaterialTheme.typography.bodyLarge,
                            color = surfaceColors.textPrimary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }
}
