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
import com.chooloo.www.koler.domain.model.LastCall
import com.chooloo.www.koler.domain.model.PhoneAccount
import com.chooloo.www.koler.domain.repository.CallRepository
import com.chooloo.www.koler.domain.usecase.GetCallsState
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import com.chooloo.www.koler.domain.usecase.SetSpeaker
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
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
    private val clock: Clock,
) : ViewModel() {
    enum class Sheet { KEYPAD, ADD_CALL, MANAGE, AUDIO_ROUTE, DECLINE_MESSAGE }

    data class UiState(
        val call: Call? = null,
        val waitingCall: Call? = null,
        val calls: List<Call> = emptyList(),
        val callsState: CallsState = CallsState.NO_CALLS,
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

    private val primaryCall = callRepository.calls.map(::shownCall)

    private val lastCall = callRepository.calls
        .runningFold(NO_LAST_CALL) { last, calls ->
            last.followedBy(calls, shownCall(calls), clock.millis())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NO_LAST_CALL)

    private val isFinished = lastCall
        .transformLatest { last ->
            emit(false)
            if (!last.hasEnded) return@transformLatest
            if (last.finalSeconds != null) delay(FINAL_TIME_MS)
            emit(true)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private var areButtonsGuarded = false
    private var isScreenShown = false

    val elapsedSeconds: StateFlow<Long?> = combine(
        primaryCall,
        lastCall,
        callRepository.hasPendingOutgoing,
    ) { primary, last, hasPendingOutgoing ->
        when {
            !last.hasEnded -> last.copy(call = primary ?: last.call)
            hasPendingOutgoing -> NO_LAST_CALL
            else -> last
        }
    }
        .flatMapLatest { if (it.hasEnded) flowOf(it.finalSeconds) else secondsOf(it.call) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val uiState: StateFlow<UiState> = combine(
        callRepository.calls,
        callRepository.audio,
        combine(
            callRepository.hasPendingOutgoing,
            callRepository.canAddCall,
            callRepository.canSwap,
            ::Triple,
        ),
        lastCall,
        combine(localState, preferenceRepository.settings, callRepository.failure, ::Triple),
    ) {
            calls,
            audio,
            (hasPendingOutgoing, canAddCall, canSwap),
            last,
            (local, settings, failure),
        ->
        val primary = shownCall(calls)
        val state = getCallsState(calls, hasPendingOutgoing)
        val call = if (state.isEnded) {
            (last.call ?: primary)?.copy(state = CallState.DISCONNECTED)
        } else {
            primary
        }
        UiState(
            call = call,
            waitingCall = calls.firstOrNull { it.state == CallState.SELECT_PHONE_ACCOUNT },
            calls = calls,
            callsState = state,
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
        closeSheetWhenCallsEnd()
        guardButtonsWhenTheyChange()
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

            CallActionType.MANAGE -> showSheet(Sheet.MANAGE)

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
        combine(callRepository.calls, callRepository.failure, isFinished) { _, _, _ ->
            callRepository.calls.value.isEmpty() &&
                callRepository.failure.value == null &&
                isFinished.value
        }.first { it }
    }

    fun onScreenShown() {
        isScreenShown = true
        callRepository.setCallScreenShown(true)
    }

    fun onScreenHidden() {
        reportScreenHidden()
        callRepository.clearFailure()
    }

    override fun onCleared() = reportScreenHidden()

    fun onFailureDismiss() = callRepository.clearFailure()

    fun onAccept() {
        getPrimaryCall(callRepository.calls.value)?.id?.let(callRepository::answer)
    }

    fun onHangup() {
        if (areButtonsGuarded) return
        uiState.value.call?.id?.let(callRepository::decline)
    }

    fun onKeypadKeyClick(key: Char) {
        if (uiState.value.callsState.isEnded) return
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

    fun onAnswerCall(call: Call) {
        if (areButtonsGuarded) return
        callRepository.answer(call.id)
    }

    fun onDeclineCall(call: Call) {
        if (areButtonsGuarded) return
        callRepository.decline(call.id)
    }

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

    private fun closeSheetWhenCallsEnd() {
        viewModelScope.launch {
            lastCall.filter { it.hasEnded }.collect {
                localState.update { it.copy(sheet = null, keypadValue = "") }
            }
        }
    }

    private fun guardButtonsWhenTheyChange() {
        viewModelScope.launch {
            var hadCall = false
            primaryCall
                .distinctUntilChanged { old, new ->
                    old?.id == new?.id &&
                        (old?.state == CallState.INCOMING) == (new?.state == CallState.INCOMING)
                }
                .collectLatest { call ->
                    areButtonsGuarded = hadCall && call != null
                    hadCall = hadCall || call != null
                    delay(BUTTON_GUARD_MS)
                    areButtonsGuarded = false
                }
        }
    }

    private fun reportScreenHidden() {
        if (!isScreenShown) return
        isScreenShown = false
        callRepository.setCallScreenShown(false)
    }

    private fun shownCall(calls: List<Call>): Call? =
        getPrimaryCall(calls.filter { it.state != CallState.DISCONNECTED }) ?: getPrimaryCall(calls)

    private fun secondsOf(call: Call?): Flow<Long?> = flow {
        while (true) {
            val now = clock.millis()
            emit(call?.elapsedSeconds(now))
            if (call?.hasStarted != true) return@flow
            val millisIntoSecond = (now - call.connectTimeMillis).mod(Call.MILLIS_PER_SECOND)
            delay(Call.MILLIS_PER_SECOND - millisIntoSecond)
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
        if (call == null || state.isEnded) return emptyList()
        if (state == CallsState.INCOMING) {
            if (call.textReplies.isEmpty()) return emptyList()
            return listOf(CallAction(CallActionType.MESSAGE, isEnabled = true))
        }
        return audioActions(call, audio) + callActions(state, call, canAddCall, canSwap)
    }

    private fun audioActions(call: Call, audio: CallAudio) = listOf(
        CallAction(
            CallActionType.MUTE,
            isEnabled = call.can(CallCapability.MUTE),
            isActive = audio.isMuted,
            isToggle = true,
        ),
        CallAction(
            CallActionType.SPEAKER,
            isEnabled = true,
            isActive = audio.route == AudioRoute.SPEAKER,
            isToggle = !hasBluetoothOutput(audio),
        ),
        CallAction(CallActionType.KEYPAD, isEnabled = true),
    )

    private fun callActions(
        state: CallsState,
        call: Call,
        canAddCall: Boolean,
        canSwap: Boolean,
    ): List<CallAction> {
        val actions = if (state == CallsState.ACTIVE_MULTI) {
            listOf(
                CallAction(CallActionType.SWAP, isEnabled = canSwap),
                CallAction(CallActionType.MERGE, isEnabled = call.can(CallCapability.MERGE)),
            )
        } else {
            listOf(
                CallAction(
                    CallActionType.HOLD,
                    isEnabled = call.can(CallCapability.HOLD),
                    isActive = call.state == CallState.HOLDING,
                    isToggle = true,
                ),
                CallAction(CallActionType.ADD_CALL, isEnabled = canAddCall),
            )
        }
        if (!state.canManage) return actions
        return actions + CallAction(CallActionType.MANAGE, isEnabled = true)
    }

    private fun hasBluetoothOutput(audio: CallAudio) =
        audio.outputs.any { it.route == AudioRoute.BLUETOOTH }

    private companion object {
        const val TAG = "CallViewModel"
        const val DTMF_TONE_MS = 150L
        const val DTMF_GAP_MS = 70L
        const val FINAL_TIME_MS = 1500L
        const val BUTTON_GUARD_MS = 500L
        val NO_LAST_CALL = LastCall(call = null, finalSeconds = null, hasEnded = false)
    }
}
