package com.chooloo.www.chooloolib.ui.contacts

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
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
    onClick: () -> Unit,
    menuItems: List<ListMenuItem>,
    modifier: Modifier = Modifier,
) {
    ListItem(
        modifier = modifier.heightIn(min = Sizes.CompactListItem),
        subtitle = contact.number?.forceLtr(),
        title = contact.name ?: stringResource(id = R.string.contact_unknown_name),
        onClick = onClick,
        menuItems = menuItems,
        startContainer = {
            Avatar(name = contact.name, photoUri = contact.photoUri, size = Sizes.AvatarSmall)
        },
    )
}
