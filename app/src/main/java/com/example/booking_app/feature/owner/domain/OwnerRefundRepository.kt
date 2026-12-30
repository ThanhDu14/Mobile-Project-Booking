package com.example.booking_app.feature.owner.domain

data class PendingRefund(val id: String, val userId: String, val amount: Long, val reason: String)

interface OwnerRefundRepository {
    suspend fun pending(venueId: String): List<PendingRefund>
    suspend fun mark(id: String)
}
