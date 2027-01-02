package com.chooloo.www.chooloolib.ui.preferences

import com.chooloo.www.chooloolib.domain.model.ContactAccount
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.testing.FakeContactRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PreferencesViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val contacts = FakeContactRepository()
    private val recents = FakeRecentRepository()
    private val viewModel by lazy {
        PreferencesViewModel(contacts, recents, FakePreferenceRepository())
    }

    @Test
    fun `failed clearing of recents shows message`() {
        recents.deleteError =
            ContentException.RequestFailed("uri", SecurityException("no WRITE_CALL_LOG"))

        viewModel.onClearRecentsClick()

        assertEquals(UserMessage.CLEAR_RECENTS_FAILED, viewModel.message.value)
    }

    @Test
    fun `failed account visibility change shows message`() {
        contacts.visibilityError =
            ContentException.RequestFailed("uri", SecurityException("no WRITE_CONTACTS"))

        viewModel.onIsContactAccountVisible(
            ContactAccount(type = "type", name = "name", isVisible = true),
            isVisible = false,
        )

        assertEquals(UserMessage.CONTACT_ACCOUNT_VISIBILITY_FAILED, viewModel.message.value)
    }
}
