package com.chooloo.www.chooloolib.data.repository

import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TelecomRepositoryImplTest {
    private val emergencyNumbers = setOf("112")

    private fun hidden(number: String) =
        TelecomRepositoryImpl.hiddenNumber(number) { it in emergencyNumbers }

    @Test
    fun `internet call addresses are SIP addresses`() {
        assertTrue(TelecomRepository.isSipAddress("1234@example.com"))
        assertTrue(TelecomRepository.isSipAddress("1234%40example.com"))
    }

    @Test
    fun `phone numbers and codes are not SIP addresses`() {
        assertFalse(TelecomRepository.isSipAddress("+972501234567"))
        assertFalse(TelecomRepository.isSipAddress("*21#"))
    }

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

    @Test
    fun `failed emergency check throws telephony unavailable`() {
        assertThrows(TelephonyUnavailableException::class.java) {
            TelecomRepositoryImpl.hiddenNumber("0501234567") {
                throw UnsupportedOperationException("no telephony")
            }
        }
    }
}
