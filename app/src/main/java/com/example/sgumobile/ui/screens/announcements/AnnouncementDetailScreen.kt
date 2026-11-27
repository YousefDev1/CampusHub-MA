package com.example.sgumobile.ui.screens.announcements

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.BookmarkBorder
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
import com.example.sgumobile.navigation.CampusRoute
import com.example.sgumobile.state.CampusAppState
import com.example.sgumobile.ui.components.CampusAvatar
import com.example.sgumobile.ui.components.CampusConfirmationDialog
import com.example.sgumobile.ui.components.CampusDestructiveButton
import com.example.sgumobile.ui.components.CampusOutlinedButton
import com.example.sgumobile.ui.components.CampusSecondaryButton
import com.example.sgumobile.ui.components.CampusTagChip
import com.example.sgumobile.ui.components.CampusTopBar
import com.example.sgumobile.ui.components.EmptyStateView
import com.example.sgumobile.ui.components.GlassCard
import com.example.sgumobile.ui.components.GlassContainer
import com.example.sgumobile.ui.components.SuccessBanner
import com.example.sgumobile.ui.theme.CampusSpacing
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.GlassIntensity
import com.example.sgumobile.ui.theme.GlassTheme
import com.example.sgumobile.ui.theme.GoldAccent
import com.example.sgumobile.ui.theme.bi

@Composable
fun AnnouncementDetailScreen(
    announcementId: String,
    appState: CampusAppState,
    modifier: Modifier = Modifier
) {
    val uiState by appState.uiState.collectAsState()
    val canManage = uiState.currentUser.role.canPostOfficialAnnouncements
    val announcement = uiState.data.announcements.firstOrNull { it.id == announcementId }

    var isBookmarked by rememberSaveable(announcementId) { mutableStateOf(false) }
    var attachmentSaved by rememberSaveable(announcementId) { mutableStateOf(false) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(announcementId) {
        if (announcement != null && !announcement.isRead) {
            appState.markAnnouncementRead(announcementId)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            CampusTopBar(
                title = bi("Announcement details", "تفاصيل الإعلان"),
                onBack = { appState.navigateBack() },
                backContentDescription = bi("Navigate back", "العودة"),
                actions = {
                    if (announcement != null) {
                        IconButton(
                            onClick = { isBookmarked = !isBookmarked },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (isBookmarked) {
                                    bi("Remove bookmark", "إزالة من المحفوظات")
                                } else {
                                    bi("Bookmark announcement", "حفظ الإعلان")
                                },
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (canManage) {
                            IconButton(
                                onClick = { appState.togglePinAnnouncement(announcement.id) },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PushPin,
                                    contentDescription = if (announcement.isPinned) {
                                        bi("Unpin announcement", "إلغاء تثبيت الإعلان")
                                    } else {
                                        bi("Pin announcement", "تثبيت الإعلان")
                                    },
                                    tint = if (announcement.isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    appState.navigateTo(CampusRoute.CreateAnnouncement(announcement.id))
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
                }
            )
        }
    ) { innerPadding ->
        if (announcement == null) {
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
            val extended = CampusTheme.extendedColors
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(CampusSpacing.screenHorizontal),
                verticalArrangement = Arrangement.spacedBy(CampusSpacing.lg)
            ) {
                if (isBookmarked) {
                    SuccessBanner(
                        message = bi(
                            "Saved to your bookmarked notices.",
                            "تم حفظ الإعلان في قائمتك المحفوظة."
                        )
                    )
                }

                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = if (announcement.isPinned) GlassIntensity.Hero else GlassIntensity.Regular,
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

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = bi(announcement.titleEn, announcement.titleAr),
                        style = MaterialTheme.typography.headlineSmall,
                        color = GlassTheme.colors.textPrimary
                    )

                    val audienceTarget = when {
                        !announcement.facultyEn.isNullOrBlank() -> bi(
                            announcement.facultyEn,
                            announcement.facultyAr ?: announcement.facultyEn
                        )
                        !announcement.departmentEn.isNullOrBlank() -> bi(
                            announcement.departmentEn,
                            announcement.departmentAr ?: announcement.departmentEn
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
                        color = GlassTheme.colors.textPrimary
                    )
                }

                // Author details card
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    intensity = GlassIntensity.UltraThin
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
                        CampusAvatar(initials = initials, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi(announcement.authorEn, announcement.authorAr),
                                style = MaterialTheme.typography.titleSmall,
                                color = GlassTheme.colors.textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CampusTagChip(
                                    text = bi(
                                        announcement.authorRole.displayNameEn,
                                        announcement.authorRole.displayNameAr
                                    )
                                )
                                Text(
                                    text = announcement.timestamp,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = GlassTheme.colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // Attachment card
                if (!announcement.attachmentName.isNullOrBlank()) {
                    GlassContainer(
                        title = bi("Attached document", "المستند المرفق"),
                        subtitle = bi("Official notice attachment", "مرفق الإعلان الرسمي")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = announcement.attachmentName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = GlassTheme.colors.textPrimary
                                    )
                                    Text(
                                        text = if (attachmentSaved) {
                                            bi("Saved for offline viewing", "تم الحفظ للعرض دون اتصال")
                                        } else {
                                            bi("PDF document · 1.4 MB", "ملف PDF · ١.٤ ميجابايت")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GlassTheme.colors.textSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            CampusSecondaryButton(
                                text = if (attachmentSaved) bi("Saved", "محفوظ") else bi("Download", "تنزيل"),
                                onClick = { attachmentSaved = !attachmentSaved },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (attachmentSaved) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                // Authorized Role Management Controls (Strict RBAC)
                if (canManage) {
                    GlassContainer(
                        title = bi("Announcement controls", "إدارة الإعلان"),
                        subtitle = bi(
                            "Visible to authorized faculty and staff roles",
                            "متاحة فقط لأعضاء هيئة التدريس والموظفين المخولين"
                        )
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CampusSecondaryButton(
                                    text = bi("Edit notice", "تعديل"),
                                    onClick = {
                                        appState.navigateTo(CampusRoute.CreateAnnouncement(announcement.id))
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                CampusOutlinedButton(
                                    text = if (announcement.isPinned) {
                                        bi("Unpin", "إلغاء التثبيت")
                                    } else {
                                        bi("Pin to top", "تثبيت بالأعلى")
                                    },
                                    onClick = { appState.togglePinAnnouncement(announcement.id) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.PushPin,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            CampusDestructiveButton(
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

                Spacer(modifier = Modifier.height(CampusSpacing.lg))
            }
        }
    }

    if (showDeleteDialog && announcement != null) {
        CampusConfirmationDialog(
            title = bi("Delete announcement?", "حذف الإعلان؟"),
            message = bi(
                "\"${announcement.titleEn}\" will be permanently removed for all recipients.",
                "سيتم حذف الإعلان \"${announcement.titleAr}\" نهائياً لجميع المستلمين."
            ),
            confirmLabel = bi("Delete announcement", "حذف الإعلان"),
            dismissLabel = bi("Cancel", "إلغاء"),
            isDestructive = true,
            onConfirm = {
                appState.deleteAnnouncement(announcement.id)
                showDeleteDialog = false
                appState.navigateBack()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}
