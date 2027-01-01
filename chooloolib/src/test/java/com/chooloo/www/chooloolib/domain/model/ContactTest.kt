package com.chooloo.www.chooloolib.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactTest {
    @Test
    fun `text inside a name matches`() {
        assertTrue(aContact(name = "Sara").matches("ra"))
        assertFalse(aContact(name = "Sara").matches("rb"))
    }

    @Test
    fun `text inside a number matches with and without spaces`() {
        val contact = aContact(number = "+44 123 456 7890")

        assertTrue(contact.matches("123"))
        assertTrue(contact.matches("3456"))
        assertTrue(contact.matches("23 45"))
        assertTrue(contact.matches("(123) 456-78"))
        assertFalse(contact.matches("124"))
    }

    @Test
    fun `text inside another number matches`() {
        val contact = aContact(number = "111", otherNumbers = listOf("020 7946 0999"))

        assertTrue(contact.matches("460"))
    }

    @Test
    fun `digits do not match across two numbers`() {
        assertFalse(aContact(number = "111", otherNumbers = listOf("222")).matches("1122"))
    }

    @Test
    fun `capitals and accents are ignored on both sides`() {
        assertTrue(aContact(name = "José").matches("OSE"))
        assertTrue(aContact(name = "Jose").matches("osé"))
    }

    @Test
    fun `greek capitals match inside a name`() {
        assertTrue(aContact(name = "Αναστασία").matches("ΤΑΣ"))
    }

    @Test
    fun `words with vowel signs are not split into letters`() {
        assertFalse(aContact(name = "मीरा").matches("राम"))
        assertTrue(aContact(name = "सीताराम").matches("राम"))
    }

    @Test
    fun `punctuation inside a typed word is part of it`() {
        assertTrue(aContact(name = "Dana O'Brien").matches("o'b"))
        assertFalse(aContact(name = "Bob").matches("o'b"))
    }

    @Test
    fun `every typed word must be in the name in any order`() {
        val contact = aContact(name = "Sara Miller")

        assertTrue(contact.matches("ill ara"))
        assertTrue(contact.matches(" sara "))
        assertTrue(contact.matches("sara - miller"))
        assertFalse(contact.matches("sara jones"))
    }

    @Test
    fun `blank text matches everyone`() {
        assertTrue(aContact().matches(""))
        assertTrue(aContact().matches("  "))
    }

    @Test
    fun `symbols alone match nobody`() {
        assertFalse(aContact(number = "+44 123").matches("+"))
        assertFalse(aContact(name = "Sara (work)").matches("("))
    }

    @Test
    fun `letters with digits are compared to the name only`() {
        assertFalse(aContact(name = "Sara", number = "123").matches("sara 123"))
        assertTrue(aContact(name = "Sara 2", number = "555").matches("ra 2"))
    }

    @Test
    fun `digits in a name match`() {
        assertTrue(aContact(name = "Flat 42", number = "555").matches("42"))
    }

    @Test
    fun `a contact without a name or number matches no text`() {
        assertFalse(aContact(name = null, number = null).matches("a"))
        assertFalse(aContact(name = null, number = null).matches("1"))
    }

    private fun aContact(
        name: String? = "Sara",
        number: String? = "555",
        otherNumbers: List<String> = emptyList(),
    ) = Contact(id = 1, name = name, number = number, otherNumbers = otherNumbers)
}
