package com.chooloo.www.chooloolib.data.repository

import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.Companion.chatsOf
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.Companion.distinctPhoneContacts
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.Companion.distinctPhones
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.Companion.withNumbers
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.DataRow
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.PhoneContactRow
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.PhoneRow
import com.chooloo.www.chooloolib.domain.enum.ChatApp
import com.chooloo.www.chooloolib.domain.model.Chat
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.Phone
import org.junit.Assert.assertEquals
import org.junit.Test

class ContactRepositoryImplTest {
    @Test
    fun `chats follow app order and keep the first row of each app`() {
        val rows = listOf(
            DataRow(1, TELEGRAM, null),
            DataRow(2, WHATSAPP, null),
            DataRow(3, WHATSAPP, null),
        )
        assertEquals(
            listOf(Chat(ChatApp.WHATSAPP, 2), Chat(ChatApp.TELEGRAM, 1)),
            chatsOf(rows),
        )
    }

    @Test
    fun `rows of other kinds are not chats`() {
        assertEquals(emptyList<Chat>(), chatsOf(listOf(DataRow(1, EMAIL, "a@b.c"))))
    }

    @Test
    fun `phones with the same normalized number show once and keep the first row`() {
        val local = Phone("050-123-4567", MOBILE, null)
        val international = Phone("+972501234567", MOBILE, null)
        assertEquals(
            listOf(local),
            distinctPhones(
                listOf(PhoneRow(local, NORMALIZED), PhoneRow(international, NORMALIZED)),
            ),
        )
    }

    @Test
    fun `phone contacts keep one row per contact and number`() {
        val local = Contact(id = 1, name = "John", number = "050-111-1111")
        val international = local.copy(number = "+972 50 111 1111")
        val work = local.copy(number = "0502222222")
        val home = local.copy(number = "03-333-3333")
        val other = Contact(id = 2, name = "Dana", number = "050-111-1111")
        val rows = listOf(
            PhoneContactRow(local, "+972501111111"),
            PhoneContactRow(international, "+972501111111"),
            PhoneContactRow(work, null),
            PhoneContactRow(work, "+972502222222"),
            PhoneContactRow(home, null),
            PhoneContactRow(home.copy(number = "033333333"), null),
            PhoneContactRow(other, "+972501111111"),
        )

        assertEquals(
            listOf(local, work, home, other),
            distinctPhoneContacts(rows) { null }.map { it.copy(otherNumbers = emptyList()) },
        )
    }

    @Test
    fun `phones with a missing or blank normalized number fall back to the exact number`() {
        val first = Phone("*100", MOBILE, null)
        val second = Phone("*101", MOBILE, null)
        assertEquals(
            listOf(first, second),
            distinctPhones(
                listOf(PhoneRow(first, null), PhoneRow(first, ""), PhoneRow(second, "")),
            ),
        )
    }

    @Test
    fun `phone contacts carry the international and local forms of their number`() {
        val national = Contact(id = 1, name = "John", number = "050-111-1111")
        val international = Contact(id = 2, name = "Dana", number = "+972 52 222 2222")
        val foreign = Contact(id = 3, name = "Jane", number = "+1 415 555 0100")
        val rows = listOf(
            PhoneContactRow(national, null),
            PhoneContactRow(national, "+972501111111"),
            PhoneContactRow(international, "+972522222222"),
            PhoneContactRow(foreign, "+14155550100"),
        )
        val e164Numbers = mapOf(
            "0501111111" to "+972501111111",
            "0522222222" to "+972522222222",
        )

        assertEquals(
            listOf(
                listOf("+972501111111", "0501111111"),
                listOf("+972522222222", "0522222222"),
                listOf("+14155550100"),
            ),
            distinctPhoneContacts(rows, e164Numbers::get).map { it.otherNumbers },
        )
    }

    @Test
    fun `contacts keep their first number and carry all the others`() {
        val sara = Contact(id = 1, name = "Sara")
        val dana = Contact(id = 2, name = "Dana")
        val rows = listOf(
            PhoneContactRow(Contact(id = 1, name = null, number = null), null),
            PhoneContactRow(Contact(id = 1, name = null, number = "050-111-1111"), "+972501111111"),
            PhoneContactRow(Contact(id = 1, name = null, number = "03-333-3333"), ""),
        )

        assertEquals(
            listOf(
                sara.copy(
                    number = "050-111-1111",
                    otherNumbers = listOf("03-333-3333", "+972501111111"),
                ),
                dana,
            ),
            withNumbers(listOf(sara, dana), rows),
        )
    }

    companion object {
        private const val MOBILE = 2
        private const val NORMALIZED = "+972501234567"

        private const val WHATSAPP = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
        private const val TELEGRAM =
            "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile"
        private const val EMAIL = "vnd.android.cursor.item/email_v2"
    }
}
