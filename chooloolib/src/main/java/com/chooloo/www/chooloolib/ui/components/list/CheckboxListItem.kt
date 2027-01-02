package com.chooloo.www.chooloolib.ui.components.list

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role

@Composable
fun CheckboxListItem(title: String, isChecked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    ListItem(
        title = title,
        modifier = Modifier.toggleable(
            value = isChecked,
            role = Role.Checkbox,
            interactionSource = interactionSource,
            onValueChange = onCheckedChange,
        ),
        startContainer = { Checkbox(checked = isChecked, onCheckedChange = null) },
        interactionSource = interactionSource,
    )
}
