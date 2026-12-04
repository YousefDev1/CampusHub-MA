package com.sgu.app.ui.components.feedback

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.sgu.app.ui.components.inputs.CampusTextField
import com.sgu.app.ui.theme.bi

/**
 * Reusable confirmation dialog with consistent Material 3 styling and
 * optional destructive action coloring.
 */
@Composable
fun CampusConfirmDialog(
    title: String,
    message: String? = null,
    confirmLabel: String,
    cancelLabel: String = bi("Cancel", "إلغاء"),
    confirmEnabled: Boolean = true,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!message.isNullOrBlank()) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                content?.invoke(this)
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmEnabled,
                onClick = onConfirm
            ) {
                Text(
                    text = confirmLabel,
                    color = if (isDestructive && confirmEnabled) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(cancelLabel)
            }
        }
    )
}

/**
 * Reusable single-field input dialog (e.g., ticket reply, quick creation).
 */
@Composable
fun CampusInputDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    confirmLabel: String,
    cancelLabel: String = bi("Cancel", "إلغاء"),
    singleLine: Boolean = false,
    minLines: Int = if (singleLine) 1 else 2,
    confirmEnabled: Boolean = value.isNotBlank(),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    CampusConfirmDialog(
        title = title,
        confirmLabel = confirmLabel,
        cancelLabel = cancelLabel,
        confirmEnabled = confirmEnabled,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    ) {
        CampusTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else minLines.coerceAtLeast(3)
        )
    }
}
