package com.chooloo.www.chooloolib.domain.usecase

import com.chooloo.www.chooloolib.domain.model.PhoneLookup
import com.chooloo.www.chooloolib.testing.FakeNumberLabelRepository
import com.chooloo.www.chooloolib.testing.FakePhoneRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdentifyCallerTest {
    private val lookups = mapOf(
        "111" to PhoneLookup(contactId = 1, name = "Dana"),
        "444" to PhoneLookup(contactId = 2, name = null),
    )
    private val labels = FakeNumberLabelRepository(
        mapOf("111" to "Taxi", "222" to "Plumber", "444" to "Gate"),
    )
    private val identifyCaller = IdentifyCaller(FakePhoneRepository(lookups), labels)

    @Test
    fun `a contact name wins over a label`() = runTest {
        val identity = identifyCaller("111").first()

        assertEquals("Dana", identity.name)
        assertNull(identity.label)
    }

    @Test
    fun `an unsaved number is named by its label`() = runTest {
        val identity = identifyCaller("222").first()

        assertEquals("Plumber", identity.name)
        assertEquals("Plumber", identity.label)
    }

    @Test
    fun `a contact without a name is named by its label`() = runTest {
        assertEquals("Gate", identifyCaller("444").first().name)
    }

    @Test
    fun `an unknown number has no name`() = runTest {
        assertNull(identifyCaller("333").first().name)
    }
}
