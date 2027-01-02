package com.chooloo.www.chooloolib.ui.contacts

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.common.LoadingState
import com.chooloo.www.chooloolib.ui.components.list.ItemList
import com.chooloo.www.chooloolib.ui.components.list.ListMenuItem

private data class ContactRow(val contact: Contact, val isFavorite: Boolean)

@Composable
fun ContactsList(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyListState = rememberLazyListState(),
    items: List<Contact>,
    selectedIds: Set<Long>,
    withFavorites: Boolean = false,
    onItemClick: (Contact) -> Unit,
    onSelectClick: ((Contact) -> Unit)?,
    onCopyClick: (String) -> Unit,
    isSwipeable: Boolean,
    swipeEndAction: SwipeAction,
    swipeStartAction: SwipeAction,
    onSwipe: (String, SwipeAction) -> Unit,
    loadingState: LoadingState,
) {
    val rows = remember(items, withFavorites) {
        val favorites = if (withFavorites) {
            items.filter { it.isFavorite }.map { ContactRow(it, isFavorite = true) }
        } else {
            emptyList()
        }
        favorites + items.map { ContactRow(it, isFavorite = false) }
    }

    ItemList(
        items = rows,
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
        loadingState = loadingState,
        key = { row -> "${row.isFavorite}_${row.contact.id}" },
        loadingTitle = R.string.loading_contacts,
        emptyTitle = R.string.no_results_contacts,
        emptyIcon = Icons.Rounded.Person,
        header = { row ->
            if (row.isFavorite) "★" else row.contact.name?.firstOrNull()?.uppercase() ?: "#"
        },
        item = { row ->
            val number = row.contact.number?.takeIf(String::isNotEmpty)
            val isRowSwipeable = isSwipeable && number != null && selectedIds.isEmpty()
            ContactListItem(
                contact = row.contact,
                isSelected = row.contact.id in selectedIds,
                onClick = { onItemClick(row.contact) },
                menuItems = if (selectedIds.isEmpty()) {
                    listOfNotNull(
                        onSelectClick?.let {
                            ListMenuItem(R.string.action_select) { it(row.contact) }
                        },
                        number?.let {
                            ListMenuItem(R.string.action_copy_number) { onCopyClick(it) }
                        },
                    )
                } else {
                    emptyList()
                },
                swipeEndAction = if (isRowSwipeable) swipeEndAction else SwipeAction.OFF,
                swipeStartAction = if (isRowSwipeable) swipeStartAction else SwipeAction.OFF,
                onSwipe = { action -> number?.let { onSwipe(it, action) } },
            )
        },
    )
}
