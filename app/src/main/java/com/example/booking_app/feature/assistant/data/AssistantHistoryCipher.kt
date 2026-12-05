package com.example.booking_app.feature.assistant.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.IOException
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class EncryptedHistory(val schemaVersion: Int = 1, val nonce: String, val ciphertext: String)

/** Pure codec: the account hash is authenticated, as well as the ciphertext. */
class AssistantHistoryCodec @Inject constructor() {
    private val json = Json
    fun encrypt(text: String, ownerHash: String, key: SecretKey): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        cipher.updateAAD(ownerHash.toByteArray(Charsets.UTF_8))
        val encoded = Base64.getEncoder()
        return json.encodeToString(EncryptedHistory(nonce = encoded.encodeToString(cipher.iv), ciphertext = encoded.encodeToString(cipher.doFinal(text.toByteArray(Charsets.UTF_8)))))
    }
    fun decrypt(text: String, ownerHash: String, key: SecretKey): String {
        try {
            val envelope = json.decodeFromString<EncryptedHistory>(text)
            check(envelope.schemaVersion == 1)
            val decoder = Base64.getDecoder()
            val nonce = decoder.decode(envelope.nonce)
            check(nonce.size == 12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
            cipher.updateAAD(ownerHash.toByteArray(Charsets.UTF_8))
            return cipher.doFinal(decoder.decode(envelope.ciphertext)).toString(Charsets.UTF_8)
        } catch (_: Exception) { throw IOException("ASSISTANT_HISTORY_UNREADABLE") }
    }
}

/** Only AtomicAssistantHistoryDisk calls these leaf methods, while holding the account gate. */
class AssistantHistoryCipher @Inject constructor(private val codec: AssistantHistoryCodec) {
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private fun alias(uid: String) = "assistant-v1-${accountHash(uid)}"
    private fun existing(uid: String): SecretKey? = store().getKey(alias(uid), null) as? SecretKey
    internal fun encrypt(uid: String, text: String): String {
        val key = existing(uid) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias(uid), KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).setRandomizedEncryptionRequired(true).build())
        }.generateKey()
        return codec.encrypt(text, accountHash(uid), key)
    }
    internal fun decrypt(uid: String, text: String): String = codec.decrypt(text, accountHash(uid), existing(uid) ?: throw IOException("ASSISTANT_HISTORY_KEY_MISSING"))
    internal fun delete(uid: String) {
        val store = store(); store.deleteEntry(alias(uid))
        if (store.containsAlias(alias(uid))) throw IOException("ASSISTANT_HISTORY_CLEAR_FAILED")
    }
}
