package com.chooloo.www.koler.domain.model

import com.chooloo.www.koler.domain.enum.CallState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallTest {
    private fun call(state: CallState, connectTimeMillis: Long) = Call(
        id = "a",
        state = state,
        number = "a",
        textReplies = emptyList(),
        connectTimeMillis = connectTimeMillis,
    )

    @Test
    fun `call has started only once connected outside setup states`() {
        assertTrue(call(CallState.ACTIVE, connectTimeMillis = 1).hasStarted)
        assertFalse(call(CallState.ACTIVE, connectTimeMillis = 0).hasStarted)
        assertFalse(call(CallState.DIALING, connectTimeMillis = 1).hasStarted)
    }

    @Test
    fun `elapsed time counts full seconds since the call connected`() {
        val call = call(CallState.ACTIVE, connectTimeMillis = 1_000)

        assertEquals(1L, call.elapsedSeconds(nowMillis = 2_999))
        assertEquals(2L, call.elapsedSeconds(nowMillis = 3_000))
    }

    @Test
    fun `a call that has not started has no elapsed time`() {
        assertNull(call(CallState.DIALING, connectTimeMillis = 1).elapsedSeconds(nowMillis = 2_000))
    }
}
