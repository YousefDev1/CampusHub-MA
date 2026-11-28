package com.sgu.app.ui.components.cards

import com.sgu.app.ui.components.buttons.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sgu.app.ui.theme.CampusTheme

enum class TimelineStepState {
    Completed,
    Current,
    Upcoming,
    Error
}

data class TimelineItemData(
    val title: String,
    val subtitle: String? = null,
    val timestamp: String? = null,
    val actor: String? = null,
    val state: TimelineStepState = TimelineStepState.Upcoming
)

@Composable
fun CampusTimeline(
    items: List<TimelineItemData>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            CampusTimelineItem(
                item = item,
                isLast = index == items.lastIndex
            )
        }
    }
}

@Composable
fun CampusTimelineItem(
    item: TimelineItemData,
    isLast: Boolean,
    modifier: Modifier = Modifier
) {
    val extended = CampusTheme.extendedColors
    val nodeColor = when (item.state) {
        TimelineStepState.Completed -> extended.success
        TimelineStepState.Current -> MaterialTheme.colorScheme.primary
        TimelineStepState.Upcoming -> MaterialTheme.colorScheme.outline
        TimelineStepState.Error -> MaterialTheme.colorScheme.error
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxHeight()
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .then(
                        if (item.state == TimelineStepState.Upcoming) {
                            Modifier
                                .background(MaterialTheme.colorScheme.surface, CircleShape)
                                .border(2.dp, nodeColor, CircleShape)
                        } else {
                            Modifier.background(nodeColor, CircleShape)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                when (item.state) {
                    TimelineStepState.Completed -> Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = extended.onSuccess,
                        modifier = Modifier.size(14.dp)
                    )
                    TimelineStepState.Error -> Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(14.dp)
                    )
                    TimelineStepState.Current -> Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(MaterialTheme.colorScheme.onPrimary, CircleShape)
                    )
                    TimelineStepState.Upcoming -> Unit
                }
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (item.state == TimelineStepState.Upcoming) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                if (!item.timestamp.isNullOrBlank()) {
                    Text(
                        text = item.timestamp,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!item.subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!item.actor.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.actor,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
