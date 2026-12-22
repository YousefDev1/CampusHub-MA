package com.sgu.app.features.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sgu.app.core.designsystem.theme.*

/** Reusable status pill used for inline validation, error, or success feedback. */
@Composable
internal fun InlineFeedbackBanner(
    message: String,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = SguTheme.extendedColors
    val tint = when {
        isError -> MaterialTheme.colorScheme.error
        isSuccess -> extended.success
        else -> MaterialTheme.colorScheme.primary
    }
    val container = when {
        isError -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        isSuccess -> extended.successContainer
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
    }
    val icon = when {
        isError -> Icons.Rounded.ErrorOutline
        isSuccess -> Icons.Rounded.CheckCircle
        else -> Icons.Rounded.Info
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = SguSurfaceShapes.pill,
        color = container,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (isSuccess) extended.onSuccessContainer else tint,
            )
        }
    }
}
