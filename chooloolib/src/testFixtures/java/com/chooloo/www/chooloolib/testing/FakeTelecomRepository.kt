package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.repository.TelecomRepository

class FakeTelecomRepository(private val defaultDialer: Boolean = true) : TelecomRepository {
    val calledNumbers = mutableListOf<String>()
    val hiddenCalledNumbers = mutableListOf<String>()
    val secretCodes = mutableListOf<String>()
    var voicemailCalls = 0
    var missedCallsNotificationCancels = 0
    var callError: Exception? = null
    var secretCodeError: Exception? = null
    var cancelError: Exception? = null

    override fun isDefaultDialer() = defaultDialer

    override suspend fun callNumber(number: String, hidden: Boolean) {
        callError?.let { throw it }
        calledNumbers += number
        if (hidden) hiddenCalledNumbers += number
    }

    override suspend fun callVoicemail() {
        voicemailCalls++
    }

    override suspend fun handleSecretCode(code: String) {
        secretCodeError?.let { throw it }
        secretCodes += code
    }

    override suspend fun cancelMissedCallsNotification() {
        cancelError?.let { throw it }
        missedCallsNotificationCancels++
    }
}
