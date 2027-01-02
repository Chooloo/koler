package com.chooloo.www.koler.data.mapper

import android.content.ContentResolver
import android.os.Build
import android.provider.Settings
import android.telecom.Call as TelecomCall
import android.telecom.Call.Details
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.DisconnectCause
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import androidx.annotation.RequiresApi
import androidx.core.os.BundleCompat
import com.chooloo.www.chooloolib.data.source.PhoneAccountSource
import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.enum.CallCapability
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.AudioOutput
import com.chooloo.www.koler.domain.model.BluetoothAudioDevice
import com.chooloo.www.koler.domain.model.Call
import com.chooloo.www.koler.domain.model.CallAudio
import com.chooloo.www.koler.domain.model.CallFailure
import com.chooloo.www.koler.domain.model.PhoneAccount
import javax.inject.Inject

class CallMapper @Inject constructor(
    private val telecomManager: TelecomManager,
    private val phoneAccountSource: PhoneAccountSource,
    private val contentResolver: ContentResolver,
) {
    fun toCall(call: TelecomCall, id: String): Call {
        val details = call.details
        val state = telecomState(call)
        val number = details.gatewayInfo?.originalAddress?.schemeSpecificPart
            ?: details.handle?.schemeSpecificPart
        return Call(
            id = id,
            state = if (call.parent != null) {
                CallState.CONFERENCED
            } else {
                when (state) {
                    TelecomCall.STATE_NEW, TelecomCall.STATE_CONNECTING -> CallState.CONNECTING
                    TelecomCall.STATE_DIALING -> CallState.DIALING
                    TelecomCall.STATE_RINGING -> CallState.INCOMING
                    TelecomCall.STATE_ACTIVE -> CallState.ACTIVE
                    TelecomCall.STATE_HOLDING -> CallState.HOLDING
                    TelecomCall.STATE_DISCONNECTING -> CallState.DISCONNECTING
                    TelecomCall.STATE_DISCONNECTED -> CallState.DISCONNECTED
                    TelecomCall.STATE_SELECT_PHONE_ACCOUNT -> CallState.SELECT_PHONE_ACCOUNT
                    else -> CallState.UNKNOWN
                }
            },
            number = number,
            textReplies = call.cannedTextResponses
                ?.takeIf { state == TelecomCall.STATE_RINGING && !number.isNullOrBlank() }
                .orEmpty(),
            displayName = details.callerDisplayName?.takeIf { it.isNotEmpty() },
            isConference = details.hasProperty(Details.PROPERTY_CONFERENCE),
            connectTimeMillis = details.connectTimeMillis,
            capabilities = buildSet {
                if (details.can(Details.CAPABILITY_MUTE)) add(CallCapability.MUTE)
                if (details.can(Details.CAPABILITY_HOLD)) add(CallCapability.HOLD)
                if (call.parent != null &&
                    details.can(Details.CAPABILITY_SEPARATE_FROM_CONFERENCE)
                ) {
                    add(CallCapability.SEPARATE)
                }
                if (call.conferenceableCalls.isNotEmpty() ||
                    details.can(Details.CAPABILITY_MERGE_CONFERENCE)
                ) {
                    add(CallCapability.MERGE)
                }
            },
            phoneAccounts = if (state == TelecomCall.STATE_SELECT_PHONE_ACCOUNT) {
                availablePhoneAccounts(call).map { handle ->
                    PhoneAccount(accountId(handle), label(handle) ?: handle.id)
                }
            } else {
                emptyList()
            },
            phoneAccount = details.accountHandle
                ?.takeIf { phoneAccountSource.names().isNotEmpty() }
                ?.let { handle -> label(handle)?.let { PhoneAccount(accountId(handle), it) } },
        )
    }

    fun toFailure(call: TelecomCall): CallFailure? {
        val details = call.details
        val cause = details.disconnectCause ?: return null
        return toFailure(
            code = cause.code,
            reason = cause.reason,
            description = cause.description?.toString(),
            hasConnected = details.connectTimeMillis > 0,
            isAirplaneModeOn =
                Settings.Global.getInt(contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0,
        )
    }

    internal fun toFailure(
        code: Int,
        reason: String?,
        description: String?,
        hasConnected: Boolean,
        isAirplaneModeOn: Boolean,
    ): CallFailure? {
        if (code != DisconnectCause.ERROR && code != DisconnectCause.RESTRICTED) return null
        val hasNoSignal = reason != null &&
            (
                REASON_OUT_OF_SERVICE in reason ||
                    REASON_LOST_SIGNAL in reason ||
                    reason == DisconnectCause.REASON_WIFI_ON_BUT_WFC_OFF
                )
        return when {
            !hasConnected && isAirplaneModeOn -> CallFailure.AirplaneMode
            hasNoSignal -> CallFailure.NoSignal
            else -> CallFailure.Other(description?.trim()?.takeIf { it.isNotEmpty() })
        }
    }

    private fun label(handle: PhoneAccountHandle): String? =
        telecomManager.getPhoneAccount(handle)?.label?.toString()?.takeIf { it.isNotBlank() }

    fun toCallAudio(
        audioState: CallAudioState,
        bluetoothEndpoints: List<CallEndpoint>,
        activeEndpoint: CallEndpoint?,
    ): CallAudio {
        val activeRoute = AudioRoute.entries.firstOrNull { toTelecomRoute(it) == audioState.route }
        return CallAudio(
            isMuted = audioState.isMuted,
            route = activeRoute,
            outputs = AudioRoute.entries.filter {
                audioState.supportedRouteMask and toTelecomRoute(it) == toTelecomRoute(it)
            }.flatMap { route ->
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    route == AudioRoute.BLUETOOTH &&
                    bluetoothEndpoints.isNotEmpty()
                ) {
                    bluetoothEndpoints.map {
                        AudioOutput(
                            route = route,
                            isActive = route == activeRoute && it == activeEndpoint,
                            bluetoothDevice = BluetoothAudioDevice(
                                id = endpointId(it),
                                name = it.endpointName.toString(),
                            ),
                        )
                    }
                } else {
                    listOf(AudioOutput(route, isActive = route == activeRoute))
                }
            },
        )
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    fun endpointId(endpoint: CallEndpoint): String = endpoint.identifier.toString()

    fun toTelecomRoute(route: AudioRoute): Int = when (route) {
        AudioRoute.EARPIECE -> CallAudioState.ROUTE_EARPIECE
        AudioRoute.SPEAKER -> CallAudioState.ROUTE_SPEAKER
        AudioRoute.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
        AudioRoute.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
        AudioRoute.WIRED_OR_EARPIECE -> CallAudioState.ROUTE_WIRED_OR_EARPIECE
    }

    fun telecomState(call: TelecomCall): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        call.details.state
    } else {
        @Suppress("DEPRECATION")
        call.state
    }

    fun availablePhoneAccounts(call: TelecomCall): List<PhoneAccountHandle> =
        call.details.intentExtras
            ?.let {
                BundleCompat.getParcelableArrayList(
                    it,
                    TelecomCall.AVAILABLE_PHONE_ACCOUNTS,
                    PhoneAccountHandle::class.java,
                )
            }
            .orEmpty()

    fun accountId(handle: PhoneAccountHandle): String =
        "${handle.componentName.flattenToString()}/${handle.id}"

    private companion object {
        // WORKAROUND: the telephony cause is SystemApi, so the logging text is the only source.
        const val REASON_OUT_OF_SERVICE = "OUT_OF_SERVICE"
        const val REASON_LOST_SIGNAL = "LOST_SIGNAL"
    }
}
