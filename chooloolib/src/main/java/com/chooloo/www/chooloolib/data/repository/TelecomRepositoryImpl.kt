package com.chooloo.www.chooloolib.data.repository

import android.Manifest.permission.CALL_PHONE
import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.telecom.PhoneAccount
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import androidx.annotation.RequiresPermission
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.model.TelephonyUnavailableException
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class TelecomRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val telecomManager: TelecomManager,
    private val telephonyManager: TelephonyManager,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : TelecomRepository {
    override fun isDefaultDialer(): Boolean =
        context.packageName == telecomManager.defaultDialerPackage

    @RequiresPermission(CALL_PHONE)
    override suspend fun callNumber(number: String, hidden: Boolean) {
        val isSip = number.contains("@") || number.contains("%40")
        val scheme = if (isSip) PhoneAccount.SCHEME_SIP else PhoneAccount.SCHEME_TEL
        withContext(ioDispatcher) {
            val dialed = if (hidden && !isSip) {
                hiddenNumber(number) {
                    telephonyManager.isEmergencyNumber(PhoneNumberUtils.extractNetworkPortion(it))
                }
            } else {
                number
            }
            telecomManager.placeCall(Uri.fromParts(scheme, dialed, null), Bundle())
        }
    }

    @RequiresPermission(CALL_PHONE)
    override suspend fun callVoicemail() = withContext(ioDispatcher) {
        telecomManager.placeCall(Uri.fromParts(PhoneAccount.SCHEME_VOICEMAIL, "", null), Bundle())
    }

    override suspend fun handleSecretCode(code: String) {
        if (code.length > 8 && code.startsWith("*#*#") && code.endsWith("#*#*")) {
            telephonyManager.sendDialerSpecialCode(code.substring(4, code.length - 4))
        }
    }

    // Telecom also allows the default dialer, which the annotation on this API does not list.
    @SuppressLint("MissingPermission")
    override suspend fun cancelMissedCallsNotification() = withContext(ioDispatcher) {
        if (isDefaultDialer()) telecomManager.cancelMissedCallsNotification()
    }

    internal companion object {
        private const val HIDE_NUMBER_PREFIX = "#31#"
        private val KNOWN_EMERGENCY_NUMBERS = setOf("112", "911")

        fun hiddenNumber(number: String, isEmergencyNumber: (String) -> Boolean): String {
            val isCode = number.startsWith("*") || number.startsWith("#")
            return if (isCode || isEmergency(number, isEmergencyNumber)) {
                number
            } else {
                "$HIDE_NUMBER_PREFIX$number"
            }
        }

        // When the check itself fails, 112 and 911 must still go through, without the prefix.
        private fun isKnownEmergency(number: String, error: Exception): Boolean =
            if (number in KNOWN_EMERGENCY_NUMBERS) {
                true
            } else {
                throw TelephonyUnavailableException(error)
            }

        private fun isEmergency(number: String, isEmergencyNumber: (String) -> Boolean): Boolean =
            try {
                isEmergencyNumber(number)
            } catch (error: UnsupportedOperationException) {
                isKnownEmergency(number, error)
            } catch (error: IllegalStateException) {
                isKnownEmergency(number, error)
            }
    }
}
