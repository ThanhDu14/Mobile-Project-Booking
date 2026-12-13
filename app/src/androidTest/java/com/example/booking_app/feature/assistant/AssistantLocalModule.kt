package com.example.booking_app.feature.assistant

import androidx.test.platform.app.InstrumentationRegistry
import com.example.booking_app.feature.assistant.data.AssistantTransport
import com.example.booking_app.feature.assistant.data.SupabaseAssistantApi
import com.example.booking_app.feature.assistant.domain.*
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*

/** Test-only transport. No configurable host, production credentials, redirects or system proxy. */
internal class AssistantLocalModule : AssistantApi {
    private val token = requireNotNull(InstrumentationRegistry.getArguments().getString("dubaiSession"))
    init {
        check(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        check(token.matches(Regex("[a-f0-9]{64}")))
    }
    private val api = SupabaseAssistantApi(AssistantTransport { body ->
        withContext(Dispatchers.IO) {
            val url = URL("http://127.0.0.1:18423/functions/v1/ai-search-parse")
            val connection = url.openConnection(Proxy.NO_PROXY) as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 1500
                connection.readTimeout = 8500
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.setRequestProperty("X-Assistant-Version", "2")
                connection.setRequestProperty("X-Test-Session", token)
                val bytes = body.toString().toByteArray()
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
                val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
                checkNotNull(stream).bufferedReader().use { it.readText() }
            } finally { connection.disconnect() }
        }
    })
    var last: AssistantReply? = null
    override suspend fun usage(requestId: String?) = api.usage(requestId)
    override suspend fun parse(request: AssistantRequest) = api.parse(request).also { last = it }
}
