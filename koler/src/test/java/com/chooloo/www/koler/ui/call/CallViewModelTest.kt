package com.chooloo.www.koler.ui.call

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.chooloo.www.chooloolib.domain.model.CallerIdentity
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.testing.FakeAudioRepository
import com.chooloo.www.chooloolib.testing.FakePreferenceRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.chooloolib.testing.MainDispatcherRule
import com.chooloo.www.chooloolib.ui.common.UserMessage
import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.enum.CallCapability
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.enum.CallsState
import com.chooloo.www.koler.domain.model.AudioOutput
import com.chooloo.www.koler.domain.model.BluetoothAudioDevice
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.model.PhoneAccount
import com.chooloo.www.koler.domain.usecase.GetCallsState
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import com.chooloo.www.koler.domain.usecase.SetSpeaker
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CallViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val callRepository = FakeCallRepository()
    private val telecomRepository = FakeTelecomRepository()
    private val preferenceRepository = FakePreferenceRepository()
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC

        override fun withZone(zone: ZoneId): Clock = this

        override fun instant(): Instant =
            Instant.ofEpochMilli(START_MILLIS + mainDispatcherRule.dispatcher.scheduler.currentTime)
    }
    private val viewModel by lazy {
        CallViewModel(
            callRepository,
            FakeAudioRepository(),
            preferenceRepository,
            CallNumber(telecomRepository, preferenceRepository),
            GetPrimaryCall(),
            GetCallsState(),
            SetSpeaker(callRepository),
            clock,
        )
    }

    private fun activeCall(id: String = "c1", state: CallState = CallState.ACTIVE) = Call(
        id = id,
        state = state,
        number = "111",
        textReplies = emptyList(),
        capabilities = setOf(CallCapability.MUTE, CallCapability.HOLD),
    )

    private val simAccount = PhoneAccount(id = "sim", label = "SIM 1")

    private fun waitingCall() = activeCall("waiting", CallState.SELECT_PHONE_ACCOUNT)
        .copy(phoneAccounts = listOf(simAccount))

    private fun photoCall(state: CallState = CallState.INCOMING) = activeCall(state = state).copy(
        caller = CallerIdentity(
            name = "Ann",
            contact = PhoneLookup(
                contactId = 1,
                name = "Ann",
                photoUri = "photo",
                largePhotoUri = "large",
            ),
        ),
    )

    private fun ringingCall(id: String = "c1", textReplies: List<String> = listOf("Busy")) =
        activeCall(id, CallState.INCOMING).copy(textReplies = textReplies)

    private fun toggleTypes() =
        viewModel.uiState.value.actions.filter { it.isToggle }.map { it.type }

    private fun connectedCall(id: String = "c1", state: CallState = CallState.ACTIVE) =
        activeCall(id, state).copy(connectTimeMillis = START_MILLIS)

    private fun mergedCalls() = listOf(
        activeCall("conf").copy(isConference = true),
        activeCall("c1", CallState.CONFERENCED),
        activeCall("c2", CallState.CONFERENCED),
    )

    private fun shownTypes() = viewModel.uiState.value.actions.map { it.type }

    private fun awaitEnd(scope: TestScope): Job =
        scope.backgroundScope.launch { viewModel.awaitCallsEnded() }

    private val scheduler get() = mainDispatcherRule.dispatcher.scheduler

    private fun runSubscribed(block: suspend TestScope.() -> Unit) =
        runTest(mainDispatcherRule.dispatcher) {
            viewModel.uiState.launchIn(backgroundScope)
            viewModel.elapsedSeconds.launchIn(backgroundScope)
            block()
        }

    @Test
    fun `state follows the primary call`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())

        val state = viewModel.uiState.value
        assertEquals("c1", state.call?.id)
        assertEquals(CallsState.ACTIVE, state.callsState)
    }

    @Test
    fun `a held call is shown as soon as the other call disconnects`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall(), activeCall("c2", CallState.HOLDING))

        callRepository.calls.value =
            listOf(activeCall(state = CallState.DISCONNECTED), activeCall("c2", CallState.HOLDING))

        assertEquals("c2", viewModel.uiState.value.call?.id)
    }

    @Test
    fun `screen shown and hidden are reported to the repository`() {
        viewModel.onScreenShown()
        viewModel.onScreenHidden()

        assertEquals(listOf("screen shown true", "screen shown false"), callRepository.actions)
    }

    @Test
    fun `mute and hold toggle from their current state`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall(state = CallState.HOLDING))
        callRepository.audio.value = CallAudio(isMuted = true)

        viewModel.onCallActionClick(CallActionType.MUTE)
        viewModel.onCallActionClick(CallActionType.HOLD)

        assertEquals(listOf("muted false", "unhold c1"), callRepository.actions)
    }

    @Test
    fun `speaker toggles directly without bluetooth`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        callRepository.audio.value =
            CallAudio(
                route = AudioRoute.EARPIECE,
                outputs = listOf(
                    AudioOutput(AudioRoute.EARPIECE, isActive = true),
                    AudioOutput(AudioRoute.SPEAKER, isActive = false),
                ),
            )

        viewModel.onCallActionClick(CallActionType.SPEAKER)

        assertEquals(listOf("route SPEAKER"), callRepository.actions)
    }

    @Test
    fun `speaker opens the route picker when bluetooth is available`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        callRepository.audio.value =
            CallAudio(
                outputs = listOf(
                    AudioOutput(AudioRoute.SPEAKER, isActive = false),
                    AudioOutput(AudioRoute.BLUETOOTH, isActive = false),
                ),
            )

        viewModel.onCallActionClick(CallActionType.SPEAKER)

        assertEquals(CallViewModel.Sheet.AUDIO_ROUTE, viewModel.uiState.value.sheet)
        assertTrue(callRepository.actions.isEmpty())
    }

    @Test
    fun `selecting a bluetooth device switches to it and closes the picker`() = runSubscribed {
        callRepository.audio.value =
            CallAudio(outputs = listOf(AudioOutput(AudioRoute.BLUETOOTH, isActive = false)))
        viewModel.onCallActionClick(CallActionType.SPEAKER)
        viewModel.onAudioOutputSelected(
            AudioOutput(
                AudioRoute.BLUETOOTH,
                isActive = false,
                bluetoothDevice = BluetoothAudioDevice(id = "w", name = "Watch"),
            ),
        )

        assertEquals(listOf("bluetooth w"), callRepository.actions)
        assertEquals(null, viewModel.uiState.value.sheet)
    }

    @Test
    fun `selecting a route without a device switches the route`() = runSubscribed {
        viewModel.onAudioOutputSelected(AudioOutput(AudioRoute.BLUETOOTH, isActive = false))

        assertEquals(listOf("route BLUETOOTH"), callRepository.actions)
    }

    @Test
    fun `actions reflect capabilities and active state`() = runSubscribed {
        callRepository.calls.value =
            listOf(activeCall().copy(capabilities = setOf(CallCapability.MUTE)))
        callRepository.audio.value = CallAudio(isMuted = true, route = AudioRoute.SPEAKER)

        val actions = viewModel.uiState.value.actions.associateBy { it.type }
        assertEquals(true, actions.getValue(CallActionType.MUTE).isActive)
        assertEquals(false, actions.getValue(CallActionType.HOLD).isEnabled)
        assertEquals(true, actions.getValue(CallActionType.SPEAKER).isActive)
    }

    @Test
    fun `mute and hold are toggles`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())

        val toggles = toggleTypes()

        assertTrue(CallActionType.MUTE in toggles)
        assertTrue(CallActionType.HOLD in toggles)
    }

    @Test
    fun `speaker is a toggle without bluetooth`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        callRepository.audio.value =
            CallAudio(outputs = listOf(AudioOutput(AudioRoute.SPEAKER, isActive = false)))

        assertTrue(CallActionType.SPEAKER in toggleTypes())
    }

    @Test
    fun `speaker is not a toggle with bluetooth`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        callRepository.audio.value =
            CallAudio(outputs = listOf(AudioOutput(AudioRoute.BLUETOOTH, isActive = false)))

        assertFalse(CallActionType.SPEAKER in toggleTypes())
    }

    @Test
    fun `keypad, swap, merge and manage are not toggles`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall("c1"), activeCall("c2", CallState.HOLDING))

        assertEquals(listOf(CallActionType.MUTE, CallActionType.SPEAKER), toggleTypes())
    }

    @Test
    fun `two calls show swap, merge and manage in the second row`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall("c1"), activeCall("c2", CallState.HOLDING))

        assertEquals(
            listOf(CallActionType.SWAP, CallActionType.MERGE, CallActionType.MANAGE),
            shownTypes().drop(3),
        )
    }

    @Test
    fun `a merged call shows hold, add call and manage in the second row`() = runSubscribed {
        callRepository.calls.value = mergedCalls()

        assertEquals(
            listOf(CallActionType.HOLD, CallActionType.ADD_CALL, CallActionType.MANAGE),
            shownTypes().drop(3),
        )
    }

    @Test
    fun `mute, speaker and keypad come first in every call state`() = runSubscribed {
        listOf(
            listOf(activeCall(state = CallState.DIALING)),
            listOf(activeCall()),
            listOf(activeCall(state = CallState.HOLDING)),
            listOf(activeCall("c1"), activeCall("c2", CallState.HOLDING)),
            mergedCalls(),
        ).forEach { calls ->
            callRepository.calls.value = calls

            assertEquals(
                listOf(CallActionType.MUTE, CallActionType.SPEAKER, CallActionType.KEYPAD),
                shownTypes().take(3),
            )
        }
    }

    @Test
    fun `manage opens the calls list`() = runSubscribed {
        callRepository.calls.value = mergedCalls()

        viewModel.onCallActionClick(CallActionType.MANAGE)

        assertEquals(CallViewModel.Sheet.MANAGE, viewModel.uiState.value.sheet)
    }

    @Test
    fun `swap is enabled when the repository can swap and tapping it swaps`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall("c1"), activeCall("c2", CallState.HOLDING))
        callRepository.canSwap.value = true

        val swap = viewModel.uiState.value.actions.first { it.type == CallActionType.SWAP }
        viewModel.onCallActionClick(CallActionType.SWAP)

        assertTrue(swap.isEnabled)
        assertEquals(listOf("swap"), callRepository.actions)
    }

    @Test
    fun `swap is disabled when the repository cannot swap`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall("c1"), activeCall("c2", CallState.HOLDING))

        val swap = viewModel.uiState.value.actions.first { it.type == CallActionType.SWAP }

        assertEquals(false, swap.isEnabled)
    }

    @Test
    fun `a merged call shows speaker instead of swap and merge`() = runSubscribed {
        callRepository.calls.value = listOf(
            activeCall("conf").copy(isConference = true),
            activeCall("c1", CallState.CONFERENCED),
            activeCall("c2", CallState.CONFERENCED),
        )

        val state = viewModel.uiState.value
        val types = state.actions.map { it.type }
        assertEquals(CallsState.CONFERENCE, state.callsState)
        assertTrue(CallActionType.SPEAKER in types)
        assertTrue(CallActionType.SWAP !in types && CallActionType.MERGE !in types)
    }

    @Test
    fun `keypad key plays a dtmf tone for the tone length and builds the keypad text`() =
        runSubscribed {
            callRepository.calls.value = listOf(activeCall())

            viewModel.onKeypadKeyClick('5')
            scheduler.advanceTimeBy(149)
            assertEquals("5", viewModel.uiState.value.keypadValue)
            assertEquals(listOf("dtmf start c1 5"), callRepository.actions)

            scheduler.advanceTimeBy(2)
            assertEquals(listOf("dtmf start c1 5", "dtmf stop c1"), callRepository.actions)
        }

    @Test
    fun `fast keypad keys play in order with a gap between tones`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())

        viewModel.onKeypadKeyClick('5')
        viewModel.onKeypadKeyClick('5')
        scheduler.advanceTimeBy(219)
        assertEquals(listOf("dtmf start c1 5", "dtmf stop c1"), callRepository.actions)

        scheduler.advanceTimeBy(2)
        assertEquals(
            listOf("dtmf start c1 5", "dtmf stop c1", "dtmf start c1 5"),
            callRepository.actions,
        )
    }

    @Test
    fun `keypad key without a call plays no dtmf`() = runSubscribed {
        viewModel.onKeypadKeyClick('5')
        scheduler.advanceTimeBy(1_000)

        assertTrue(callRepository.actions.isEmpty())
    }

    @Test
    fun `accept answers the incoming call before state is subscribed`() =
        runTest(mainDispatcherRule.dispatcher) {
            callRepository.calls.value = listOf(
                activeCall(id = "c1", state = CallState.HOLDING),
                activeCall(id = "c2", state = CallState.INCOMING),
            )

            viewModel.onAccept()

            assertEquals(listOf("answer c2"), callRepository.actions)
        }

    @Test
    fun `answering and declining act on the shown call after it was replaced`() = runSubscribed {
        val shown = activeCall(id = "c1", state = CallState.INCOMING)
        callRepository.calls.value = listOf(activeCall(id = "c2", state = CallState.INCOMING))

        viewModel.onAnswerCall(shown)
        viewModel.onHangupCall(shown)

        assertEquals(listOf("answer c1", "decline c1"), callRepository.actions)
    }

    @Test
    fun `swipe to answer follows the setting`() = runSubscribed {
        assertFalse(viewModel.uiState.value.isSwipeToAnswerEnabled)

        preferenceRepository.setIsSwipeToAnswerEnabled(true)

        assertTrue(viewModel.uiState.value.isSwipeToAnswerEnabled)
    }

    @Test
    fun `hanging up while choosing a phone account declines the pending call`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall(state = CallState.SELECT_PHONE_ACCOUNT))

        viewModel.onHangup()

        assertEquals(listOf("decline c1"), callRepository.actions)
    }

    @Test
    fun `dismissing the phone account picker declines the pending call`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall(state = CallState.SELECT_PHONE_ACCOUNT))

        viewModel.onPhoneAccountDismiss()

        assertEquals(listOf("decline c1"), callRepository.actions)
    }

    @Test
    fun `dismissing the account picker while the first call dials ends only the waiting call`() =
        runSubscribed {
            callRepository.calls.value =
                listOf(activeCall(state = CallState.DIALING), waitingCall())

            viewModel.onPhoneAccountDismiss()

            assertEquals(CallsState.WAITING_FOR_ACCOUNT, viewModel.uiState.value.callsState)
            assertEquals(listOf("decline waiting"), callRepository.actions)
        }

    @Test
    fun `selecting an account during an active call uses it for the waiting call`() =
        runSubscribed {
            callRepository.calls.value = listOf(activeCall(), waitingCall())

            viewModel.onPhoneAccountSelected(simAccount)

            assertEquals(listOf("account waiting sim"), callRepository.actions)
        }

    @Test
    fun `dismissing the account picker during an active call ends only the waiting call`() =
        runSubscribed {
            callRepository.calls.value = listOf(activeCall(), waitingCall())

            viewModel.onPhoneAccountDismiss()

            assertEquals(listOf("decline waiting"), callRepository.actions)
        }

    @Test
    fun `selecting an account while another call rings leaves the ringing call alone`() =
        runSubscribed {
            callRepository.calls.value =
                listOf(activeCall(), waitingCall(), activeCall("ringing", CallState.INCOMING))

            viewModel.onPhoneAccountSelected(simAccount)

            assertEquals(listOf("account waiting sim"), callRepository.actions)
        }

    @Test
    fun `dismissing the account picker while another call rings leaves the ringing call alone`() =
        runSubscribed {
            callRepository.calls.value =
                listOf(activeCall(), waitingCall(), activeCall("ringing", CallState.INCOMING))

            viewModel.onPhoneAccountDismiss()

            assertEquals(listOf("decline waiting"), callRepository.actions)
        }

    @Test
    fun `the account picker keeps its accounts while another call rings`() = runSubscribed {
        callRepository.calls.value =
            listOf(activeCall(), waitingCall(), activeCall("ringing", CallState.INCOMING))

        val state = viewModel.uiState.value

        assertEquals("ringing", state.call?.id)
        assertEquals(listOf(simAccount), state.waitingCall?.phoneAccounts)
    }

    @Test
    fun `the account picker returns after the ringing call is declined`() = runSubscribed {
        callRepository.calls.value =
            listOf(activeCall(), waitingCall(), activeCall("ringing", CallState.INCOMING))
        val ringingState = viewModel.uiState.value.callsState

        callRepository.calls.value = listOf(activeCall(), waitingCall())

        assertEquals(CallsState.INCOMING, ringingState)
        assertEquals(CallsState.WAITING_FOR_ACCOUNT, viewModel.uiState.value.callsState)
    }

    @Test
    fun `the account picker returns after the ringing call is answered`() = runSubscribed {
        callRepository.calls.value =
            listOf(activeCall(), waitingCall(), activeCall("ringing", CallState.INCOMING))
        val ringingState = viewModel.uiState.value.callsState

        callRepository.calls.value =
            listOf(activeCall(state = CallState.HOLDING), waitingCall(), activeCall("ringing"))

        assertEquals(CallsState.INCOMING, ringingState)
        assertEquals(CallsState.WAITING_FOR_ACCOUNT, viewModel.uiState.value.callsState)
    }

    @Test
    fun `only add call requires unlocking the phone`() {
        assertEquals(
            listOf(CallActionType.ADD_CALL),
            CallActionType.entries.filter { it.requiresUnlock },
        )
    }

    @Test
    fun `a ringing call with text replies shows only the message button`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())

        assertEquals(
            listOf(CallAction(CallActionType.MESSAGE, isEnabled = true)),
            viewModel.uiState.value.actions,
        )
    }

    @Test
    fun `a ringing call without text replies shows no actions`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall(textReplies = emptyList()))

        assertTrue(viewModel.uiState.value.actions.isEmpty())
    }

    @Test
    fun `a ready-made message declines only the ringing call and closes the sheet`() =
        runSubscribed {
            callRepository.calls.value = listOf(activeCall("c1"), ringingCall("c2"))
            viewModel.onCallActionClick(CallActionType.MESSAGE)

            viewModel.onDeclineMessageClick("Busy")

            assertEquals(listOf("decline c2 with Busy"), callRepository.actions)
            assertNull(viewModel.uiState.value.sheet)
        }

    @Test
    fun `a typed message is trimmed and sent`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        viewModel.onDeclineMessageWrite()
        viewModel.onDeclineMessageChange(" On my way \n")

        viewModel.onDeclineMessageSend()

        assertEquals(listOf("decline c1 with On my way"), callRepository.actions)
    }

    @Test
    fun `a blank message is not sent`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        viewModel.onDeclineMessageWrite()
        viewModel.onDeclineMessageChange(" \n")

        viewModel.onDeclineMessageSend()

        assertTrue(callRepository.actions.isEmpty())
        assertEquals(CallViewModel.Sheet.DECLINE_MESSAGE, viewModel.uiState.value.sheet)
    }

    @Test
    fun `a second tap on a message sends nothing`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        viewModel.onDeclineMessageClick("Busy")

        viewModel.onDeclineMessageClick("Busy")

        assertEquals(listOf("decline c1 with Busy"), callRepository.actions)
    }

    @Test
    fun `decline message sheet closes when the call stops ringing`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        assertEquals(CallViewModel.Sheet.DECLINE_MESSAGE, viewModel.uiState.value.sheet)

        callRepository.calls.value = listOf(activeCall(state = CallState.DISCONNECTED))

        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `decline message sheet closes when another call rings instead`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall("c1"))
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        assertEquals(CallViewModel.Sheet.DECLINE_MESSAGE, viewModel.uiState.value.sheet)

        callRepository.calls.value = listOf(ringingCall("c2"))

        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `a message tapped after another call took over never goes to that call`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall("c1"))
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        callRepository.calls.value = listOf(ringingCall("c2"))

        viewModel.onDeclineMessageClick("Busy")

        assertEquals(listOf("decline c1 with Busy"), callRepository.actions)
    }

    @Test
    fun `write your own does nothing once the sheet is closing`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        callRepository.calls.value = emptyList()

        viewModel.onDeclineMessageWrite()

        assertNull(viewModel.uiState.value.declineMessage)
    }

    @Test
    fun `decline message sheet reopens on the list`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onCallActionClick(CallActionType.MESSAGE)
        viewModel.onDeclineMessageWrite()
        viewModel.onDeclineMessageChange("On my way")
        viewModel.onSheetDismiss()

        viewModel.onCallActionClick(CallActionType.MESSAGE)

        assertNull(viewModel.uiState.value.declineMessage)
    }

    @Test
    fun `add call sheet closes when the new call is added`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        viewModel.onCallActionClick(CallActionType.ADD_CALL)

        callRepository.calls.value =
            listOf(
                activeCall(state = CallState.HOLDING),
                activeCall(id = "c2", state = CallState.DIALING),
            )

        assertEquals(null, viewModel.uiState.value.sheet)
    }

    @Test
    fun `add call sheet reopens with search closed`() = runSubscribed {
        viewModel.onCallActionClick(CallActionType.ADD_CALL)
        viewModel.onAddCallSearchOpen()
        viewModel.onAddCallSearchChange("Dana")
        viewModel.onSheetDismiss()

        viewModel.onCallActionClick(CallActionType.ADD_CALL)

        assertEquals(null, viewModel.uiState.value.addCallSearch)
    }

    @Test
    fun `picking a contact calls its number`() = runSubscribed {
        viewModel.onAddCallContactClick(Contact(id = 2, name = "Noa", number = "222"))

        assertEquals(listOf("222"), telecomRepository.calledNumbers)
        assertEquals(null, viewModel.uiState.value.message)
    }

    @Test
    fun `picking a contact follows the hide number setting`() = runSubscribed {
        preferenceRepository.setIsNumberHidden(true)

        viewModel.onAddCallContactClick(Contact(id = 2, name = "Noa", number = "222"))

        assertEquals(listOf("222"), telecomRepository.hiddenCalledNumbers)
    }

    @Test
    fun `picking a contact without a number shows call failed`() = runSubscribed {
        viewModel.onAddCallContactClick(Contact(id = 2, name = "Noa"))

        assertTrue(telecomRepository.calledNumbers.isEmpty())
        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `a failed contact call shows call failed`() = runSubscribed {
        telecomRepository.callError = TelecomException(SecurityException("no CALL_PHONE"))

        viewModel.onAddCallContactClick(Contact(id = 2, name = "Noa", number = "222"))

        assertEquals(UserMessage.CALL_FAILED, viewModel.uiState.value.message)
    }

    @Test
    fun `a cancelled contact call shows no message`() = runSubscribed {
        telecomRepository.callError = CancellationException("screen closed")

        viewModel.onAddCallContactClick(Contact(id = 2, name = "Noa", number = "222"))

        assertEquals(null, viewModel.uiState.value.message)
    }

    @Test
    fun `keypad sheet stays open when a call is added`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall())
        viewModel.onShowKeypad()

        callRepository.calls.value =
            listOf(activeCall(), activeCall(id = "c2", state = CallState.INCOMING))

        assertEquals(CallViewModel.Sheet.KEYPAD, viewModel.uiState.value.sheet)
    }

    @Test
    fun `no full-screen photo while the setting is off`() = runSubscribed {
        callRepository.calls.value = listOf(photoCall())

        assertNull(viewModel.uiState.value.fullScreenPhotoUri)
    }

    @Test
    fun `a ringing call shows the large photo full screen`() = runSubscribed {
        preferenceRepository.setIsCallerPhotoFullScreen(true)
        callRepository.calls.value = listOf(photoCall())

        assertEquals("large", viewModel.uiState.value.fullScreenPhotoUri)
    }

    @Test
    fun `no full-screen photo after the call is answered`() = runSubscribed {
        preferenceRepository.setIsCallerPhotoFullScreen(true)
        callRepository.calls.value = listOf(photoCall())
        callRepository.calls.value = listOf(photoCall(CallState.ACTIVE))

        assertNull(viewModel.uiState.value.fullScreenPhotoUri)
    }

    @Test
    fun `no full-screen photo for a thumbnail-only contact`() = runSubscribed {
        preferenceRepository.setIsCallerPhotoFullScreen(true)
        callRepository.calls.value = listOf(
            photoCall().copy(
                caller = CallerIdentity(
                    name = "Ann",
                    contact = PhoneLookup(contactId = 1, name = "Ann", photoUri = "photo"),
                ),
            ),
        )

        assertNull(viewModel.uiState.value.fullScreenPhotoUri)
    }

    @Test
    fun `no full-screen photo for a conference`() = runSubscribed {
        preferenceRepository.setIsCallerPhotoFullScreen(true)
        callRepository.calls.value = listOf(photoCall().copy(isConference = true))

        assertNull(viewModel.uiState.value.fullScreenPhotoUri)
    }

    @Test
    fun `state carries the call failure`() = runSubscribed {
        callRepository.failure.value = CallFailure.NoSignal

        assertEquals(CallFailure.NoSignal, viewModel.uiState.value.failure)
    }

    @Test
    fun `dismissing the failure clears it`() = runSubscribed {
        callRepository.failure.value = CallFailure.NoSignal

        viewModel.onFailureDismiss()

        assertNull(viewModel.uiState.value.failure)
    }

    @Test
    fun `a screen destroyed without being hidden is reported hidden once`() {
        val store = ViewModelStore()
        ViewModelProvider.create(
            store,
            viewModelFactory { initializer { viewModel } },
        )[CallViewModel::class].onScreenShown()

        store.clear()
        viewModel.onScreenHidden()

        assertEquals(listOf("screen shown true", "screen shown false"), callRepository.actions)
    }

    @Test
    fun `hiding the screen clears the failure`() = runSubscribed {
        callRepository.failure.value = CallFailure.NoSignal

        viewModel.onScreenHidden()

        assertNull(viewModel.uiState.value.failure)
    }

    @Test
    fun `calls have not ended until the failure is dismissed`() =
        runTest(mainDispatcherRule.dispatcher) {
            callRepository.failure.value = CallFailure.NoSignal
            val ended = backgroundScope.launch { viewModel.awaitCallsEnded() }
            assertFalse(ended.isCompleted)

            viewModel.onFailureDismiss()

            assertTrue(ended.isCompleted)
        }

    @Test
    fun `calls have not ended after a dismiss while another call goes on`() =
        runTest(mainDispatcherRule.dispatcher) {
            callRepository.calls.value = listOf(activeCall())
            callRepository.failure.value = CallFailure.NoSignal
            val ended = backgroundScope.launch { viewModel.awaitCallsEnded() }

            viewModel.onFailureDismiss()

            assertFalse(ended.isCompleted)
        }

    @Test
    fun `a connected call closes one and a half seconds after it ends`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        val ended = awaitEnd(this)

        callRepository.calls.value = emptyList()
        scheduler.advanceTimeBy(1_499)
        assertFalse(ended.isCompleted)

        scheduler.advanceTimeBy(2)
        assertTrue(ended.isCompleted)
    }

    @Test
    fun `the close waits until a disconnected call is removed`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        val ended = awaitEnd(this)
        callRepository.calls.value = listOf(connectedCall(state = CallState.DISCONNECTED))
        scheduler.advanceTimeBy(5_000)
        assertFalse(ended.isCompleted)

        callRepository.calls.value = emptyList()

        assertTrue(ended.isCompleted)
    }

    @Test
    fun `waiting again after a rotation does not restart the close`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        callRepository.calls.value = emptyList()
        awaitEnd(this).cancel()
        scheduler.advanceTimeBy(1_000)

        val ended = awaitEnd(this)
        scheduler.advanceTimeBy(501)

        assertTrue(ended.isCompleted)
    }

    @Test
    fun `a call that never connected closes at once`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        val ended = awaitEnd(this)

        callRepository.calls.value = emptyList()

        assertTrue(ended.isCompleted)
    }

    @Test
    fun `a new call during the final time cancels the close`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        val ended = awaitEnd(this)
        callRepository.calls.value = emptyList()
        scheduler.advanceTimeBy(1_000)

        callRepository.calls.value = listOf(ringingCall("c2"))
        scheduler.advanceTimeBy(5_000)

        assertFalse(ended.isCompleted)
        assertEquals("c2", viewModel.uiState.value.call?.id)
    }

    @Test
    fun `a call ringing during the final time ignores taps at first`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        callRepository.calls.value = emptyList()
        scheduler.advanceTimeBy(1_000)
        callRepository.calls.value = listOf(ringingCall("c2"))

        viewModel.onDeclineCall(ringingCall("c2"))
        assertTrue(callRepository.actions.isEmpty())

        scheduler.advanceTimeBy(501)
        viewModel.onDeclineCall(ringingCall("c2"))

        assertEquals(listOf("decline c2"), callRepository.actions)
    }

    @Test
    fun `a failure dismissed after the final time closes at once`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        val ended = awaitEnd(this)
        callRepository.failure.value = CallFailure.NoSignal
        callRepository.calls.value = emptyList()
        scheduler.advanceTimeBy(5_000)
        assertFalse(ended.isCompleted)

        viewModel.onFailureDismiss()

        assertTrue(ended.isCompleted)
    }

    @Test
    fun `one of two calls ending does not close the screen`() = runSubscribed {
        val held = connectedCall("c2", CallState.HOLDING)
        callRepository.calls.value = listOf(connectedCall(), held)
        val ended = awaitEnd(this)

        callRepository.calls.value = listOf(held)
        scheduler.advanceTimeBy(5_000)

        assertFalse(ended.isCompleted)
        assertEquals("c2", viewModel.uiState.value.call?.id)
    }

    @Test
    fun `the last caller stays as disconnected after the call is removed`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())

        callRepository.calls.value = emptyList()

        val state = viewModel.uiState.value
        assertEquals("c1", state.call?.id)
        assertEquals(CallState.DISCONNECTED, state.call?.state)
        assertTrue(state.callsState.isEnded)
    }

    @Test
    fun `the screen never loses its caller while the call ends`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        val shownIds = mutableListOf<String?>()
        backgroundScope.launch { viewModel.uiState.collect { shownIds += it.call?.id } }

        callRepository.calls.value = emptyList()

        assertEquals(setOf<String?>("c1"), shownIds.toSet())
    }

    @Test
    fun `the time ticks each second and stops at the end`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        scheduler.advanceTimeBy(3_500)
        assertEquals(3L, viewModel.elapsedSeconds.value)

        callRepository.calls.value = emptyList()
        scheduler.advanceTimeBy(5_000)

        assertEquals(3L, viewModel.elapsedSeconds.value)
    }

    @Test
    fun `a pending outgoing call does not show the time of the ended call`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        scheduler.advanceTimeBy(3_500)
        callRepository.calls.value = emptyList()

        callRepository.hasPendingOutgoing.value = true

        assertNull(viewModel.elapsedSeconds.value)
    }

    @Test
    fun `the time changes on the full second of the call`() = runSubscribed {
        scheduler.advanceTimeBy(400)
        callRepository.calls.value = listOf(connectedCall())

        scheduler.advanceTimeBy(601)

        assertEquals(1L, viewModel.elapsedSeconds.value)
    }

    @Test
    fun `the open sheet and the keypad digits are cleared at the end`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        viewModel.onShowKeypad()
        viewModel.onKeypadKeyClick('5')

        callRepository.calls.value = emptyList()
        viewModel.onKeypadKeyClick('6')

        assertNull(viewModel.uiState.value.sheet)
        assertEquals("", viewModel.uiState.value.keypadValue)
    }

    @Test
    fun `a double tap on answer does not hang up`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        viewModel.onAnswerCall(ringingCall())
        callRepository.calls.value = listOf(connectedCall())

        scheduler.advanceTimeBy(499)
        viewModel.onHangup()

        assertEquals(listOf("answer c1"), callRepository.actions)
    }

    @Test
    fun `end works half a second after answering`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())
        callRepository.calls.value = listOf(connectedCall())

        scheduler.advanceTimeBy(501)
        viewModel.onHangup()

        assertEquals(listOf("decline c1"), callRepository.actions)
    }

    @Test
    fun `the first ring can be answered at once`() = runSubscribed {
        callRepository.calls.value = listOf(ringingCall())

        viewModel.onAnswerCall(ringingCall())

        assertEquals(listOf("answer c1"), callRepository.actions)
    }

    @Test
    fun `choosing a phone account does not block end`() = runSubscribed {
        callRepository.calls.value = listOf(activeCall(state = CallState.SELECT_PHONE_ACCOUNT))
        callRepository.calls.value = listOf(activeCall(state = CallState.DIALING))

        viewModel.onHangup()

        assertEquals(listOf("decline c1"), callRepository.actions)
    }

    @Test
    fun `a second call ringing over a live call ignores taps at first`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        callRepository.calls.value = listOf(connectedCall(), ringingCall("c2"))

        viewModel.onAnswerCall(ringingCall("c2"))
        viewModel.onDeclineCall(ringingCall("c2"))
        assertTrue(callRepository.actions.isEmpty())

        scheduler.advanceTimeBy(501)
        viewModel.onDeclineCall(ringingCall("c2"))

        assertEquals(listOf("decline c2"), callRepository.actions)
    }

    @Test
    fun `the manage list and the notification answer work at once`() = runSubscribed {
        callRepository.calls.value = listOf(connectedCall())
        callRepository.calls.value = listOf(connectedCall(), ringingCall("c2"))

        viewModel.onAccept()
        viewModel.onHangupCall(connectedCall())

        assertEquals(listOf("answer c2", "decline c1"), callRepository.actions)
    }

    private companion object {
        const val START_MILLIS = 1_000_000L
    }
}
