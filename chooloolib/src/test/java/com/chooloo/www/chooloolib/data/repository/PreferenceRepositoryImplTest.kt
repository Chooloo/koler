package com.chooloo.www.chooloolib.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.chooloo.www.chooloolib.domain.enum.SwipeAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferenceRepositoryImplTest {
    private val repository = PreferenceRepositoryImpl(InMemoryDataStore())

    @Test
    fun `swipe actions never chosen read as not set`() = runTest {
        val settings = repository.settings.first()

        assertEquals(SwipeAction.NOT_SET, settings.swipeEndAction)
        assertEquals(SwipeAction.NOT_SET, settings.swipeStartAction)
    }

    @Test
    fun `chosen swipe actions read back per direction`() = runTest {
        repository.setSwipeEndAction(SwipeAction.CALL)
        repository.setSwipeStartAction(SwipeAction.MESSAGE)

        val settings = repository.settings.first()
        assertEquals(SwipeAction.CALL, settings.swipeEndAction)
        assertEquals(SwipeAction.MESSAGE, settings.swipeStartAction)
    }

    @Test
    fun `a swipe action turned off reads as off`() = runTest {
        repository.setSwipeEndAction(SwipeAction.OFF)

        assertEquals(SwipeAction.OFF, repository.settings.first().swipeEndAction)
    }

    @Test
    fun `tap to call never chosen reads as off`() = runTest {
        assertFalse(repository.settings.first().isTapToCallEnabled)
    }

    @Test
    fun `tap to call turned on reads back on`() = runTest {
        repository.setIsTapToCallEnabled(true)

        assertTrue(repository.settings.first().isTapToCallEnabled)
    }

    private class InMemoryDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())

        override suspend fun updateData(
            transform: suspend (t: Preferences) -> Preferences,
        ): Preferences = transform(data.value).also { data.value = it }
    }
}
