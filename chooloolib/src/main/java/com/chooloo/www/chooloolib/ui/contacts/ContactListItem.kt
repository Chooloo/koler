package com.chooloo.www.chooloolib.ui.contacts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.common.forceLtr
import com.chooloo.www.chooloolib.ui.components.Avatar
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.components.list.ListMenuItem
import com.chooloo.www.chooloolib.ui.theme.Sizes

@Composable
fun ContactListItem(
    contact: Contact,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    menuItems: List<ListMenuItem>,
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier
            .heightIn(min = Sizes.CompactListItem)
            .semantics { if (isSelected) selected = true },
        subtitle = contact.number?.forceLtr(),
        title = contact.name ?: stringResource(id = R.string.contact_unknown_name),
        onClick = onClick,
        menuItems = menuItems,
        startContainer = {
            if (isSelected) {
                SelectedMark()
            } else {
                Avatar(name = contact.name, photoUri = contact.photoUri, size = Sizes.AvatarSmall)
            }
        },
    )
}

@Composable
private fun SelectedMark() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(Sizes.AvatarSmall)
            .background(MaterialTheme.colorScheme.primary, CircleShape),
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
        )
    }
}
