package com.chooloo.www.chooloolib.domain.repository

import kotlinx.coroutines.flow.Flow

interface NumberLabelRepository {
    fun labelsOf(numbers: Set<String>): Flow<Map<String, String>>
    suspend fun setLabel(number: String, label: String)
    suspend fun removeLabel(number: String)
}
