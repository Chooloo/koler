package com.chooloo.www.koler.ui.call

import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.repository.CallRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeCallRepository : CallRepository {
    override val calls = MutableStateFlow<List<Call>>(emptyList())
    override val audio = MutableStateFlow(CallAudio())
    override val canAddCall = MutableStateFlow(true)
    override val canSwap = MutableStateFlow(false)
    override val hasPendingOutgoing = MutableStateFlow(false)
    override val isCallScreenOpening = MutableStateFlow(false)
    override val isCallScreenShown = MutableStateFlow(false)
    override val failure = MutableStateFlow<CallFailure?>(null)

    val actions = mutableListOf<String>()

    override fun answer(callId: String) = record("answer $callId")
    override fun decline(callId: String) = record("decline $callId")
    override fun declineWithMessage(callId: String, message: String) =
        record("decline $callId with $message")
    override fun hold(callId: String) = record("hold $callId")
    override fun unhold(callId: String) = record("unhold $callId")
    override fun swap() = record("swap")
    override fun merge(callId: String) = record("merge $callId")
    override fun separate(callId: String) = record("separate $callId")
    override fun startDtmf(callId: String, key: Char) = record("dtmf start $callId $key")
    override fun stopDtmf(callId: String) = record("dtmf stop $callId")
    override fun selectPhoneAccount(callId: String, accountId: String) =
        record("account $callId $accountId")
    override fun setMuted(isMuted: Boolean) = record("muted $isMuted")
    override fun setAudioRoute(route: AudioRoute) = record("route $route")
    override fun setBluetoothDevice(deviceId: String) = record("bluetooth $deviceId")
    override fun setCallScreenShown(isShown: Boolean) = record("screen shown $isShown")
    override fun clearFailure() {
        failure.value = null
    }

    private fun record(action: String) {
        actions += action
    }
}
