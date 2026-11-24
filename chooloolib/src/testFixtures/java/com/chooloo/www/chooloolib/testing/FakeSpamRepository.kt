package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.repository.SpamRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSpamRepository(initial: Set<String> = emptySet()) : SpamRepository {
    val spam = MutableStateFlow(initial)
    var changeError: IOException? = null

    override fun spamOf(numbers: Set<String>): Flow<Set<String>> =
        spam.map { stored -> numbers.filter { it in stored }.toSet() }

    override suspend fun mark(number: String) {
        changeError?.let { throw it }
        spam.value += number
    }

    override suspend fun unmark(number: String) {
        changeError?.let { throw it }
        spam.value -= number
    }
}
