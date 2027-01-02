package com.chooloo.www.koler.ui.common

import android.content.ContextWrapper
import com.chooloo.www.chooloolib.domain.model.CallerIdentity
import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallFailure
import org.junit.Assert.assertEquals
import org.junit.Test

class CallLabelsTest {
    @Test
    fun `no caller leaves the phone number, kept left to right, as the title`() {
        val call =
            Call(id = "c1", state = CallState.INCOMING, number = "111", textReplies = emptyList())

        assertEquals("\u2066111\u2069", CallLabels.title(call, ContextWrapper(null)))
    }

    @Test
    fun `the contact name is the title`() {
        val call = Call(
            id = "c1",
            state = CallState.HOLDING,
            number = "111",
            textReplies = emptyList(),
            caller = CallerIdentity(
                name = "Dana",
                contact = PhoneLookup(contactId = 1, name = "Dana"),
            ),
        )

        assertEquals("Dana", CallLabels.title(call, ContextWrapper(null)))
    }

    @Test
    fun `a label comes before the carrier name`() {
        val call = Call(
            id = "c1",
            state = CallState.INCOMING,
            number = "111",
            textReplies = emptyList(),
            displayName = "CARRIER",
            caller = CallerIdentity(name = "Plumber", label = "Plumber"),
        )

        assertEquals("Plumber", CallLabels.title(call, ContextWrapper(null)))
    }

    @Test
    fun `a failure with an explanation shows that explanation`() {
        val failure = CallFailure.Other("Call barring is on")

        assertEquals("Call barring is on", CallLabels.text(failure, ContextWrapper(null)))
    }
}
