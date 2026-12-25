package com.chooloo.www.kontacts.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.caller.CallerScreen
import com.chooloo.www.chooloolib.ui.common.rememberExternalActions
import com.chooloo.www.chooloolib.ui.components.BottomSheet
import com.chooloo.www.chooloolib.ui.components.FloatingBubble
import com.chooloo.www.chooloolib.ui.contacts.ContactsScreen
import com.chooloo.www.chooloolib.ui.contacts.ContactsSelectionBar
import com.chooloo.www.chooloolib.ui.contacts.ContactsViewModel
import com.chooloo.www.chooloolib.ui.home.HomeScaffold
import com.chooloo.www.chooloolib.ui.preferences.PreferencesScreen

@Composable
fun MainScreen(viewModel: MainViewModel, contactsViewModel: ContactsViewModel) {
    val externalActions = rememberExternalActions()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedIds by contactsViewModel.selectedIds.collectAsStateWithLifecycle()

    HomeScaffold(
        title = stringResource(R.string.contacts),
        isSearching = uiState.isSearching,
        searchText = uiState.searchText,
        searchHintRes = R.string.hint_search_contacts,
        onSearchOpen = viewModel.search::open,
        onSearchTextChange = viewModel.search::changeText,
        onSearchClose = viewModel.search::close,
        onSettingsOpen = viewModel::onSettingsOpen,
        selectionContent = if (selectedIds.isNotEmpty()) {
            {
                ContactsSelectionBar(
                    selectedCount = selectedIds.size,
                    onClear = contactsViewModel::onSelectionCleared,
                    onDelete = contactsViewModel::onDeleteConfirmed,
                )
            }
        } else {
            null
        },
        bottomBarContent = {
            FloatingBubble(
                icon = Icons.Rounded.PersonAdd,
                contentDescription = stringResource(R.string.cd_add_contact),
                onClick = { externalActions.createContact() },
                modifier = Modifier.align(Alignment.CenterStart),
            )
        },
    ) { listPadding ->
        ContactsScreen(
            filter = uiState.searchText,
            isSelectable = true,
            contentPadding = listPadding,
            onItemClick = { viewModel.onContactSelected(it.id) },
            viewModel = contactsViewModel,
        )
    }

    BottomSheet(
        visible = uiState.isSettingsOpen,
        skipPartiallyExpanded = true,
        onDismiss = viewModel::onSettingsClose,
    ) {
        PreferencesScreen(showDialerPreferences = false)
    }

    BottomSheet(visible = uiState.selectedCaller != null, onDismiss = viewModel::onContactDismiss) {
        uiState.selectedCaller?.let {
            CallerScreen(target = it, onDismiss = viewModel::onContactDismiss)
        }
    }
}
