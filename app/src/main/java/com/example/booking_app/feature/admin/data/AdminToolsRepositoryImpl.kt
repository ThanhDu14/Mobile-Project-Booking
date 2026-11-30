package com.example.booking_app.feature.admin.data

import com.example.booking_app.core.network.FunctionErrors
import com.example.booking_app.feature.admin.domain.model.AdminDistrict
import com.example.booking_app.feature.admin.domain.model.AdminCategoryKind
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.FieldValue
import com.example.booking_app.feature.admin.domain.model.AdminSystemStats
import com.example.booking_app.feature.admin.domain.model.AdminLiveStats
import com.example.booking_app.feature.admin.domain.model.AdminStatsRange
import kotlinx.coroutines.async
import com.example.booking_app.feature.admin.domain.model.AdminSystemVoucher
import com.example.booking_app.feature.admin.domain.model.BroadcastNotificationRequest
import com.example.booking_app.feature.admin.domain.repository.AdminToolsRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.functions.functions
import io.ktor.client.call.body
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.Serializable
import java.util.Locale
import javax.inject.Inject
import com.example.booking_app.core.di.ApplicationScope
import com.example.booking_app.core.session.AppRole
import com.example.booking_app.core.session.SessionManager
import com.example.booking_app.core.session.SessionReadCache
import kotlinx.coroutines.CoroutineScope
import javax.inject.Singleton

@Serializable
data class AdminBroadcastRequest(
    val title: String,
    val body: String,
    val requestId: String,
)

@Serializable
data class AdminBroadcastResponse(
    val success: Boolean = false,
    val count: Int = 0,
)

@Serializable
data class AdminManageVoucherRequest(
    val action: String,
    val code: String? = null,
    val type: String? = null,
    val value: Long? = null,
    val maxDiscount: Long? = null,
    val minOrderTotal: Long? = null,
    val validFrom: String? = null,
    val validTo: String? = null,
    val usageLimit: Long? = null,
    val perUserLimit: Long? = null,
    val isActive: Boolean? = null,
)

@Serializable
data class AdminManageVoucherResponse(
    val success: Boolean = false,
    val code: String? = null,
    val isActive: Boolean? = null,
)

