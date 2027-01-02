package com.chooloo.www.koler.domain.model

import com.chooloo.www.chooloolib.domain.model.CallerIdentity
import com.chooloo.www.koler.domain.enum.CallCapability
import com.chooloo.www.koler.domain.enum.CallState

data class Call(
    val id: String,
    val state: CallState,
    val number: String?,
    val textReplies: List<String>,
    val displayName: String? = null,
    val isConference: Boolean = false,
    val connectTimeMillis: Long = 0,
    val capabilities: Set<CallCapability> = emptySet(),
    val phoneAccounts: List<PhoneAccount> = emptyList(),
    val phoneAccount: PhoneAccount? = null,
    val caller: CallerIdentity? = null,
    val isSpam: Boolean = false,
) {
    val hasStarted: Boolean
        get() = connectTimeMillis > 0 && state !in NOT_STARTED_STATES

    fun can(capability: CallCapability) = capability in capabilities

    fun elapsedSeconds(nowMillis: Long): Long? {
        if (!hasStarted) return null
        return ((nowMillis - connectTimeMillis) / MILLIS_PER_SECOND).coerceAtLeast(0)
    }

    companion object {
        const val MILLIS_PER_SECOND = 1000L
        private val NOT_STARTED_STATES = setOf(
            CallState.DIALING,
            CallState.INCOMING,
            CallState.CONNECTING,
            CallState.SELECT_PHONE_ACCOUNT,
        )
    }
}
