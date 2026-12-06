package com.sgu.app.core.designsystem.components.surfaces

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.sgu.app.core.designsystem.components.buttons.SguDestructiveButton
import com.sgu.app.core.designsystem.components.buttons.SguPrimaryButton
import com.sgu.app.core.designsystem.components.buttons.SguTextButton
import com.sgu.app.core.designsystem.theme.DarkBackground
import com.sgu.app.core.designsystem.theme.LocalIsArabic
import com.sgu.app.core.designsystem.theme.SguGradients
import com.sgu.app.core.designsystem.theme.SguSurfaceElevation
import com.sgu.app.core.designsystem.theme.SguSurfaceShapes
import com.sgu.app.core.designsystem.theme.SguSurfaceTheme
import com.sgu.app.core.designsystem.theme.SguSurfaceTone
import com.sgu.app.core.designsystem.theme.bi

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SguBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val surfaceColors = SguSurfaceTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = SguSurfaceShapes.sheet,
        containerColor = surfaceColors.fallbackFillThick,
        contentColor = surfaceColors.textPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .width(36.dp)
                        .height(4.dp),
                    shape = SguSurfaceShapes.pill,
                    color = MaterialTheme.colorScheme.outline
                ) {}
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = surfaceColors.textPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
            content()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SguDialog(
    onDismissRequest: () -> Unit,
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    dismissLabel: String = bi("Cancel", "إلغاء", LocalIsArabic.current),
    icon: ImageVector? = null,
    isDestructive: Boolean = false
) {
    val surfaceColors = SguSurfaceTheme.colors
    Dialog(onDismissRequest = onDismissRequest) {
        SguSurface(
            modifier = modifier.fillMaxWidth(),
            tone = SguSurfaceTone.Thick,
            shape = SguSurfaceShapes.dialog,
            elevation = SguSurfaceElevation.modal
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                if (icon != null) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RectangleShape,
                        color = if (isDestructive) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isDestructive) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = surfaceColors.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = surfaceColors.textSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SguTextButton(text = dismissLabel, onClick = onDismissRequest)
                    Spacer(modifier = Modifier.width(8.dp))
                    if (isDestructive) {
                        SguDestructiveButton(text = confirmLabel, onClick = onConfirm)
                    } else {
                        SguPrimaryButton(text = confirmLabel, onClick = onConfirm)
                    }
                }
            }
        }
    }
}

@Composable
fun SguActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    prominent: Boolean = true,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !loading && isPressed) 0.98f else 1f,
        label = "sguActionButtonScale"
    )
    val surfaceColors = SguSurfaceTheme.colors
    val contentAlpha = if (enabled) 1f else 0.48f

    Surface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .outwardAmbientShadow(
                shape = SguSurfaceShapes.control,
                elevation = SguSurfaceElevation.subtle,
                color = surfaceColors.ambientShadowColor
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = contentAlpha
            },
        enabled = enabled && !loading,
        shape = SguSurfaceShapes.control,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .clip(SguSurfaceShapes.control)
                .then(
                    if (prominent) {
                        Modifier.background(SguGradients.primary, SguSurfaceShapes.control)
                    } else {
                        val isDark = MaterialTheme.colorScheme.background == DarkBackground
                        Modifier
                            .background(
                                if (isDark) Color(0xFF1A253D) else Color(0xFFE8EEF8),
                                SguSurfaceShapes.control
                            )
                            .border(
                                0.5.dp,
                                surfaceColors.controlBorder,
                                SguSurfaceShapes.control
                            )
                    }
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val labelColor = if (prominent) Color.White else surfaceColors.textPrimary
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = labelColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                } else if (leadingIcon != null) {
                    leadingIcon()
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = labelColor
                )
            }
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
    shape: Shape = RectangleShape
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed) 0.94f else 1f,
        label = "sguIconButtonScale"
    )
    val surfaceColors = SguSurfaceTheme.colors

    IconButton(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        enabled = enabled,
        interactionSource = interactionSource
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .outwardAmbientShadow(
                    shape = shape,
                    elevation = SguSurfaceElevation.subtle,
                    color = surfaceColors.ambientShadowColor
                )
                .clip(shape)
                .background(surfaceColors.fallbackFillRegular, shape)
                .border(0.5.dp, surfaceColors.controlBorder, shape),
            contentAlignment = Alignment.Center
        ) {
            if (badgeCount > 0) {
                BadgedBox(
                    badge = {
                        Badge {
                            Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = contentDescription,
                        tint = tint
                    )
                }
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint
                )
            }
        }
    }
}
