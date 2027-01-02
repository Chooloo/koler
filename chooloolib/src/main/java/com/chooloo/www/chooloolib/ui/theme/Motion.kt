package com.chooloo.www.chooloolib.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

object Motion {
    const val PRESSED_SCALE = 0.93f
    const val PRESSED_ROW_SCALE = 0.97f

    val Press: FiniteAnimationSpec<Float> = tween(PRESS_MILLIS)
    val Release: SpringSpec<Float> = spring(
        dampingRatio = RELEASE_DAMPING,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = SCALE_VISIBILITY_THRESHOLD,
    )

    val Grow: SpringSpec<Float> = spring(
        dampingRatio = MOVE_DAMPING,
        stiffness = Spring.StiffnessMediumLow,
        visibilityThreshold = SCALE_VISIBILITY_THRESHOLD,
    )

    fun <T> settle(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    fun <T> move(): SpringSpec<T> = spring(
        dampingRatio = MOVE_DAMPING,
        stiffness = Spring.StiffnessMediumLow,
    )

    private const val PRESS_MILLIS = 80
    private const val RELEASE_DAMPING = 0.65f
    private const val MOVE_DAMPING = 0.8f
    private const val SCALE_VISIBILITY_THRESHOLD = 0.001f
}
