package com.chooloo.www.chooloolib.ui.dialpad

import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.testing.FakeAudioRepository
import com.chooloo.www.chooloolib.testing.FakeContactRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DialpadViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val audio = FakeAudioRepository()
    private val telecom = FakeTelecomRepository()
    private val recents = FakeRecentRepository(lastOutgoingNumber = "0501234567")

    private fun viewModel(
        settings: Settings = Settings(),
        phoneContacts: List<Contact> = emptyList(),
        contactRepository: FakeContactRepository =
            FakeContactRepository(phoneContacts = phoneContacts),
    ): DialpadViewModel {
        val preferences = FakePreferenceRepository(settings)
        return DialpadViewModel(
            audio,
            contactRepository,
            recents,
            telecom,
            preferences,
            CallNumber(telecom, preferences),
        )
    }

    @Test
    fun `suggestions respect the custom contact filter`() = runTest(mainDispatcherRule.dispatcher) {
        val contactRepository = FakeContactRepository()
        val viewModel = viewModel(
            Settings(isContactFilterCustom = true),
            contactRepository = contactRepository,
        )
        viewModel.suggestions.launchIn(backgroundScope)

        assertEquals(listOf(true), contactRepository.phoneContactsQueries)
    }

    @Test
    fun `keypad digits suggest contacts by the start of any name word`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel(phoneContacts = listOf(JOHN, JOSE, MARIA))
            viewModel.suggestions.launchIn(backgroundScope)

            viewModel.setNumber("5646")
            assertEquals(listOf(JOHN), viewModel.suggestions.value)

            viewModel.setNumber("76484")
            assertEquals(listOf(JOHN), viewModel.suggestions.value)

            viewModel.setNumber("5673")
            assertEquals(listOf(JOSE), viewModel.suggestions.value)
        }

    @Test
    fun `digits inside a name word do not suggest it`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(phoneContacts = listOf(JOHN))
        viewModel.suggestions.launchIn(backgroundScope)

        viewModel.setNumber("646")

        assertEquals(emptyList<Contact>(), viewModel.suggestions.value)
    }

    @Test
    fun `digits inside a number suggest the contact`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel(phoneContacts = listOf(JOHN, MARIA))
        viewModel.suggestions.launchIn(backgroundScope)

        viewModel.setNumber("+97252")

        assertEquals(listOf(MARIA), viewModel.suggestions.value)
    }

    @Test
    fun `digits inside another form of the number suggest the contact`() =
        runTest(mainDispatcherRule.dispatcher) {
            val maria = MARIA.copy(otherNumbers = listOf("+972522222222", "0522222222"))
            val viewModel = viewModel(phoneContacts = listOf(JOHN, maria))
            viewModel.suggestions.launchIn(backgroundScope)

            viewModel.setNumber("0522")

            assertEquals(listOf(maria), viewModel.suggestions.value)
        }

    @Test
    fun `empty input suggests nothing and a click fills the number`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = viewModel(phoneContacts = listOf(JOHN))
            viewModel.suggestions.launchIn(backgroundScope)

            assertEquals(emptyList<Contact>(), viewModel.suggestions.value)

            viewModel.onSuggestionClick(JOHN)
            assertEquals("0501111111", viewModel.uiState.value.input.text)
        }

    @Test
    fun `set number keeps only dialable characters`() {
        val viewModel = viewModel()

        viewModel.setNumber("+972 (50) 123-45#*")

        assertEquals("+9725012345#*", viewModel.uiState.value.input.text)
    }

    @Test
    fun `set number keeps pause and wait characters and drops uri parameters`() {
        val viewModel = viewModel()

        viewModel.setNumber("+18005550100,,1234#;5")
        assertEquals("+18005550100,,1234#;5", viewModel.uiState.value.input.text)

        viewModel.setNumber("5551234;ext=89")
        assertEquals("5551234", viewModel.uiState.value.input.text)
    }

    @Test
    fun `set number again replaces an edited number`() {
        val viewModel = viewModel()
        viewModel.setNumber("123")
        viewModel.onDeleteLongClick()

        viewModel.setNumber("123")

        assertEquals("123", viewModel.uiState.value.input.text)
    }

    @Test
    fun `key click appends key and plays enabled feedback`() {
        val viewModel =
            viewModel(Settings(isDialpadTonesEnabled = true, isDialpadVibrateEnabled = false))

        viewModel.onKeyClick('1')
        viewModel.onKeyClick('2')

        assertEquals("12", viewModel.uiState.value.input.text)
        assertEquals(listOf('1', '2'), audio.playedTones)
        assertEquals(0, audio.vibrations)
        assertEquals(listOf("1", "12"), telecom.secretCodes)
    }

    @Test
    fun `failed secret code keeps the typed value`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = viewModel()
        telecom.secretCodeError = TelecomException(SecurityException("not the default dialer"))

        viewModel.onKeyClick('1')

        assertEquals("1", viewModel.uiState.value.input.text)
    }

    @Test
    fun `delete removes last character and long delete clears`() {
        val viewModel = viewModel()
        viewModel.setNumber("123")

        viewModel.onDeleteClick()
        assertEquals("12", viewModel.uiState.value.input.text)

        viewModel.onDeleteLongClick()
        assertEquals("", viewModel.uiState.value.input.text)
    }

    @Test
    fun `open clears the typed number`() {
        val viewModel = viewModel()
        viewModel.onKeyClick('5')

        viewModel.onOpen()

        assertEquals(DialpadInput(), viewModel.uiState.value.input)
    }

    @Test
    fun `call with a number places the call`() {
        val viewModel = viewModel()
        viewModel.setNumber("123")

        viewModel.onCallClick()

        assertEquals(listOf("123"), telecom.calledNumbers)
        assertEquals(emptyList<String>(), telecom.hiddenCalledNumbers)
    }

    @Test
    fun `call follows the hide number setting`() {
        val viewModel = viewModel(Settings(isNumberHidden = true))
        viewModel.setNumber("123")

        viewModel.onCallClick()

        assertEquals(false, viewModel.uiState.value.isHiddenCallOffered)
        assertEquals(listOf("123"), telecom.hiddenCalledNumbers)
    }

    @Test
    fun `hidden call hides the number once and ignores an empty number`() {
        val viewModel = viewModel()

        assertEquals(false, viewModel.uiState.value.isHiddenCallOffered)
        viewModel.onCallHiddenClick()
        viewModel.setNumber("123")
        assertEquals(true, viewModel.uiState.value.isHiddenCallOffered)
        viewModel.onCallHiddenClick()

        assertEquals(listOf("123"), telecom.calledNumbers)
        assertEquals(listOf("123"), telecom.hiddenCalledNumbers)
    }

    @Test
    fun `failed call reports an error message`() {
        val viewModel = viewModel()
        telecom.callError = TelecomException(SecurityException("no CALL_PHONE"))
        viewModel.setNumber("123")

        viewModel.onCallClick()
        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)

        viewModel.onMessageShown()
        assertEquals(null, viewModel.uiState.value.message)
    }

    @Test
    fun `cancelled call shows no message`() {
        val viewModel = viewModel()
        telecom.callError = CancellationException("screen closed")
        viewModel.setNumber("123")

        viewModel.onCallClick()

        assertEquals(null, viewModel.uiState.value.message)
    }

    @Test
    fun `call with an empty number fills the last outgoing number`() {
        val viewModel = viewModel()

        viewModel.onCallClick()

        assertEquals("0501234567", viewModel.uiState.value.input.text)
        assertEquals(emptyList<String>(), telecom.calledNumbers)
    }

    @Test
    fun `failed last outgoing number lookup reports an error message`() {
        val viewModel = viewModel()
        recents.lastOutgoingError =
            ContentException.RequestFailed("uri", SecurityException("no READ_CALL_LOG"))

        viewModel.onCallClick()

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `long press zero adds plus and long press one calls voicemail`() {
        val viewModel = viewModel()

        viewModel.onKeyLongClick('0')
        viewModel.onKeyLongClick('1')

        assertEquals("+", viewModel.uiState.value.input.text)
        assertEquals(1, telecom.voicemailCalls)
    }

    @Test
    fun `key click inserts at the cursor and replaces a selection`() {
        val viewModel = viewModel()
        viewModel.onInputChange(DialpadInput("1234", 2))

        viewModel.onKeyClick('9')
        assertEquals(DialpadInput("12934", 3), viewModel.uiState.value.input)

        viewModel.onInputChange(DialpadInput("12934", 1, 4))
        viewModel.onKeyClick('5')
        assertEquals(DialpadInput("154", 2), viewModel.uiState.value.input)
    }

    @Test
    fun `delete removes before the cursor or the selection and does nothing at the start`() {
        val viewModel = viewModel()
        viewModel.onInputChange(DialpadInput("1234", 2))

        viewModel.onDeleteClick()
        assertEquals(DialpadInput("134", 1), viewModel.uiState.value.input)

        viewModel.onInputChange(DialpadInput("134", 0))
        viewModel.onDeleteClick()
        assertEquals(DialpadInput("134", 0), viewModel.uiState.value.input)

        viewModel.onInputChange(DialpadInput("134", 1, 2))
        viewModel.onDeleteClick()
        assertEquals(DialpadInput("14", 1), viewModel.uiState.value.input)
    }

    @Test
    fun `long press zero adds plus at the cursor`() {
        val viewModel = viewModel()
        viewModel.onInputChange(DialpadInput("0501234567", 0))

        viewModel.onKeyLongClick('0')

        assertEquals(DialpadInput("+0501234567", 1), viewModel.uiState.value.input)
    }

    @Test
    fun `paste keeps only dialable characters and puts the cursor after them`() {
        val viewModel = viewModel()

        viewModel.onInputChange(DialpadInput("12(050) 1-800-ab34", 16))

        assertEquals(DialpadInput("12050180034", 9), viewModel.uiState.value.input)
    }

    @Test
    fun `set number puts the cursor at the end`() {
        val viewModel = viewModel()

        viewModel.setNumber("050 123")

        assertEquals(DialpadInput("050123", 6), viewModel.uiState.value.input)
    }

    @Test
    fun `key click replaces a reversed selection`() {
        val viewModel = viewModel()
        viewModel.onInputChange(DialpadInput("12345", 4, 1))

        viewModel.onKeyClick('9')

        assertEquals(DialpadInput("195", 2), viewModel.uiState.value.input)
    }

    private companion object {
        val JOHN = Contact(id = 1, name = "John Smith", number = "050-111-1111")
        val JOSE = Contact(id = 2, name = "José", number = "0503333333")
        val MARIA = Contact(id = 3, name = "Maria", number = "+972 52 222 2222")
    }
}
