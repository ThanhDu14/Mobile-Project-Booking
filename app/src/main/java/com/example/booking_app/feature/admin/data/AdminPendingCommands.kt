package com.example.booking_app.feature.admin.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private val Context.adminPendingStore by preferencesDataStore("admin_pending")

/** Private local state for confirmed commands whose server response has not arrived. */
@Singleton
class AdminPendingCommands(
    private val store: DataStore<Preferences>,
    private val session: SessionManager,
) {
    @Inject
    constructor(@ApplicationContext context: Context, session: SessionManager) : this(context.adminPendingStore, session)

    private val codec = ListSerializer(String.serializer())
    private val inFlight = ConcurrentHashMap.newKeySet<Preferences.Key<String>>()

    suspend fun read(operation: String, target: String = ""): List<String>? {
        val actor = actor()
        val value = store.data.first()[key(actor, operation, target)]
        require(actor == actor()) { "Phiên quản trị đã thay đổi." }
        return value?.let { Json.decodeFromString(codec, it) }
    }

    suspend fun <T> send(
        operation: String,
        target: String = "",
        requestId: String,
        payload: List<String>,
        send: suspend (String) -> Result<T>,
    ): Result<T> = adminRunCatching {
        val actor = actor()
        val key = key(actor, operation, target)
        require(inFlight.add(key)) { "Thao tác đang được xử lý." }
        try {
            val proposed = Json.encodeToString(codec, listOf(requestId) + payload)
            val pending = checkNotNull(store.edit { preferences ->
                if (preferences[key] == null) preferences[key] = proposed
            }[key])
            val saved = Json.decodeFromString(codec, pending)
            require(saved.drop(1) == payload) { "Hãy thử lại thao tác đang chờ với nội dung đã xác nhận trước đó." }
            require(actor == actor()) { "Phiên quản trị đã thay đổi." }
            val value = send(saved.first()).getOrThrow()
            store.edit { if (it[key] == pending) it.remove(key) }
            value
        } finally {
            inFlight.remove(key)
        }
    }

    private fun actor(): String {
        require(session.currentAppRole() == AppRole.ADMIN) { "Phiên quản trị đã hết hiệu lực." }
        return requireNotNull(session.currentUid()) { "Phiên quản trị đã hết hiệu lực." }
    }

    private fun key(actor: String, operation: String, target: String) =
        stringPreferencesKey("admin_pending." + Json.encodeToString(codec, listOf(actor, operation, target)))
}
