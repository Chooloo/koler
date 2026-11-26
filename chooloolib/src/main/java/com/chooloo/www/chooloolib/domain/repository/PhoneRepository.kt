package com.chooloo.www.chooloolib.domain.repository

import com.chooloo.www.chooloolib.domain.model.PhoneLookup

interface PhoneRepository {
    fun isSame(first: String, second: String): Boolean
    suspend fun lookup(number: String): PhoneLookup?
    suspend fun lookupAll(numbers: Set<String>): Map<String, PhoneLookup>
}
