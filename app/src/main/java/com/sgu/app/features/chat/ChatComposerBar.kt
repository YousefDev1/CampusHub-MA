package com.sgu.app.features.chat

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.components.buttons.SguTextButton
import com.sgu.app.core.designsystem.components.cards.SguAvatar
import com.sgu.app.core.designsystem.components.feedback.SguTagChip
import com.sgu.app.core.designsystem.components.navigation.SguModalBottomSheet
import com.sgu.app.core.designsystem.components.surfaces.SguIconButton
import com.sgu.app.core.designsystem.components.surfaces.SguSurface
import com.sgu.app.core.designsystem.theme.SguSpacing
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi
import com.sgu.app.core.model.ChatAttachment
import com.sgu.app.core.model.ChatConversation
import com.sgu.app.core.model.ChatMessage
import com.sgu.app.core.model.User

@Composable
internal fun ChatComposerBar(
    draftText: String,
    onDraftChange: (String) -> Unit,
    replyingTo: ChatMessage?,
    stagedAttachment: ChatAttachment?,
    stagedPreviewBitmap: Bitmap?,
    isUploadingAttachment: Boolean,
    isArabic: Boolean,
    onCancelReply: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onOpenAttachmentPicker: () -> Unit,
    onSend: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val sendDesc = bi("Send message", "إرسال الرسالة", isArabic)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        SguSurface(
            modifier = Modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Thick,
            shape = SguSurfaceShapes.card,
            elevation = SguSurfaceElevation.floating
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (replyingTo != null) {
                    val replySender = bi(replyingTo.senderNameEn, replyingTo.senderNameAr, isArabic)
                    val replySnippet = bi(replyingTo.textEn, replyingTo.textAr, isArabic)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(surfaceColors.iconAccent.copy(alpha = 0.10f))
                            .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(34.dp)
                                .background(surfaceColors.iconAccent, RectangleShape)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bi("Replying to $replySender", "الرد على $replySender"),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = surfaceColors.iconAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = replySnippet,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDirection = TextDirection.Content
                                ),
                                color = surfaceColors.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onCancelReply,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = bi("Cancel reply", "إلغاء الرد"),
                                tint = surfaceColors.iconAccent
                            )
                        }
                    }
                    HorizontalDivider(color = surfaceColors.borderSubtle)
                }

                if (isUploadingAttachment) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = bi("Uploading attachment...", "جارٍ رفع المرفق...", isArabic),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    HorizontalDivider(color = surfaceColors.borderSubtle)
                }

                if (stagedAttachment != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (stagedPreviewBitmap != null) {
                            Image(
                                bitmap = stagedPreviewBitmap.asImageBitmap(),
                                contentDescription = stagedAttachment.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RectangleShape)
                            )
                        } else {
                            Icon(
                                imageVector = attachmentIconForType(stagedAttachment.fileType),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = "${stagedAttachment.fileName} (${stagedAttachment.fileSize})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRemoveAttachment,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = bi("Remove attachment", "إزالة المرفق"),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    HorizontalDivider(color = surfaceColors.borderSubtle)
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SguIconButton(
                        onClick = onOpenAttachmentPicker,
                        icon = Icons.Default.AttachFile,
                        contentDescription = bi("Attach file", "إرفاق ملف"),
                        tint = surfaceColors.iconAccent
                    )

                    OutlinedTextField(
                        value = draftText,
                        onValueChange = onDraftChange,
                        modifier = Modifier.weight(1f),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            textDirection = TextDirection.Content
                        ),
                        placeholder = {
                            Text(
                                text = bi("Write a message...", "اكتب رسالة...", isArabic),
                                style = MaterialTheme.typography.bodyMedium,
                                color = surfaceColors.textSecondary
                            )
                        },
                        maxLines = 4,
                        shape = RectangleShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = surfaceColors.textPrimary,
                            unfocusedTextColor = surfaceColors.textPrimary,
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            disabledBorderColor = Color.Transparent,
                            errorBorderColor = Color.Transparent,
                            focusedContainerColor = surfaceColors.inputFill,
                            unfocusedContainerColor = surfaceColors.inputFill
                        )
                    )

                    val canSend = draftText.isNotBlank() || stagedAttachment != null
                    val waGreen = Color(0xFF00A884)
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RectangleShape)
                            .background(if (canSend) waGreen else waGreen.copy(alpha = 0.45f), RectangleShape)
                            .semantics {
                                contentDescription = sendDesc
                                role = Role.Button
                            }
                            .clickable(enabled = canSend, onClick = onSend),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ConversationInfoModalSheet(
    conversation: ChatConversation,
    participantUser: User?,
    groupMembers: List<User>,
    sharedMediaCount: Int,
    isArabic: Boolean,
    onOpenSharedMedia: () -> Unit,
    onDismiss: () -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    val name = bi(conversation.participantNameEn, conversation.participantNameAr, isArabic)
    SguModalBottomSheet(
        onDismissRequest = onDismiss,
        title = bi("Conversation info", "معلومات المحادثة")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SguSpacing.md)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SguAvatar(
                    initials = conversation.avatarInitials,
                    size = 52.dp,
                    isOnline = false
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        color = surfaceColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SguTagChip(
                            text = if (conversation.isGroup) {
                                bi("Study group", "مجموعة دراسية")
                            } else {
                                conversation.participantRole.displayName(isArabic)
                            }
                        )
                        if (!conversation.courseCode.isNullOrBlank()) {
                            SguTagChip(
                                text = conversation.courseCode,
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RectangleShape,
                color = surfaceColors.fillRegular
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable(onClick = onOpenSharedMedia)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderShared,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent
                            )
                            Column {
                                Text(
                                    text = bi("Shared media, docs & links", "الوسائط والمستندات والروابط"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textPrimary
                                )
                                Text(
                                    text = bi(
                                        "$sharedMediaCount shared items",
                                        "$sharedMediaCount عناصر مشتركة"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = surfaceColors.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = bi("Open shared media", "فتح الوسائط المشتركة"),
                            tint = surfaceColors.textSecondary
                        )
                    }
                }
            }

            if (conversation.isGroup) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Groups,
                            contentDescription = null,
                            tint = surfaceColors.iconAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = bi(
                                "Participants (${groupMembers.size})",
                                "المشاركون (${groupMembers.size})"
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            color = surfaceColors.textPrimary
                        )
                    }
                    groupMembers.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SguAvatar(
                                initials = member.avatarInitials,
                                size = 36.dp,
                                isOnline = false
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = member.displayName(isArabic),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = surfaceColors.textPrimary
                                )
                                Text(
                                    text = member.role.displayName(isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = surfaceColors.textSecondary
                                )
                            }
                        }
                    }
                }
            } else if (participantUser != null) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = bi("Academic details", "البيانات الأكاديمية"),
                        style = MaterialTheme.typography.titleSmall,
                        color = surfaceColors.textPrimary
                    )
                    Text(
                        text = "${participantUser.displayFaculty(isArabic)} · ${participantUser.displayDepartment(isArabic)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = surfaceColors.textSecondary
                    )
                    val officeLocation = if (isArabic) participantUser.officeLocationAr else participantUser.officeLocationEn
                    val officeHours = if (isArabic) participantUser.officeHoursAr else participantUser.officeHoursEn
                    if (!officeLocation.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = officeLocation,
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }
                    if (!officeHours.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = surfaceColors.iconAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = officeHours,
                                style = MaterialTheme.typography.bodySmall,
                                color = surfaceColors.textSecondary
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterEnd
            ) {
                SguTextButton(
                    text = bi("Close", "إغلاق"),
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                )
            }
        }
    }
}
