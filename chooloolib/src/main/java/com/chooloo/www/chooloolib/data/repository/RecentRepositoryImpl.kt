package com.chooloo.www.chooloolib.data.repository

import android.Manifest.permission.WRITE_CALL_LOG
import android.content.ComponentName
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager.PERMISSION_GRANTED
import android.provider.CallLog.Calls
import android.telecom.PhoneAccountHandle
import android.util.Log
import androidx.core.content.contentValuesOf
import com.chooloo.www.chooloolib.data.source.ContentQuery
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.data.source.CursorRow
import com.chooloo.www.chooloolib.data.source.PhoneAccountSource
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.enum.RecentPresentation
import com.chooloo.www.chooloolib.domain.enum.RecentType
import com.chooloo.www.chooloolib.domain.model.Recent
import com.chooloo.www.chooloolib.domain.repository.NumberLabelRepository
import com.chooloo.www.chooloolib.domain.repository.PhoneRepository
import com.chooloo.www.chooloolib.domain.repository.RecentRepository
import com.chooloo.www.chooloolib.domain.repository.SpamRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class RecentRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
    private val contentSource: ContentSource,
    private val phoneAccountSource: PhoneAccountSource,
    private val phoneRepository: PhoneRepository,
    private val spamRepository: SpamRepository,
    private val numberLabelRepository: NumberLabelRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : RecentRepository {
    override fun recents(filter: String): Flow<List<Recent>> {
        return observeRecents(selection = null, selectionArgs = null).mapLatest { recents ->
            val lookups = phoneRepository.lookupAll(
                recents.map { it.number }.filterTo(mutableSetOf()) { it.isNotEmpty() },
            )
            val shown = recents.map { recent ->
                val lookup = lookups[recent.number] ?: return@map recent
                recent.copy(
                    name = lookup.name ?: recent.name,
                    label = recent.label.takeIf { lookup.name == null },
                    photoUri = lookup.photoUri,
                    numberType = lookup.type,
                    numberLabel = lookup.label,
                )
            }
            // Filtered here, not in the query, so that the search matches the name the row shows.
            shown.filter {
                it.name?.contains(filter, ignoreCase = true) == true ||
                    it.number.contains(filter, ignoreCase = true) ||
                    filter.isEmpty()
            }
        }.flowOn(ioDispatcher)
    }

    override fun recent(recentId: Long): Flow<Recent?> =
        observeRecents("${Calls._ID} = ?", arrayOf(recentId.toString()))
            .map { it.firstOrNull() }
            .flowOn(ioDispatcher)

    override fun recentsOfNumbers(numbers: List<String>): Flow<List<Recent>> {
        val suffixes = numbers.map { it.filter(Char::isDigit).takeLast(MATCH_DIGITS) }
            .filter { it.isNotEmpty() }
        if (suffixes.isEmpty()) return flowOf(emptyList())
        return observeRecents(
            selection = suffixes.joinToString(" OR ") { "${Calls.NUMBER} LIKE ?" },
            selectionArgs = suffixes.map { "%$it" }.toTypedArray(),
        )
            .map { recents ->
                recents.filter { recent ->
                    numbers.any { phoneRepository.isSame(it, recent.number) }
                }
            }
            .flowOn(ioDispatcher)
    }

    override suspend fun lastOutgoingNumber(): String? = withContext(ioDispatcher) {
        try {
            Calls.getLastOutgoingCall(context)?.takeIf { it.isNotEmpty() }
        } catch (error: Exception) {
            throw ContentSource.failure(Calls.CONTENT_URI.toString(), error)
        }
    }

    override suspend fun deleteRecents(recentIds: List<Long>) {
        delete(
            selection = "${Calls._ID} IN (${recentIds.joinToString(",") { "?" }})",
            selectionArgs = recentIds.map(Long::toString).toTypedArray(),
        )
    }

    override suspend fun deleteAllRecents() {
        delete(selection = null, selectionArgs = null)
    }

    override suspend fun markMissedCallsRead() {
        if (context.checkSelfPermission(WRITE_CALL_LOG) != PERMISSION_GRANTED) {
            Log.e(TAG, "Missed calls stay unread: WRITE_CALL_LOG is not granted")
            return
        }
        withContext(ioDispatcher) {
            try {
                contentResolver.update(
                    Calls.CONTENT_URI,
                    contentValuesOf(Calls.NEW to 0, Calls.IS_READ to 1),
                    "${Calls.TYPE} = ? AND ${Calls.NEW} = 1",
                    arrayOf(Calls.MISSED_TYPE.toString()),
                )
            } catch (error: Exception) {
                throw ContentSource.failure(Calls.CONTENT_URI.toString(), error)
            }
        }
    }

    private suspend fun delete(selection: String?, selectionArgs: Array<String>?) {
        withContext(ioDispatcher) {
            try {
                contentResolver.delete(Calls.CONTENT_URI, selection, selectionArgs)
            } catch (error: Exception) {
                throw ContentSource.failure(Calls.CONTENT_URI.toString(), error)
            }
        }
    }

    private fun observeRecents(selection: String?, selectionArgs: Array<String>?) =
        contentSource.observeAll(
            ContentQuery(
                uri = Calls.CONTENT_URI,
                projection = PROJECTION,
                selection = selection,
                selectionArgs = selectionArgs,
                sortOrder = "${Calls.DATE} DESC",
            ),
        ) { row ->
            phoneAccountHandle(row) to Recent(
                id = row.long(Calls._ID),
                number = row.string(Calls.NUMBER).orEmpty(),
                dateMillis = row.long(Calls.DATE),
                type = when (row.int(Calls.TYPE)) {
                    Calls.INCOMING_TYPE, Calls.ANSWERED_EXTERNALLY_TYPE -> RecentType.INCOMING
                    Calls.OUTGOING_TYPE -> RecentType.OUTGOING
                    Calls.MISSED_TYPE -> RecentType.MISSED
                    Calls.VOICEMAIL_TYPE -> RecentType.VOICEMAIL
                    Calls.REJECTED_TYPE -> RecentType.REJECTED
                    Calls.BLOCKED_TYPE -> RecentType.BLOCKED
                    else -> RecentType.UNKNOWN
                },
                simName = null,
                durationSeconds = row.long(Calls.DURATION),
                name = row.string(Calls.CACHED_NAME)?.takeIf { it.isNotEmpty() },
                photoUri = row.string(Calls.CACHED_PHOTO_URI),
                numberType = row.int(Calls.CACHED_NUMBER_TYPE).takeIf { it != 0 },
                numberLabel = row.string(Calls.CACHED_NUMBER_LABEL),
                presentation = when (row.int(Calls.NUMBER_PRESENTATION)) {
                    Calls.PRESENTATION_RESTRICTED -> RecentPresentation.RESTRICTED
                    Calls.PRESENTATION_PAYPHONE -> RecentPresentation.PAYPHONE
                    Calls.PRESENTATION_UNKNOWN -> RecentPresentation.UNKNOWN
                    else -> RecentPresentation.ALLOWED
                },
            )
        }.map { rows ->
            val simNames = phoneAccountSource.names()
            rows.map { (handle, recent) -> recent.copy(simName = simNames[handle]) }
        }.flatMapLatest { recents ->
            val numbers = recents.mapTo(mutableSetOf()) { it.number }
            combine(
                spamRepository.spamOf(numbers),
                numberLabelRepository.labelsOf(numbers),
            ) { spam, labels ->
                recents.map { recent ->
                    val label = labels[recent.number]?.takeIf {
                        recent.name == null && recent.presentation == RecentPresentation.ALLOWED
                    }
                    recent.copy(
                        isSpam = recent.number in spam,
                        name = recent.name ?: label,
                        label = label,
                    )
                }
            }
        }

    private fun phoneAccountHandle(row: CursorRow): PhoneAccountHandle? {
        val component = row.string(Calls.PHONE_ACCOUNT_COMPONENT_NAME)
            ?.let(ComponentName::unflattenFromString) ?: return null
        val id = row.string(Calls.PHONE_ACCOUNT_ID)?.takeIf { it.isNotEmpty() } ?: return null
        return PhoneAccountHandle(component, id)
    }

    private companion object {
        const val TAG = "RecentRepository"
        const val MATCH_DIGITS = 7
        val PROJECTION = arrayOf(
            Calls._ID,
            Calls.NUMBER,
            Calls.NUMBER_PRESENTATION,
            Calls.DATE,
            Calls.DURATION,
            Calls.CACHED_NAME,
            Calls.CACHED_PHOTO_URI,
            Calls.CACHED_NUMBER_TYPE,
            Calls.CACHED_NUMBER_LABEL,
            Calls.TYPE,
            Calls.PHONE_ACCOUNT_COMPONENT_NAME,
            Calls.PHONE_ACCOUNT_ID,
        )
    }
}
