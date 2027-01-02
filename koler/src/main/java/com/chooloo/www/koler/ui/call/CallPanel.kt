package com.chooloo.www.koler.ui.call

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.chooloo.www.chooloolib.ui.theme.Corners
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.koler.domain.enum.CallsState

@Composable
fun CallPanel(
    callsState: CallsState,
    callId: String?,
    actions: List<CallAction>,
    isSwipeToAnswerEnabled: Boolean,
    onActionClick: (CallActionType) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = PanelCard(
        mode = when {
            callsState != CallsState.INCOMING -> CallButtonsMode.END
            isSwipeToAnswerEnabled -> CallButtonsMode.SWIPE_TO_ANSWER
            else -> CallButtonsMode.TAP_TO_ANSWER
        },
        callId = callId,
        actions = if (callsState.hasActions) actions else emptyList(),
    )
    AnimatedContent(
        targetState = card.takeUnless { callsState.isEnded },
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            fadeIn(Motion.settle()) +
                expandVertically(Motion.settle(), Alignment.Top, clip = false) togetherWith
                fadeOut(Motion.settle()) +
                shrinkVertically(Motion.settle(), Alignment.Top, clip = false) using null
        },
        contentKey = { it != null },
        label = "panel",
    ) { shownCard ->
        LeavingBox(isLeaving = transition.targetState == EnterExitState.PostExit) {
            shownCard?.let { PanelCardContent(it, onActionClick, onAccept, onDecline, onHangup) }
        }
    }
}

@Composable
internal fun LeavingBox(isLeaving: Boolean, content: @Composable () -> Unit) {
    Box(
        propagateMinConstraints = true,
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(isLeaving) {
                if (!isLeaving) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
            .then(if (isLeaving) Modifier.clearAndSetSemantics {} else Modifier),
    ) {
        content()
    }
}

private data class PanelCard(
    val mode: CallButtonsMode,
    val callId: String?,
    val actions: List<CallAction>,
)

@Composable
private fun PanelCardContent(
    card: PanelCard,
    onActionClick: (CallActionType) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(Corners.CallPanel),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(modifier = Modifier.padding(Spacing.Page)) {
            val tileRoom = Sizes.CallTileMin + Spacing.Small
            val swipeTravel = ((maxHeight - Sizes.ButtonLarge - tileRoom) / 2)
                .coerceIn(Sizes.SwipeTravelMin, Sizes.SwipeTravel)
            Column {
                PanelTiles(
                    actions = card.actions,
                    onActionClick = onActionClick,
                    modifier = Modifier.weight(1f, fill = false),
                )
                CallButtons(
                    mode = card.mode,
                    callId = card.callId,
                    swipeTravel = swipeTravel,
                    onAccept = onAccept,
                    onDecline = onDecline,
                    onHangup = onHangup,
                )
            }
        }
    }
}

@Composable
private fun PanelTiles(
    actions: List<CallAction>,
    onActionClick: (CallActionType) -> Unit,
    modifier: Modifier,
) {
    AnimatedContent(
        targetState = actions,
        modifier = modifier.fillMaxWidth(),
        transitionSpec = {
            fadeIn(Motion.settle()) togetherWith fadeOut(Motion.settle()) using
                SizeTransform { _, _ -> Motion.move() }
        },
        contentKey = { it.firstOrNull()?.type },
        label = "tiles",
    ) { shownActions ->
        LeavingBox(isLeaving = transition.targetState == EnterExitState.PostExit) {
            if (shownActions.isNotEmpty()) {
                CallActions(
                    actions = shownActions,
                    onActionClick = onActionClick,
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = Spacing.Small),
                )
            }
        }
    }
}
