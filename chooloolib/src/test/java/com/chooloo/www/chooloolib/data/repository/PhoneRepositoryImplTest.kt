package com.chooloo.www.chooloolib.data.repository

import android.content.ContentResolver
import android.content.ContextWrapper
import com.chooloo.www.chooloolib.data.source.ContentSource
import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneRepositoryImplTest {
    private val repository = PhoneRepositoryImpl(
        ContextWrapper(null),
        ContentSource(object : ContentResolver(null) {}),
        Dispatchers.Unconfined,
    )

    @Test
    fun `failed lookup returns no caller`() = runTest {
        assertNull(repository.lookup("111"))
    }

    @Test
    fun `failed bulk lookup returns no callers`() = runTest {
        assertEquals(emptyMap<String, PhoneLookup>(), repository.lookupAll(setOf("111")))
    }
}
