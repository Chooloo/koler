package com.chooloo.www.koler.domain.model

import com.chooloo.www.koler.domain.enum.AudioRoute

data class AudioOutput(
    val route: AudioRoute,
    val isActive: Boolean,
    val bluetoothDevice: BluetoothAudioDevice? = null,
)
