package com.chooloo.www.chooloolib.ui.recents

import android.Manifest
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.model.RecentGroup
import com.chooloo.www.chooloolib.ui.common.rememberExternalActions
import com.chooloo.www.chooloolib.ui.components.ConfirmDialog
import com.chooloo.www.chooloolib.ui.components.MessageToast
import com.chooloo.www.chooloolib.ui.components.Permissioned

@Composable
fun RecentsScreen(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    state: LazyListState = rememberLazyListState(),
    filter: String,
    onItemClick: (RecentGroup) -> Unit,
    onEditNumberClick: (String) -> Unit,
    viewModel: RecentsViewModel = hiltViewModel(),
) {
    Permissioned(
        permissions = listOf(Manifest.permission.READ_CALL_LOG),
        optionalPermissions = listOf(Manifest.permission.WRITE_CALL_LOG),
        rationaleRes = R.string.permission_rationale_call_log,
    ) {
        val externalActions = rememberExternalActions()
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        var deleteIds by rememberSaveable { mutableStateOf<LongArray?>(null) }
        var labelNumber by rememberSaveable { mutableStateOf<String?>(null) }
        LaunchedEffect(key1 = filter) {
            viewModel.onFilterChanged(filter)
        }
        MessageToast(message = uiState.message, onShown = viewModel::onMessageShown)
        RecentsList(
            modifier = modifier,
            contentPadding = contentPadding,
            state = state,
            items = uiState.items,
            groupSimilar = uiState.isGroupRecentsEnabled && filter.isEmpty(),
            isTapToCallEnabled = uiState.isTapToCallEnabled,
            onItemClick = onItemClick,
            onCallClick = viewModel::onCallClick,
            onEditNumberClick = onEditNumberClick,
            onCopyClick = externalActions::copyToClipboard,
            onSpamClick = viewModel::onSpamToggled,
            onLabelClick = { labelNumber = it.number },
            onDeleteClick = { deleteIds = it.recents.map(Recent::id).toLongArray() },
            loadingState = uiState.loadingState,
        )
        labelNumber?.let { number ->
            NumberLabelDialog(
                number = number,
                initialLabel = uiState.items.find { it.number == number }?.label.orEmpty(),
                onSave = { viewModel.onLabelSaved(number, it) },
                onDismiss = { labelNumber = null },
            )
        }
        deleteIds?.let { ids ->
            ConfirmDialog(
                title = pluralStringResource(
                    R.plurals.confirm_delete_recents_title,
                    ids.size,
                    ids.size,
                ),
                text = stringResource(R.string.confirm_delete_recents),
                confirmLabel = stringResource(R.string.action_delete),
                onConfirm = { viewModel.onDeleteConfirmed(ids.toList()) },
                onDismiss = { deleteIds = null },
            )
        }
    }
}
