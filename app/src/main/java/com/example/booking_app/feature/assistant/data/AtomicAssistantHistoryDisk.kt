package com.example.booking_app.feature.assistant.data

import android.content.Context
import android.util.AtomicFile
import com.example.booking_app.core.assistant.AssistantMode
import com.example.booking_app.core.di.IoDispatcher
import com.example.booking_app.feature.assistant.domain.AssistantHistoryOperationCoordinator
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class AtomicAssistantHistoryDisk @Inject constructor(
    @ApplicationContext private val context: Context,
    private val cipher: AssistantHistoryCipher,
    private val operations: AssistantHistoryOperationCoordinator,
    @IoDispatcher private val io: CoroutineDispatcher,
) : AssistantHistoryDisk {
    private fun file(uid: String) = File(context.noBackupFilesDir, "assistant/${accountHash(uid)}/history.enc")
    private fun exists(target: File) = target.exists() || File(target.path + ".bak").exists() || File(target.path + ".new").exists()
    override suspend fun read(uid: String, mode: AssistantMode): String? = withContext(io) {
        operations.requireHeld(uid)
        val identity = historyIdentity(uid, mode)
        val target = file(identity)
        val atomic = AtomicFile(target)
        if (!exists(target)) return@withContext null
        val encoded = atomic.openRead().use { input ->
            val out = ByteArrayOutputStream(); val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer); if (n < 0) break
                if (out.size() + n > 3_000_000) throw IOException("ASSISTANT_HISTORY_TOO_LARGE")
                out.write(buffer, 0, n)
            }
            out.toString("UTF-8")
        }
        cipher.decrypt(identity, encoded)
    }
    override suspend fun write(uid: String, text: String, mode: AssistantMode): Unit = withContext(io) {
        operations.requireHeld(uid)
        val identity = historyIdentity(uid, mode)
        if (text.toByteArray(Charsets.UTF_8).size > 2_000_000) throw IOException("ASSISTANT_HISTORY_TOO_LARGE")
        val target = file(identity); val directory = target.parentFile!!
        if (!directory.isDirectory && !directory.mkdirs()) throw IOException("ASSISTANT_HISTORY_WRITE_FAILED")
        val encrypted = cipher.encrypt(identity, text).toByteArray(Charsets.UTF_8)
        val atomic = AtomicFile(target)
        val output = atomic.startWrite()
        try { output.write(encrypted); atomic.finishWrite(output) }
        catch (e: Exception) { atomic.failWrite(output); throw IOException("ASSISTANT_HISTORY_WRITE_FAILED") }
    }
    override suspend fun delete(uid: String, mode: AssistantMode): Unit = withContext(io) {
        operations.requireHeld(uid)
        val identity = historyIdentity(uid, mode)
        val target = file(identity)
        AtomicFile(target).delete()
        val directory = target.parentFile!!
        val files = if (directory.exists()) directory.listFiles() ?: throw IOException("ASSISTANT_HISTORY_CLEAR_FAILED") else emptyArray()
        val remnants = files.filter { it.name == "history.enc" || it.name.startsWith("history.enc.") }
        for (remaining in remnants) if (!remaining.delete() && remaining.exists()) throw IOException("ASSISTANT_HISTORY_CLEAR_FAILED")
        if (exists(target)) throw IOException("ASSISTANT_HISTORY_CLEAR_FAILED")
        cipher.delete(identity)
    }
}
