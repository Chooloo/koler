package com.chooloo.www.koler.data.repository

import android.telecom.TelecomManager
import com.chooloo.www.chooloolib.data.source.PhoneAccountSource
import com.chooloo.www.chooloolib.domain.usecase.IdentifyCaller
import com.chooloo.www.chooloolib.testing.FakeNumberLabelRepository
import com.chooloo.www.chooloolib.testing.FakePhoneRepository
import com.chooloo.www.chooloolib.testing.FakeSpamRepository
import com.chooloo.www.chooloolib.testing.FakeTelecomRepository
import com.chooloo.www.koler.data.mapper.CallMapper
import com.chooloo.www.koler.domain.enum.AudioRoute
import kotlinx.coroutines.test.TestScope
import org.junit.Test

class CallRepositoryImplTest {
    private val telecomManager = TelecomManager::class.java.getDeclaredConstructor().apply {
        isAccessible = true
    }.newInstance()
    private val repository = CallRepositoryImpl(
        CallMapper(telecomManager, PhoneAccountSource(telecomManager, FakeTelecomRepository())),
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
}
