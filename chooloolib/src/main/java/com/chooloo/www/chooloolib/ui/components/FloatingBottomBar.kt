package com.chooloo.www.chooloolib.ui.components

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

private const val HIDDEN_TABS_SCALE = 0.8f

@Composable
fun FloatingBottomBar(
    isSearching: Boolean,
    searchText: String,
    @StringRes searchHintRes: Int,
    onSearchOpen: () -> Unit,
    onSearchTextChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    modifier: Modifier = Modifier,
    selectionContent: @Composable (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isSelecting = selectionContent != null

    BackHandler(enabled = isSearching && !isSelecting, onBack = onSearchClose)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Spacing.Medium),
    ) {
        Reveal(
            visible = !isSearching && !isSelecting,
            modifier = Modifier.padding(end = Sizes.Bar + Spacing.Small),
            hiddenScale = HIDDEN_TABS_SCALE,
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth(),
                content = content,
            )
        }
        Reveal(visible = !isSelecting, hiddenScale = 1f) {
            FloatingSearchField(
                isOpen = isSearching,
                text = searchText,
                hintRes = searchHintRes,
                onOpen = onSearchOpen,
                onTextChange = onSearchTextChange,
                onClose = onSearchClose,
            )
        }
        selectionContent?.invoke()
    }
}
