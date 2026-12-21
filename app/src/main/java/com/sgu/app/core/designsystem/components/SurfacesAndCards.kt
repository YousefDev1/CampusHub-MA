package com.sgu.app.core.designsystem.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import com.sgu.app.core.designsystem.theme.*

enum class SguCardVariant { Elevated, Outlined, Tonal }

@Composable
fun SguScreenBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier = modifier.background(Color(0xFFF5F7FA)), content = content)
}

@Composable
fun SguSurface(
    modifier: Modifier = Modifier,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    shape: Shape = RoundedCornerShape(14.dp),
    elevation: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val cardElevation = if (tone == SguSurfaceTone.UltraThin) 0.dp else elevation.coerceAtMost(2.dp)
    Surface(
        modifier = modifier,
        shape = shape,
        color = Color.White,
        shadowElevation = cardElevation,
        border = BorderStroke(0.5.dp, SguSurfaceTheme.colors.hairlineBorder),
    ) {
        Box(content = content)
    }
}

@Composable
fun SguCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    shape: Shape = RoundedCornerShape(14.dp),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val cardElevation = if (tone == SguSurfaceTone.UltraThin) 0.dp else 1.dp
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = Color.White,
            shadowElevation = cardElevation,
            border = BorderStroke(0.5.dp, SguSurfaceTheme.colors.hairlineBorder),
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = Color.White,
            shadowElevation = cardElevation,
            border = BorderStroke(0.5.dp, SguSurfaceTheme.colors.hairlineBorder),
        ) {
            Column(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun SguSurfaceCard(
    modifier: Modifier = Modifier,
    variant: SguCardVariant = SguCardVariant.Outlined,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tone = if (variant == SguCardVariant.Outlined) SguSurfaceTone.UltraThin else SguSurfaceTone.Regular
    SguCard(modifier = modifier, onClick = onClick, tone = tone, content = content)
}

@Composable
fun SguSectionContainer(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    tone: SguSurfaceTone = SguSurfaceTone.Regular,
    content: @Composable ColumnScope.() -> Unit,
) {
    SguCard(modifier = modifier.fillMaxWidth(), tone = tone) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = SguSurfaceTheme.colors.textPrimary)
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = SguSurfaceTheme.colors.textSecondary)
                }
            }
            trailing?.invoke()
        }
        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SguBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val surfaceColors = SguSurfaceTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        containerColor = Color.White,
        contentColor = surfaceColors.textPrimary,
        dragHandle = {
            Box(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                Surface(modifier = Modifier.width(36.dp).height(4.dp), shape = CircleShape, color = MaterialTheme.colorScheme.outlineVariant) {}
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            if (!title.isNullOrBlank()) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = surfaceColors.textPrimary)
                Spacer(modifier = Modifier.height(12.dp))
            }
            content()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SguIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = SguSurfaceTheme.colors.iconAccent,
    badgeCount: Int = 0,
    shape: Shape = RectangleShape,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(shape)
                .background(Color.White, shape)
                .border(0.5.dp, SguSurfaceTheme.colors.controlBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (badgeCount > 0) {
                BadgedBox(badge = { Badge { Text(if (badgeCount > 99) "99+" else badgeCount.toString()) } }) {
                    Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
                }
            } else {
                Icon(imageVector = icon, contentDescription = contentDescription, tint = tint)
            }
        }
    }
}

