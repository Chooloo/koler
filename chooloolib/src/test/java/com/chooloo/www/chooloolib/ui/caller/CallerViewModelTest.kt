package com.chooloo.www.chooloolib.ui.caller

import com.chooloo.www.chooloolib.domain.enum.RecentType
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContactDetails
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Phone
import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.testing.FakeBlockedRepository
import com.chooloo.www.chooloolib.testing.FakeContactRepository
import com.chooloo.www.chooloolib.testing.FakePhoneRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallerViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val number = "0551234567"
    private val internationalNumber = "+972551234567"
    private val secondNumber = "0557654321"
    private val contact = Contact(id = 7, name = "Dana", number = number)
    private val recent = Recent(
        id = 1,
        number = number,
        dateMillis = 0,
        type = RecentType.BLOCKED,
        simName = null,
    )
    private val contacts = FakeContactRepository(
        contacts = listOf(contact),
        details = mapOf(
            contact.id to ContactDetails(
                phones = listOf(Phone(number, MOBILE, null), Phone(secondNumber, WORK, null)),
            ),
        ),
    )
    private val blocked = FakeBlockedRepository(initial = setOf(number))
    private val telecom = FakeTelecomRepository(defaultDialer = true)
    private val preferences = FakePreferenceRepository(Settings(isNumberHidden = true))

    private fun viewModel(isDefaultDialer: Boolean) = CallerViewModel(
        CallerTarget.RecentTarget(recent.id),
        FakePhoneRepository(),
        FakeRecentRepository(recents = listOf(recent)),
        blocked,
        FakeContactRepository(),
        FakeTelecomRepository(defaultDialer = isDefaultDialer),
        CallNumber(FakeTelecomRepository(), FakePreferenceRepository()),
    )

    @Test
    fun `not default dialer never reads the blocked list`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel(isDefaultDialer = false)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(number, viewModel.uiState.value.number)
            assertNull(viewModel.uiState.value.isBlocked)
            assertTrue(blocked.checkedNumbers.isEmpty())
        }

    @Test
    fun `default dialer shows the blocked state`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(isDefaultDialer = true)
        viewModel.uiState.launchIn(backgroundScope)

        assertEquals(true, viewModel.uiState.value.isBlocked)
        assertEquals(listOf(number), blocked.checkedNumbers)
    }

    @Test
    fun `failed blocked check shows no blocked state`() = runTest(mainDispatcherRule.dispatcher) {
        blocked.checkError = ContentException.RequestFailed("uri", Exception("provider died"))
        val viewModel = viewModel(isDefaultDialer = true)
        viewModel.uiState.launchIn(backgroundScope)

        assertEquals(number, viewModel.uiState.value.number)
        assertNull(viewModel.uiState.value.isBlocked)
    }

    @Test
    fun `contact shows blocked only when all its numbers are blocked`() =
        runTest(mainDispatcherRule.dispatcher) {
            val blocked = FakeBlockedRepository(initial = setOf(secondNumber))
            val viewModel = contactViewModel(blocked)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(false, viewModel.uiState.value.isBlocked)
        }

    @Test
    fun `blocking a contact blocks all its numbers`() = runTest(mainDispatcherRule.dispatcher) {
        val blocked = FakeBlockedRepository(initial = setOf(secondNumber))
        val viewModel = contactViewModel(blocked)
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onToggleBlocked()

        assertEquals(setOf(number, secondNumber), blocked.blocked)
        assertEquals(true, viewModel.uiState.value.isBlocked)
    }

    @Test
    fun `unblocking a contact unblocks all its numbers`() = runTest(mainDispatcherRule.dispatcher) {
        val blocked = FakeBlockedRepository(initial = setOf(number, secondNumber))
        val viewModel = contactViewModel(blocked)
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onToggleBlocked()

        assertTrue(blocked.blocked.isEmpty())
        assertEquals(false, viewModel.uiState.value.isBlocked)
    }

    @Test
    fun `blocking from a recent of a saved contact blocks all its numbers`() =
        runTest(mainDispatcherRule.dispatcher) {
            val blocked = FakeBlockedRepository()
            val viewModel = contactViewModel(blocked, CallerTarget.RecentTarget(recent.id))
            viewModel.uiState.launchIn(backgroundScope)

            viewModel.onToggleBlocked()

            assertEquals(setOf(number, secondNumber), blocked.blocked)
        }

    @Test
    fun `call follows the hide number setting`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = contactViewModel(blocked)

        viewModel.onCall(number)

        assertEquals(listOf(number), telecom.hiddenCalledNumbers)
    }

    @Test
    fun `failed call shows call failed`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = contactViewModel(blocked)
        viewModel.uiState.launchIn(backgroundScope)
        telecom.callError = TelecomException(SecurityException("no CALL_PHONE"))

        viewModel.onCall(number)

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `failed contact deletion shows message`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = contactViewModel(blocked)
        viewModel.uiState.launchIn(backgroundScope)
        contacts.deleteError =
            ContentException.RequestFailed("uri", SecurityException("no WRITE_CONTACTS"))

        viewModel.onDeleteConfirmed()

        assertEquals(UserMessage.CONTACT_DELETION_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `cancelled call shows no message`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = contactViewModel(blocked)
        viewModel.uiState.launchIn(backgroundScope)
        telecom.callError = CancellationException("screen closed")

        viewModel.onCall(number)

        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `recent in another format shows its number with the saved type`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = savedCallViewModel(internationalNumber, MOBILE)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(internationalNumber, viewModel.uiState.value.number)
            assertEquals(
                Phone(internationalNumber, MOBILE, null),
                viewModel.uiState.value.savedPhone,
            )
        }

    @Test
    fun `recent of a second number shows that number with its own type`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = savedCallViewModel(secondNumber, WORK)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(secondNumber, viewModel.uiState.value.number)
            assertEquals(Phone(secondNumber, WORK, null), viewModel.uiState.value.savedPhone)
        }

    @Test
    fun `recent of an unsaved number has no saved phone`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel(isDefaultDialer = false)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(number, viewModel.uiState.value.number)
            assertNull(viewModel.uiState.value.savedPhone)
        }

    @Test
    fun `contact shows its primary number with its type`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = contactViewModel(blocked)
            viewModel.uiState.launchIn(backgroundScope)

            assertEquals(number, viewModel.uiState.value.number)
            assertEquals(Phone(number, MOBILE, null), viewModel.uiState.value.savedPhone)
        }

    private fun savedCallViewModel(callNumber: String, type: Int) = contactViewModel(
        blocked,
        CallerTarget.RecentTarget(recent.id),
        recent.copy(number = callNumber),
        PhoneLookup(contact.id, contact.name, type = type),
    )

    private fun contactViewModel(
        blocked: FakeBlockedRepository,
        target: CallerTarget = CallerTarget.ContactTarget(contact.id),
        recent: Recent = this.recent,
        lookup: PhoneLookup = PhoneLookup(contact.id, contact.name),
    ) = CallerViewModel(
        target,
        FakePhoneRepository(lookups = mapOf(recent.number to lookup)),
        FakeRecentRepository(recents = listOf(recent)),
        blocked,
        contacts,
        telecom,
        CallNumber(telecom, preferences),
    )

    private companion object {
        const val MOBILE = 2
        const val WORK = 3
    }
}
