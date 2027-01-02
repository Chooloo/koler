package com.chooloo.www.koler.domain.model

import com.chooloo.www.koler.domain.enum.CallState

data class LastCall(val call: Call?, val finalSeconds: Long?, val hasEnded: Boolean) {
    fun followedBy(calls: List<Call>, primary: Call?, nowMillis: Long): LastCall {
        if (calls.any { it.state != CallState.DISCONNECTED }) {
            return LastCall(call = primary ?: call, finalSeconds = null, hasEnded = false)
        }
        if (hasEnded) return this

        val endedCall = call ?: calls.firstOrNull()
        return LastCall(
            call = endedCall,
            finalSeconds = endedCall?.elapsedSeconds(nowMillis),
            hasEnded = true,
        )
    }
}
