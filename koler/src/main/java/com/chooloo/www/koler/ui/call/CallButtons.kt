package com.chooloo.www.koler.ui.call

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.MultiContentMeasurePolicy
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.util.lerp
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.theme.Colors
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.Spacing
import com.chooloo.www.chooloolib.ui.theme.pressScale
import kotlin.math.roundToInt

enum class CallButtonsMode { TAP_TO_ANSWER, SWIPE_TO_ANSWER, END }

@Composable
fun CallButtons(
    mode: CallButtonsMode,
    callId: String?,
    swipeTravel: Dp,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onHangup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var ringingMode by remember { mutableStateOf(mode) }
    if (mode != CallButtonsMode.END) ringingMode = mode
    val progress = animateFloatAsState(
        targetValue = if (mode == CallButtonsMode.END) 1f else 0f,
        animationSpec = Motion.Grow,
        label = "answerToEnd",
    )
    val density = LocalDensity.current
    val swipe = remember(callId, density, swipeTravel) {
        SwipeToAnswer(travel = with(density) { swipeTravel.toPx() })
    }
    val fadingAlpha = { 1f - progress.value.coerceIn(0f, 1f) }

    Layout(
        contents = listOf(
            {
                AnswerEndButton(
                    mode = mode,
                    swipe = swipe.takeIf { ringingMode == CallButtonsMode.SWIPE_TO_ANSWER },
                    progress = progress,
                    onClick = if (mode == CallButtonsMode.END) onHangup else onAccept,
                    modifier = if (mode == CallButtonsMode.SWIPE_TO_ANSWER) {
                        swipeGesture(swipe, onAccept, onDecline)
                    } else {
                        Modifier
                    },
                )
            },
            {
                if (ringingMode == CallButtonsMode.TAP_TO_ANSWER) {
                    LeavingBox(isLeaving = mode != CallButtonsMode.TAP_TO_ANSWER) {
                        DeclineButton(alpha = fadingAlpha, onClick = onDecline)
                    }
                }
            },
            {
                if (ringingMode == CallButtonsMode.SWIPE_TO_ANSWER) SwipeHints(alpha = fadingAlpha)
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(mode, callId) { ignoreEarlierPress(this) }
            .then(
                if (mode == CallButtonsMode.SWIPE_TO_ANSWER) {
                    swipeSemantics(onAccept, onDecline)
                } else {
                    Modifier
                },
            ),
        measurePolicy = remember(ringingMode, swipe) {
            CallButtonsMeasurePolicy(ringingMode, progress, swipe)
        },
    )
}

private suspend fun ignoreEarlierPress(pointer: PointerInputScope) =
    pointer.awaitPointerEventScope {
        do {
            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
            val isEarlierPress = changes.any { it.previousPressed }
            if (isEarlierPress) changes.forEach { it.consume() }
        } while (isEarlierPress)
    }

@Composable
private fun swipeGesture(
    swipe: SwipeToAnswer,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
): Modifier {
    val currentOnAccept by rememberUpdatedState(onAccept)
    val currentOnDecline by rememberUpdatedState(onDecline)
    val haptics = LocalHapticFeedback.current
    return Modifier.pointerInput(swipe) {
        swipe.followDrags(
            pointer = this,
            haptics = haptics,
            onAccept = { currentOnAccept() },
            onDecline = { currentOnDecline() },
        )
    }
}

@Composable
private fun swipeSemantics(onAccept: () -> Unit, onDecline: () -> Unit): Modifier {
    val description = stringResource(R.string.cd_answer_or_decline_call)
    val acceptLabel = stringResource(R.string.cd_accept_call)
    val declineLabel = stringResource(R.string.cd_decline_call)
    return Modifier.clearAndSetSemantics {
        contentDescription = description
        customActions = listOf(
            CustomAccessibilityAction(acceptLabel) {
                onAccept()
                true
            },
            CustomAccessibilityAction(declineLabel) {
                onDecline()
                true
            },
        )
    }
}

@Composable
private fun AnswerEndButton(
    mode: CallButtonsMode,
    swipe: SwipeToAnswer?,
    progress: State<Float>,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val endRotation = 135f
    val isEnd = mode == CallButtonsMode.END
    val label = stringResource(if (isEnd) R.string.cd_hangup_call else R.string.cd_accept_call)
    val outcome = if (swipe == null) SwipeOutcome.ANSWER else swipe.outcome
    val ringingColor = when (outcome) {
        SwipeOutcome.ANSWER -> Colors.CallAccept
        SwipeOutcome.DECLINE -> Colors.CallDecline
        SwipeOutcome.NONE -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val ringingIconColor = when (outcome) {
        SwipeOutcome.ANSWER, SwipeOutcome.DECLINE -> Colors.OnCall
        SwipeOutcome.NONE -> MaterialTheme.colorScheme.onSurface
    }
    val isDeclining = !isEnd && outcome == SwipeOutcome.DECLINE
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interactionSource)
            .clip(CircleShape)
            .drawBehind {
                drawRect(lerp(ringingColor, Colors.CallDecline, progress.value.coerceIn(0f, 1f)))
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Colors.OnCall),
                enabled = mode != CallButtonsMode.SWIPE_TO_ANSWER,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        Icon(
            painter = rememberVectorPainter(
                if (isDeclining) Icons.Rounded.CallEnd else Icons.Rounded.Call,
            ),
            tint = ColorProducer {
                lerp(ringingIconColor, Colors.OnCall, progress.value.coerceIn(0f, 1f))
            },
            contentDescription = null,
            modifier = Modifier.graphicsLayer { rotationZ = endRotation * progress.value },
        )
    }
}

@Composable
private fun DeclineButton(alpha: () -> Float, onClick: () -> Unit) {
    val label = stringResource(R.string.cd_hangup_call)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .pressScale(interactionSource)
            .graphicsLayer { this.alpha = alpha() }
            .clip(CircleShape)
            .background(Colors.CallDecline)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Colors.OnCall),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label },
    ) {
        Icon(imageVector = Icons.Rounded.CallEnd, contentDescription = null, tint = Colors.OnCall)
    }
}

