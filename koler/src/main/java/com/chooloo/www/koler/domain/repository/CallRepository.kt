package com.chooloo.www.koler.domain.repository

import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import kotlinx.coroutines.flow.StateFlow

interface CallRepository {
    val calls: StateFlow<List<Call>>
    val audio: StateFlow<CallAudio>
    val canAddCall: StateFlow<Boolean>
    val canSwap: StateFlow<Boolean>
    val hasPendingOutgoing: StateFlow<Boolean>
    val isCallScreenOpening: StateFlow<Boolean>
    val isCallScreenShown: StateFlow<Boolean>
    val failure: StateFlow<CallFailure?>

    fun answer(callId: String)
    fun decline(callId: String)
    fun declineWithMessage(callId: String, message: String)
    fun hold(callId: String)
    fun unhold(callId: String)
    fun swap()
    fun merge(callId: String)
    fun separate(callId: String)
    fun startDtmf(callId: String, key: Char)
    fun stopDtmf(callId: String)
    fun selectPhoneAccount(callId: String, accountId: String)
    fun setMuted(isMuted: Boolean)
    fun setAudioRoute(route: AudioRoute)
    fun setBluetoothDevice(deviceId: String)
    fun setCallScreenShown(isShown: Boolean)
    fun clearFailure()
}
