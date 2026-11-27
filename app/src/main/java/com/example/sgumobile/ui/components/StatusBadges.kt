package com.example.sgumobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.example.sgumobile.model.GradeStatus
import com.example.sgumobile.ui.theme.CampusTheme
import com.example.sgumobile.ui.theme.LocalIsArabic
import com.example.sgumobile.ui.theme.bi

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
        shape = MaterialTheme.shapes.extraLarge,
        color = visuals.containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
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

@Composable
fun CampusTagChip(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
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
