package com.chooloo.www.koler.ui.call

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing

@Composable
fun CallActions(
    actions: List<CallAction>,
    onActionClick: (CallActionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val perRow = 3
    Column(modifier = modifier.fillMaxWidth()) {
        TileRow(actions = actions.take(perRow), onActionClick = onActionClick)
        AnimatedContent(
            targetState = actions.drop(perRow),
            modifier = Modifier.fillMaxWidth(),
            transitionSpec = {
                val enteringScale = 0.9f
                fadeIn(Motion.settle()) + scaleIn(Motion.move(), enteringScale) togetherWith
                    fadeOut(Motion.settle()) using SizeTransform { _, _ -> Motion.move() }
            },
            contentKey = { row -> row.map { it.type } },
            label = "secondRow",
        ) { row ->
            LeavingBox(isLeaving = transition.targetState == EnterExitState.PostExit) {
                TileRow(
                    actions = row,
                    onActionClick = onActionClick,
                    modifier = Modifier
                        .padding(top = Spacing.Small)
                        .heightIn(min = twoLineTileHeight()),
                )
            }
        }
    }
}

@Composable
private fun twoLineTileHeight(): Dp {
    val twoLines = rememberTextMeasurer().measure("\n", MaterialTheme.typography.labelLarge)
    val labelHeight = with(LocalDensity.current) { twoLines.size.height.toDp() }
    return Sizes.CallTileIcon + Spacing.ExtraSmall + labelHeight + Spacing.Small * 2
}

@Composable
private fun TileRow(
    actions: List<CallAction>,
    onActionClick: (CallActionType) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return

    Row(
        horizontalArrangement = Arrangement.spacedBy(Spacing.Small),
        modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min),
    ) {
        actions.forEach { action ->
            CallTile(
                action = action,
                onClick = { onActionClick(action.type) },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}
