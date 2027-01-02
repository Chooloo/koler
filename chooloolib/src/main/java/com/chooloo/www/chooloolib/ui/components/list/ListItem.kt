package com.chooloo.www.chooloolib.ui.components.list

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ListItem as MaterialListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.pressScale

@Composable
fun ListItem(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    menuItems: List<ListMenuItem> = emptyList(),
    startContainer: @Composable (() -> Unit)? = null,
    endContainer: @Composable (() -> Unit)? = null,
    interactionSource: MutableInteractionSource? = null,
) {
    val rowInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    var isMenuOpen by remember { mutableStateOf(false) }

    Box {
        MaterialListItem(
            headlineContent = {
                Text(text = title, maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            supportingContent = subtitle?.let {
                { Text(text = it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            },
            leadingContent = startContainer,
            trailingContent = endContainer,
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier
                .pressScale(rowInteractionSource, Motion.PRESSED_ROW_SCALE)
                .clip(MaterialTheme.shapes.extraLarge)
                .then(modifier)
                .then(
                    if (onClick != null) {
                        Modifier.combinedClickable(
                            role = Role.Button,
                            onClick = onClick,
                            onLongClick = { isMenuOpen = true }
                                .takeIf { menuItems.isNotEmpty() },
                            interactionSource = rowInteractionSource,
                        )
                    } else {
                        Modifier
                    },
                ),
        )
        if (menuItems.isNotEmpty()) {
            DropdownMenu(expanded = isMenuOpen, onDismissRequest = { isMenuOpen = false }) {
                menuItems.forEach { menuItem ->
                    DropdownMenuItem(
                        text = { Text(stringResource(menuItem.labelRes)) },
                        onClick = {
                            isMenuOpen = false
                            menuItem.onClick()
                        },
                    )
                }
            }
        }
    }
}
