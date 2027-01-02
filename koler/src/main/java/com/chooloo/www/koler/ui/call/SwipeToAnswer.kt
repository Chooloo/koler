package com.chooloo.www.koler.ui.call

import androidx.annotation.StringRes
import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.chooloo.www.chooloolib.R
import com.chooloo.www.chooloolib.ui.theme.Motion
import com.chooloo.www.chooloolib.ui.theme.Sizes
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Stable
class SwipeToAnswer(val travel: Float) {
    private val threshold = travel * (Sizes.SwipeThreshold / Sizes.SwipeTravel)

    var distance by mutableFloatStateOf(0f)
        private set

    val outcome by derivedStateOf { SwipeOutcome.of(distance, threshold) }

    suspend fun followDrags(
        pointer: PointerInputScope,
        haptics: HapticFeedback,
        onAccept: () -> Unit,
        onDecline: () -> Unit,
    ) = coroutineScope {
        var settling: Job? = null
        pointer.detectVerticalDragGestures(
            onDragStart = { settling?.cancel() },
            onDragEnd = {
                val finalOutcome = outcome
                settling = launch { settle() }
                when (finalOutcome) {
                    SwipeOutcome.ANSWER -> onAccept()
                    SwipeOutcome.DECLINE -> onDecline()
                    SwipeOutcome.NONE -> Unit
                }
            },
            onDragCancel = { settling = launch { settle() } },
        ) { change, amount ->
            change.consume()
            val previous = outcome
            distance = (distance + amount).coerceIn(-travel, travel)
            if (outcome != previous && outcome != SwipeOutcome.NONE) {
                haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            }
        }
    }

    private suspend fun settle() =
        animate(distance, 0f, animationSpec = Motion.settle()) { value, _ -> distance = value }
}

@Composable
fun SwipeHints(alpha: () -> Float) {
    SwipeHint(R.string.hint_swipe_up_to_answer, alpha)
    SwipeHint(R.string.hint_swipe_down_to_decline, alpha)
}

@Composable
private fun SwipeHint(@StringRes textRes: Int, alpha: () -> Float) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha() }
            .clearAndSetSemantics {},
    )
}