@Singleton
class AdminToolsRepositoryImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val supabase: SupabaseClient,
    private val functionErrors: FunctionErrors,
    session: SessionManager,
    @ApplicationScope scope: CoroutineScope,
) : AdminToolsRepository {

    private val vouchers = SessionReadCache<Unit, List<AdminSystemVoucher>>(session, scope, AppRole.ADMIN)
    private val categories = SessionReadCache<AdminCategoryKind, List<AdminDistrict>>(session, scope, AppRole.ADMIN)

    override suspend fun getSystemStats(): Result<AdminSystemStats> = getSystemStats(java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).format(java.time.format.DateTimeFormatter.BASIC_ISO_DATE))

    override suspend fun getSystemStats(date: String): Result<AdminSystemStats> = adminRunCatching {
        require(Regex("[0-9]{8}").matches(date))
        val doc = firestore.collection("systemStats").document(date).get(Source.SERVER).await()
        if (!doc.exists()) {
            return@adminRunCatching AdminSystemStats(hasData = false)
        }
        AdminSystemStats(
            totalUsers = doc.getLong("totalUsers") ?: 0L,
            totalVenues = doc.getLong("totalVenues") ?: 0L,
            totalBookings = doc.getLong("totalBookings") ?: 0L,
            totalRevenue = doc.getLong("totalRevenue") ?: 0L,
            updatedAt = when (val value = doc.get("updatedAt")) {
                is com.google.firebase.Timestamp -> value.toDate().toInstant().toString()
                is String -> value
                else -> null
            },
            hasData = true,
            metrics = doc.data.orEmpty().filterValues { it is Number }.mapValues { (_, value) -> (value as Number).toLong() },
            source = "systemStats/${doc.id}",
            date = date,
        )
    }

    override suspend fun getLiveStats(range: AdminStatsRange): Result<AdminLiveStats> = adminRunCatching {
        val zone = java.time.ZoneId.of("Asia/Ho_Chi_Minh")
        val startInstant = java.time.LocalDate.now(zone).minusDays(range.days - 1).atStartOfDay(zone).toInstant()
        val start = com.google.firebase.Timestamp(java.util.Date.from(startInstant))
        val server = com.google.firebase.firestore.AggregateSource.SERVER
        val users = firestore.collection("users")
        val venues = firestore.collection("venues")
        kotlinx.coroutines.coroutineScope {
            fun count(query: com.google.firebase.firestore.Query) = async { query.count().get(server).await().count }
            val totalUsers = count(users)
            val newUsers = count(users.whereGreaterThanOrEqualTo("createdAt", start))
            val byStatus = listOf("ACTIVE", "SETUP", "HIDDEN", "LOCKED").associateWith { count(venues.whereEqualTo("status", it)) }
            val paid = com.google.firebase.firestore.AggregateField.sum("paidAmount")
            val refunded = com.google.firebase.firestore.AggregateField.sum("refundAmount")
            val bookings = async {
                firestore.collection("bookings").whereGreaterThanOrEqualTo("createdAt", start)
                    .aggregate(com.google.firebase.firestore.AggregateField.count(), paid, refunded).get(server).await()
            }
            val b = bookings.await()
            AdminLiveStats(
                range = range,
                totalUsers = totalUsers.await(),
                newUsers = newUsers.await(),
                bookings = b.count,
                collected = ((b.getLong(paid) ?: 0L) - (b.getLong(refunded) ?: 0L)).coerceAtLeast(0L),
                venuesActive = byStatus.getValue("ACTIVE").await(),
                venuesSetup = byStatus.getValue("SETUP").await(),
                venuesHidden = byStatus.getValue("HIDDEN").await(),
                venuesLocked = byStatus.getValue("LOCKED").await(),
                computedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    override suspend fun getSystemVouchers() = getSystemVouchers(refresh = false)

    override suspend fun getSystemVouchers(refresh: Boolean): Result<List<AdminSystemVoucher>> = adminRunCatching {
        vouchers.get(Unit, refresh) { fetchSystemVouchers() }
    }

    private suspend fun fetchSystemVouchers(): List<AdminSystemVoucher> {
        val snapshot = firestore.collection("systemVouchers").get(Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            val code = doc.id
            val type = doc.getString("type") ?: "PERCENTAGE"
            val value = doc.getLong("value") ?: 0L
            val maxDiscount = doc.getLong("maxDiscount") ?: 0L
            val minOrderTotal = doc.getLong("minOrderTotal") ?: 0L
            val validFrom = doc.readVoucherDate("validFrom")
            val validTo = doc.readVoucherDate("validTo")
            val usageLimit = doc.getLong("usageLimit") ?: 0L
            val perUserLimit = doc.getLong("perUserLimit") ?: 0L
            val usedCount = doc.getLong("usedCount") ?: 0L
            val isActive = doc.getBoolean("isActive") ?: true

            AdminSystemVoucher(
                code = code,
                type = type,
                value = value,
                maxDiscount = maxDiscount,
                minOrderTotal = minOrderTotal,
                validFrom = validFrom,
                validTo = validTo,
                usageLimit = usageLimit,
                perUserLimit = perUserLimit,
                usedCount = usedCount,
                isActive = isActive,
            )
        }.sortedByDescending { it.code }
    }

    override suspend fun createSystemVoucher(voucher: AdminSystemVoucher): Result<Unit> = persistVoucher(voucher, "CREATE")
    override suspend fun updateSystemVoucher(voucher: AdminSystemVoucher): Result<Unit> = persistVoucher(voucher, "UPDATE")

    private suspend fun persistVoucher(voucher: AdminSystemVoucher, action: String): Result<Unit> = adminRunCatching {
        val validationErr = voucher.validate()
        if (validationErr != null) {
            throw IllegalArgumentException(validationErr)
        }

        functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_MANAGE_VOUCHER,
                body = AdminManageVoucherRequest(
                    action = action,
                    code = voucher.code.trim().uppercase(Locale.ROOT),
                    type = voucher.type.trim().uppercase(Locale.ROOT).replace("PERCENTAGE", "PERCENT"),
                    value = voucher.value,
                    maxDiscount = voucher.maxDiscount,
                    minOrderTotal = voucher.minOrderTotal,
                    validFrom = voucher.validFrom,
                    validTo = voucher.validTo,
                    usageLimit = voucher.usageLimit,
                    perUserLimit = voucher.perUserLimit,
                    isActive = voucher.isActive,
                ),
            ).body<AdminManageVoucherResponse>()
        }
        vouchers.invalidate(Unit)
    }

    override suspend fun toggleVoucherActive(code: String, isActive: Boolean): Result<Unit> = adminRunCatching {
        functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_MANAGE_VOUCHER,
                body = AdminManageVoucherRequest(
                    action = "TOGGLE_ACTIVE",
                    code = code.trim().uppercase(Locale.ROOT),
                    isActive = isActive,
                ),
            ).body<AdminManageVoucherResponse>()
        }
        vouchers.invalidate(Unit)
    }

    override suspend fun getDistricts(): Result<List<AdminDistrict>> = getCategories(AdminCategoryKind.DISTRICTS)

    override suspend fun getCategories(kind: AdminCategoryKind) = getCategories(kind, refresh = false)

    override suspend fun getCategories(kind: AdminCategoryKind, refresh: Boolean): Result<List<AdminDistrict>> = adminRunCatching {
        categories.get(kind, refresh) { fetchCategories(kind) }
    }

    private suspend fun fetchCategories(kind: AdminCategoryKind): List<AdminDistrict> {
        val snapshot = firestore.collection(kind.collection).get(Source.SERVER).await()
        return snapshot.documents.mapNotNull { doc ->
            AdminDistrict(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                sortOrder = doc.getLong("sortOrder")?.toInt() ?: 0,
                isActive = doc.getBoolean("isActive") ?: true,
                kind = kind,
            )
        }.sortedBy { it.sortOrder }
    }

    override suspend fun saveDistrict(district: AdminDistrict): Result<Unit> = adminRunCatching {
        val id = district.id.trim()
        val name = district.name.trim()
        require(id.isNotEmpty() && '/' !in id) { "Mã danh mục không hợp lệ" }
        require(name.length in 1..100) { "Nhập tên danh mục từ 1 đến 100 ký tự." }
        val data = mapOf(
            "name" to name,
            "sortOrder" to district.sortOrder,
            "isActive" to district.isActive,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val reference = firestore.collection(district.kind.collection).document(id)
        firestore.runTransaction { transaction ->
            val snapshot = transaction.get(reference)
            val fields = if (snapshot.exists()) data else data + ("createdAt" to FieldValue.serverTimestamp())
            transaction.set(reference, fields, SetOptions.merge())
            Unit
        }.await()
        categories.invalidate(district.kind)
    }

    override suspend fun broadcastSystemNotification(request: BroadcastNotificationRequest): Result<Int> = adminRunCatching {
        val err = request.validate()
        if (err != null) throw IllegalArgumentException(err)

        val response = functionErrors.invokeWithAuthRetry {
            supabase.functions.invoke(
                FUNCTION_BROADCAST,
                body = AdminBroadcastRequest(
                    title = request.title.trim(),
                    body = request.body.trim(),
                    requestId = request.requestId,
                ),
            ).body<AdminBroadcastResponse>()
        }
        check(response.success && response.count >= 0) { "Chưa xác nhận được kết quả phát thông báo." }
        response.count
    }

    companion object {
        private const val FUNCTION_BROADCAST = "admin-broadcast-notification"
        private const val FUNCTION_MANAGE_VOUCHER = "admin-manage-voucher"
    }

    private fun DocumentSnapshot.readVoucherDate(field: String): String = when (val value = get(field)) {
        is Timestamp -> value.toDate().toInstant().toString()
        is String -> value
        else -> ""
    }
}
