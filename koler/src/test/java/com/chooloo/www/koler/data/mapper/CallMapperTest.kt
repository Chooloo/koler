package com.chooloo.www.koler.data.mapper

import android.content.ContentResolver
import android.telecom.DisconnectCause
import android.telecom.TelecomManager
import com.chooloo.www.chooloolib.data.source.PhoneAccountSource
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.koler.domain.model.CallFailure
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallMapperTest {
    private val telecomManager = TelecomManager::class.java.getDeclaredConstructor().apply {
        isAccessible = true
    }.newInstance()
    private val mapper = CallMapper(
        telecomManager,
        PhoneAccountSource(telecomManager, FakeTelecomRepository()),
        object : ContentResolver(null) {},
    )

    private fun failure(
        code: Int = DisconnectCause.ERROR,
        reason: String? = null,
        description: String? = null,
        hasConnected: Boolean = false,
        isAirplaneModeOn: Boolean = false,
    ) = mapper.toFailure(code, reason, description, hasConnected, isAirplaneModeOn)

    @Test
    fun `a call that did not fail has no failure`() {
        val codes = listOf(
            DisconnectCause.UNKNOWN,
            DisconnectCause.LOCAL,
            DisconnectCause.REMOTE,
            DisconnectCause.CANCELED,
            DisconnectCause.MISSED,
            DisconnectCause.REJECTED,
            DisconnectCause.BUSY,
            DisconnectCause.OTHER,
            DisconnectCause.CONNECTION_MANAGER_NOT_SUPPORTED,
            DisconnectCause.ANSWERED_ELSEWHERE,
            DisconnectCause.CALL_PULLED,
        )

        val failures = codes.mapNotNull { failure(code = it, description = "Ended") }

        assertEquals(emptyList<CallFailure>(), failures)
    }

    @Test
    fun `a restricted call fails with the explanation`() {
        val failure = failure(code = DisconnectCause.RESTRICTED, description = " Barred ")

        assertEquals(CallFailure.Other("Barred"), failure)
    }

    @Test
    fun `an error fails with the explanation`() {
        val failure = failure(description = "Number not in use")

        assertEquals(CallFailure.Other("Number not in use"), failure)
    }

    @Test
    fun `a blank description leaves no explanation`() {
        val failure = failure(description = " ")

        assertEquals(CallFailure.Other(null), failure)
    }

    @Test
    fun `out of service means no signal`() {
        val failure = failure(reason = "OUT_OF_SERVICE, extra")

        assertEquals(CallFailure.NoSignal, failure)
    }

    @Test
    fun `lost signal means no signal`() {
        val failure = failure(reason = "LOST_SIGNAL", hasConnected = true)

        assertEquals(CallFailure.NoSignal, failure)
    }

    @Test
    fun `wifi on with wifi calling off means no signal`() {
        val failure = failure(reason = DisconnectCause.REASON_WIFI_ON_BUT_WFC_OFF)

        assertEquals(CallFailure.NoSignal, failure)
    }

    @Test
    fun `airplane mode explains a call that never connected`() {
        val failure = failure(reason = "OUT_OF_SERVICE", isAirplaneModeOn = true)

        assertEquals(CallFailure.AirplaneMode, failure)
    }

    @Test
    fun `a connected call in airplane mode follows the reason`() {
        val failure = failure(reason = "LOST_SIGNAL", hasConnected = true, isAirplaneModeOn = true)

        assertEquals(CallFailure.NoSignal, failure)
    }

    @Test
    fun `a busy number in airplane mode has no failure`() {
        val failure = failure(code = DisconnectCause.BUSY, isAirplaneModeOn = true)

        assertNull(failure)
    }
}
