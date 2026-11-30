package com.example.booking_app.feature.admin

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.FakeSessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.feature.admin.data.AdminPendingCommands
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

internal fun testAdminPendingCommands() = AdminPendingCommands(
    object : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    },
    demoAdminSession(),
)

private fun demoAdminSession() = FakeSessionManager(SessionState.SignedIn("admin", AppRole.ADMIN, true))

class AdminPendingCommandsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun restoresExactCommandsFromDiskAfterTransportFailure() = runBlocking {
        val session = demoAdminSession()
        for ((operation, target, payload) in listOf(
            Triple("broadcast", "", listOf("Bảo trì", "Nội dung thử nghiệm")),
            Triple("revoke_owner", "target", listOf("Lý do đã xác nhận")),
        )) {
            val file = folder.root.resolve("$operation.preferences_pb")
            val firstScope = Job()
            val secondScope = Job()
            try {
                val first = AdminPendingCommands(
                    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + firstScope)) { file }, session,
                )
                val lost = IllegalStateException("No response")
                assertEquals(lost, first.send(operation, target, "original-id", payload) {
                    Result.failure<Unit>(lost)
                }.exceptionOrNull())
                firstScope.cancelAndJoin()
                val restored = AdminPendingCommands(
                    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + secondScope)) { file }, session,
                )
                assertEquals(listOf("original-id") + payload, restored.read(operation, target))
                session.sessionState.value = SessionState.SignedIn("other-admin", AppRole.ADMIN, true)
                assertNull(restored.read(operation, target))
                session.sessionState.value = SessionState.SignedIn("admin", AppRole.ADMIN, true)
            } finally {
                firstScope.cancelAndJoin()
                secondScope.cancelAndJoin()
            }
        }
    }

    @Test
    fun changedPayloadCannotReplaceAnUnacknowledgedRequest() = runBlocking {
        val commands = testAdminPendingCommands()
        val payload = listOf("Title", "Body")
        assertTrue(commands.send("broadcast", requestId = "original", payload = payload) {
            Result.failure<Unit>(IllegalStateException("No response"))
        }.isFailure)
        var sent = false
        assertTrue(commands.send("broadcast", requestId = "other", payload = listOf("Different title")) {
            sent = true
            Result.success(Unit)
        }.isFailure)
        assertTrue(!sent)
        assertEquals(listOf("original") + payload, commands.read("broadcast"))
    }

    @Test
    fun rejectsSecondSendWhileFirstRequestIsInFlight() = runBlocking {
        val commands = testAdminPendingCommands()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val payload = listOf("Title", "Body")
        val first = async {
            commands.send("broadcast", requestId = "first", payload = payload) {
                started.complete(Unit)
                release.await()
                Result.success(it)
            }
        }
        try {
            withTimeout(5000) { started.await() }
            var secondSent = false
            assertTrue(commands.send("broadcast", requestId = "second", payload = payload) {
                secondSent = true
                Result.success(it)
            }.isFailure)
            assertTrue(!secondSent)
        } finally {
            release.complete(Unit)
        }
        assertEquals("first", first.await().getOrThrow())
    }
}
