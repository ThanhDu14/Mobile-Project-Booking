package com.example.booking_app.feature.assistant

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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

/** Test-only transport. Loopback or a private IP with a dedicated test trust store. No redirects or proxies. */
internal class AssistantLocalModule : AssistantApi {
    private val token = requireNotNull(InstrumentationRegistry.getArguments().getString("dubaiSession"))
    init {
        check(isolatedFixtureContext().packageName == "com.example.booking_app.adminlocal")
        check(token.matches(Regex("[a-f0-9]{64}")))
    }
    private val args = InstrumentationRegistry.getArguments()
    private val host = args.getString("dubaiWifi")
    // A54 can switch the default route to mobile data during the 61 s quota pause.
    // Select only the Wi-Fi interface the bridge paired with, scoped to this connection.
    @Suppress("DEPRECATION")
    private fun wifiNetwork(): android.net.Network {
        val manager = checkNotNull(isolatedFixtureContext().getSystemService(ConnectivityManager::class.java))
        return checkNotNull(manager.allNetworks.singleOrNull { network ->
            val caps = manager.getNetworkCapabilities(network)
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN) &&
                manager.getLinkProperties(network)?.interfaceName == "wlan0"
        }) { "No unique Wi-Fi network for the isolated test" }
    }

    private val tls = host?.let {
        require(it.matches(Regex("""192[.]168[.][0-9]{1,3}[.][0-9]{1,3}""")))
        val der = android.util.Base64.decode(requireNotNull(args.getString("dubaiCert")), android.util.Base64.DEFAULT)
        val cert = java.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(der.inputStream())
        val store = java.security.KeyStore.getInstance(java.security.KeyStore.getDefaultType())
        store.load(null)
        store.setCertificateEntry("qa", cert)
        val trust = javax.net.ssl.TrustManagerFactory.getInstance(javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm())
        trust.init(store)
        javax.net.ssl.SSLContext.getInstance("TLS").apply { init(null, trust.trustManagers, null) }.socketFactory
    }
    private val transport = AssistantTransport { body ->
        withContext(Dispatchers.IO) {
            val origin = if (host == null) "http://127.0.0.1" else "https://$host"
            val url = URL("$origin:18423/functions/v1/ai-search-parse")
            val connection = (if (host == null) url.openConnection(Proxy.NO_PROXY)
                else wifiNetwork().openConnection(url, Proxy.NO_PROXY)) as HttpURLConnection
            try {
                if (connection is javax.net.ssl.HttpsURLConnection) connection.sslSocketFactory = requireNotNull(tls)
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
    }
    private val api = SupabaseAssistantApi(transport)
    suspend fun candidates(district: String?, max: Long?): List<AssistantCard> {
        val result = transport.exchange(buildJsonObject { put("action", "TEST_VENUES") })
        return Json.parseToJsonElement(result).jsonArray.map { it.jsonObject }.filter {
            (district == null || it.getValue("districtId").jsonPrimitive.content == district) &&
                (max == null || it.getValue("price").jsonPrimitive.long <= max)
        }.sortedByDescending { it.getValue("rating").jsonPrimitive.int }.map {
            val id = it.getValue("id").jsonPrimitive.content
            AssistantCard(it.getValue("name").jsonPrimitive.content,
                "${it.getValue("rating").jsonPrimitive.int}/5 · ${AssistantDisplay.money(it.getValue("price").jsonPrimitive.long)}/giờ",
                com.example.booking_app.core.assistant.AssistantAction(
                    com.example.booking_app.core.assistant.AssistantActionKind.OPEN_VENUE, venueId = id))
        }
    }
    var last: AssistantReply? = null
    override suspend fun usage(requestId: String?) = api.usage(requestId)
    override suspend fun parse(request: AssistantRequest) = api.parse(request).also { last = it }
}
