package com.example.booking_app.feature.assistant.data

import android.content.Context
import com.example.booking_app.core.di.IoDispatcher
import com.example.booking_app.feature.assistant.domain.AssistantGuide
import com.example.booking_app.feature.assistant.domain.AssistantGuideCatalog
import com.example.booking_app.feature.assistant.domain.AssistantGuideProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Normalizer
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private fun normalize(value: String) = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}"), "").replace('đ', 'd').replace(Regex("[^a-z0-9]+"), " ").trim()
@Serializable private data class GuideEntry(val topic: String, val text: String, val examples: List<String>, val actions: List<String>, val sources: List<String>)
@Serializable private data class GuideFile(val version: String, val updatedAt: String, val guides: List<GuideEntry>)
class JsonAssistantGuideCatalog(raw: String) : AssistantGuideCatalog {
    private val file = Json.decodeFromString<GuideFile>(raw)
    override val version = file.version
    private val guides = file.guides.map { AssistantGuide(it.topic, it.text, it.examples, it.actions, it.sources) }
    val examples: List<Pair<String, String>> = guides.flatMap { g -> g.examples.map { it to g.topic } }
    init {
        require(version == "assistant-guide-1" && file.updatedAt.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
        require(guides.map { it.topic }.distinct().size == guides.size)
        require(guides.all { it.text.codePointCount(0, it.text.length) <= 600 && it.sources.isNotEmpty() && it.actionKinds.size <= 3 })
        require(examples.map { normalize(it.first) }.distinct().size == examples.size)
    }
    override fun get(topic: String): AssistantGuide? = guides.firstOrNull { it.topic == topic }
    // Only reviewed exact examples are handled locally. Other text goes through the bounded server parser.
    override fun match(text: String): AssistantGuide? = guides.firstOrNull { g -> g.examples.any { normalize(it) == normalize(text) } }
}
@Singleton
class AssetAssistantGuideRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:IoDispatcher private val io: CoroutineDispatcher,
) : AssistantGuideProvider {
    @Volatile private var cached: AssistantGuideCatalog? = null
    override suspend fun catalog(): AssistantGuideCatalog = withContext(io) {
        cached ?: JsonAssistantGuideCatalog(context.assets.open("assistant/guides.vi.json").bufferedReader().use { it.readText() }).also { cached = it }
    }
}
