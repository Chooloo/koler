package com.chooloo.www.chooloolib.testing

import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class FakeRecentRepository(
    var lastOutgoingNumber: String? = null,
    private val recents: List<Recent> = emptyList(),
) : RecentRepository {
    var missedCallsReadMarks = 0
    var deletedRecentIds: List<Long>? = null
    var deleteError: Throwable? = null
    var lastOutgoingError: Exception? = null
    var markReadError: Exception? = null

    override fun recents(filter: String): Flow<List<Recent>> = flowOf(emptyList())

    override fun recent(recentId: Long): Flow<Recent?> = flowOf(recents.find { it.id == recentId })

    override fun recentsOfNumbers(numbers: List<String>): Flow<List<Recent>> = flowOf(emptyList())

    override suspend fun lastOutgoingNumber(): String? {
        lastOutgoingError?.let { throw it }
        return lastOutgoingNumber
    }

    override suspend fun deleteRecents(recentIds: List<Long>) {
        deleteError?.let { throw it }
        deletedRecentIds = recentIds
    }

    override suspend fun deleteAllRecents() {
        deleteError?.let { throw it }
    }

    override suspend fun markMissedCallsRead() {
        markReadError?.let { throw it }
        missedCallsReadMarks++
    }
}
