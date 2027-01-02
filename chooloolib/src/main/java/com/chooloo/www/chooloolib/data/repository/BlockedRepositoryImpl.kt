package com.chooloo.www.chooloolib.data.repository

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.provider.BlockedNumberContract
import android.provider.BlockedNumberContract.BlockedNumbers
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.model.ContentException
import com.chooloo.www.chooloolib.domain.repository.BlockedRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class BlockedRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BlockedRepository {
    override suspend fun isBlocked(number: String): Boolean = withContext(ioDispatcher) {
        try {
            BlockedNumberContract.isBlocked(context, number)
        } catch (error: Exception) {
            throw ContentSource.failure(BlockedNumbers.CONTENT_URI.toString(), error)
        }
    }

    override suspend fun block(number: String) = withContext(ioDispatcher) {
        if (isBlocked(number)) return@withContext
        val values = ContentValues().apply { put(BlockedNumbers.COLUMN_ORIGINAL_NUMBER, number) }
        val inserted = try {
            contentResolver.insert(BlockedNumbers.CONTENT_URI, values)
        } catch (error: Exception) {
            throw ContentSource.failure(BlockedNumbers.CONTENT_URI.toString(), error)
        }
        if (inserted == null) {
            throw ContentException.InsertFailed(BlockedNumbers.CONTENT_URI.toString())
        }
    }

    override suspend fun unblock(number: String) {
        withContext(ioDispatcher) {
            try {
                BlockedNumberContract.unblock(context, number)
            } catch (error: Exception) {
                throw ContentSource.failure(BlockedNumbers.CONTENT_URI.toString(), error)
            }
        }
    }
}
