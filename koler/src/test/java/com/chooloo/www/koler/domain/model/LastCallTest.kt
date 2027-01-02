package com.chooloo.www.koler.domain.model

import com.chooloo.www.koler.domain.enum.CallState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LastCallTest {
    private val noCall = LastCall(call = null, finalSeconds = null, hasEnded = false)

    private fun call(
        id: String = "a",
        state: CallState = CallState.ACTIVE,
        connectTimeMillis: Long = 1_000,
    ) = Call(
        id = id,
        state = state,
        number = "111",
        textReplies = emptyList(),
        connectTimeMillis = connectTimeMillis,
    )

    private fun liveWith(call: Call) =
        noCall.followedBy(calls = listOf(call), primary = call, nowMillis = 2_000)

    private fun ended(last: LastCall, nowMillis: Long) =
        last.followedBy(calls = emptyList(), primary = null, nowMillis = nowMillis)

    @Test
    fun `a live call is remembered without a final time`() {
        val last = liveWith(call())

        assertEquals("a", last.call?.id)
        assertNull(last.finalSeconds)
        assertFalse(last.hasEnded)
    }

    @Test
    fun `the final time is frozen at the disconnect`() {
        val disconnected = liveWith(call()).followedBy(
            calls = listOf(call(state = CallState.DISCONNECTED)),
            primary = null,
            nowMillis = 6_000,
        )

        val removed = ended(disconnected, nowMillis = 9_000)

        assertTrue(disconnected.hasEnded)
        assertEquals(5L, disconnected.finalSeconds)
        assertEquals(disconnected, removed)
    }

    @Test
    fun `a call removed straight from active keeps its caller and final time`() {
        val last = ended(liveWith(call()), nowMillis = 6_000)

        assertEquals("a", last.call?.id)
        assertEquals(5L, last.finalSeconds)
        assertTrue(last.hasEnded)
    }

    @Test
    fun `a call that never connected has no final time`() {
        val ringing = call(state = CallState.INCOMING, connectTimeMillis = 0)

        val last = ended(liveWith(ringing), nowMillis = 6_000)

        assertNull(last.finalSeconds)
        assertTrue(last.hasEnded)
    }

    @Test
    fun `one of two calls ending leaves the other as the last call`() {
        val held = call(id = "b", state = CallState.HOLDING)

        val last = liveWith(call()).followedBy(
            calls = listOf(call(state = CallState.DISCONNECTED), held),
            primary = held,
            nowMillis = 6_000,
        )

        assertEquals("b", last.call?.id)
        assertFalse(last.hasEnded)
    }

    @Test
    fun `a new call after an end replaces the ended call`() {
        val newCall = call(id = "b", state = CallState.INCOMING, connectTimeMillis = 0)

        val last = ended(liveWith(call()), nowMillis = 6_000).followedBy(
            calls = listOf(newCall),
            primary = newCall,
            nowMillis = 7_000,
        )

        assertEquals(LastCall(call = newCall, finalSeconds = null, hasEnded = false), last)
    }

    @Test
    fun `no call at all has ended without a caller or final time`() {
        val last = ended(noCall, nowMillis = 6_000)

        assertEquals(LastCall(call = null, finalSeconds = null, hasEnded = true), last)
    }

    @Test
    fun `a call first seen disconnected keeps its caller`() {
        val failed = call(state = CallState.DISCONNECTED, connectTimeMillis = 0)
        val seen = noCall.followedBy(listOf(failed), primary = null, nowMillis = 2_000)

        val last = ended(seen, nowMillis = 3_000)

        assertEquals("a", last.call?.id)
        assertNull(last.finalSeconds)
    }

    @Test
    fun `a live call without a primary keeps the remembered caller`() {
        val unknown = call(state = CallState.UNKNOWN)

        val last = liveWith(call()).followedBy(listOf(unknown), primary = null, nowMillis = 3_000)

        assertEquals("a", last.call?.id)
        assertFalse(last.hasEnded)
    }

    @Test
    fun `a clock set back before the connect time gives a final time of zero`() {
        val last = ended(liveWith(call(connectTimeMillis = 5_000)), nowMillis = 1_000)

        assertEquals(0L, last.finalSeconds)
    }
}
