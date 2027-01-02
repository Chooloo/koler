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
import com.chooloo.www.chooloolib.domain.model.TelecomException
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
        val isSip = TelecomRepository.isSipAddress(number)
        val scheme = if (isSip) PhoneAccount.SCHEME_SIP else PhoneAccount.SCHEME_TEL
        withContext(ioDispatcher) {
            val dialed = if (hidden && !isSip) {
                hiddenNumber(number) {
                    telephonyManager.isEmergencyNumber(PhoneNumberUtils.extractNetworkPortion(it))
                }
            } else {
                number
            }
            placeCall(Uri.fromParts(scheme, dialed, null))
        }
    }

    @RequiresPermission(CALL_PHONE)
    override suspend fun callVoicemail() = withContext(ioDispatcher) {
        placeCall(Uri.fromParts(PhoneAccount.SCHEME_VOICEMAIL, "", null))
    }

    override suspend fun handleSecretCode(code: String) {
        if (code.length <= SECRET_CODE_PREFIX.length + SECRET_CODE_SUFFIX.length) return
        if (!code.startsWith(SECRET_CODE_PREFIX) || !code.endsWith(SECRET_CODE_SUFFIX)) return
        try {
            telephonyManager.sendDialerSpecialCode(
                code.removeSurrounding(SECRET_CODE_PREFIX, SECRET_CODE_SUFFIX),
            )
        } catch (error: SecurityException) {
            throw TelecomException(error)
        }
    }

    // Telecom also allows the default dialer, which the annotation on this API does not list.
    @SuppressLint("MissingPermission")
    override suspend fun cancelMissedCallsNotification() = withContext(ioDispatcher) {
        try {
            if (isDefaultDialer()) telecomManager.cancelMissedCallsNotification()
        } catch (error: SecurityException) {
            throw TelecomException(error)
        }
    }

    @RequiresPermission(CALL_PHONE)
    private fun placeCall(uri: Uri) {
        try {
            telecomManager.placeCall(uri, Bundle())
        } catch (error: Exception) {
            throw failure(error)
        }
    }

    internal companion object {
        private const val HIDE_NUMBER_PREFIX = "#31#"
        private val KNOWN_EMERGENCY_NUMBERS = setOf("112", "911")
        private const val SECRET_CODE_PREFIX = "*#*#"
        private const val SECRET_CODE_SUFFIX = "#*#*"

        fun failure(error: Exception): Exception = when (error) {
            is SecurityException, is IllegalArgumentException -> TelecomException(error)
            else -> error
        }

        fun hiddenNumber(number: String, isEmergencyNumber: (String) -> Boolean): String {
            val isCode = number.startsWith("*") || number.startsWith("#")
            return if (isCode || isEmergency(number, isEmergencyNumber)) {
                number
            } else {
                "$HIDE_NUMBER_PREFIX$number"
            }
        }

        // When the check itself fails, 112 and 911 must still go through, without the prefix.
        private fun isKnownEmergency(number: String, failure: Exception): Boolean =
            if (number in KNOWN_EMERGENCY_NUMBERS) true else throw failure

        private fun isEmergency(number: String, isEmergencyNumber: (String) -> Boolean): Boolean =
            try {
                isEmergencyNumber(number)
            } catch (error: UnsupportedOperationException) {
                isKnownEmergency(number, TelecomException(error))
            } catch (error: IllegalStateException) {
                isKnownEmergency(number, TelecomException(error))
            } catch (error: Exception) {
                isKnownEmergency(number, failure(error))
            }
    }
}
