package com.chooloo.www.chooloolib.data.repository

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.chooloo.www.chooloolib.di.IoDispatcher
import com.chooloo.www.chooloolib.di.NumberLabelsDataStore
import com.chooloo.www.chooloolib.domain.repository.NumberLabelRepository
import com.chooloo.www.chooloolib.domain.repository.PhoneRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

@Singleton
class NumberLabelRepositoryImpl @Inject constructor(
    @NumberLabelsDataStore private val dataStore: DataStore<Preferences>,
    private val phoneRepository: PhoneRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : NumberLabelRepository {
    override fun labelsOf(numbers: Set<String>): Flow<Map<String, String>> = dataStore.data
        .catch { error ->
            if (error !is IOException) throw error
            Log.e(TAG, "Failed reading number labels", error)
            emit(emptyPreferences())
        }
        .map { preferences ->
            numbers.mapNotNull { number ->
                labelOf(number, preferences)?.let { number to it }
            }.toMap()
        }
        .distinctUntilChanged()
        .flowOn(ioDispatcher)

    override suspend fun setLabel(number: String, label: String) {
        require(number.isNotEmpty()) { "Cannot label an empty number" }
        require(label.isNotBlank()) { "Cannot set a blank label" }
        dataStore.edit { preferences ->
            removeMatching(preferences, number)
            preferences[stringPreferencesKey(number)] = label
        }
    }

    override suspend fun removeLabel(number: String) {
        dataStore.edit { preferences -> removeMatching(preferences, number) }
    }

    private fun labelOf(number: String, preferences: Preferences): String? =
        preferences[stringPreferencesKey(number)]
            ?: preferences.asMap().keys
                .firstOrNull { phoneRepository.isSame(it.name, number) }
                ?.let { preferences[stringPreferencesKey(it.name)] }

    private fun removeMatching(preferences: MutablePreferences, number: String) {
        preferences.asMap().keys
            .filter { phoneRepository.isSame(it.name, number) }
            .forEach { preferences -= it }
    }

    private companion object {
        const val TAG = "NumberLabelRepository"
    }
}
