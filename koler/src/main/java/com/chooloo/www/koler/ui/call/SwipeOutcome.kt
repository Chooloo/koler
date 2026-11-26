package com.chooloo.www.koler.ui.call

enum class SwipeOutcome {
    ANSWER,
    DECLINE,
    NONE,
    ;

    companion object {
        fun of(distance: Float, threshold: Float): SwipeOutcome = when {
            distance <= -threshold -> ANSWER
            distance >= threshold -> DECLINE
            else -> NONE
        }
    }
}
