package com.chooloo.www.koler.ui.main

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.caller.CallerScreen
import com.chooloo.www.chooloolib.ui.caller.CallerTarget
import com.chooloo.www.chooloolib.ui.components.BottomSheet
import com.chooloo.www.chooloolib.ui.contacts.ContactsScreen
import com.chooloo.www.chooloolib.ui.contacts.ContactsSelectionBar
import com.chooloo.www.chooloolib.ui.contacts.ContactsViewModel
import com.chooloo.www.chooloolib.ui.dialpad.DialpadScreen
import com.chooloo.www.chooloolib.ui.dialpad.DialpadViewModel
import com.chooloo.www.chooloolib.ui.home.HomeScaffold
import com.chooloo.www.chooloolib.ui.preferences.PreferencesScreen
import com.chooloo.www.chooloolib.ui.recents.RecentsScreen
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.koler.ui.call.CallActivity
import com.chooloo.www.koler.ui.main.MainViewModel.Tab
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    dialpadViewModel: DialpadViewModel,
    contactsViewModel: ContactsViewModel,
    onDialpadRequest: (String) -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedIds by contactsViewModel.selectedIds.collectAsStateWithLifecycle()
    val ongoingCall by viewModel.ongoingCall.collectAsStateWithLifecycle()
    val tab = uiState.tab ?: return

    val pagerState = rememberPagerState(initialPage = tab.ordinal) { Tab.entries.size }
    val recentsListState = rememberLazyListState()
    val contactsListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    NewestCallEffect(
        listState = recentsListState,
        isRecentsOpen = tab == Tab.RECENTS,
        isRequested = uiState.isNewestCallRequested,
        onShown = viewModel::onNewestCallShown,
    )
    LaunchedEffect(tab) {
        pagerState.animateScrollToPage(tab.ordinal, animationSpec = Motion.settle())
    }
    BackHandler(enabled = tab != uiState.startTab) { viewModel.onTabSelected(uiState.startTab) }

    DefaultDialerRequest()

    HomeScaffold(
        title = stringResource(if (tab == Tab.RECENTS) R.string.recents else R.string.contacts),
        isSearching = uiState.isSearching,
        searchText = uiState.searchText,
        searchHintRes = if (tab == Tab.RECENTS) {
            R.string.hint_search_recents
        } else {
            R.string.hint_search_contacts
        },
        onSearchOpen = viewModel.search::open,
        onSearchTextChange = viewModel.search::changeText,
        onSearchClose = viewModel.search::close,
        canAddContact = tab == Tab.CONTACTS,
        onSettingsOpen = viewModel::onSettingsOpen,
        selectionContent = if (tab == Tab.CONTACTS && selectedIds.isNotEmpty()) {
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
            MainNavigationBar(
                selectedTab = tab,
                position = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                onTabSelected = { selected ->
                    if (selected == tab) {
                        val listState = when (tab) {
                            Tab.RECENTS -> recentsListState
                            Tab.CONTACTS -> contactsListState
                        }
                        coroutineScope.launch { listState.animateScrollToItem(0) }
                    } else {
                        viewModel.onTabSelected(selected)
                    }
                },
                onDialpadClick = {
                    dialpadViewModel.onOpen()
                    viewModel.onDialpadOpen()
                },
            )
        },
    ) { listPadding ->
        ongoingCall?.let {
            Box(modifier = Modifier.padding(horizontal = Spacing.Page)) {
                OngoingCallBanner(
                    call = it,
                    onClick = { context.startActivity(Intent(context, CallActivity::class.java)) },
                )
            }
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f),
            beyondViewportPageCount = 0,
            verticalAlignment = Alignment.Top,
            userScrollEnabled = false,
        ) { page ->
            val pageTab = Tab.entries[page]
            val filter = if (pageTab == tab) uiState.searchText else ""
            when (pageTab) {
                Tab.RECENTS -> RecentsScreen(
                    filter = filter,
                    contentPadding = listPadding,
                    state = recentsListState,
                    onItemClick = {
                        viewModel.onCallerSelected(CallerTarget.RecentTarget(it.latest.id))
                    },
                    onEditNumberClick = onDialpadRequest,
                )

                Tab.CONTACTS -> ContactsScreen(
                    filter = filter,
                    isSelectable = true,
                    isSwipeable = true,
                    contentPadding = listPadding,
                    state = contactsListState,
                    onItemClick = { viewModel.onCallerSelected(CallerTarget.ContactTarget(it.id)) },
                    viewModel = contactsViewModel,
                )
            }
        }
    }

    BottomSheet(
        visible = uiState.isSettingsOpen,
        skipPartiallyExpanded = true,
        onDismiss = viewModel::onSettingsClose,
    ) {
        PreferencesScreen(showDialerPreferences = true)
    }

    BottomSheet(
        visible = uiState.isDialpadOpen,
        skipPartiallyExpanded = true,
        onDismiss = viewModel::onDialpadClose,
    ) {
        DialpadScreen(dialpadViewModel = dialpadViewModel)
    }

    BottomSheet(visible = uiState.selectedCaller != null, onDismiss = viewModel::onCallerDismiss) {
        uiState.selectedCaller?.let {
            CallerScreen(target = it, onDismiss = viewModel::onCallerDismiss)
        }
    }
}

@Composable
private fun NewestCallEffect(
    listState: LazyListState,
    isRecentsOpen: Boolean,
    isRequested: Boolean,
    onShown: () -> Unit,
) {
    var isLeftAtTop by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .drop(1)
            .filterNot { it }
            .collect {
                isLeftAtTop = listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
            }
    }
    LaunchedEffect(isRecentsOpen) {
        if (isRecentsOpen && isLeftAtTop) listState.requestScrollToItem(0)
    }
    LaunchedEffect(isRequested) {
        if (isRequested) {
            listState.requestScrollToItem(0)
            isLeftAtTop = true
            onShown()
        }
    }
}
