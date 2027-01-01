package com.chooloo.www.chooloolib.data.source

import android.annotation.SuppressLint
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import javax.inject.Inject

class PhoneAccountSource @Inject constructor(
    private val telecomManager: TelecomManager,
    private val telecomRepository: TelecomRepository,
) {
    @SuppressLint("MissingPermission")
    fun names(): Map<PhoneAccountHandle, String> {
        if (!telecomRepository.isDefaultDialer()) return emptyMap()
        val handles = telecomManager.callCapablePhoneAccounts
        if (handles.size < 2) return emptyMap()
        return buildMap {
            handles.forEach { handle ->
                telecomManager.getPhoneAccount(handle)?.label?.toString()
                    ?.takeIf { it.isNotBlank() }
                    ?.let { put(handle, it) }
            }
        }
    }
}
