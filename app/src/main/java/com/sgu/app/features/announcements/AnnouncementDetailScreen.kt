package com.sgu.app.features.announcements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sgu.app.core.designsystem.components.buttons.SguDestructiveButton
import com.sgu.app.core.designsystem.components.buttons.SguSecondaryButton
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.EmptyStateView
import com.sgu.app.core.designsystem.components.feedback.SguConfirmationDialog
import com.sgu.app.core.designsystem.components.feedback.SguDetailSkeleton
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguTopBar
import com.sgu.app.core.designsystem.components.surfaces.SguCard
import com.sgu.app.core.designsystem.components.surfaces.SguSectionContainer
import com.sgu.app.core.designsystem.theme.GoldAccent
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.navigation.SguRoute
import com.sgu.app.state.SguAppState

@Composable
fun AnnouncementDetailScreen(
    announcementId: String,
    appState: SguAppState,
    modifier: Modifier = Modifier,
    announcementsViewModel: AnnouncementsViewModel = viewModel()
) {
    val uiState by appState.uiState.collectAsState()
    val canManage = uiState.currentUser.role.canPostOfficialAnnouncements
    val announcement = uiState.data.announcements.firstOrNull { it.id == announcementId }
    val surfaceColors = SguSurfaceTheme.colors

    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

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
                title = bi("Announcement details", "تفاصيل الإعلان"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (announcement != null && canManage) {
                        IconButton(
                            onClick = {
                                appState.navigateTo(SguRoute.CreateAnnouncement(announcement.id))
                            },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = bi("Edit announcement", "تعديل الإعلان")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (announcement == null && uiState.isInitialOrRouteLoading) {
            SguDetailSkeleton(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (announcement == null) {
            EmptyStateView(
                icon = Icons.Filled.Campaign,
                title = bi("Announcement unavailable", "الإعلان غير متاح"),
                description = bi(
                    "This notice may have been removed or archived.",
                    "ربما تم حذف هذا الإعلان أو أرشفته."
                ),
                actionLabel = bi("Back to announcements", "العودة إلى الإعلانات"),
                onAction = { appState.navigateBack() },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            val extended = SguTheme.extendedColors
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(SguSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(SguSpacing.lg)
            ) {
                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = if (announcement.isPinned) SguSurfaceTone.Hero else SguSurfaceTone.Regular,
                    accentGlow = if (announcement.isPinned) GoldAccent else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ScopePill(scope = announcement.scope, courseCode = announcement.courseCode)
                        if (announcement.isPinned) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = extended.warningContainer,
                                contentColor = extended.onWarningContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PushPin,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = bi("Pinned", "مثبت"),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        if (announcement.isRead) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = extended.successContainer,
                                contentColor = extended.onSuccessContainer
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
                                        text = bi("Read", "مقروء"),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = bi(announcement.titleEn, announcement.titleAr),
                        style = MaterialTheme.typography.headlineSmall,
                        color = surfaceColors.textPrimary
                    )

                    val audienceTarget = when {
                        !announcement.facultyEn.isNullOrBlank() -> bi(
                            announcement.facultyEn!!,
                            announcement.facultyAr ?: announcement.facultyEn!!
                        )
                        !announcement.departmentEn.isNullOrBlank() -> bi(
                            announcement.departmentEn!!,
                            announcement.departmentAr ?: announcement.departmentEn!!
                        )
                        !announcement.courseCode.isNullOrBlank() -> bi(
                            "Course ${announcement.courseCode}",
                            "مقرر ${announcement.courseCode}"
                        )
                        else -> bi("All university students & staff", "جميع طلاب وموظفي الجامعة")
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${bi("Audience:", "الجمهور المستهدف:")} $audienceTarget",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = bi(announcement.bodyEn, announcement.bodyAr),
                        style = MaterialTheme.typography.bodyLarge,
                        color = surfaceColors.textPrimary
                    )
                }

                SguCard(
                    modifier = Modifier.fillMaxWidth(),
                    tone = SguSurfaceTone.UltraThin
                ) {
                    val initials = announcement.authorEn
                        .split(" ")
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .take(2)
                        .joinToString("")
                        .ifBlank { "SG" }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SguAvatar(initials = initials, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi(announcement.authorEn, announcement.authorAr),
                                style = MaterialTheme.typography.titleSmall,
                                color = surfaceColors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SguTagChip(
                                    text = bi(
                                        announcement.authorRole.displayNameEn,
                                        announcement.authorRole.displayNameAr
                                    )
                                )
                                Text(
                                    text = announcement.timestamp,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = surfaceColors.textSecondary
                                )
                            }
                        }
                    }
                }

                if (!announcement.attachmentName.isNullOrBlank()) {
                    SguSectionContainer(
                        title = bi("Attached document", "المستند المرفق"),
                        subtitle = bi("Official notice attachment", "مرفق الإعلان الرسمي")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AttachFile,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent
                            )
                            Text(
                                text = announcement.attachmentName!!,
                                style = MaterialTheme.typography.titleSmall,
                                color = surfaceColors.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                if (canManage) {
                    SguSectionContainer(
                        title = bi("Announcement controls", "إدارة الإعلان"),
                        subtitle = bi(
                            "Visible to authorized faculty and staff roles",
                            "متاحة فقط لأعضاء هيئة التدريس والموظفين المخولين"
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SguSecondaryButton(
                                text = bi("Edit notice", "تعديل"),
                                onClick = {
                                    appState.navigateTo(SguRoute.CreateAnnouncement(announcement.id))
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            SguDestructiveButton(
                                text = bi("Delete announcement", "حذف الإعلان"),
                                onClick = { showDeleteDialog = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Delete,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(SguSpacing.lg))
            }
        }
    }

    if (showDeleteDialog && announcement != null) {
        SguConfirmationDialog(
            title = bi("Delete announcement?", "حذف الإعلان؟"),
            message = bi(
                "\"${announcement.titleEn}\" will be permanently removed for all recipients.",
                "سيتم حذف الإعلان \"${announcement.titleAr}\" نهائياً لجميع المستلمين."
            ),
            confirmLabel = bi("Delete announcement", "حذف الإعلان"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                announcementsViewModel.deleteAnnouncement(announcement.id)
                showDeleteDialog = false
                appState.navigateBack()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
