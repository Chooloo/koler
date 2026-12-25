package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.repository.NumberLabelRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeNumberLabelRepository(initial: Map<String, String> = emptyMap()) :
    NumberLabelRepository {
    val labels = MutableStateFlow(initial)
    var changeError: Throwable? = null

    override fun labelsOf(numbers: Set<String>): Flow<Map<String, String>> =
        labels.map { stored -> stored.filterKeys { it in numbers } }

    override suspend fun setLabel(number: String, label: String) {
        changeError?.let { throw it }
        labels.value += number to label
    }

    override suspend fun removeLabel(number: String) {
        changeError?.let { throw it }
        labels.value -= number
    }
}
