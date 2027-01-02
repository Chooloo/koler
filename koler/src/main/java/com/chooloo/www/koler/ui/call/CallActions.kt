package com.chooloo.www.koler.ui.call

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import com.chooloo.www.chooloolib.ui.components.RoundAction
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun CallActions(
    actions: List<CallAction>,
    onActionClick: (CallActionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(contentAlignment = Alignment.Center, modifier = modifier.fillMaxWidth()) {
        val perRow = 3
        val rowShare = (maxWidth - Spacing.Medium * (perRow - 1)) / perRow
        val fontWidth = Sizes.CallActionWidth * LocalDensity.current.fontScale
        val cellWidth = fontWidth.coerceAtMost(rowShare)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.Large),
        ) {
            actions.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Medium)) {
                    row.forEach { action ->
                        CallActionButton(
                            action = action,
                            onClick = { onActionClick(action.type) },
                            modifier = Modifier.width(cellWidth),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallActionButton(action: CallAction, onClick: () -> Unit, modifier: Modifier) {
    val haptics = LocalHapticFeedback.current
    val toggleFeedback =
        if (action.isActive) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
    RoundAction(
        icon = action.type.icon,
        label = stringResource(action.type.labelRes),
        onClick = {
            if (action.isToggle) haptics.performHapticFeedback(toggleFeedback)
            onClick()
        },
        isHighlighted = action.isActive,
        enabled = action.isEnabled,
        modifier = modifier,
    )
}
