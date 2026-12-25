package com.chooloo.www.koler.ui.call

import org.junit.Assert.assertEquals
import org.junit.Test

class SwipeOutcomeTest {
    @Test
    fun `reaching the threshold upwards answers`() {
        assertEquals(SwipeOutcome.ANSWER, SwipeOutcome.of(distance = -72f, threshold = 72f))
    }

    @Test
    fun `reaching the threshold downwards declines`() {
        assertEquals(SwipeOutcome.DECLINE, SwipeOutcome.of(distance = 72f, threshold = 72f))
    }

    @Test
    fun `stopping short of the threshold does nothing`() {
        listOf(-71f, 0f, 71f).forEach {
            assertEquals(SwipeOutcome.NONE, SwipeOutcome.of(distance = it, threshold = 72f))
        }
    }
}
