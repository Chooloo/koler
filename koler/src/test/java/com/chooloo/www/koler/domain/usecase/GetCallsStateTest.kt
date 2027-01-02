package com.chooloo.www.koler.domain.usecase

import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.enum.CallsState
import com.chooloo.www.koler.domain.model.Call
import org.junit.Assert.assertEquals
import org.junit.Test

class GetCallsStateTest {
    private val getCallsState = GetCallsState()

    private fun call(id: String, state: CallState) =
        Call(id = id, state = state, number = id, textReplies = emptyList())

    @Test
    fun `no calls is outgoing only while an outgoing call is pending`() {
        assertEquals(CallsState.NO_CALLS, getCallsState(emptyList(), hasPendingOutgoing = false))
        assertEquals(CallsState.OUTGOING, getCallsState(emptyList(), hasPendingOutgoing = true))
    }

    @Test
    fun `any ringing call is incoming`() {
        assertEquals(
            CallsState.INCOMING,
            getCallsState(listOf(call("a", CallState.INCOMING)), false),
        )
        assertEquals(
            CallsState.INCOMING,
            getCallsState(
                listOf(call("a", CallState.ACTIVE), call("b", CallState.INCOMING)),
                false,
            ),
        )
    }

    @Test
    fun `a call waiting for an account beside another call is waiting for account`() {
        val otherStates = listOf(CallState.ACTIVE, CallState.HOLDING, CallState.DISCONNECTED)

        val states = otherStates.map { state ->
            getCallsState(
                listOf(call("a", state), call("b", CallState.SELECT_PHONE_ACCOUNT)),
                hasPendingOutgoing = false,
            )
        }

        assertEquals(otherStates.map { CallsState.WAITING_FOR_ACCOUNT }, states)
    }

    @Test
    fun `a ringing call wins over a call waiting for an account`() {
        val state = getCallsState(
            listOf(call("a", CallState.SELECT_PHONE_ACCOUNT), call("b", CallState.INCOMING)),
            hasPendingOutgoing = false,
        )

        assertEquals(CallsState.INCOMING, state)
    }

    @Test
    fun `ongoing calls are active or active multi`() {
        assertEquals(CallsState.ACTIVE, getCallsState(listOf(call("a", CallState.ACTIVE)), false))
        assertEquals(
            CallsState.ACTIVE_MULTI,
            getCallsState(listOf(call("a", CallState.ACTIVE), call("b", CallState.HOLDING)), false),
        )
    }

    @Test
    fun `a merged call alone is a conference, not multiple calls`() {
        val conference = call("conf", CallState.ACTIVE).copy(isConference = true)
        assertEquals(
            CallsState.CONFERENCE,
            getCallsState(
                listOf(
                    conference,
                    call("a", CallState.CONFERENCED),
                    call("b", CallState.CONFERENCED),
                ),
                false,
            ),
        )
    }

    @Test
    fun `a conference with another call is multiple calls`() {
        val conference = call("conf", CallState.ACTIVE).copy(isConference = true)
        assertEquals(
            CallsState.ACTIVE_MULTI,
            getCallsState(
                listOf(
                    conference,
                    call("a", CallState.CONFERENCED),
                    call("b", CallState.CONFERENCED),
                    call("c", CallState.HOLDING),
                ),
                false,
            ),
        )
    }

    @Test
    fun `dialing connecting account selection and disconnected map to their states`() {
        assertEquals(
            CallsState.OUTGOING,
            getCallsState(listOf(call("a", CallState.DIALING)), false),
        )
        assertEquals(
            CallsState.OUTGOING,
            getCallsState(listOf(call("a", CallState.CONNECTING)), false),
        )
        assertEquals(
            CallsState.OUTGOING,
            getCallsState(
                listOf(call("a", CallState.CONNECTING), call("b", CallState.DIALING)),
                false,
            ),
        )
        assertEquals(
            CallsState.WAITING_FOR_ACCOUNT,
            getCallsState(listOf(call("a", CallState.SELECT_PHONE_ACCOUNT)), false),
        )
        assertEquals(
            CallsState.DISCONNECTED,
            getCallsState(listOf(call("a", CallState.DISCONNECTED)), false),
        )
    }
}
