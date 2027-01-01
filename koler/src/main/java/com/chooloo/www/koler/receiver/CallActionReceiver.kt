package com.chooloo.www.koler.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chooloo.www.koler.domain.repository.CallRepository
import com.chooloo.www.koler.domain.usecase.GetPrimaryCall
import com.chooloo.www.koler.domain.usecase.SetSpeaker
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class CallActionReceiver : BroadcastReceiver() {
    @Inject lateinit var callRepository: CallRepository

    @Inject lateinit var getPrimaryCall: GetPrimaryCall

    @Inject lateinit var setSpeaker: SetSpeaker

    override fun onReceive(context: Context, intent: Intent) {
        val primaryCallId = getPrimaryCall(callRepository.calls.value)?.id
        when (intent.action) {
            ACTION_DECLINE -> primaryCallId?.let(callRepository::decline)
            ACTION_MUTE_ON -> callRepository.setMuted(true)
            ACTION_MUTE_OFF -> callRepository.setMuted(false)
            ACTION_SPEAKER_ON -> setSpeaker(true)
            ACTION_SPEAKER_OFF -> setSpeaker(false)
        }
    }

    companion object {
        const val ACTION_DECLINE = "action_decline"
        const val ACTION_MUTE_ON = "action_mute_on"
        const val ACTION_MUTE_OFF = "action_mute_off"
        const val ACTION_SPEAKER_ON = "action_speaker_on"
        const val ACTION_SPEAKER_OFF = "action_speaker_off"
    }
}
