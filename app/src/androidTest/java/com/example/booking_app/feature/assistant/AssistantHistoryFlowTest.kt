package com.example.booking_app.feature.assistant

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.booking_app.core.assistant.AssistantAction
import com.example.booking_app.core.assistant.AssistantActionKind
import com.example.booking_app.feature.assistant.ui.AssistantViewModel
import kotlinx.coroutines.flow.first
import java.util.concurrent.atomic.AtomicInteger
import android.os.Process
import android.util.AtomicFile
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.core.session.*
import com.example.booking_app.feature.assistant.data.*
import com.example.booking_app.feature.assistant.domain.*
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

internal class AssistantFixtureSession(var uid: String?) : SessionManager {
    override val sessionState = MutableStateFlow<SessionState>(SessionState.SignedOut(null))
    override val isGuest = MutableStateFlow(false)
    override suspend fun refresh(forceTokenRefresh: Boolean) = Unit
    override suspend fun signOut() { error("Fixture session never touches device login") }
    override fun currentUid() = uid
    override fun currentAppRole() = AppRole.PLAYER
}
internal fun isolatedFixtureContext(): Context {
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    org.junit.Assume.assumeTrue("Requires explicit isolated assistant storage test run",
        context.packageName in setOf("com.example.booking_app", "com.example.booking_app.adminlocal") &&
            InstrumentationRegistry.getArguments().getString("assistantStorageChecks") == "true")
    return context
}
internal fun fixtureHash(uid: String) = MessageDigest.getInstance("SHA-256")
    .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
internal fun fixtureFile(context: Context, uid: String) = File(context.noBackupFilesDir, "assistant/${fixtureHash(uid)}/history.enc")
internal fun fixtureAlias(uid: String) = "assistant-v1-${fixtureHash(uid)}"
internal fun fixtureKeys() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
internal fun fixtureDisk(context: Context, gate: AssistantHistoryOperationCoordinator) = AtomicAssistantHistoryDisk(
    context, AssistantHistoryCipher(AssistantHistoryCodec()), gate, Dispatchers.IO)

