package com.chooloo.www.koler.ui.call

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R

@Composable
fun CallFailureDialog(text: String, onOpenSettings: (() -> Unit)?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = onOpenSettings?.let {
            {
                TextButton(onClick = it) { Text(stringResource(R.string.action_open_settings)) }
            }
        },
    )
}
