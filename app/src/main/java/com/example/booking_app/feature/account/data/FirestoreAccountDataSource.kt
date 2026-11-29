package com.example.booking_app.feature.account.data

import com.example.booking_app.core.network.AppError
import com.example.booking_app.core.network.awaitWithTimeout
import com.example.booking_app.feature.account.domain.model.AccountError
import com.example.booking_app.feature.account.domain.model.OwnerApplicationSummary
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.Instant
import javax.inject.Inject

class FirestoreAccountDataSource @Inject constructor(
    private val firestore: FirebaseFirestore,
) : AccountDataSource {

    override suspend fun update(uid: String, fields: Map<String, Any?>) {
        val data = fields.mapValues { (_, value) -> if (value == ServerTimestamp) FieldValue.serverTimestamp() else value }
        firestore.collection("users").document(uid).update(data).awaitWithTimeout()
    }

    override fun observeLatestOwnerApplication(uid: String): Flow<OwnerApplicationSummary?> = callbackFlow {
        val registration = firestore.collection("ownerApplications")
            .whereEqualTo("uid", uid)
            .orderBy("submittedAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error.toAccountError())
                    return@addSnapshotListener
                }
                trySend(latestOnboardingSummary(snapshot?.documents.orEmpty()))
            }
        awaitClose { registration.remove() }
    }

    private fun FirebaseFirestoreException.toAccountError(): Exception = when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> AccountError.PermissionDenied
        FirebaseFirestoreException.Code.UNAVAILABLE -> AccountError.Network
        FirebaseFirestoreException.Code.UNAUTHENTICATED -> AppError.NotSignedIn
        else -> AccountError.Unknown(this)
    }
}

internal fun latestOnboardingSummary(documents: List<DocumentSnapshot>): OwnerApplicationSummary? =
    documents.asSequence()
        .filter { it.getString("purpose") in listOf(null, "OWNER_ONBOARDING") }
        .map { document ->
            val submittedAt = when (val value = document.get("submittedAt")) {
                is Timestamp -> value.toInstant()
                is String -> runCatching { Instant.parse(value) }.getOrNull()
                else -> null
            }
            OwnerApplicationSummary(
                status = document.getString("status").orEmpty(),
                submittedAt = submittedAt,
                rejectReason = document.getString("rejectReason"),
            )
        }
        // Firestore orders mixed types by type before comparing values.
        .maxByOrNull { it.submittedAt ?: Instant.MIN }