@RunWith(AndroidJUnit4::class)
class AssistantHistoryFlowTest {
    private lateinit var context: Context
    private lateinit var gate: AssistantHistoryOperationCoordinator
    private lateinit var disk: AtomicAssistantHistoryDisk
    private lateinit var session: AssistantFixtureSession
    private lateinit var repo: EncryptedAssistantHistoryRepository
    private val accounts = mutableListOf<String>()
    private fun account() = "assistant-device-fixture-${UUID.randomUUID()}".also { accounts += it }
    @Before fun setUp() = runBlocking {
        context = isolatedFixtureContext()
        gate = AssistantHistoryOperationCoordinator(); disk = fixtureDisk(context, gate)
        session = AssistantFixtureSession(account()); gate.activate(session.uid)
        repo = EncryptedAssistantHistoryRepository(disk, gate, session)
    }
    @After fun cleanUp() = runBlocking {
        for (uid in accounts) {
            // Only UUID fixture folders and keys created by this test are removed.
            fixtureFile(context, uid).parentFile?.deleteRecursively()
            repo.clear(uid)
            check(!fixtureKeys().containsAlias(fixtureAlias(uid)))
        }
    }
    private suspend fun append(text: String, repository: AssistantHistory = repo): AssistantCorrelation {
        val c = gate.newRequest(session.uid!!)
        assertTrue(repository.append(c, AssistantMessage(conversationId = c.conversationId, fromUser = true, text = text)))
        return c
    }
    @Test fun logoutRetainsHistoryAndDeletionCleansInactiveAccount() = runBlocking {
        val uid = session.uid!!
        val hook = com.example.booking_app.feature.assistant.domain.AssistantSessionCoordinator(gate, disk)
        append("retained")
        hook.end(uid, null)
        assertTrue(repo.load(uid).isEmpty())
        gate.activate(uid)
        assertEquals("retained", repo.load(uid).single().text)
        session.uid = account()
        gate.activate(session.uid)
        append("other")
        hook.end(uid, com.example.booking_app.core.session.SignOutReason.ACCOUNT_DELETED)
        assertFalse(fixtureFile(context, uid).exists())
        assertFalse(fixtureKeys().containsAlias(fixtureAlias(uid)))
        assertEquals("other", repo.load(session.uid!!).single().text)
    }
    @Test fun restoredActionRequiresFreshValidationAndNeverRunsAutomatically() = runBlocking {
        withTimeout(15_000) {
            val uid = session.uid!!
            val old = gate.newRequest(uid)
            val action = AssistantAction(AssistantActionKind.OPEN_VENUE, venueId = "fixture-venue")
            assertTrue(repo.append(old, AssistantMessage(conversationId = old.conversationId,
                fromUser = false, text = "Saved result", actions = listOf(action))))
            gate.deactivate(uid)
            session.sessionState.value = SessionState.SignedIn(uid, AppRole.PLAYER, true)
            session.isGuest.value = false
            val checks = AtomicInteger()
            val parses = AtomicInteger()
            val reader = object : AssistantReader by NavigationAssistantReader() {
                override suspend fun validateAction(action: AssistantAction) = checks.incrementAndGet() == 2
            }
            val api = object : AssistantApi {
                override suspend fun parse(request: AssistantRequest): Nothing {
                    parses.incrementAndGet()
                    error("Unexpected replay")
                }
                override suspend fun usage(requestId: String?) = AssistantUsage(serviceAvailable = false)
            }
            val modes = object : AppModeController {
                override val mode = MutableStateFlow(AppMode.PLAYER)
                override fun modeFor(state: SessionState) = mode.value
                override suspend fun switchTo(target: AppMode) = Result.success(target)
            }
            val catalog = JsonAssistantGuideCatalog(context.assets.open("assistant/guides.vi.json")
                .bufferedReader().use { it.readText() })
            val vm = withContext(Dispatchers.Main) {
                AssistantViewModel(api, repo, reader, AssistantGuideProvider { catalog }, session, modes, gate)
            }
            try {
                val restored = vm.uiState.first { it.usageKnown && it.messages.isNotEmpty() }
                val saved = restored.messages.single().actions.single()
                assertEquals(action, saved)
                assertEquals(0, checks.get())
                assertEquals(AssistantPhase.IDLE, restored.phase)
                withContext(Dispatchers.Main) { vm.open(saved) }
                vm.uiState.first { it.error != null }
                assertEquals(1, checks.get())
                assertNull(withTimeoutOrNull(300) { vm.effects.first() })
                withContext(Dispatchers.Main) { vm.open(saved) }
                val effect = vm.effects.first()
                assertEquals(2, checks.get())
                assertEquals(action, effect.action)
                assertTrue(vm.accepts(effect))
                assertFalse(gate.isCurrent(old))
                assertEquals(0, parses.get())
                assertEquals(1, repo.load(uid).size)
            } finally {
                vm.viewModelScope.cancel()
            }
        }
    }

