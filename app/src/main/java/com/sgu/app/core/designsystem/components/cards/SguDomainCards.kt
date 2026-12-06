package com.sgu.app.core.designsystem.components.cards

import com.sgu.app.core.designsystem.components.feedback.*
import com.sgu.app.core.designsystem.components.media.*

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.theme.SguTheme

@Composable
fun SguAvatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isOnline: Boolean = false,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    avatarRes: Int? = null,
    avatarPath: String? = null,
    avatarUrl: String? = null
) {
    val extended = SguTheme.extendedColors
    val context = LocalContext.current
    var localBitmap by remember(avatarPath) {
        mutableStateOf(
            avatarPath?.takeIf { it.isNotBlank() }?.let { path ->
                RemoteImageLoader.getCached("local:$path")?.asImageBitmap()
            }
        )
    }
    LaunchedEffect(avatarPath) {
        if (localBitmap == null && !avatarPath.isNullOrBlank()) {
            val loaded = RemoteImageLoader.loadLocalBitmap(avatarPath)
            if (loaded != null) {
                localBitmap = loaded.asImageBitmap()
            }
        }
    }
    var remoteBitmap by remember(avatarUrl) {
        mutableStateOf(
            avatarUrl?.takeIf { it.isNotBlank() }?.let { url ->
                RemoteImageLoader.getCached(url.substringBefore('?'))?.asImageBitmap()
            }
        )
    }
    LaunchedEffect(avatarUrl, localBitmap) {
        if (localBitmap == null && !avatarUrl.isNullOrBlank()) {
            val loaded = RemoteImageLoader.loadBitmap(context, avatarUrl)
            if (loaded != null) {
                remoteBitmap = loaded.asImageBitmap()
            }
        }
    }
    val resolvedBitmap = localBitmap ?: remoteBitmap
    val resolvedRes = avatarRes
    Box(modifier = modifier.size(size)) {
        Surface(
            modifier = Modifier.size(size),
            shape = CircleShape,
            color = containerColor
        ) {
            if (resolvedBitmap != null) {
                Image(
                    bitmap = resolvedBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else if (resolvedRes != null) {
                Image(
                    painter = painterResource(id = resolvedRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            } else {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = initials.take(2).uppercase(),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = contentColor
                    )
                }
            }
        }
        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .background(extended.success, RectangleShape)
            )
        }
    }
}

@Composable
fun CourseCard(
    code: String,
    title: String,
    instructor: String,
    creditsLabel: String,
    modifier: Modifier = Modifier,
    scheduleLabel: String? = null,
    onClick: (() -> Unit)? = null
) {
    SguSurfaceCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SguTagChip(text = code)
            Text(
                text = creditsLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = instructor,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!scheduleLabel.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = scheduleLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}



@Composable
fun TimetableCard(
    timeRange: String,
    courseCode: String,
    courseTitle: String,
    room: String,
    modifier: Modifier = Modifier,
    instructor: String? = null,
    onClick: (() -> Unit)? = null
) {
    SguSurfaceCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = timeRange,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$courseCode · $courseTitle",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (instructor.isNullOrBlank()) room else "$room · $instructor",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}


