package com.sgu.app.core.designsystem.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sgu.app.core.model.GradeStatus
import com.sgu.app.core.designsystem.theme.LocalIsArabic
import com.sgu.app.core.designsystem.theme.SguTheme
import com.sgu.app.core.designsystem.theme.bi

enum class SguStatus(val defaultLabel: String) {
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
    status: SguStatus,
    modifier: Modifier = Modifier,
    label: String = status.defaultLabel,
    showIcon: Boolean = true
) {
    val extended = SguTheme.extendedColors
    val visuals = when (status) {
        SguStatus.Draft -> StatusVisuals(
            extended.neutralContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            extended.neutral,
            Icons.Default.Edit
        )
        SguStatus.Cancelled -> StatusVisuals(
            extended.neutralContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            extended.neutral,
            Icons.Default.Close
        )
        SguStatus.Pending -> StatusVisuals(
            extended.warningContainer,
            extended.onWarningContainer,
            extended.warning,
            Icons.Default.Schedule
        )
        SguStatus.InReview -> StatusVisuals(
            extended.warningContainer,
            extended.onWarningContainer,
            extended.warning,
            Icons.Default.Refresh
        )
        SguStatus.Submitted -> StatusVisuals(
            extended.successContainer,
            extended.onSuccessContainer,
            extended.success,
            Icons.Default.Check
        )
        SguStatus.Published -> StatusVisuals(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary,
            Icons.Default.Done
        )
        SguStatus.Approved, SguStatus.Completed -> StatusVisuals(
            extended.successContainer,
            extended.onSuccessContainer,
            extended.success,
            Icons.Default.Check
        )
        SguStatus.Rejected -> StatusVisuals(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            MaterialTheme.colorScheme.error,
            Icons.Default.Close
        )
    }

    Surface(
        modifier = modifier,
        shape = RectangleShape,
        color = visuals.containerColor
    ) {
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
                color = visuals.contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun SguSectionAccentBar(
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
fun SguTagChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer
) {
    if (text.isBlank()) return
    Surface(
        modifier = modifier,
        shape = RectangleShape,
        color = containerColor
    ) {
        Text(
            text = text.trim(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun GradeStatusBadge(
    status: GradeStatus,
    modifier: Modifier = Modifier,
    isArabic: Boolean = LocalIsArabic.current
) {
    val (mappedStatus, label) = when (status) {
        GradeStatus.DRAFT -> SguStatus.Draft to bi("Draft", "مسودة", isArabic)
        GradeStatus.SUBMITTED -> SguStatus.Submitted to bi("Submitted", "مُقدّم", isArabic)
        GradeStatus.APPROVED -> SguStatus.Approved to bi("Approved", "معتمد", isArabic)
        GradeStatus.PUBLISHED -> SguStatus.Published to bi("Published", "منشور", isArabic)
    }
    StatusBadge(
        status = mappedStatus,
        label = label,
        modifier = modifier
    )
}
