package com.sgu.app.ui.components.buttons

import com.sgu.app.ui.components.cards.*
import com.sgu.app.ui.components.chat.*
import com.sgu.app.ui.components.feedback.*
import com.sgu.app.ui.components.glass.*
import com.sgu.app.ui.components.inputs.*
import com.sgu.app.ui.components.media.*
import com.sgu.app.ui.components.navigation.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val DefaultButtonHeight = 48.dp
private val DefaultButtonPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)

@Composable
fun CampusPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val active = enabled && !loading
    val shape = RectangleShape
    val containerColor = when {
        !active -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        isDark -> Color(0xFF2563EB)
        else -> Color(0xFF1D4ED8)
    }
    val contentColor = if (active) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)

    Surface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = DefaultButtonHeight)
            .clip(shape),
        enabled = active,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.padding(DefaultButtonPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ButtonContent(text = text, loading = loading, leadingIcon = leadingIcon)
            }
        }
    }
}

@Composable
fun CampusSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val active = enabled && !loading
    val shape = RectangleShape
    val container = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
    val content = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

    Surface(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = DefaultButtonHeight),
        enabled = active,
        shape = shape,
        color = if (active) container else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
        contentColor = if (active) content else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        border = if (active) BorderStroke(0.5.dp, if (isDark) Color(0x24E2E8F0) else Color(0x1A0F172A)) else null
    ) {
        Box(
            modifier = Modifier.padding(DefaultButtonPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ButtonContent(text = text, loading = loading, leadingIcon = leadingIcon)
            }
        }
    }
}

@Composable
fun CampusOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val active = enabled && !loading
    val shape = RectangleShape
    val container = if (isDark) Color(0xFF1E293B) else Color(0xFFE8EEF8)
    val content = if (isDark) Color(0xFFE2E8F0) else Color(0xFF1E3A8A)

    Surface(
        onClick = onClick,
        modifier = modifier
            .defaultMinSize(minHeight = DefaultButtonHeight)
            .clip(shape),
        enabled = active,
        shape = shape,
        color = if (active) container else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
        contentColor = if (active) content else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        border = if (active) BorderStroke(0.5.dp, if (isDark) Color(0x24E2E8F0) else Color(0x1A0F172A)) else null,
        shadowElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.padding(DefaultButtonPadding),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ButtonContent(text = text, loading = loading, leadingIcon = leadingIcon)
            }
        }
    }
}

@Composable
fun CampusDestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    Button(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minHeight = DefaultButtonHeight),
        enabled = enabled && !loading,
        shape = RectangleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError
        ),
        contentPadding = DefaultButtonPadding
    ) {
        ButtonContent(text = text, loading = loading, leadingIcon = leadingIcon)
    }
}

@Composable
fun CampusTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.small
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}


@Composable
private fun ButtonContent(
    text: String,
    loading: Boolean,
    leadingIcon: (@Composable () -> Unit)?
) {
    if (loading) {
        SalheyaArcSpinner(
            modifier = Modifier.size(18.dp),
            primaryColor = LocalContentColor.current
        )
        Spacer(modifier = Modifier.width(8.dp))
    } else if (leadingIcon != null) {
        leadingIcon()
        Spacer(modifier = Modifier.width(8.dp))
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    )
}
