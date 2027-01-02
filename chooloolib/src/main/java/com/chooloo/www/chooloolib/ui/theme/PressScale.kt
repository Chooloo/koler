package com.chooloo.www.chooloolib.ui.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

fun Modifier.pressScale(
    interactionSource: InteractionSource,
    pressedScale: Float = Motion.PRESSED_SCALE,
): Modifier = this then PressScaleElement(interactionSource, pressedScale)

private data class PressScaleElement(
    private val interactionSource: InteractionSource,
    private val pressedScale: Float,
) : ModifierNodeElement<PressScaleNode>() {
    override fun create() = PressScaleNode(interactionSource, pressedScale)

    override fun update(node: PressScaleNode) = node.update(interactionSource, pressedScale)
}

private class PressScaleNode(
    private var interactionSource: InteractionSource,
    private var pressedScale: Float,
) : Modifier.Node(),
    DrawModifierNode {
    private var animatedScale = Animatable(1f)
    private var pressJob: Job? = null

    override fun onAttach() {
        pressJob = coroutineScope.launch { followPresses() }
    }

    override fun onDetach() = reset()

    override fun ContentDrawScope.draw() {
        scale(animatedScale.value) { this@draw.drawContent() }
    }

    fun update(interactionSource: InteractionSource, pressedScale: Float) {
        this.pressedScale = pressedScale
        if (this.interactionSource == interactionSource) return

        this.interactionSource = interactionSource
        reset()
        if (!isAttached) return

        pressJob = coroutineScope.launch { followPresses() }
        invalidateDraw()
    }

    private fun reset() {
        pressJob?.cancel()
        animatedScale = Animatable(1f)
    }

    private suspend fun followPresses() = interactionSource.interactions.collect { interaction ->
        when (interaction) {
            is PressInteraction.Press -> press()
            is PressInteraction.Release, is PressInteraction.Cancel -> release()
        }
    }

    private suspend fun press() {
        val motionScale = coroutineScope.coroutineContext[MotionDurationScale]?.scaleFactor ?: 1f
        if (motionScale == 0f) return

        animatedScale.animateTo(pressedScale, Motion.Press)
    }

    private fun release() {
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            animatedScale.animateTo(1f, Motion.Release)
        }
    }
}