private class CallButtonsMeasurePolicy(
    private val ringingMode: CallButtonsMode,
    private val progress: State<Float>,
    private val swipe: SwipeToAnswer,
) : MultiContentMeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<List<Measurable>>,
        constraints: Constraints,
    ): MeasureResult {
        val (answerEnd, decline, hints) = measurables
        val isSwipe = ringingMode == CallButtonsMode.SWIPE_TO_ANSWER
        val ended = progress.value.coerceIn(0f, 1f)
        val width = constraints.maxWidth
        val buttonHeight = Sizes.ButtonLarge.roundToPx()
        val gap = Spacing.Small.roundToPx()
        val travel = if (isSwipe) lerp(swipe.travel.roundToInt(), 0, ended) else 0
        val height = constraints.constrainHeight(buttonHeight + travel * 2)

        val ringingWidth = if (isSwipe) buttonHeight else (width - gap) / 2
        val buttonWidth = lerp(ringingWidth, width, progress.value)
            .coerceIn(buttonHeight.coerceAtMost(width), width)
        val declineWidth = (width - gap - buttonWidth).coerceAtLeast(0)
        val button = answerEnd.single().measure(Constraints.fixed(buttonWidth, buttonHeight))
        val declineButton = decline.firstOrNull()
            ?.measure(Constraints.fixed(declineWidth, buttonHeight))
        val hintTexts = hints.map { it.measure(Constraints(maxWidth = width)) }

        return layout(width, height) {
            val freeWidth = width - buttonWidth
            val buttonY = (height - buttonHeight) / 2
            val dragY = (swipe.distance * (1f - ended)).roundToInt()
            button.placeRelative(if (isSwipe) freeWidth / 2 else freeWidth, buttonY + dragY, 1f)
            if (ended == 1f) return@layout

            declineButton?.placeRelative(0, buttonY)
            hintTexts.forEachIndexed { index, hint ->
                val y = if (index == 0) 0 else height - hint.height
                hint.placeRelative((width - hint.width) / 2, y)
            }
        }
    }
}
