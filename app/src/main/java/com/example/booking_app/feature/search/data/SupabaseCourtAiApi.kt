package com.example.booking_app.feature.search.data

import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.feature.search.domain.AiExplanationResponse
import com.example.booking_app.feature.search.domain.AiParseResponse
import com.example.booking_app.feature.search.domain.AiQueryHistory
import com.example.booking_app.feature.search.domain.AiSearchUsage
import com.example.booking_app.feature.search.domain.CourtAiApi
import com.example.booking_app.feature.search.domain.ReviewPreference
import com.example.booking_app.feature.search.domain.ReviewRecommendation
import com.example.booking_app.feature.search.domain.ReviewSource
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject

class SupabaseCourtAiApi internal constructor(
    private val send: suspend (Request) -> String,
    private val errors: FunctionErrors,
) : CourtAiApi {
    @Inject constructor(supabase: SupabaseClient, errors: FunctionErrors) : this(
        { request -> supabase.functions.invoke("ai-search-parse", body = request).bodyAsText() },
        errors,
    )

    override suspend fun usage(): AiSearchUsage = call<UsageResponse>(Request("USAGE")).usage

    override suspend fun parse(query: String): AiParseResponse =
        call<AiParseResponse>(Request("PARSE", query = AiQueryHistory.mask(query))).safeIntent()

    override suspend fun recommend(preference: ReviewPreference, venueIds: List<String>): List<ReviewRecommendation> =
        call<RecommendationsResponse>(Request("RECOMMEND", preference = preference.name, venueIds = venueIds)).recommendations

    override suspend fun source(venueId: String, source: ReviewSource): String =
        call<SourceResponse>(Request("SOURCE", venueId = venueId, source = source)).comment

    override suspend fun explain(
        venueId: String,
        preference: ReviewPreference,
        sources: List<ReviewSource>,
    ): AiExplanationResponse = call(Request("EXPLAIN", venueId = venueId, preference = preference.name, sources = sources))

    private suspend inline fun <reified T : Any> call(request: Request): T =
        aiSearchDeadline {
            errors.invokeWithAuthRetry {
                json.decodeFromString<T>(send(request))
            }
        }

    @Serializable
    internal data class Request(
        val action: String,
        val query: String? = null,
        val venueId: String? = null,
        val venueIds: List<String>? = null,
        val preference: String? = null,
        val source: ReviewSource? = null,
        val sources: List<ReviewSource>? = null,
    )

    @Serializable private data class UsageResponse(val usage: AiSearchUsage)
    @Serializable private data class RecommendationsResponse(val recommendations: List<ReviewRecommendation>)
    @Serializable private data class SourceResponse(val comment: String)

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

internal suspend fun <T : Any> aiSearchDeadline(block: suspend () -> T): T =
    withTimeoutOrNull(10_000) { block() } ?: throw AppError.Timeout

internal fun AiParseResponse.safeIntent(): AiParseResponse =
    if (result.intent in setOf("search", "faq", "off_topic", "unclear")) this
    else copy(result = com.example.booking_app.feature.search.domain.AiCourtParse("unclear", dropped = listOf("SCHEMA_INVALID")))
