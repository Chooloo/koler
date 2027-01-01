package com.chooloo.www.chooloolib.domain.repository

interface TelecomRepository {
    fun isDefaultDialer(): Boolean
    suspend fun callNumber(number: String, hidden: Boolean)
    suspend fun callVoicemail()
    suspend fun handleSecretCode(code: String)
    suspend fun cancelMissedCallsNotification()

    companion object {
        internal fun isSipAddress(number: String): Boolean =
            number.contains("@") || number.contains("%40")
    }
}
