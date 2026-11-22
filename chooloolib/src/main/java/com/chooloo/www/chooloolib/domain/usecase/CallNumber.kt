package com.chooloo.www.chooloolib.domain.usecase

import com.chooloo.www.chooloolib.domain.repository.PreferenceRepository
import com.chooloo.www.chooloolib.domain.repository.TelecomRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

class CallNumber @Inject constructor(
    private val telecomRepository: TelecomRepository,
    private val preferenceRepository: PreferenceRepository,
) {
    suspend operator fun invoke(number: String) {
        val isNumberHidden = preferenceRepository.settings.first().isNumberHidden
        telecomRepository.callNumber(number, isNumberHidden)
    }
}
