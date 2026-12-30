package com.example.booking_app.feature.owner.data

import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.feature.owner.domain.OwnerRefundRepository
import com.example.booking_app.feature.owner.domain.PendingRefund
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

class OwnerRefunds @Inject constructor(
    private val db: FirebaseFirestore,
    private val supabase: SupabaseClient,
    private val errors: FunctionErrors
) : OwnerRefundRepository {
    override suspend fun pending(venueId: String): List<PendingRefund> =
        db.collection("refunds").whereEqualTo("venueId", venueId).whereEqualTo("status", "PENDING")
            .get(Source.SERVER).await().documents.map { doc ->
                PendingRefund(doc.id, requireNotNull(doc.getString("userId")), requireNotNull(doc.getLong("amount")),
                    requireNotNull(doc.getString("reason")))
            }

    override suspend fun mark(id: String) {
        errors.invokeWithAuthRetry {
            val body = supabase.functions.invoke("owner-mark-refunded", body = mapOf("refundId" to id)).bodyAsText()
            val result = Json.parseToJsonElement(body).jsonObject
            check(result["refundId"]?.jsonPrimitive?.content == id && result["status"]?.jsonPrimitive?.content == "DONE")
        }
    }
}