    @Test fun keystoreCiphertextNonceAndTwoAccounts() = runBlocking { withTimeout(60_000) {
        val a = session.uid!!; append("private fixture one")
        val first = fixtureFile(context, a).readText()
        assertFalse(first.contains("private fixture")); assertTrue(fixtureKeys().containsAlias(fixtureAlias(a)))
        append("private fixture two"); val second = fixtureFile(context, a).readText()
        assertNotEquals(first, second)
        assertNotEquals(org.json.JSONObject(first).getString("nonce"), org.json.JSONObject(second).getString("nonce"))
        assertEquals("private fixture two", repo.load(a).last().text)
        val b = account(); session.uid = b; gate.activate(b)
        assertTrue(repo.load(a).isEmpty()); assertTrue(repo.load(b).isEmpty()); append("account B")
        session.uid = a; gate.activate(a)
        val restored = EncryptedAssistantHistoryRepository(fixtureDisk(context, gate), gate, session).load(a)
        assertEquals(2, restored.size); assertFalse(restored.any { it.text == "account B" })
        // A's authenticated ciphertext cannot be decrypted with B's key/account binding.
        fixtureFile(context, b).writeText(first)
        session.uid = b; gate.activate(b); assertTrue(runCatching { repo.load(b) }.isFailure)
    } }
    @Test fun boundedHistoryAcrossConversationsAndSecretRedaction() = runBlocking { withTimeout(60_000) {
        val uid = session.uid!!
        repeat(55) { index ->
            if (index % 10 == 0) gate.newConversation(uid)
            append("fixture-$index email fixture@example.test otp 123456")
        }
        val restored = EncryptedAssistantHistoryRepository(fixtureDisk(context, gate), gate, session).load(uid)
        assertEquals(50, restored.size)
        assertTrue(restored.first().text.startsWith("fixture-5 "))
        assertFalse(restored.any { it.text.contains("fixture@example.test") || it.text.contains("123456") })
    } }
    @Test fun corruptionAndMissingKeyRequireExplicitClear() = runBlocking { withTimeout(30_000) {
        val uid = session.uid!!; append("keep this fixture")
        val original = fixtureFile(context, uid).readBytes()
        fixtureFile(context, uid).writeText("corrupt")
        assertTrue(runCatching { repo.load(uid) }.isFailure)
        fixtureFile(context, uid).writeBytes(original)
        fixtureKeys().deleteEntry(fixtureAlias(uid))
        assertTrue(runCatching { repo.load(uid) }.isFailure)
        assertTrue(runCatching { append("must not replace unreadable history") }.isFailure)
        assertArrayEquals(original, fixtureFile(context, uid).readBytes())
        repo.clear(uid); assertTrue(repo.load(uid).isEmpty())
        append("fresh history"); assertEquals("fresh history", repo.load(uid).single().text)
    } }
    @Test fun atomicFileRollbackKeepsPreviousCommittedCiphertext() = runBlocking { withTimeout(30_000) {
        val uid = session.uid!!; append("committed")
        val before = fixtureFile(context, uid).readBytes()
        val c = gate.current(uid)!!
        gate.ifCurrent(c) {
            val atomic = AtomicFile(fixtureFile(context, uid))
            val output = atomic.startWrite(); output.write("incomplete".toByteArray())
            atomic.failWrite(output)
        }
        assertArrayEquals(before, fixtureFile(context, uid).readBytes())
        assertEquals("committed", repo.load(uid).single().text)
    } }
    @Test fun clearDuringRealWriteRejectsOldWriterAndRemovesSidecarsAndKey() = runBlocking { withTimeout(30_000) {
        val uid = session.uid!!; val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val waitingDisk = object : AssistantHistoryDisk {
            override suspend fun read(uid: String) = disk.read(uid)
            override suspend fun write(uid: String, text: String) {
                disk.write(uid, text); entered.complete(Unit); release.await()
            }
            override suspend fun delete(uid: String) = disk.delete(uid)
        }
        val writerRepo = EncryptedAssistantHistoryRepository(waitingDisk, gate, session)
        val c = gate.newRequest(uid)
        val writer = async { writerRepo.append(c, AssistantMessage(conversationId = c.conversationId, fromUser = false, text = "old reply")) }
        entered.await()
        val clear = async(start = CoroutineStart.UNDISPATCHED) { repo.clear(uid) }
        assertNull(gate.current(uid))
        val queued = async { repo.append(c, AssistantMessage(conversationId = c.conversationId, fromUser = false, text = "queued reply")) }
        release.complete(Unit)
        assertFalse(writer.await()); clear.await(); assertFalse(queued.await())
        assertFalse(fixtureFile(context, uid).exists()); assertFalse(fixtureKeys().containsAlias(fixtureAlias(uid)))
        assertTrue(repo.load(uid).isEmpty()); assertTrue(fixtureFile(context, uid).parentFile!!.listFiles()!!.isEmpty())
    } }
    @Test fun failedClearRemainsBlockedUntilRetryAndDeletesRealSidecars() = runBlocking { withTimeout(30_000) {
        val uid = session.uid!!; append("fixture")
        val base = fixtureFile(context, uid)
        val obstacle = File(base.path + ".new"); assertTrue(obstacle.mkdir())
        val child = File(obstacle, "obstacle"); child.writeText("fixture only")
        assertTrue(runCatching { repo.clear(uid) }.isFailure)
        assertNull(gate.current(uid)); assertTrue(runCatching { gate.newRequest(uid) }.isFailure)
        assertTrue(fixtureKeys().containsAlias(fixtureAlias(uid)))
        assertTrue(child.delete()); repo.clear(uid)
        assertTrue(base.parentFile!!.listFiles()!!.isEmpty()); assertFalse(fixtureKeys().containsAlias(fixtureAlias(uid)))
        assertTrue(repo.load(uid).isEmpty()); append("after successful retry"); Unit
    } }
    @Test fun fileLivesInNoBackupAndUngatedIoIsRejected() = runBlocking { withTimeout(30_000) {
        val uid = session.uid!!
        assertTrue(runCatching { disk.write(uid, "no gate") }.isFailure)
        assertFalse(fixtureFile(context, uid).exists())
        append("no backup fixture")
        assertTrue(fixtureFile(context, uid).canonicalPath.startsWith(context.noBackupFilesDir.canonicalPath + File.separator))
        assertFalse(fixtureFile(context, uid).canonicalPath.startsWith(context.filesDir.canonicalPath + File.separator))
    } }
}

