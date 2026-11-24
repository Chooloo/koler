package com.chooloo.www.chooloolib.domain.repository

import kotlinx.coroutines.flow.Flow

interface SpamRepository {
    fun spamOf(numbers: Set<String>): Flow<Set<String>>
    suspend fun mark(number: String)
    suspend fun unmark(number: String)
}
