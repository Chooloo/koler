package com.chooloo.www.koler.ui.call

import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.IntOffset
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.theme.Colors
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import com.chooloo.www.chooloolib.ui.theme.softShadow
import kotlin.math.roundToInt

@Composable
fun SwipeToAnswer(onAccept: () -> Unit, onDecline: () -> Unit) {
    val currentOnAccept by rememberUpdatedState(onAccept)
    val currentOnDecline by rememberUpdatedState(onDecline)
    val threshold = with(LocalDensity.current) { Sizes.SwipeThreshold.toPx() }
    val travel = with(LocalDensity.current) { Sizes.SwipeTravel.toPx() }
    val haptics = LocalHapticFeedback.current
    val description = stringResource(R.string.cd_answer_or_decline_call)
    val acceptLabel = stringResource(R.string.cd_accept_call)
    val declineLabel = stringResource(R.string.cd_decline_call)
    var distance by remember { mutableFloatStateOf(0f) }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(Sizes.ButtonLarge + Sizes.SwipeTravel * 2)
            .clearAndSetSemantics {
                contentDescription = description
                customActions = listOf(
                    CustomAccessibilityAction(acceptLabel) {
                        currentOnAccept()
                        true
                    },
                    CustomAccessibilityAction(declineLabel) {
                        currentOnDecline()
                        true
                    },
                )
            },
    ) {
        SwipeHint(R.string.hint_swipe_up_to_answer, Modifier.align(Alignment.TopCenter))
        SwipeHint(R.string.hint_swipe_down_to_decline, Modifier.align(Alignment.BottomCenter))
        SwipeHandle(
            distance = distance,
            outcome = SwipeOutcome.of(distance, threshold),
            modifier = Modifier.pointerInput(threshold, travel) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        val outcome = SwipeOutcome.of(distance, threshold)
                        distance = 0f
                        when (outcome) {
                            SwipeOutcome.ANSWER -> currentOnAccept()
                            SwipeOutcome.DECLINE -> currentOnDecline()
                            SwipeOutcome.NONE -> Unit
                        }
                    },
                    onDragCancel = { distance = 0f },
                ) { change, amount ->
                    change.consume()
                    val previous = SwipeOutcome.of(distance, threshold)
                    distance = (distance + amount).coerceIn(-travel, travel)
                    val outcome = SwipeOutcome.of(distance, threshold)
                    if (outcome != previous && outcome != SwipeOutcome.NONE) {
                        haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                    }
                }
            },
        )
    }
}

@Composable
private fun SwipeHint(@StringRes textRes: Int, modifier: Modifier) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun SwipeHandle(distance: Float, outcome: SwipeOutcome, modifier: Modifier) {
    val shownDistance by animateFloatAsState(
        targetValue = distance,
        animationSpec = if (distance == 0f) Motion.settle() else snap(),
    )
    Surface(
        shape = CircleShape,
        color = when (outcome) {
            SwipeOutcome.ANSWER -> Colors.CallAccept
            SwipeOutcome.DECLINE -> Colors.CallDecline
            SwipeOutcome.NONE -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = when (outcome) {
            SwipeOutcome.ANSWER, SwipeOutcome.DECLINE -> Colors.OnCall
            SwipeOutcome.NONE -> MaterialTheme.colorScheme.onSurface
        },
        modifier = Modifier
            .offset { IntOffset(0, shownDistance.roundToInt()) }
            .softShadow()
            .size(Sizes.ButtonLarge)
            .then(modifier),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (outcome == SwipeOutcome.DECLINE) {
                    Icons.Rounded.CallEnd
                } else {
                    Icons.Rounded.Call
                },
                contentDescription = null,
            )
        }
    }
}
