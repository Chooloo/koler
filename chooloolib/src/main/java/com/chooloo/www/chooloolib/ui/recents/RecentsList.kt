package com.chooloo.www.chooloolib.ui.recents

import android.text.format.DateUtils
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.RecentPresentation
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.model.RecentGroup
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import com.chooloo.www.chooloolib.ui.common.LoadingState
import com.chooloo.www.chooloolib.ui.components.list.ItemList
import com.chooloo.www.chooloolib.ui.components.list.ListMenuItem

@Composable
fun RecentsList(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyListState = rememberLazyListState(),
    items: List<Recent>,
    groupSimilar: Boolean = false,
    isTapToCallEnabled: Boolean,
    onItemClick: (item: RecentGroup) -> Unit,
    onCallClick: (String) -> Unit,
    onEditNumberClick: (String) -> Unit,
    onCopyClick: (String) -> Unit,
    onSpamClick: (Recent) -> Unit,
    onLabelClick: (Recent) -> Unit,
    onDeleteClick: (RecentGroup) -> Unit,
    loadingState: LoadingState,
) {
    val groups = remember(items, groupSimilar) {
        if (groupSimilar) {
            RecentGroup.groupedByNumberAndDay(items)
        } else {
            RecentGroup.ungrouped(items)
        }
    }

    ItemList(
        modifier = modifier,
        contentPadding = contentPadding,
        state = state,
        loadingState = loadingState,
        emptyIcon = Icons.Rounded.History,
        loadingTitle = R.string.loading_recents,
        emptyTitle = R.string.no_results_recents,
        items = groups,
        key = { group -> group.latest.id.toString() },
        header = { group ->
            DateUtils.getRelativeTimeSpanString(
                group.latest.dateMillis,
                System.currentTimeMillis(),
                DateUtils.DAY_IN_MILLIS,
            ).toString()
        },
        item = { group ->
            val latest = group.latest
            val spamLabel =
                if (latest.isSpam) R.string.action_unmark_spam else R.string.action_mark_spam
            val labelAction =
                if (latest.label == null) R.string.action_add_label else R.string.action_edit_label
            val number = latest.number
            val isNumberShown =
                number.isNotEmpty() && latest.presentation == RecentPresentation.ALLOWED
            val isCallOnClick = isTapToCallEnabled && number.isNotEmpty()
            RecentListItem(
                group = group,
                onClick = { if (isCallOnClick) onCallClick(number) else onItemClick(group) },
                menuItems = buildList {
                    if (isCallOnClick) {
                        add(ListMenuItem(R.string.action_view_details) { onItemClick(group) })
                    }
                    if (isNumberShown && !TelecomRepository.isSipAddress(number)) {
                        add(
                            ListMenuItem(R.string.action_edit_before_calling) {
                                onEditNumberClick(number)
                            },
                        )
                    }
                    if (number.isNotEmpty()) {
                        add(ListMenuItem(R.string.action_copy_number) { onCopyClick(number) })
                        add(ListMenuItem(spamLabel) { onSpamClick(latest) })
                    }
                    val canBeLabelled =
                        latest.label != null || (latest.name == null && isNumberShown)
                    if (canBeLabelled) {
                        add(ListMenuItem(labelAction) { onLabelClick(latest) })
                    }
                    add(ListMenuItem(R.string.action_delete) { onDeleteClick(group) })
                },
            )
        },
    )
}
