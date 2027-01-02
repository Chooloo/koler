package com.chooloo.www.chooloolib.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import com.chooloo.www.chooloolib.ui.theme.Spacing
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(
    visible: Boolean,
    skipPartiallyExpanded: Boolean = false,
    onDismiss: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded)
    val isVisible by rememberUpdatedState(visible)
    var isShown by remember { mutableStateOf(false) }
    var isDismissed by remember(visible) { mutableStateOf(false) }
    LaunchedEffect(visible) {
        when {
            visible && isShown -> sheetState.show()

            visible -> isShown = true

            isShown -> try {
                sheetState.hide()
            } finally {
                if (isActive) isShown = false
            }
        }
    }

    if (isShown) {
        ReopenLostSheet(sheetState = sheetState, enabled = visible && !isDismissed)
        ModalBottomSheet(
            sheetState = sheetState,
            onDismissRequest = {
                isDismissed = true
                if (isVisible) onDismiss()
            },
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            TransparentNavigationBar()
            Box(
                modifier = Modifier.padding(
                    start = Spacing.Page,
                    end = Spacing.Page,
                    bottom = Spacing.Medium,
                ),
            ) {
                content()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReopenLostSheet(sheetState: SheetState, enabled: Boolean) {
    // WORKAROUND: Material3 can hide the sheet unasked when the keyboard resizes it on rotation.
    val scope = rememberCoroutineScope()
    val isLost = enabled &&
        sheetState.hasExpandedState &&
        !sheetState.isAnimationRunning &&
        sheetState.currentValue == SheetValue.Hidden &&
        sheetState.targetValue == SheetValue.Hidden
    LaunchedEffect(isLost) {
        if (isLost) scope.launch { sheetState.show() }
    }
}

@Composable
private fun TransparentNavigationBar() {
    // The sheet runs in its own window, which doesn't inherit the activity's navigation bar setup.
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.isNavigationBarContrastEnforced = false }
}
