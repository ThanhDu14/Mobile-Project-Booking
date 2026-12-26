package com.example.booking_app.core.model

import kotlinx.coroutines.flow.Flow

/**
 * Cổng tới tính năng yêu thích của 070 (contracts/navigation.md §3). 020 và 030 chỉ phụ thuộc interface này để test
 * ViewModel bằng bản giả; dùng chung repository của 070.
 */
interface FavoriteGateway {

    /** Chỉ gọi khi đã đăng nhập. */
    fun observeIsFavorite(venueId: String): Flow<Boolean>

    suspend fun setFavorite(venue: VenueSummary, favorite: Boolean): Result<Unit>
}
