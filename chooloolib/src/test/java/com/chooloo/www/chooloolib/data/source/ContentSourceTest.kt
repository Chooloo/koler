package com.chooloo.www.chooloolib.data.source

import android.content.OperationApplicationException
import android.database.sqlite.SQLiteException
import android.os.RemoteException
import com.chooloo.www.chooloolib.domain.model.ContentException
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentSourceTest {
    @Test
    fun `android error becomes a failed request that keeps its uri and cause`() {
        val errors = listOf(
            SecurityException("no WRITE_CONTACTS"),
            IllegalArgumentException("unknown uri"),
            SQLiteException(),
            OperationApplicationException(),
            RemoteException(),
        )

        errors.forEach { error ->
            val failure = ContentSource.failure("uri", error)

            assertTrue(failure is ContentException.RequestFailed)
            assertEquals("uri", (failure as ContentException).uri)
            assertSame(error, failure.cause)
        }
    }

    @Test
    fun `cancellation stays a cancellation`() {
        val error = CancellationException("screen closed")

        assertSame(error, ContentSource.failure("uri", error))
    }

    @Test
    fun `app error stays as it is`() {
        val error = ContentException.ProviderUnavailable("uri")

        assertSame(error, ContentSource.failure("uri", error))
    }
}
