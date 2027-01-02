package com.chooloo.www.koler.data.repository

import android.os.Build
import android.os.OutcomeReceiver
import android.telecom.Call as TelecomCall
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import android.util.Log
import androidx.annotation.RequiresApi
import com.chooloo.www.chooloolib.di.ApplicationScope
import com.chooloo.www.chooloolib.domain.model.CallerIdentity
import com.chooloo.www.chooloolib.domain.repository.SpamRepository
import com.chooloo.www.chooloolib.domain.usecase.IdentifyCaller
import com.chooloo.www.koler.data.mapper.CallMapper
import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.repository.CallRepository
import java.io.IOException
import java.util.IdentityHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Singleton
class CallRepositoryImpl @Inject constructor(
    private val callMapper: CallMapper,
    private val identifyCaller: IdentifyCaller,
    private val spamRepository: SpamRepository,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : CallRepository {
    private var service: InCallService? = null
    private var nextCallId = 0
    private val telecomCalls = LinkedHashMap<String, TelecomCall>()
    private val callIds = IdentityHashMap<TelecomCall, String>()
    private var audioState: CallAudioState? = null
    private var bluetoothEndpoints = emptyList<CallEndpoint>()
    private var activeEndpoint: CallEndpoint? = null
    private val callCallback = object : TelecomCall.Callback() {
        override fun onStateChanged(call: TelecomCall, state: Int) = publishCalls()
        override fun onParentChanged(call: TelecomCall, parent: TelecomCall?) = publishCalls()
        override fun onChildrenChanged(call: TelecomCall, children: List<TelecomCall>) =
            publishCalls()
        override fun onDetailsChanged(call: TelecomCall, details: TelecomCall.Details) =
            publishCalls()
        override fun onConferenceableCallsChanged(call: TelecomCall, calls: List<TelecomCall>) =
            publishCalls()
        override fun onCannedTextResponsesLoaded(call: TelecomCall, responses: List<String>) =
            publishCalls()
    }

    private val _calls = MutableStateFlow<List<Call>>(emptyList())
    private val callNumbers = _calls.map { calls -> calls.associate { it.id to it.number } }
        .distinctUntilChanged()
    private val _audio = MutableStateFlow(CallAudio())
    private val _canAddCall = MutableStateFlow(false)
    private val _canSwap = MutableStateFlow(false)
    private val _hasPendingOutgoing = MutableStateFlow(false)
    private val _isCallScreenOpening = MutableStateFlow(false)
    private val _isCallScreenShown = MutableStateFlow(false)
    private val _failure = MutableStateFlow<CallFailure?>(null)

    override val calls: StateFlow<List<Call>> = _calls.asStateFlow()
    override val audio: StateFlow<CallAudio> = _audio.asStateFlow()
    override val canAddCall: StateFlow<Boolean> = _canAddCall.asStateFlow()
    override val canSwap: StateFlow<Boolean> = _canSwap.asStateFlow()
    override val hasPendingOutgoing: StateFlow<Boolean> = _hasPendingOutgoing.asStateFlow()
    override val isCallScreenOpening: StateFlow<Boolean> = _isCallScreenOpening.asStateFlow()
    override val isCallScreenShown: StateFlow<Boolean> = _isCallScreenShown.asStateFlow()
    override val failure: StateFlow<CallFailure?> = _failure.asStateFlow()

    init {
        applicationScope.launch { identifyCallers() }
        applicationScope.launch { observeSpam() }
    }

    override fun answer(callId: String) = withCall(callId) { answer(details.videoState) }

    override fun decline(callId: String) = withCall(callId) {
        when {
            callMapper.telecomState(this) != TelecomCall.STATE_RINGING -> disconnect()

            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> reject(
                TelecomCall.REJECT_REASON_DECLINED,
            )

            else -> reject(false, null)
        }
    }

    override fun declineWithMessage(callId: String, message: String) = withCall(callId) {
        if (callMapper.telecomState(this) != TelecomCall.STATE_RINGING) {
            Log.w(TAG, "Ignoring decline with message, call $callId is not ringing")
            return@withCall
        }
        reject(true, message)
    }

    override fun hold(callId: String) = withCall(callId) { hold() }

    override fun unhold(callId: String) = withCall(callId) { unhold() }

    override fun swap() {
        conferenceToSwap()?.swapConference()
            ?: callToUnhold()?.unhold()
            ?: Log.e(TAG, "Cannot swap, no swappable conference or held call")
    }

    override fun merge(callId: String) = withCall(callId) {
        conferenceableCalls.firstOrNull()?.conference(this) ?: mergeConference()
    }

    override fun separate(callId: String) = withCall(callId) { splitFromConference() }

    override fun startDtmf(callId: String, key: Char) = withCall(callId) { playDtmfTone(key) }

    override fun stopDtmf(callId: String) = withCall(callId) { stopDtmfTone() }

    override fun selectPhoneAccount(callId: String, accountId: String) = withCall(callId) {
        val handle = callMapper.availablePhoneAccounts(this)
            .firstOrNull { callMapper.accountId(it) == accountId }
        if (handle == null) {
            Log.e(TAG, "Phone account $accountId is not available for call $callId")
            return@withCall
        }
        phoneAccountSelected(handle, false)
    }

    override fun setMuted(isMuted: Boolean) = withService { setMuted(isMuted) }

    override fun setAudioRoute(route: AudioRoute) = withService {
        setAudioRoute(callMapper.toTelecomRoute(route))
    }

    override fun setBluetoothDevice(deviceId: String) = withService {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Log.e(TAG, "Choosing a bluetooth device needs Android 14")
            return@withService
        }
        val endpoint = bluetoothEndpoints.firstOrNull { callMapper.endpointId(it) == deviceId }
        if (endpoint == null) {
            Log.e(TAG, "Bluetooth device $deviceId is not available")
            return@withService
        }
        requestCallEndpointChange(
            endpoint,
            mainExecutor,
            object : OutcomeReceiver<Void, CallEndpointException> {
                override fun onResult(result: Void?) = Unit

                override fun onError(error: CallEndpointException) {
                    Log.e(TAG, "Failed to switch to bluetooth device $deviceId", error)
                }
            },
        )
    }

    override fun setCallScreenShown(isShown: Boolean) {
        _isCallScreenOpening.value = false
        _isCallScreenShown.value = isShown
    }

    override fun clearFailure() {
        _failure.value = null
    }

    fun onServiceCreated(service: InCallService) {
        this.service = service
        _isCallScreenOpening.value = false
    }

    fun onServiceDestroyed(service: InCallService) {
        if (this.service !== service) return
        this.service = null
        callIds.keys.forEach { it.unregisterCallback(callCallback) }
        telecomCalls.clear()
        callIds.clear()
        audioState = null
        bluetoothEndpoints = emptyList()
        activeEndpoint = null
        _calls.value = emptyList()
        _audio.value = CallAudio()
        _canAddCall.value = false
        _canSwap.value = false
        _hasPendingOutgoing.value = false
        if (_failure.value == null) _isCallScreenOpening.value = false
    }

    fun onCallAdded(call: TelecomCall): Call {
        val id = "call-${nextCallId++}"
        callIds[call] = id
        telecomCalls[id] = call
        call.registerCallback(callCallback)
        _hasPendingOutgoing.value = false
        publishCalls()
        return _calls.value.first { it.id == id }
    }

    fun onCallRemoved(call: TelecomCall) {
        call.unregisterCallback(callCallback)
        callIds.remove(call)?.let(telecomCalls::remove)
        publishCalls()
    }

    internal fun onCallDisconnected(previousState: CallState?, failure: CallFailure?) {
        if (previousState == CallState.DISCONNECTED || previousState == CallState.DISCONNECTING) {
            return
        }
        if (failure != null) _failure.value = failure
    }

    fun onPendingOutgoing() {
        _hasPendingOutgoing.value = true
    }

    fun onCallScreenOpening() {
        _isCallScreenOpening.value = !_isCallScreenShown.value
    }

    fun onCanAddCallChanged(canAddCall: Boolean) {
        _canAddCall.value = canAddCall
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        this.audioState = audioState
        publishAudio()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun onAvailableEndpointsChanged(endpoints: List<CallEndpoint>) {
        bluetoothEndpoints = endpoints.filter { it.endpointType == CallEndpoint.TYPE_BLUETOOTH }
        publishAudio()
    }

    fun onEndpointChanged(endpoint: CallEndpoint) {
        activeEndpoint = endpoint
        publishAudio()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun observeSpam() {
        callNumbers
            .flatMapLatest { numbersById ->
                spamRepository.spamOf(numbersById.values.filterNotNull().toSet()).catch { error ->
                    if (error !is IOException) throw error
                    Log.e(TAG, "Failed loading spam numbers", error)
                }
            }
            .collect { spam ->
                _calls.update { calls -> calls.map { it.copy(isSpam = it.number in spam) } }
            }
    }

    private fun publishAudio() {
        val audioState = audioState ?: return
        _audio.value = callMapper.toCallAudio(audioState, bluetoothEndpoints, activeEndpoint)
    }

    private suspend fun identifyCallers() {
        callNumbers.collectLatest { numbersById ->
            numbersById.mapNotNull { (callId, number) ->
                number?.takeIf { it.isNotBlank() }?.let {
                    identifyCaller(it).onEach { caller -> setCaller(callId, it, caller) }
                }
            }.merge().collect()
        }
    }

    private fun setCaller(callId: String, number: String, caller: CallerIdentity) {
        _calls.update { calls ->
            calls.map {
                if (it.id == callId && it.number == number) it.copy(caller = caller) else it
            }
        }
    }

    private fun publishCalls() {
        val previousStates = _calls.value.associate { it.id to it.state }
        val currentCalls = telecomCalls.map { (id, call) -> callMapper.toCall(call, id) }
        _calls.update { previous ->
            currentCalls.map { call ->
                val known = previous.firstOrNull { it.id == call.id && it.number == call.number }
                call.copy(caller = known?.caller, isSpam = known?.isSpam ?: false)
            }
        }
        if (currentCalls.any { it.id !in previousStates }) clearFailure()
        for (call in currentCalls) {
            val previousState = previousStates[call.id]
            if (call.state == CallState.DISCONNECTED && previousState != CallState.DISCONNECTED) {
                val failure = callMapper.toFailure(telecomCalls.getValue(call.id))
                onCallDisconnected(previousState, failure)
            }
        }
        _canSwap.value = conferenceToSwap() != null || callToUnhold() != null
    }

    private fun conferenceToSwap(): TelecomCall? = telecomCalls.values.firstOrNull {
        it.parent == null && it.details.can(TelecomCall.Details.CAPABILITY_SWAP_CONFERENCE)
    }

    private fun callToUnhold(): TelecomCall? = topLevelCall(TelecomCall.STATE_HOLDING)?.takeIf {
        topLevelCall(TelecomCall.STATE_ACTIVE) != null
    }

    private fun topLevelCall(state: Int): TelecomCall? = telecomCalls.values.firstOrNull {
        it.parent == null && callMapper.telecomState(it) == state
    }

    private inline fun withService(action: InCallService.() -> Unit) {
        val service = service
        if (service == null) {
            Log.e(TAG, "Ignoring action, no in-call service is bound")
            return
        }
        service.action()
    }

    private inline fun withCall(callId: String, action: TelecomCall.() -> Unit) {
        val call = telecomCalls[callId]
        if (call == null) {
            Log.w(TAG, "Ignoring action on removed call $callId")
            return
        }
        call.action()
    }

    private companion object {
        const val TAG = "CallRepository"
    }
}
