package com.chooloo.www.koler.data.repository

import android.content.ContentResolver
import android.telecom.InCallService
import android.telecom.TelecomManager
import com.chooloo.www.chooloolib.data.source.PhoneAccountSource
import com.chooloo.www.chooloolib.domain.usecase.IdentifyCaller
import com.chooloo.www.chooloolib.testing.FakeNumberLabelRepository
import com.chooloo.www.chooloolib.testing.FakePhoneRepository
import com.chooloo.www.chooloolib.testing.FakeSpamRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.koler.data.mapper.CallMapper
import com.chooloo.www.koler.domain.enum.AudioRoute
import com.chooloo.www.koler.domain.enum.CallState
import com.chooloo.www.koler.domain.model.CallFailure
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRepositoryImplTest {
    private val telecomManager = TelecomManager::class.java.getDeclaredConstructor().apply {
        isAccessible = true
    }.newInstance()
    private val repository = CallRepositoryImpl(
        CallMapper(
            telecomManager,
            PhoneAccountSource(telecomManager, FakeTelecomRepository()),
            object : ContentResolver(null) {},
        ),
        IdentifyCaller(FakePhoneRepository(), FakeNumberLabelRepository()),
        FakeSpamRepository(),
        TestScope(),
    )

    @Test
    fun `mute with no bound service does not throw`() {
        repository.setMuted(true)
    }

    @Test
    fun `audio route with no bound service does not throw`() {
        repository.setAudioRoute(AudioRoute.SPEAKER)
    }

    @Test
    fun `bluetooth device with no bound service does not throw`() {
        repository.setBluetoothDevice("unknown")
    }

    @Test
    fun `a failed active call is recorded`() {
        repository.onCallDisconnected(CallState.ACTIVE, CallFailure.NoSignal)

        assertEquals(CallFailure.NoSignal, repository.failure.value)
    }

    @Test
    fun `a call the user hung up records no failure`() {
        repository.onCallDisconnected(CallState.DISCONNECTING, CallFailure.NoSignal)

        assertNull(repository.failure.value)
    }

    @Test
    fun `a dismissed failure is not recorded again for the same call`() {
        repository.onCallDisconnected(CallState.ACTIVE, CallFailure.NoSignal)
        repository.clearFailure()

        repository.onCallDisconnected(CallState.DISCONNECTED, CallFailure.NoSignal)

        assertNull(repository.failure.value)
    }

    @Test
    fun `a normal end records no failure`() {
        repository.onCallDisconnected(CallState.ACTIVE, null)

        assertNull(repository.failure.value)
    }

    @Test
    fun `clearing removes the failure`() {
        repository.onCallDisconnected(CallState.ACTIVE, CallFailure.NoSignal)

        repository.clearFailure()

        assertNull(repository.failure.value)
    }

    @Test
    fun `a failure and the shown call screen outlive the service`() {
        val service = object : InCallService() {}
        repository.onServiceCreated(service)
        repository.setCallScreenShown(true)
        repository.onCallDisconnected(CallState.ACTIVE, CallFailure.NoSignal)

        repository.onServiceDestroyed(service)

        assertEquals(CallFailure.NoSignal, repository.failure.value)
        assertTrue(repository.isCallScreenShown.value)
    }

    @Test
    fun `the call screen stops opening once it is shown`() {
        repository.onCallScreenOpening()
        assertTrue(repository.isCallScreenOpening.value)

        repository.setCallScreenShown(true)

        assertFalse(repository.isCallScreenOpening.value)
    }

    @Test
    fun `a shown call screen does not open again`() {
        repository.setCallScreenShown(true)

        repository.onCallScreenOpening()

        assertFalse(repository.isCallScreenOpening.value)
    }

    @Test
    fun `a call screen that never opened for a failed call is reset with the next service`() {
        val service = object : InCallService() {}
        repository.onServiceCreated(service)
        repository.onCallScreenOpening()
        repository.onCallDisconnected(CallState.ACTIVE, CallFailure.NoSignal)
        repository.onServiceDestroyed(service)

        repository.onServiceCreated(service)

        assertFalse(repository.isCallScreenOpening.value)
    }

    @Test
    fun `a call screen that never opened is reset with the service`() {
        val service = object : InCallService() {}
        repository.onServiceCreated(service)
        repository.onCallScreenOpening()

        repository.onServiceDestroyed(service)

        assertFalse(repository.isCallScreenOpening.value)
    }

    @Test
    fun `the shown call screen stays shown after the service until the screen reports it`() {
        val service = object : InCallService() {}
        repository.onServiceCreated(service)
        repository.setCallScreenShown(true)

        repository.onServiceDestroyed(service)
        assertTrue(repository.isCallScreenShown.value)

        repository.setCallScreenShown(false)

        assertFalse(repository.isCallScreenShown.value)
    }
}
