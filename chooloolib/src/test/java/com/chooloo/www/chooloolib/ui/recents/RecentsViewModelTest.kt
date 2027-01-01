package com.chooloo.www.chooloolib.ui.recents

import com.chooloo.www.chooloolib.domain.enum.RecentType
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.testing.FakeNumberLabelRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.FakeSpamRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RecentsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val marked = recent(1, "111").copy(isSpam = true)
    private val unmarked = recent(2, "222")
    private val recents = FakeRecentRepository()
    private val spam = FakeSpamRepository(setOf(marked.number))
    private val labels = FakeNumberLabelRepository(mapOf("222" to "Plumber"))
    private val telecom = FakeTelecomRepository()
    private val preferences = FakePreferenceRepository(Settings(isTapToCallEnabled = true))
    private val viewModel by lazy {
        RecentsViewModel(recents, spam, labels, CallNumber(telecom, preferences), preferences)
    }

    @Test
    fun `tap to call setting reaches the ui state`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        assertTrue(viewModel.uiState.value.isTapToCallEnabled)
    }

    @Test
    fun `call click calls the number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onCallClick("0501234567")

        assertEquals(listOf("0501234567"), telecom.calledNumbers)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `call failure shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        telecom.callError = SecurityException("no CALL_PHONE")

        viewModel.onCallClick("0501234567")

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `call with telephony unavailable shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        telecom.callError = TelephonyUnavailableException(IllegalStateException("no telephony"))

        viewModel.onCallClick("0501234567")

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `spam toggle marks an unmarked number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSpamToggled(unmarked)

        assertEquals(setOf(marked.number, unmarked.number), spam.spam.value)
    }

    @Test
    fun `spam toggle unmarks a marked number`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onSpamToggled(marked)

        assertEquals(emptySet<String>(), spam.spam.value)
    }

    @Test
    fun `spam change failure shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        spam.changeError = IOException("disk full")

        viewModel.onSpamToggled(unmarked)

        assertEquals(UserMessage.SPAM_CHANGE_FAILED, viewModel.uiState.value.message)
        assertEquals(setOf(marked.number), spam.spam.value)
    }

    @Test
    fun `delete confirmed deletes the given calls`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)

        viewModel.onDeleteConfirmed(listOf(7L, 3L))

        assertEquals(listOf(7L, 3L), recents.deletedRecentIds)
        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `delete failure shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        recents.deleteError = SecurityException("no WRITE_CALL_LOG")

        viewModel.onDeleteConfirmed(listOf(7L))

        assertEquals(UserMessage.DELETE_RECENTS_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `cancelled delete shows no message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        recents.deleteError = CancellationException("screen closed")

        viewModel.onDeleteConfirmed(listOf(7L))

        assertNull(viewModel.uiState.value.message)
    }

    @Test
    fun `saved label is trimmed to one line`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.onLabelSaved("111", " Taxi\nnight ")

        assertEquals("Taxi night", labels.labels.value["111"])
    }

    @Test
    fun `saving a blank label removes it`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.onLabelSaved("222", "  ")

        assertNull(labels.labels.value["222"])
    }

    @Test
    fun `label failure shows message`() = runTest(mainDispatcherRule.dispatcher) {
        viewModel.uiState.launchIn(backgroundScope)
        labels.changeError = IOException("disk full")

        viewModel.onLabelSaved("111", "Taxi")

        assertEquals(UserMessage.NUMBER_LABEL_CHANGE_FAILED, viewModel.uiState.value.message)
    }

    private fun recent(id: Long, number: String) = Recent(
        id = id,
        number = number,
        dateMillis = 0,
        type = RecentType.INCOMING,
        simName = null,
    )
}
