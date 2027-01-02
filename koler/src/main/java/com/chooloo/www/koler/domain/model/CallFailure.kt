package com.chooloo.www.koler.domain.model

sealed interface CallFailure {
    data object AirplaneMode : CallFailure
    data object NoSignal : CallFailure
    data class Other(val explanation: String?) : CallFailure
}
