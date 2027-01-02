package com.chooloo.www.chooloolib.ui.contacts

import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.testing.FakeContactRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class ContactsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val dana = Contact(id = 7, name = "Dana")
    private val noa = Contact(id = 3, name = "Noa")
    private val contacts = FakeContactRepository(listOf(dana, noa))
    private val preferences = FakePreferenceRepository()
    private val telecom = FakeTelecomRepository()
    private val viewModel by lazy {
        ContactsViewModel(contacts, preferences, CallNumber(telecom, preferences))
    }

    @Test
    fun `second toggle deselects a contact`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSelectionToggled(dana.id)
        viewModel.onSelectionToggled(noa.id)
        viewModel.onSelectionToggled(dana.id)

        assertEquals(setOf(noa.id), viewModel.selectedIds.value)
    }

    @Test
    fun `vanished contact is not deleted`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSelectionToggled(dana.id)
        viewModel.onSelectionToggled(noa.id)
        contacts.contacts.value = listOf(noa)
        assertEquals(setOf(noa.id), viewModel.selectedIds.value)

        viewModel.onDeleteConfirmed()
        assertEquals(listOf(noa.id), contacts.deletedContactIds)
    }

    @Test
    fun `contact that vanished and returned is not selected`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.uiState.launchIn(backgroundScope)

            viewModel.onSelectionToggled(dana.id)
            contacts.contacts.value = listOf(noa)
            contacts.contacts.value = listOf(dana, noa)

            assertEquals(emptySet<Long>(), viewModel.selectedIds.value)
        }

    @Test
    fun `changed search clears the selection`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSelectionToggled(dana.id)
        viewModel.onFilterChanged("no")

        assertEquals(emptySet<Long>(), viewModel.selectedIds.value)
    }

    @Test
    fun `repeated search keeps the selection`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onFilterChanged("da")
        viewModel.onSelectionToggled(dana.id)
        viewModel.onFilterChanged("da")

        assertEquals(setOf(dana.id), viewModel.selectedIds.value)
    }

    @Test
    fun `delete removes and clears the selection`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSelectionToggled(dana.id)
        viewModel.onDeleteConfirmed()

        assertEquals(listOf(dana.id), contacts.deletedContactIds)
        assertEquals(emptySet<Long>(), viewModel.selectedIds.value)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `delete failure shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        contacts.deleteError = ContentException.RequestFailed("uri", Exception("provider died"))
        viewModel.onSelectionToggled(dana.id)
        viewModel.onDeleteConfirmed()

        assertEquals(UserMessage.CONTACT_DELETION_FAILED, viewModel.uiState.value.message)
        assertEquals(setOf(dana.id), viewModel.selectedIds.value)
    }

    @Test
    fun `swipe call calls the number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onCall("0501234567")

        assertEquals(listOf("0501234567"), telecom.calledNumbers)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `failed swipe call shows call failed`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        telecom.callError = TelecomException(SecurityException("no CALL_PHONE"))

        viewModel.onCall("0501234567")

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `swipe with no action set shows the settings hint`() =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.uiState.launchIn(backgroundScope)

            viewModel.onSwipeActionNotSet()

            assertEquals(UserMessage.SWIPE_ACTION_NOT_SET, viewModel.uiState.value.message)
        }

    @Test
    fun `swipe actions follow the settings`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        preferences.setSwipeEndAction(SwipeAction.CALL)
        preferences.setSwipeStartAction(SwipeAction.OFF)

        assertEquals(SwipeAction.CALL, viewModel.uiState.value.swipeEndAction)
        assertEquals(SwipeAction.OFF, viewModel.uiState.value.swipeStartAction)
    }
}
