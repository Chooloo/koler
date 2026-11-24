package com.chooloo.www.chooloolib.ui.recents

import com.chooloo.www.chooloolib.domain.enum.RecentType
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.FakeSpamRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class RecentsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val marked = Recent(
        id = 1,
        number = "111",
        dateMillis = 0,
        type = RecentType.INCOMING,
        isSpam = true,
    )
    private val unmarked = Recent(
        id = 2,
        number = "222",
        dateMillis = 0,
        type = RecentType.INCOMING,
    )
    private val recents = FakeRecentRepository()
    private val spam = FakeSpamRepository(setOf(marked.number))
    private val viewModel by lazy {
        RecentsViewModel(recents, spam, FakePreferenceRepository())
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
}
