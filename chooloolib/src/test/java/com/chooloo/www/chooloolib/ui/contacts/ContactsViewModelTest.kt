package com.chooloo.www.chooloolib.ui.contacts

import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.testing.FakeContactRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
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
    private val viewModel by lazy { ContactsViewModel(contacts, FakePreferenceRepository()) }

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

        contacts.deleteError = ContentException.BatchFailed("uri", Exception("provider died"))
        viewModel.onSelectionToggled(dana.id)
        viewModel.onDeleteConfirmed()

        assertEquals(UserMessage.CONTACT_DELETION_FAILED, viewModel.uiState.value.message)
        assertEquals(setOf(dana.id), viewModel.selectedIds.value)
    }
}
