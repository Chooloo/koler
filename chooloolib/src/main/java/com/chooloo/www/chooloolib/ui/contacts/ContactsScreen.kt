package com.chooloo.www.chooloolib.ui.contacts

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.ui.common.rememberExternalActions
import com.chooloo.www.chooloolib.ui.components.MessageToast
import com.chooloo.www.chooloolib.ui.components.Permissioned

@Composable
fun ContactsScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyListState = rememberLazyListState(),
    filter: String,
    withFavorites: Boolean = true,
    isSelectable: Boolean = false,
    isSwipeable: Boolean = false,
    onItemClick: (Contact) -> Unit,
    viewModel: ContactsViewModel = hiltViewModel(),
) {
    Permissioned(
        permissions = listOf(Manifest.permission.READ_CONTACTS),
        optionalPermissions = listOf(Manifest.permission.WRITE_CONTACTS),
        rationaleRes = R.string.permission_rationale_contacts,
    ) {
        val externalActions = rememberExternalActions()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val selectedIds by viewModel.selectedIds.collectAsStateWithLifecycle()
        LaunchedEffect(key1 = filter) {
            viewModel.onFilterChanged(filter)
        }
        val isSelecting = selectedIds.isNotEmpty()
        BackHandler(enabled = isSelecting, onBack = viewModel::onSelectionCleared)
        MessageToast(message = uiState.message, onShown = viewModel::onMessageShown)
        ContactsList(
            modifier = modifier,
            contentPadding = contentPadding,
            state = state,
            items = uiState.items,
            selectedIds = selectedIds,
            withFavorites = withFavorites && filter.isEmpty(),
            onItemClick = {
                if (isSelecting) viewModel.onSelectionToggled(it.id) else onItemClick(it)
            },
            onSelectClick = if (isSelectable) {
                { viewModel.onSelectionToggled(it.id) }
            } else {
                null
            },
            onCopyClick = externalActions::copyToClipboard,
            isSwipeable = isSwipeable,
            swipeEndAction = uiState.swipeEndAction,
            swipeStartAction = uiState.swipeStartAction,
            onSwipe = { number, action ->
                when (action) {
                    SwipeAction.CALL -> viewModel.onCall(number)
                    SwipeAction.MESSAGE -> externalActions.openSms(number)
                    SwipeAction.NOT_SET -> viewModel.onSwipeActionNotSet()
                    SwipeAction.OFF -> Unit
                }
            },
            loadingState = uiState.loadingState,
        )
    }
}
