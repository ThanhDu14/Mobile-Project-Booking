package com.example.booking_app.feature.admin.data

import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.feature.admin.domain.model.AdminUserLookup
import com.example.booking_app.feature.admin.domain.model.AdminUserPage
import com.example.booking_app.feature.admin.domain.model.AdminVenueItem
import com.example.booking_app.feature.admin.domain.model.OwnerRevocationDecision
import com.example.booking_app.feature.admin.domain.model.OwnerRevocationOutcome
import com.example.booking_app.feature.admin.domain.model.UserAccountStatus
import com.example.booking_app.feature.admin.domain.repository.AdminUserVenueRepository
import com.example.booking_app.feature.admin.domain.repository.AdminVenueDailyStats
import com.google.firebase.firestore.Source
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.google.firebase.firestore.FirebaseFirestore
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class AdminUserDto(
    val uid: String? = null,
    val fullName: String? = null,
    val phone: String? = null,
    val role: String? = null,
    val ownerStatus: String? = null,
    val accountStatus: String? = null,
    val ownerRevokedReason: String? = null,
    val createdAt: String? = null,
    val email: String? = null,
)

@Serializable
data class AdminManageUserRequest(
    val action: String,
    val query: String? = null,
    val uid: String? = null,
    val accountStatus: String? = null,
    val pageToken: String? = null,
    val filter: String? = null,
)

@Serializable
data class AdminManageUserResponse(
    val success: Boolean = false,
    val user: AdminUserDto? = null,
    val uid: String? = null,
    val accountStatus: String? = null,
    val alreadyCommitted: Boolean = false,
    val users: List<AdminUserDto> = emptyList(),
    val nextPageToken: String = "",
)

@Serializable
data class AdminRevokeOwnerRequest(
    val uid: String,
    val reason: String,
    val requestId: String,
)

@Serializable
data class AdminRevokeOwnerResponse(
    val success: Boolean = false,
    val uid: String? = null,
    val alreadyCommitted: Boolean = false,
)

@Serializable
data class AdminManageVenueRequest(
    val venueId: String,
    val status: String,
)

@Serializable
data class AdminManageVenueResponse(
    val success: Boolean = false,
    val venueId: String? = null,
    val status: String? = null,
    val alreadyCommitted: Boolean = false,
)

@Singleton
private const val MAX_VENUES = 500L

class AdminUserVenueRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val supabase: SupabaseClient,
    private val functionErrors: FunctionErrors,
) : AdminUserVenueRepository {

    override suspend fun lookupUser(query: String): Result<AdminUserLookup?> = adminRunCatching {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@adminRunCatching null

        val response = functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_MANAGE_USER,
                body = AdminManageUserRequest(
                    action = "LOOKUP",
                    query = trimmed,
                ),
            ).body<AdminManageUserResponse>()
        }

        val dto = response.user ?: return@adminRunCatching null
        AdminUserLookup(
            uid = dto.uid ?: trimmed,
            phone = dto.phone.orEmpty(),
            fullName = dto.fullName.orEmpty(),
            role = dto.role ?: "PLAYER",
            ownerStatus = dto.ownerStatus ?: "NONE",
            accountStatus = UserAccountStatus.fromString(dto.accountStatus),
            ownerRevokedReason = dto.ownerRevokedReason,
            createdAt = dto.createdAt,
            email = dto.email.orEmpty(),
        )
    }

    override suspend fun listUsers(query: String, filter: String, pageToken: String): Result<AdminUserPage> = adminRunCatching {
        val response = functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(FUNCTION_MANAGE_USER, body = AdminManageUserRequest(
                action = "LIST", query = query, filter = filter, pageToken = pageToken,
            )).body<AdminManageUserResponse>()
        }
        AdminUserPage(response.users.map { dto ->
            AdminUserLookup(requireNotNull(dto.uid), dto.phone.orEmpty(), dto.fullName.orEmpty(),
                dto.role.orEmpty(), dto.ownerStatus.orEmpty(), UserAccountStatus.fromString(dto.accountStatus),
                dto.ownerRevokedReason, dto.createdAt, dto.email.orEmpty())
        }, response.nextPageToken)
    }

    override suspend fun setAccountStatus(uid: String, status: UserAccountStatus): Result<Unit> = adminRunCatching {
        functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_MANAGE_USER,
                body = AdminManageUserRequest(
                    action = "SET_ACCOUNT_STATUS",
                    uid = uid,
                    accountStatus = status.name,
                ),
            ).body<AdminManageUserResponse>()
        }
    }

    override suspend fun revokeOwner(decision: OwnerRevocationDecision): Result<OwnerRevocationOutcome> = adminRunCatching {
        val err = decision.validate()
        if (err != null) throw IllegalArgumentException(err)

        val response = functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_REVOKE_OWNER,
                body = AdminRevokeOwnerRequest(
                    uid = decision.uid,
                    reason = decision.reason.trim(),
                    requestId = decision.requestId,
                ),
            ).body<AdminRevokeOwnerResponse>()
        }
        check(response.success && response.uid == decision.uid) { "Chưa xác nhận được kết quả thu hồi quyền." }
        if (response.alreadyCommitted) OwnerRevocationOutcome.ALREADY_PROCESSED else OwnerRevocationOutcome.REVOKED
    }

    override suspend fun getVenue(venueId: String): Result<AdminVenueItem?> = adminRunCatching {
        val trimmed = venueId.trim()
        if (trimmed.isEmpty()) return@adminRunCatching null

        val doc = firestore.collection("venues").document(trimmed).get(Source.SERVER).await()
        if (!doc.exists()) return@adminRunCatching null

        AdminVenueItem(
            venueId = doc.id,
            name = doc.getString("name").orEmpty(),
            address = doc.getString("address").orEmpty(),
            status = doc.getString("status") ?: "ACTIVE",
            ownerId = doc.getString("ownerId").orEmpty(),
        )
    }

    override suspend fun listVenues(): Result<List<AdminVenueItem>> = adminRunCatching {
        val docs = firestore.collection("venues").limit(MAX_VENUES).get(com.google.firebase.firestore.Source.SERVER).await().documents
        // Tên chủ sân: đọc users theo lô 30 id (giới hạn whereIn của Firestore).
        val owners = mutableMapOf<String, Pair<String, String>>()
        docs.mapNotNull { it.getString("ownerId")?.takeIf(String::isNotBlank) }.distinct().chunked(30).forEach { ids ->
            firestore.collection("users").whereIn(com.google.firebase.firestore.FieldPath.documentId(), ids).get().await()
                .documents.forEach { owners[it.id] = it.getString("displayName").orEmpty() to it.getString("email").orEmpty() }
        }
        docs.map { doc ->
            val ownerId = doc.getString("ownerId").orEmpty()
            AdminVenueItem(
                venueId = doc.id,
                name = doc.getString("name").orEmpty(),
                address = doc.getString("address").orEmpty(),
                status = doc.getString("status") ?: "ACTIVE",
                ownerId = ownerId,
                courtCount = (doc.getLong("courtCount") ?: 0L).toInt(),
                minPricePerHour = doc.getLong("minPricePerHour") ?: 0L,
                phone = doc.getString("phone").orEmpty(),
                ownerName = owners[ownerId]?.first.orEmpty(),
                ownerEmail = owners[ownerId]?.second.orEmpty(),
            )
        }.sortedBy { it.name.lowercase() }
    }

    override suspend fun setVenueStatus(venueId: String, status: String): Result<Unit> = adminRunCatching {
        functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_MANAGE_VENUE,
                body = AdminManageVenueRequest(
                    venueId = venueId.trim(),
                    status = status.trim().uppercase(Locale.ROOT),
                ),
            ).body<AdminManageVenueResponse>()
        }
    }

    override suspend fun getVenueDailyStats(venueId: String, day: LocalDate): Result<AdminVenueDailyStats?> =
        adminRunCatching {
            val key = day.format(DateTimeFormatter.BASIC_ISO_DATE)
            val doc = firestore.collection("venues").document(venueId)
                .collection("dailyStats").document(key).get(Source.SERVER).await()
            if (!doc.exists()) return@adminRunCatching null
            val bookings = (doc.get("bookingCount") as? Long)?.takeIf { it >= 0 }
            val revenue = (doc.get("paidRevenueVnd") as? Long)?.takeIf { it >= 0 }
            if (bookings == null && revenue == null) return@adminRunCatching null
            val updatedAt = (doc.get("updatedAt") as? com.google.firebase.Timestamp)?.toDate()?.toInstant()
            AdminVenueDailyStats(bookings, revenue, updatedAt)
        }

    companion object {
        private const val FUNCTION_MANAGE_USER = "admin-manage-user"
        private const val FUNCTION_REVOKE_OWNER = "admin-revoke-owner"
        private const val FUNCTION_MANAGE_VENUE = "admin-manage-venue"
    }
}
