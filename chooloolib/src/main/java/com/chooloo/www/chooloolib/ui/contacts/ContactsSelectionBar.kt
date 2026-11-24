package com.chooloo.www.chooloolib.ui.contacts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.components.ConfirmDialog
import com.chooloo.www.chooloolib.ui.components.FloatingBubble
import com.chooloo.www.chooloolib.ui.components.FloatingPill
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun ContactsSelectionBar(selectedCount: Int, onClear: () -> Unit, onDelete: () -> Unit) {
    var isConfirmingDelete by rememberSaveable { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
    ) {
        FloatingBubble(
            icon = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_clear_selection),
            onClick = onClear,
        )
        FloatingPill(modifier = Modifier.weight(1f, fill = false)) {
            Text(
                text = pluralStringResource(
                    R.plurals.contacts_selected,
                    selectedCount,
                    selectedCount,
                ),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = Spacing.Medium),
            )
        }
        FloatingBubble(
            icon = Icons.Rounded.Delete,
            contentDescription = stringResource(R.string.action_delete),
            onClick = { isConfirmingDelete = true },
        )
    }
    if (isConfirmingDelete) {
        ConfirmDialog(
            title = pluralStringResource(
                R.plurals.confirm_delete_contacts_title,
                selectedCount,
                selectedCount,
            ),
            text = pluralStringResource(R.plurals.confirm_delete_contacts, selectedCount),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = onDelete,
            onDismiss = { isConfirmingDelete = false },
        )
    }
}
