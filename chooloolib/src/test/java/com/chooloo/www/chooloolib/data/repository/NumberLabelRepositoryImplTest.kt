package com.chooloo.www.chooloolib.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.chooloo.www.chooloolib.testing.FakePhoneRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class NumberLabelRepositoryImplTest {
    private val repository = repository(InMemoryDataStore())

    @Test
    fun `saving again replaces the label`() = runTest {
        repository.setLabel("111", "Plumber")
        repository.setLabel("111", "Taxi")

        assertEquals(mapOf("111" to "Taxi"), repository.labelsOf(setOf("111", "222")).first())
    }

    @Test
    fun `a removed label is gone`() = runTest {
        repository.setLabel("111", "Plumber")
        repository.removeLabel("111")

        assertEquals(emptyMap<String, String>(), repository.labelsOf(setOf("111")).first())
    }

    @Test
    fun `an unreadable store gives no labels`() = runTest {
        val repository = repository(UnreadableDataStore())

        assertEquals(emptyMap<String, String>(), repository.labelsOf(setOf("111")).first())
    }

    @Test(expected = IOException::class)
    fun `a failed save is raised`() = runTest {
        repository(UnreadableDataStore()).setLabel("111", "Plumber")
    }

    private fun repository(dataStore: DataStore<Preferences>) = NumberLabelRepositoryImpl(
        dataStore,
        FakePhoneRepository(),
        Dispatchers.Unconfined,
    )

    private class InMemoryDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = transform(data.value).also { data.value = it }
    }

    private class UnreadableDataStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("unreadable") }

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = throw IOException("unreadable")
    }
}
