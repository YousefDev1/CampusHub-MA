package com.sgu.app.ui.components.feedback

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.sgu.app.model.GradeStatus
import com.sgu.app.ui.theme.CampusTheme
import com.sgu.app.ui.theme.LocalIsArabic
import com.sgu.app.ui.theme.bi

enum class CampusStatus(val defaultLabel: String) {
    Draft("Draft"),
    Submitted("Submitted"),
    Pending("Pending"),
    InReview("In review"),
    Approved("Approved"),
    Published("Published"),
    Rejected("Rejected"),
    Cancelled("Cancelled"),
    Completed("Completed")
}

private data class StatusVisuals(
    val containerColor: Color,
    val contentColor: Color,
    val iconColor: Color,
    val icon: ImageVector
)

@Composable
fun StatusBadge(
    status: CampusStatus,
    modifier: Modifier = Modifier,
    label: String = status.defaultLabel,
    showIcon: Boolean = true
) {
    val extended = CampusTheme.extendedColors
    val visuals = when (status) {
        CampusStatus.Draft -> StatusVisuals(
            extended.neutralContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            extended.neutral,
            Icons.Default.Edit
        )
        CampusStatus.Cancelled -> StatusVisuals(
            extended.neutralContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            extended.neutral,
            Icons.Default.Close
        )
        CampusStatus.Pending -> StatusVisuals(
            extended.warningContainer,
            extended.onWarningContainer,
            extended.warning,
            Icons.Default.Schedule
        )
        CampusStatus.InReview -> StatusVisuals(
            extended.warningContainer,
            extended.onWarningContainer,
            extended.warning,
            Icons.Default.Refresh
        )
        CampusStatus.Submitted -> StatusVisuals(
            extended.successContainer,
            extended.onSuccessContainer,
            extended.success,
            Icons.Default.Check
        )
        CampusStatus.Published -> StatusVisuals(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Default.Done
        )
        CampusStatus.Approved, CampusStatus.Completed -> StatusVisuals(
            extended.successContainer,
            extended.onSuccessContainer,
            extended.success,
            Icons.Default.Check
        )
        CampusStatus.Rejected -> StatusVisuals(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error,
            Icons.Default.Close
        )
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = visuals.containerColor
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccentSideBar(color = visuals.iconColor)
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (showIcon) {
                    Icon(
                        imageVector = visuals.icon,
                        contentDescription = null,
                        tint = visuals.iconColor,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = visuals.contentColor
                )
            }
        }
    }
}

@Composable
fun SectionAccentBar(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Column(
        modifier = modifier
            .width(6.dp)
            .height(20.dp)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .width(6.dp)
                .background(color)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .width(6.dp)
                .background(color.copy(alpha = 0.52f))
        )
    }
}

@Composable
private fun AccentSideBar(
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(4.dp)
            .fillMaxHeight()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .width(4.dp)
                .background(color.copy(alpha = 0.72f))
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .width(4.dp)
                .background(color)
        )
    }
}

@Composable
fun GlassAccentLabel(
    modifier: Modifier = Modifier,
    accentColor: Color,
    containerColor: Color = Color.White.copy(alpha = 0.14f),
    borderColor: Color? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    val border = borderColor?.let { BorderStroke(0.8.dp, it) }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentSideBar(color = accentColor)
                content()
            }
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.height(IntrinsicSize.Min),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccentSideBar(color = accentColor)
                content()
            }
        }
    }
}

@Composable
fun CampusTagChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    accentColor: Color = contentColor
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AccentSideBar(color = accentColor)
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun GradeStatusBadge(
    status: GradeStatus,
    modifier: Modifier = Modifier,
    isArabic: Boolean = LocalIsArabic.current
) {
    val (mappedStatus, label) = when (status) {
        GradeStatus.DRAFT -> CampusStatus.Draft to bi("Draft", "مسودة", isArabic)
        GradeStatus.SUBMITTED -> CampusStatus.Submitted to bi("Submitted", "مُقدّم", isArabic)
        GradeStatus.APPROVED -> CampusStatus.Approved to bi("Approved", "معتمد", isArabic)
        GradeStatus.PUBLISHED -> CampusStatus.Published to bi("Published", "منشور", isArabic)
    }
    StatusBadge(
        status = mappedStatus,
        label = label,
        modifier = modifier
    )
}
