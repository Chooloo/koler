package com.chooloo.www.chooloolib.ui.home

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.common.rememberExternalActions
import com.chooloo.www.chooloolib.ui.components.FloatingBottomBar
import com.chooloo.www.chooloolib.ui.components.Reveal
import com.chooloo.www.chooloolib.ui.components.ScreenTopBar
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun HomeScaffold(
    title: String,
    isSearching: Boolean,
    searchText: String,
    @StringRes searchHintRes: Int,
    onSearchOpen: () -> Unit,
    onSearchTextChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    canAddContact: Boolean,
    onSettingsOpen: () -> Unit,
    selectionContent: @Composable (() -> Unit)?,
    bottomBarContent: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.(listPadding: PaddingValues) -> Unit,
) {
    val externalActions = rememberExternalActions()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = Spacing.Medium),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ScreenTopBar(
                title = title,
                modifier = Modifier.padding(horizontal = Spacing.Page),
                actions = {
                    Reveal(visible = canAddContact) {
                        IconButton(onClick = { externalActions.createContact() }) {
                            Icon(Icons.Rounded.PersonAdd, stringResource(R.string.cd_add_contact))
                        }
                    }
                    IconButton(onClick = onSettingsOpen) {
                        Icon(Icons.Rounded.Settings, stringResource(R.string.settings))
                    }
                },
            )
            content(
                PaddingValues(
                    start = Spacing.Page,
                    end = Spacing.Page,
                    bottom = Sizes.FloatingBarInset,
                ),
            )
        }

        FloatingBottomBar(
            isSearching = isSearching,
            searchText = searchText,
            searchHintRes = searchHintRes,
            onSearchOpen = onSearchOpen,
            onSearchTextChange = onSearchTextChange,
            onSearchClose = onSearchClose,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = Spacing.Page),
            selectionContent = selectionContent,
            content = bottomBarContent,
        )
    }
}
