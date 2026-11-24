package com.chooloo.www.chooloolib.data.repository

import android.content.Context
import android.telephony.PhoneNumberUtils
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.domain.repository.SpamRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@Singleton
class SpamRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dataStore: DataStore<Preferences>,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : SpamRepository {
    override fun spamOf(numbers: Set<String>): Flow<Set<String>> = dataStore.data
        .map { preferences ->
            val stored = preferences[SPAM_NUMBERS].orEmpty()
            numbers.filter { number ->
                number.isNotEmpty() && stored.any { PhoneNumberUtils.compare(context, it, number) }
            }.toSet()
        }
        .distinctUntilChanged()
        .flowOn(ioDispatcher)

    override suspend fun mark(number: String) {
        require(number.isNotEmpty()) { "Cannot mark an empty number as spam" }
        dataStore.edit { preferences ->
            val stored = preferences[SPAM_NUMBERS].orEmpty()
            if (stored.none { PhoneNumberUtils.compare(context, it, number) }) {
                preferences[SPAM_NUMBERS] = stored + number
            }
        }
    }

    override suspend fun unmark(number: String) {
        dataStore.edit { preferences ->
            preferences[SPAM_NUMBERS] = preferences[SPAM_NUMBERS].orEmpty()
                .filterNot { PhoneNumberUtils.compare(context, it, number) }
                .toSet()
        }
    }

    private companion object {
        val SPAM_NUMBERS = stringSetPreferencesKey("spam_numbers")
    }
}