/** Two separate am instrument invocations prove restoration across process death. */
@RunWith(AndroidJUnit4::class)
class AssistantHistoryRestartTest {
    private fun uid(): String {
        val runId = InstrumentationRegistry.getArguments().getString("assistantRunId") ?: error("Run ID required")
        require(runId.matches(Regex("[a-zA-Z0-9-]{1,64}")))
        return "assistant-device-restart-$runId"
    }
    @Test fun writeBeforeProcessExit() = runBlocking { withTimeout(30_000) {
        val context = isolatedFixtureContext()
        val uid = uid(); val gate = AssistantHistoryOperationCoordinator(); gate.activate(uid)
        val repo = EncryptedAssistantHistoryRepository(fixtureDisk(context, gate), gate, AssistantFixtureSession(uid))
        val c = gate.newRequest(uid)
        assertTrue(repo.append(c, AssistantMessage(conversationId = c.conversationId, fromUser = false, text = "restart-fixture-pid:${Process.myPid()}")))
    } }
    @Test fun readAfterProcessRestartAndClear() = runBlocking { withTimeout(30_000) {
        val context = isolatedFixtureContext()
        val uid = uid(); val gate = AssistantHistoryOperationCoordinator(); gate.activate(uid)
        val repo = EncryptedAssistantHistoryRepository(fixtureDisk(context, gate), gate, AssistantFixtureSession(uid))
        try {
            val message = repo.load(uid).single()
            assertTrue(message.text.startsWith("restart-fixture-pid:"))
            assertNotEquals(Process.myPid(), message.text.substringAfter(':').toInt())
            assertTrue(gate.current(uid)!!.conversationId != message.conversationId)
        } finally {
            repo.clear(uid); assertFalse(fixtureKeys().containsAlias(fixtureAlias(uid)))
            fixtureFile(context, uid).parentFile?.delete()
        }
    } }
}

/** Only the disposable backup AVD script invokes these phases. */
@RunWith(AndroidJUnit4::class)
class AssistantBackupTest {
    @Test fun verifyBackupPhase() = runBlocking {
        val context = isolatedFixtureContext()
        val args = InstrumentationRegistry.getArguments()
        val phase = args.getString("assistantBackupPhase")
        org.junit.Assume.assumeTrue(phase != null && context.packageName.endsWith(".adminlocal"))
        val id = UUID.fromString(args.getString("assistantRunId")).toString()
        val uid = "assistant-backup-$id"
        val control = File(context.filesDir, "backup-control-$id")
        val file = fixtureFile(context, uid)
        val gate = AssistantHistoryOperationCoordinator()
        gate.activate(uid)
        val repo = EncryptedAssistantHistoryRepository(fixtureDisk(context, gate), gate, AssistantFixtureSession(uid))
        if (phase == "seed") {
            val c = gate.newRequest(uid)
            assertTrue(repo.append(c, AssistantMessage(conversationId = c.conversationId,
                fromUser = true, text = "backup fixture")))
            assertTrue(file.exists() && fixtureKeys().containsAlias(fixtureAlias(uid)))
            for (suffix in listOf(".bak", ".new")) file.copyTo(File(file.path + suffix))
            control.writeText(id)
        } else {
            assertTrue(phase == "clean" || phase == "restored")
            if (phase == "clean") assertFalse(control.exists()) else assertEquals(id, control.readText())
            assertFalse(file.exists())
            assertFalse(File(file.path + ".bak").exists())
            assertFalse(File(file.path + ".new").exists())
            assertFalse(fixtureKeys().containsAlias(fixtureAlias(uid)))
            assertTrue(repo.load(uid).isEmpty())
        }
    }
}
