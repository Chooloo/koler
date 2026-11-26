package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.chooloolib.domain.repository.PhoneRepository

class FakePhoneRepository(private val lookups: Map<String, PhoneLookup> = emptyMap()) :
    PhoneRepository {
    override fun isSame(first: String, second: String): Boolean = first == second

    override suspend fun lookup(number: String): PhoneLookup? = lookups[number]

    override suspend fun lookupAll(numbers: Set<String>): Map<String, PhoneLookup> =
        lookups.filterKeys { it in numbers }
}
