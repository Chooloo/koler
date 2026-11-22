package com.chooloo.www.chooloolib.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class TelecomRepositoryImplTest {
    private val emergencyNumbers = setOf("112")

    private fun hidden(number: String) =
        TelecomRepositoryImpl.hiddenNumber(number) { it in emergencyNumbers }

    @Test
    fun `regular number gets the hide prefix`() {
        assertEquals("#31#0501234567", hidden("0501234567"))
    }

    @Test
    fun `emergency number is never prefixed`() {
        assertEquals("112", hidden("112"))
    }

    @Test
    fun `codes starting with star or hash are left as typed`() {
        assertEquals("*21#", hidden("*21#"))
        assertEquals("#31#0501234567", hidden("#31#0501234567"))
    }
}