@Composable
fun SguSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String = "",
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(modifier = Modifier.width(4.dp).height(18.dp).background(SguSurfaceTheme.colors.iconAccent))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = SguSurfaceTheme.colors.textPrimary,
            )
        }
        if (actionLabel.isNotBlank() && onAction != null) {
            TextButton(onClick = onAction, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
fun SguStatTileCard(
    icon: ImageVector,
    value: String,
    label: String,
    tint: Color = SguSurfaceTheme.colors.iconAccent,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    SguSurfaceCard(modifier = modifier, variant = SguCardVariant.Elevated, onClick = onClick) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.height(SguSpacing.xs))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SguEntityCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    SguSurfaceCard(modifier = modifier, variant = SguCardVariant.Outlined, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!subtitle.isNullOrBlank()) {
                    Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            trailing?.invoke()
        }
        if (actions != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(SguSpacing.xs), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

private fun courseVisualStyle(code: String): Triple<Color, Color, ImageVector> {
    val upper = code.trim().uppercase()
    return when {
        upper.startsWith("AI") -> Triple(Color(0xFF4C1D95), Color(0xFF7C3AED), Icons.Default.AutoAwesome)
        upper.startsWith("CS") || upper.startsWith("SE") -> Triple(Color(0xFF1E3A8A), Color(0xFF2563EB), Icons.Default.Code)
        upper.startsWith("CE") || upper.startsWith("EE") -> Triple(Color(0xFF0F766E), Color(0xFF0891B2), Icons.Default.Memory)
        upper.startsWith("BIS") || upper.startsWith("ACC") -> Triple(Color(0xFF065F46), Color(0xFF059669), Icons.Default.AccountBalance)
        upper.startsWith("MED") -> Triple(Color(0xFF881337), Color(0xFFE11D48), Icons.Default.MedicalServices)
        upper.startsWith("PH") -> Triple(Color(0xFF92400E), Color(0xFFD97706), Icons.Default.Science)
        else -> Triple(Color(0xFF1E293B), Color(0xFF3B82F6), Icons.Default.School)
    }
}

@Composable
fun CourseGridCard(
    code: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    onClick: () -> Unit,
    topEndActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val (startColor, endColor, artworkIcon) = courseVisualStyle(code)
    val shape = RoundedCornerShape(16.dp)
    Card(
        modifier = modifier.fillMaxWidth().height(156.dp).clip(shape).clickable(onClick = onClick),
        shape = shape,
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(startColor, endColor)))) {
            Icon(
                imageVector = artworkIcon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.16f),
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 10.dp, end = 10.dp).size(72.dp),
            )
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.08f), Color.Black.copy(alpha = 0.56f)))
                )
            )
            Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.22f)) {
                        Text(
                            text = code.ifBlank { "COURSE" },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                        )
                    }
                    if (topEndActions != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically, content = topEndActions)
                    } else if (!badge.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.30f)) {
                            Text(text = badge, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), maxLines = 1)
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (subtitle.isNotBlank()) {
                        Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.86f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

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
    avatarUrl: String? = null,
) {
    val context = LocalContext.current
    var localBitmap by remember(avatarPath) {
        mutableStateOf(avatarPath?.takeIf { it.isNotBlank() }?.let { RemoteImageLoader.getCached("local:$it")?.asImageBitmap() })
    }
    LaunchedEffect(avatarPath) {
        if (localBitmap == null && !avatarPath.isNullOrBlank()) {
            RemoteImageLoader.loadLocalBitmap(avatarPath)?.let { localBitmap = it.asImageBitmap() }
        }
    }
    var remoteBitmap by remember(avatarUrl) {
        mutableStateOf(avatarUrl?.takeIf { it.isNotBlank() }?.let { RemoteImageLoader.getCached(it.substringBefore('?'))?.asImageBitmap() })
    }
    LaunchedEffect(avatarUrl, localBitmap) {
        if (localBitmap == null && !avatarUrl.isNullOrBlank()) {
            RemoteImageLoader.loadBitmap(context, avatarUrl)?.let { remoteBitmap = it.asImageBitmap() }
        }
    }
    val resolvedBitmap = localBitmap ?: remoteBitmap
    Box(modifier = modifier.size(size)) {
        Surface(modifier = Modifier.size(size), shape = CircleShape, color = containerColor) {
            when {
                resolvedBitmap != null -> Image(bitmap = resolvedBitmap, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                avatarRes != null -> Image(painter = painterResource(id = avatarRes), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape))
                else -> Box(contentAlignment = Alignment.Center) {
                    Text(text = initials.take(2).uppercase(), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = contentColor)
                }
            }
        }
        if (isOnline) {
            Box(modifier = Modifier.size(10.dp).align(Alignment.BottomEnd).clip(CircleShape).background(Color(0xFF15803D)))
        }
    }
}
