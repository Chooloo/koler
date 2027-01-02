package com.chooloo.www.koler.ui.main

import androidx.lifecycle.SavedStateHandle
import com.chooloo.www.chooloolib.domain.enum.Page
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.model.Settings
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeRecentRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.usecase.ClearMissedCalls
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import com.chooloo.www.koler.ui.call.FakeCallRepository
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val callRepository = FakeCallRepository()
    private val telecomRepository = FakeTelecomRepository()
    private val recentRepository = FakeRecentRepository()
    private val viewModel by lazy { aViewModel() }

    private fun aViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        preferenceRepository: FakePreferenceRepository = FakePreferenceRepository(),
    ) = MainViewModel(
        savedStateHandle,
        preferenceRepository,
        callRepository,
        ClearMissedCalls(telecomRepository, recentRepository),
        GetPrimaryCall(),
    )

    private fun aCall(state: CallState, id: String = "c1") =
        Call(id = id, state = state, number = "111", textReplies = emptyList())

    private fun runSubscribed(block: suspend () -> Unit) = runTest(mainDispatcherRule.dispatcher) {
        viewModel.ongoingCall.launchIn(backgroundScope)
        viewModel.uiState.launchIn(backgroundScope)
        block()
    }

    @Test
    fun `ongoing call follows the primary call`() = runSubscribed {
        val held = aCall(CallState.HOLDING)
        val active = aCall(CallState.ACTIVE, id = "c2")

        callRepository.calls.value = listOf(held, active)

        assertEquals(active, viewModel.ongoingCall.value)
    }

    @Test
    fun `ongoing call clears when the last call ends`() = runSubscribed {
        callRepository.calls.value = listOf(aCall(CallState.ACTIVE))

        callRepository.calls.value = emptyList()

        assertNull(viewModel.ongoingCall.value)
    }

    @Test
    fun `dial sheet closes when a call starts`() = runSubscribed {
        viewModel.onDialpadOpen()

        callRepository.calls.value = listOf(aCall(CallState.DIALING))

        assertFalse(viewModel.uiState.value.isDialpadOpen)
    }

    @Test
    fun `dial sheet stays open while a call only rings`() = runSubscribed {
        viewModel.onDialpadOpen()

        callRepository.calls.value = listOf(aCall(CallState.INCOMING))

        assertTrue(viewModel.uiState.value.isDialpadOpen)
    }

    @Test
    fun `dial sheet can reopen during a call`() = runSubscribed {
        callRepository.calls.value = listOf(aCall(CallState.ACTIVE))

        viewModel.onDialpadOpen()

        assertTrue(viewModel.uiState.value.isDialpadOpen)
    }

    @Test
    fun `dialer default page does not open the sheet during a call`() =
        runTest(mainDispatcherRule.dispatcher) {
            callRepository.calls.value = listOf(aCall(CallState.ACTIVE))
            val viewModel = aViewModel(
                preferenceRepository =
                    FakePreferenceRepository(Settings(defaultPage = Page.DIALER)),
            )
            viewModel.uiState.launchIn(backgroundScope)

            assertFalse(viewModel.uiState.value.isDialpadOpen)
        }

    @Test
    fun `opening missed calls shows recents with nothing covering it`() = runSubscribed {
        viewModel.onTabSelected(MainViewModel.Tab.CONTACTS)
        viewModel.onDialpadOpen()
        viewModel.onSettingsOpen()
        viewModel.search.open()
        viewModel.search.changeText("dana")

        viewModel.onMissedCallsOpened()

        val state = viewModel.uiState.value
        assertEquals(MainViewModel.Tab.RECENTS, state.tab)
        assertFalse(state.isDialpadOpen)
        assertFalse(state.isSettingsOpen)
        assertFalse(state.isSearching)
        assertEquals("", state.searchText)
    }

    @Test
    fun `opening missed calls asks for the newest call until it is shown`() = runSubscribed {
        viewModel.onMissedCallsOpened()
        assertTrue(viewModel.uiState.value.isNewestCallRequested)

        viewModel.onNewestCallShown()

        assertFalse(viewModel.uiState.value.isNewestCallRequested)
    }

    @Test
    fun `opening missed calls clears them`() = runSubscribed {
        viewModel.onMissedCallsOpened()

        assertEquals(1, telecomRepository.missedCallsNotificationCancels)
        assertEquals(1, recentRepository.missedCallsReadMarks)
    }

    @Test
    fun `failed clearing of missed calls still opens recents`() = runSubscribed {
        recentRepository.markReadError =
            ContentException.RequestFailed("uri", SecurityException("no WRITE_CALL_LOG"))
        viewModel.onTabSelected(MainViewModel.Tab.CONTACTS)

        viewModel.onMissedCallsOpened()

        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
    }

    @Test
    fun `failed cancel of the missed calls notification still opens recents`() = runSubscribed {
        telecomRepository.cancelError =
            TelecomException(SecurityException("not the default dialer"))
        viewModel.onTabSelected(MainViewModel.Tab.CONTACTS)

        viewModel.onMissedCallsOpened()

        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
    }

    @Test
    fun `recents default page starts on recents`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = aViewModel(
            preferenceRepository = FakePreferenceRepository(Settings(defaultPage = Page.RECENTS)),
        )

        viewModel.uiState.launchIn(backgroundScope)

        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.startTab)
        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
    }

    @Test
    fun `contacts default page starts on contacts`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = aViewModel(
            preferenceRepository = FakePreferenceRepository(Settings(defaultPage = Page.CONTACTS)),
        )

        viewModel.uiState.launchIn(backgroundScope)

        assertEquals(MainViewModel.Tab.CONTACTS, viewModel.uiState.value.startTab)
        assertEquals(MainViewModel.Tab.CONTACTS, viewModel.uiState.value.tab)
    }

    @Test
    fun `dialer default page starts on recents`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = aViewModel(
            preferenceRepository = FakePreferenceRepository(Settings(defaultPage = Page.DIALER)),
        )

        viewModel.uiState.launchIn(backgroundScope)

        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.startTab)
        assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
    }

    @Test
    fun `start tab is right when the open tab comes from saved state`() =
        runTest(mainDispatcherRule.dispatcher) {
            val savedStateHandle = SavedStateHandle()
            val preferenceRepository =
                FakePreferenceRepository(Settings(defaultPage = Page.CONTACTS))
            aViewModel(savedStateHandle, preferenceRepository)
                .onTabSelected(MainViewModel.Tab.RECENTS)

            val restored = aViewModel(savedStateHandle, preferenceRepository)
            restored.uiState.launchIn(backgroundScope)

            assertEquals(MainViewModel.Tab.RECENTS, restored.uiState.value.tab)
            assertEquals(MainViewModel.Tab.CONTACTS, restored.uiState.value.startTab)
        }

    @Test
    fun `changing the default page changes the start tab and keeps the open tab`() =
        runTest(mainDispatcherRule.dispatcher) {
            val preferenceRepository =
                FakePreferenceRepository(Settings(defaultPage = Page.RECENTS))
            val viewModel = aViewModel(preferenceRepository = preferenceRepository)
            viewModel.uiState.launchIn(backgroundScope)

            preferenceRepository.setDefaultPage(Page.CONTACTS)

            assertEquals(MainViewModel.Tab.CONTACTS, viewModel.uiState.value.startTab)
            assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
        }

    @Test
    fun `opening missed calls keeps contacts as the start tab`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = aViewModel(
                preferenceRepository =
                    FakePreferenceRepository(Settings(defaultPage = Page.CONTACTS)),
            )
            viewModel.uiState.launchIn(backgroundScope)

            viewModel.onMissedCallsOpened()

            assertEquals(MainViewModel.Tab.RECENTS, viewModel.uiState.value.tab)
            assertEquals(MainViewModel.Tab.CONTACTS, viewModel.uiState.value.startTab)
        }
}
