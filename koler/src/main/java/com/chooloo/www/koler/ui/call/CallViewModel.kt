package com.chooloo.www.koler.ui.call

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chooloo.www.chooloolib.domain.model.Contact
import com.chooloo.www.chooloolib.domain.model.TelecomException
import com.chooloo.www.chooloolib.domain.repository.AudioRepository
import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.usecase.CallNumber
import com.chooloo.www.chooloolib.ui.common.UserMessage
import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.enum.CallCapability
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.enum.CallsState
import com.chooloo.www.koler.domain.model.AudioOutput
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.model.PhoneAccount
import com.chooloo.www.koler.domain.repository.CallRepository
import com.chooloo.www.koler.domain.usecase.GetCallsState
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import com.chooloo.www.koler.domain.usecase.SetSpeaker
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CallViewModel @Inject constructor(
    private val callRepository: CallRepository,
    private val audioRepository: AudioRepository,
    private val preferenceRepository: PreferenceRepository,
    private val callNumber: CallNumber,
    private val getPrimaryCall: GetPrimaryCall,
    private val getCallsState: GetCallsState,
    private val setSpeaker: SetSpeaker,
) : ViewModel() {
    enum class Sheet { KEYPAD, ADD_CALL, MANAGE, AUDIO_ROUTE, DECLINE_MESSAGE }

    data class UiState(
        val call: Call? = null,
        val waitingCall: Call? = null,
        val calls: List<Call> = emptyList(),
        val callsState: CallsState = CallsState.NO_CALLS,
        val elapsedSeconds: Long? = null,
        val fullScreenPhotoUri: String? = null,
        val audio: CallAudio = CallAudio(),
        val actions: List<CallAction> = emptyList(),
        val keypadValue: String = "",
        val sheet: Sheet? = null,
        val addCallSearch: String? = null,
        val declineMessage: String? = null,
        val message: UserMessage? = null,
        val isSwipeToAnswerEnabled: Boolean = false,
        val failure: CallFailure? = null,
    )

    private data class LocalState(
        val keypadValue: String = "",
        val sheet: Sheet? = null,
        val addCallSearch: String? = null,
        val declineCallId: String? = null,
        val declineMessage: String? = null,
        val message: UserMessage? = null,
    )

    private val localState = MutableStateFlow(LocalState())
    private val dtmfMutex = Mutex()

    private val primaryCall = callRepository.calls.map { getPrimaryCall(it) }

    private val elapsedSeconds = primaryCall.map { call ->
        call?.connectTimeMillis?.takeIf { call.hasStarted }
    }
        .distinctUntilChanged()
        .flatMapLatest { connectTime ->
            if (connectTime == null) {
                flowOf<Long?>(null)
            } else {
                flow<Long?> {
                    while (true) {
                        emit((System.currentTimeMillis() - connectTime) / 1000)
                        delay(1000)
                    }
                }
            }
        }

    val uiState: StateFlow<UiState> = combine(
        callRepository.calls,
        callRepository.audio,
        combine(
            callRepository.hasPendingOutgoing,
            callRepository.canAddCall,
            callRepository.canSwap,
            ::Triple,
        ),
        elapsedSeconds,
        combine(localState, preferenceRepository.settings, callRepository.failure, ::Triple),
    ) {
            calls,
            audio,
            (hasPendingOutgoing, canAddCall, canSwap),
            elapsed,
            (local, settings, failure),
        ->
        val call = getPrimaryCall(calls)
        val state = getCallsState(calls, hasPendingOutgoing)
        UiState(
            call = call,
            waitingCall = calls.firstOrNull { it.state == CallState.SELECT_PHONE_ACCOUNT },
            calls = calls,
            callsState = state,
            elapsedSeconds = elapsed,
            fullScreenPhotoUri = call
                ?.takeIf {
                    settings.isCallerPhotoFullScreen &&
                        it.state == CallState.INCOMING &&
                        !it.isConference
                }
                ?.caller
                ?.contact
                ?.largePhotoUri,
            audio = audio,
            actions = actions(state, call, audio, canAddCall, canSwap),
            keypadValue = local.keypadValue,
            sheet = sheet(local, call),
            addCallSearch = local.addCallSearch,
            declineMessage = local.declineMessage,
            message = local.message,
            isSwipeToAnswerEnabled = settings.isSwipeToAnswerEnabled,
            failure = failure,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())

    init {
        closeAddCallWhenCallAdded()
    }

    fun onCallActionClick(type: CallActionType) {
        val state = uiState.value
        val callId = state.call?.id
        when (type) {
            CallActionType.SWAP -> callRepository.swap()

            CallActionType.MERGE -> callId?.let(callRepository::merge)

            CallActionType.HOLD -> callId?.let {
                if (state.call?.state == CallState.HOLDING) {
                    callRepository.unhold(it)
                } else {
                    callRepository.hold(it)
                }
            }

            CallActionType.MUTE -> callRepository.setMuted(!state.audio.isMuted)

            CallActionType.KEYPAD -> showSheet(Sheet.KEYPAD)

            CallActionType.ADD_CALL ->
                localState.update { it.copy(sheet = Sheet.ADD_CALL, addCallSearch = null) }

            CallActionType.SPEAKER ->
                if (hasBluetoothOutput(state.audio)) {
                    showSheet(Sheet.AUDIO_ROUTE)
                } else {
                    setSpeaker(state.audio.route != AudioRoute.SPEAKER)
                }

            CallActionType.MESSAGE -> localState.update {
                it.copy(
                    sheet = Sheet.DECLINE_MESSAGE,
                    declineCallId = callId,
                    declineMessage = null,
                )
            }
        }
    }

    suspend fun awaitCallsEnded() {
        combine(callRepository.calls, callRepository.failure) { _, _ ->
            callRepository.calls.value.isEmpty() && callRepository.failure.value == null
        }.first { it }
    }

    fun onScreenShown() = callRepository.setCallScreenShown(true)

    fun onScreenHidden() {
        callRepository.setCallScreenShown(false)
        callRepository.clearFailure()
    }

    fun onFailureDismiss() = callRepository.clearFailure()

    fun onAccept() {
        getPrimaryCall(callRepository.calls.value)?.id?.let(callRepository::answer)
    }

    fun onHangup() {
        uiState.value.call?.id?.let(callRepository::decline)
    }

    fun onManage() = showSheet(Sheet.MANAGE)

    fun onKeypadKeyClick(key: Char) {
        uiState.value.call?.id?.let { playDtmf(it, key) }
        localState.update { it.copy(keypadValue = it.keypadValue + key) }
        viewModelScope.launch {
            if (preferenceRepository.settings.first().isDialpadVibrateEnabled) {
                audioRepository.vibrate()
            }
        }
    }

    fun onPhoneAccountSelected(account: PhoneAccount) {
        uiState.value.waitingCall?.id?.let { callRepository.selectPhoneAccount(it, account.id) }
    }

    fun onPhoneAccountDismiss() {
        uiState.value.waitingCall?.id?.let(callRepository::decline)
    }

    fun onAudioOutputSelected(output: AudioOutput) {
        if (output.bluetoothDevice == null) {
            callRepository.setAudioRoute(output.route)
        } else {
            callRepository.setBluetoothDevice(output.bluetoothDevice.id)
        }
        onSheetDismiss()
    }

    fun onAnswerCall(call: Call) = callRepository.answer(call.id)

    fun onHangupCall(call: Call) = callRepository.decline(call.id)

    fun onSeparateCall(call: Call) = callRepository.separate(call.id)

    fun onShowKeypad() = showSheet(Sheet.KEYPAD)

    fun onSheetDismiss() = localState.update { it.copy(sheet = null) }

    fun onAddCallSearchOpen() = localState.update { it.copy(addCallSearch = "") }

    fun onAddCallSearchChange(text: String) = localState.update { it.copy(addCallSearch = text) }

    fun onAddCallSearchClose() = localState.update { it.copy(addCallSearch = null) }

    fun onAddCallContactClick(contact: Contact) {
        val number = contact.number
        if (number == null) {
            Log.e(TAG, "Add call failed: contact ${contact.id} has no number")
            localState.update { it.copy(message = UserMessage.CALL_FAILED) }
            return
        }
        viewModelScope.launch {
            try {
                callNumber(number)
            } catch (error: TelecomException) {
                onAddCallFailed(error)
            }
        }
    }

    fun onDeclineMessageClick(message: String) {
        val state = localState.value
        if (state.sheet != Sheet.DECLINE_MESSAGE) return
        state.declineCallId?.let { callRepository.declineWithMessage(it, message) }
        onSheetDismiss()
    }

    fun onDeclineMessageWrite() = onDeclineMessageChange("")

    fun onDeclineMessageChange(text: String) {
        if (uiState.value.sheet != Sheet.DECLINE_MESSAGE) return
        localState.update { it.copy(declineMessage = text) }
    }

    fun onDeclineMessageSend() {
        val message = localState.value.declineMessage?.trim()
        if (message.isNullOrEmpty()) return
        onDeclineMessageClick(message)
    }

    fun onMessageShown() = localState.update { it.copy(message = null) }

    private fun onAddCallFailed(error: Exception) {
        Log.e(TAG, "Add call failed", error)
        localState.update { it.copy(message = UserMessage.CALL_FAILED) }
    }

    private fun playDtmf(callId: String, key: Char) {
        viewModelScope.launch {
            dtmfMutex.withLock {
                callRepository.startDtmf(callId, key)
                try {
                    delay(DTMF_TONE_MS)
                } finally {
                    callRepository.stopDtmf(callId)
                }
                delay(DTMF_GAP_MS)
            }
        }
    }

    private fun closeAddCallWhenCallAdded() {
        viewModelScope.launch {
            var previousCount = callRepository.calls.value.size
            callRepository.calls.collect { calls ->
                if (calls.size > previousCount) {
                    localState.update {
                        if (it.sheet == Sheet.ADD_CALL) {
                            it.copy(sheet = null)
                        } else {
                            it
                        }
                    }
                }
                previousCount = calls.size
            }
        }
    }

    private fun showSheet(sheet: Sheet) = localState.update { it.copy(sheet = sheet) }

    private fun sheet(local: LocalState, call: Call?): Sheet? {
        val isDeclinable = call?.id == local.declineCallId && call?.state == CallState.INCOMING
        return local.sheet.takeIf { it != Sheet.DECLINE_MESSAGE || isDeclinable }
    }

    private fun actions(
        state: CallsState,
        call: Call?,
        audio: CallAudio,
        canAddCall: Boolean,
        canSwap: Boolean,
    ): List<CallAction> {
        if (call == null) return emptyList()
        if (state == CallsState.INCOMING) {
            if (call.textReplies.isEmpty()) return emptyList()
            return listOf(CallAction(CallActionType.MESSAGE, isEnabled = true))
        }
        val common = listOf(
            CallAction(CallActionType.KEYPAD, isEnabled = true),
            CallAction(
                CallActionType.MUTE,
                isEnabled = call.can(CallCapability.MUTE),
                isActive = audio.isMuted,
                isToggle = true,
            ),
            CallAction(
                CallActionType.HOLD,
                isEnabled = call.can(CallCapability.HOLD),
                isActive = call.state == CallState.HOLDING,
                isToggle = true,
            ),
            CallAction(CallActionType.ADD_CALL, isEnabled = canAddCall),
        )
        return if (state == CallsState.ACTIVE_MULTI) {
            listOf(
                CallAction(CallActionType.SWAP, isEnabled = canSwap),
                CallAction(CallActionType.MERGE, isEnabled = call.can(CallCapability.MERGE)),
            ) + common
        } else {
            common + CallAction(
                CallActionType.SPEAKER,
                isEnabled = true,
                isActive = audio.route == AudioRoute.SPEAKER,
                isToggle = !hasBluetoothOutput(audio),
            )
        }
    }

    private fun hasBluetoothOutput(audio: CallAudio) =
        audio.outputs.any { it.route == AudioRoute.BLUETOOTH }

    private companion object {
        const val TAG = "CallViewModel"
        const val DTMF_TONE_MS = 150L
        const val DTMF_GAP_MS = 70L
    }
}
