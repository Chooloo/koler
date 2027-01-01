package com.chooloo.www.chooloolib.ui.recents

import android.provider.ContactsContract.CommonDataKinds.Phone
import android.text.format.DateUtils
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.RecentGroup
import com.chooloo.www.chooloolib.ui.common.Labels
import com.chooloo.www.chooloolib.ui.common.forceLtr
import com.chooloo.www.chooloolib.ui.components.Avatar
import com.chooloo.www.chooloolib.ui.components.list.ListItem
import com.chooloo.www.chooloolib.ui.components.list.ListMenuItem
import com.chooloo.www.chooloolib.ui.theme.Sizes

@Composable
fun RecentListItem(
    modifier: Modifier = Modifier,
    group: RecentGroup,
    onClick: () -> Unit = {},
    menuItems: List<ListMenuItem> = emptyList(),
) {
    val context = LocalContext.current
    val recent = group.latest
    val typeLabel = recent.numberType?.let {
        Phone.getTypeLabel(LocalResources.current, it, recent.numberLabel).toString()
    }
    val subtitle = listOfNotNull(
        stringResource(R.string.label_spam).takeIf { recent.isSpam },
        DateUtils.formatDateTime(context, recent.dateMillis, DateUtils.FORMAT_SHOW_TIME),
        group.recents.size.takeIf { it > 1 }?.let { "($it)" },
        recent.simName,
        typeLabel,
        recent.number.takeIf { recent.name != null && it.isNotEmpty() }?.forceLtr(),
    ).joinToString(" · ")

    ListItem(
        modifier = modifier.heightIn(min = Sizes.CompactListItem),
        subtitle = subtitle,
        title = recent.name
            ?: Labels.fallbackNameRes(recent.presentation)?.let { stringResource(it) }
            ?: recent.number.takeIf { it.isNotEmpty() }?.forceLtr()
            ?: stringResource(R.string.caller_unknown),
        onClick = onClick,
        menuItems = menuItems,
        startContainer = {
            Avatar(name = recent.name, photoUri = recent.photoUri, size = Sizes.AvatarSmall)
        },
        endContainer = {
            RecentTypeIcon(type = recent.type)
        },
    )
}
