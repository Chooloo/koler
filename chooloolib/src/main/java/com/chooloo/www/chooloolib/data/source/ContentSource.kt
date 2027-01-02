package com.chooloo.www.chooloolib.data.source

import android.content.ContentResolver
import android.content.OperationApplicationException
import android.database.ContentObserver
import android.database.sqlite.SQLiteException
import android.os.RemoteException
import com.chooloo.www.chooloolib.domain.model.ContentException
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map

class ContentSource @Inject constructor(private val contentResolver: ContentResolver) {
    fun <T> queryAll(query: ContentQuery, map: (CursorRow) -> T): List<T> {
        try {
            val cursor = contentResolver.query(
                query.uri,
                query.projection,
                query.selection,
                query.selectionArgs,
                query.sortOrder,
            ) ?: throw ContentException.ProviderUnavailable(query.tableUri())
            return cursor.use {
                val row = CursorRow(it)
                buildList { while (it.moveToNext()) add(map(row)) }
            }
        } catch (error: Exception) {
            throw failure(query.tableUri(), error)
        }
    }

    fun <T> observeAll(query: ContentQuery, map: (CursorRow) -> T): Flow<List<T>> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        try {
            contentResolver.registerContentObserver(query.uri, true, observer)
        } catch (error: Exception) {
            throw failure(query.tableUri(), error)
        }
        trySend(Unit)
        awaitClose { contentResolver.unregisterContentObserver(observer) }
    }.conflate().map { queryAll(query, map) }

    internal companion object {
        fun failure(uri: String, error: Exception): Exception = when (error) {
            is SecurityException,
            is IllegalArgumentException,
            is SQLiteException,
            is OperationApplicationException,
            is RemoteException,
            -> ContentException.RequestFailed(uri, error)

            else -> error
        }
    }
}
