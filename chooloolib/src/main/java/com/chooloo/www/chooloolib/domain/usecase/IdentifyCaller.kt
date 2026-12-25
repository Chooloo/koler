package com.chooloo.www.chooloolib.domain.usecase

import com.chooloo.www.chooloolib.domain.model.CallerIdentity
import com.chooloo.www.chooloolib.domain.repository.NumberLabelRepository
import com.chooloo.www.chooloolib.domain.repository.PhoneRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class IdentifyCaller @Inject constructor(
    private val phoneRepository: PhoneRepository,
    private val numberLabelRepository: NumberLabelRepository,
) {
    operator fun invoke(number: String): Flow<CallerIdentity> = flow {
        val contact = phoneRepository.lookup(number)
        emitAll(
            numberLabelRepository.labelsOf(setOf(number)).map { labels ->
                val label = labels[number]?.takeIf { contact?.name == null }
                CallerIdentity(name = contact?.name ?: label, label = label, contact = contact)
            },
        )
    }
}
