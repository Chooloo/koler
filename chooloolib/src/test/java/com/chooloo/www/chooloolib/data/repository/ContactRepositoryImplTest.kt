package com.chooloo.www.chooloolib.data.repository

import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.Companion.chatsOf
import com.chooloo.www.chooloolib.data.repository.ContactRepositoryImpl.DataRow
import com.chooloo.www.chooloolib.domain.enum.ChatApp
import com.chooloo.www.chooloolib.domain.model.Chat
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

    companion object {
        private const val WHATSAPP = "vnd.android.cursor.item/vnd.com.whatsapp.profile"
        private const val TELEGRAM =
            "vnd.android.cursor.item/vnd.org.telegram.messenger.android.profile"
        private const val EMAIL = "vnd.android.cursor.item/email_v2"
    }
}
