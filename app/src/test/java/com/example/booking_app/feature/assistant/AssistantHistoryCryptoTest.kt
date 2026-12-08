package com.example.booking_app.feature.assistant

import com.example.booking_app.feature.assistant.data.AssistantHistoryCodec
import javax.crypto.KeyGenerator
import org.junit.Assert.*
import org.junit.Test

class AssistantHistoryCryptoTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    @Test fun `writes use random nonce and reject wrong account key or tampering`() {
        val codec = AssistantHistoryCodec()
        val first = codec.encrypt("private history", "account-a", key)
        val second = codec.encrypt("private history", "account-a", key)
        assertNotEquals(first, second)
        assertFalse(first.contains("private history"))
        assertEquals("private history", codec.decrypt(first, "account-a", key))
        assertTrue(runCatching { codec.decrypt(first, "account-b", key) }.isFailure)
        val other = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        assertTrue(runCatching { codec.decrypt(first, "account-a", other) }.isFailure)
        assertTrue(runCatching { codec.decrypt(first.replace("ciphertext", "changed"), "account-a", key) }.isFailure)
        assertTrue(runCatching { codec.decrypt("corrupt", "account-a", key) }.isFailure)
    }
}
