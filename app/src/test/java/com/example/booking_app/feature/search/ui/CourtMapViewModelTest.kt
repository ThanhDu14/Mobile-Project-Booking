package com.example.booking_app.feature.search.ui

import androidx.lifecycle.SavedStateHandle
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.location.LocationProvider
import com.example.booking_app.core.session.FakeSessionManager
import com.example.booking_app.core.session.SessionState
import com.example.booking_app.core.testing.FakeClock
import com.example.booking_app.core.testing.MainDispatcherRule
import com.example.booking_app.feature.search.domain.CourtAiApi
import com.example.booking_app.feature.search.domain.CourtSearchCriteria
import com.example.booking_app.feature.search.domain.CourtSearchPage
import com.example.booking_app.feature.search.domain.CourtSearchRepository
import com.example.booking_app.feature.search.domain.CourtSearchSort
import com.example.booking_app.feature.search.domain.MemoryAiQueryHistory
import com.example.booking_app.feature.search.domain.map.CourtMap
import com.example.booking_app.feature.search.domain.map.MapViewport
import com.example.booking_app.feature.search.domain.model.HomeVenue
import com.example.booking_app.feature.search.domain.model.LatLng
import com.google.firebase.firestore.GeoPoint
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

/** Chế độ bản đồ trên màn tìm sân (spec 021 FR-001, FR-004, FR-005, FR-009 → FR-013). */
@OptIn(ExperimentalCoroutinesApi::class)
class CourtMapViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private class RecordingRepository : CourtSearchRepository {
        val searches = mutableListOf<Pair<CourtSearchCriteria, GeoPoint?>>()
        var venues: List<HomeVenue> = emptyList()
        override fun search(criteria: CourtSearchCriteria, origin: GeoPoint?) =
            flowOf(CourtSearchPage(venues, complete = true, capped = false)).also { searches += criteria to origin }
    }

    private val location = mockk<LocationProvider>()
    private val repo = RecordingRepository()
    private val viewport = MapViewport(10.83, 10.79, 106.67, 106.60, 14.0)

    private fun viewModel(): CourtSearchViewModel {
        val catalog = mockk<CatalogRepository>()
        coEvery { catalog.districts() } returns emptyList()
        coEvery { catalog.amenities() } returns emptyList()
        return CourtSearchViewModel(SavedStateHandle(), repo, mockk<CourtAiApi>(), catalog, location,
            FakeSessionManager(SessionState.SignedOut(null)),
            FakeClock { Instant.parse("2026-11-18T03:00:00Z").toEpochMilli() },
            MemoryAiQueryHistory(), FakeSearchHistory(), FakeVoiceInput())
    }

    @Test
    fun switchingModesKeepsTheFiltersAndTheViewport() = runTest {
        val vm = viewModel()
        runCurrent()
        vm.applyFilters("tan-phu", null, 40_000, emptySet(), null)
        vm.showMap(true)
        vm.mapMoved(viewport, byUser = false)
        vm.selectVenue("909")
        val searches = repo.searches.size

        vm.showMap(false)
        assertEquals("tan-phu", vm.state.value.criteria.districtId)
        assertEquals(40_000L, vm.state.value.criteria.priceMax)
        assertEquals("đổi chế độ không tìm lại", searches, repo.searches.size)
        // Về danh sách thì bỏ chọn; vùng xem giữ để mở lại bản đồ đúng chỗ (FR-009).
        assertNull(vm.map.value.selectedId)
        vm.showMap(true)
        assertEquals(viewport, vm.map.value.viewport)
    }

    @Test
    fun draggingMarksTheAreaAsMovedWithoutSearchingUntilFiltersChange() = runTest {
        val vm = viewModel()
        runCurrent()
        vm.showMap(true)
        vm.mapMoved(viewport, byUser = false)
        assertFalse(vm.map.value.moved)
        val searches = repo.searches.size

        vm.mapMoved(viewport.copy(zoom = 15.0), byUser = true)
        assertTrue(vm.map.value.moved)
        assertEquals("kéo/phóng không tự tải lại (FR-004)", searches, repo.searches.size)

        vm.price(null, 100_000)
        runCurrent()
        assertFalse(vm.map.value.moved)
    }

    @Test
    fun searchThisAreaDropsTheDistrictFilterWithANotice() = runTest {
        val vm = viewModel()
        runCurrent()
        vm.applyFilters("tan-phu", null, 40_000, emptySet(), null)
        vm.showMap(true)
        vm.mapMoved(viewport, byUser = true)

        vm.searchThisArea()
        runCurrent()
        assertNull(vm.state.value.criteria.districtId)
        assertEquals(40_000L, vm.state.value.criteria.priceMax)
        assertEquals(SearchNotice.MAP_DISTRICT_DROPPED, vm.state.value.notice)
        assertFalse(vm.map.value.moved)
        assertNull(repo.searches.last().first.districtId)

        // Không có lọc quận: kết quả đã đủ, chỉ ẩn nút.
        val searches = repo.searches.size
        vm.mapMoved(viewport, byUser = true)
        vm.searchThisArea()
        assertFalse(vm.map.value.moved)
        assertEquals(searches, repo.searches.size)
    }

    @Test
    fun myLocationAsksForPermissionOnlyWhenTapped() = runTest {
        every { location.hasPermission() } returns false
        val vm = viewModel()
        runCurrent()
        vm.showMap(true)
        vm.locateOnMap()
        assertEquals(CourtSearchEffect.RequestLocation(LocationReason.MAP), vm.effects.first())

        // Từ chối: báo không có vị trí, bản đồ giữ khu vực mặc định (FR-013).
        vm.locationResult(LocationReason.MAP, granted = false)
        assertEquals(SearchNotice.LOCATION_UNAVAILABLE, vm.state.value.notice)
        assertNull(vm.map.value.myLocation)
        assertNull(vm.map.value.focus)
    }

    @Test
    fun myLocationCentersTheMapAndComputesDistancesOnTheDevice() = runTest {
        every { location.hasPermission() } returns true
        val here = GeoPoint(10.8128, 106.6283)
        coEvery { location.current() } returns here
        val vm = viewModel()
        runCurrent()
        vm.showMap(true)

        vm.locateOnMap()
        runCurrent()
        assertEquals(LatLng(10.8128, 106.6283), vm.map.value.myLocation)
        val focus = vm.map.value.focus!!
        assertEquals(CourtMap.FOCUS_ZOOM, focus.zoom, 0.0)
        // Tìm lại với vị trí để thẻ có khoảng cách; vị trí không nằm trong tiêu chí/lịch sử (FR-015).
        assertEquals(here, repo.searches.last().second)
        assertEquals(CourtSearchCriteria(), repo.searches.last().first)
        // "Sân gần bạn" dùng luôn vị trí này (trước đây vẫn mời "Bật vị trí" sau khi đã cấp quyền trên bản đồ).
        assertEquals(NearbyStatus.READY, vm.state.value.nearbyStatus)
        assertEquals(LatLng(10.8128, 106.6283), vm.state.value.nearbyLocation)

        // Bấm lại: lệnh mới để bản đồ quay về vị trí dù người dùng đã kéo đi.
        val searches = repo.searches.size
        coEvery { location.current() } returns GeoPoint(10.81285, 106.62835) // lệch khoảng 7 m
        vm.locateOnMap()
        runCurrent()
        assertTrue(vm.map.value.focus!!.id > focus.id)
        // Lệch vài mét thì không tìm lại cả danh sách (trước đây mỗi lần bấm đều tải lại).
        assertEquals(searches, repo.searches.size)

        coEvery { location.current() } returns GeoPoint(10.8228, 106.6283) // đi khoảng 1,1 km
        vm.locateOnMap()
        runCurrent()
        assertEquals(searches + 1, repo.searches.size)
        assertEquals(GeoPoint(10.8228, 106.6283), repo.searches.last().second)
    }

    @Test
    fun tappingAMarkerAnchorsTheCardsAndSwipingMovesTheHighlight() = runTest {
        val vm = viewModel()
        runCurrent()
        vm.showMap(true)

        vm.selectVenue("909")
        assertEquals("909", vm.map.value.selectedId)
        assertEquals("909", vm.map.value.cardAnchorId)

        // Vuốt sang thẻ kế bên: thứ tự thẻ giữ theo sân đã chạm (FR-008).
        vm.selectVenue("k3", fromCard = true)
        assertEquals("k3", vm.map.value.selectedId)
        assertEquals("909", vm.map.value.cardAnchorId)

        // Chạm vùng trống: ẩn thẻ, bỏ nổi bật (FR-010).
        vm.selectVenue(null)
        assertNull(vm.map.value.selectedId)
        assertNull(vm.map.value.cardAnchorId)
    }

    @Test
    fun nearbyNeverPromptsOnItsOwnAndUsesAnExistingPermission() = runTest {
        every { location.hasPermission() } returns false
        val vm = viewModel()
        runCurrent()
        vm.startNearby()
        assertEquals(NearbyStatus.NEED_LOCATION, vm.state.value.nearbyStatus)

        // Bấm "Bật vị trí": lúc này mới xin quyền (FR-012).
        vm.enableNearby()
        assertEquals(CourtSearchEffect.RequestLocation(LocationReason.NEARBY), vm.effects.first())

        // Quyền đã có từ trước: lấy vị trí ngay khi màn hình hiện.
        every { location.hasPermission() } returns true
        coEvery { location.current() } returns GeoPoint(10.8128, 106.6283)
        val granted = viewModel()
        runCurrent()
        granted.startNearby()
        runCurrent()
        assertEquals(NearbyStatus.READY, granted.state.value.nearbyStatus)
        assertEquals(LatLng(10.8128, 106.6283), granted.state.value.nearbyLocation)
        assertEquals(LatLng(10.8128, 106.6283), granted.map.value.myLocation)
        // Vị trí không đi vào tiêu chí tìm kiếm (FR-015).
        assertEquals(CourtSearchCriteria(), granted.state.value.criteria)
    }

    @Test
    fun nearbyReportsAMissingPositionAndOpensTheMapAroundTheUser() = runTest {
        every { location.hasPermission() } returns true
        coEvery { location.current() } returns null
        val vm = viewModel()
        runCurrent()
        vm.startNearby()
        runCurrent()
        assertEquals(NearbyStatus.UNAVAILABLE, vm.state.value.nearbyStatus)
        vm.openNearbyMap(13.5)
        assertFalse("chưa có vị trí thì không mở bản đồ", vm.map.value.visible)

        coEvery { location.current() } returns GeoPoint(10.8128, 106.6283)
        vm.enableNearby()
        runCurrent()
        vm.openNearbyMap(13.5)
        assertTrue(vm.map.value.visible)
        assertEquals(LatLng(10.8128, 106.6283), vm.map.value.focus!!.center)
        assertEquals(13.5, vm.map.value.focus!!.zoom, 0.0)
    }

    @Test
    fun onTabletsTappingAListCardSelectsTheVenueAndMovesTheMapToIt() = runTest {
        val k3 = LatLng(10.8020, 106.6530)
        repo.venues = listOf(HomeVenue("k3", "K3", null, null, 50_000, 0.0, 0, position = k3))
        val vm = viewModel()
        runCurrent()
        vm.showMap(true)
        vm.mapMoved(viewport.copy(zoom = 12.0), byUser = false)

        vm.selectFromList("k3")
        val map = vm.map.value
        assertEquals("k3", map.selectedId)
        assertEquals("k3", map.cardAnchorId)
        assertEquals(k3, map.focus?.center)
        // Đang xem rộng thì phóng tới mức 14; đã gần hơn thì giữ mức đang xem.
        assertEquals(14.0, map.focus!!.zoom, 0.0)
        vm.mapMoved(viewport.copy(zoom = 16.0), byUser = true)
        vm.selectFromList("k3")
        assertEquals(16.0, vm.map.value.focus!!.zoom, 0.0)
        assertTrue(vm.map.value.focus!!.id > map.focus!!.id)
    }

    @Test fun lateFixCannotRestoreNearbyAfterPermissionIsRevokedAndGrantedAgain() = runTest {
        val old = CompletableDeferred<GeoPoint>()
        every { location.hasPermission() } returns true
        coEvery { location.current() } coAnswers { old.await() }
        val vm = viewModel()
        vm.startNearby()
        runCurrent()
        assertEquals(NearbyStatus.LOCATING, vm.state.value.nearbyStatus)
        every { location.hasPermission() } returns false
        vm.refreshLocationPermission()
        assertEquals(NearbyStatus.NEED_LOCATION, vm.state.value.nearbyStatus)

        every { location.hasPermission() } returns true
        coEvery { location.current() } returns GeoPoint(10.799, 106.648)
        vm.refreshLocationPermission()
        runCurrent()
        old.complete(GeoPoint(10.77, 106.7))
        runCurrent()
        assertEquals(LatLng(10.799, 106.648), vm.state.value.nearbyLocation)
        assertEquals(vm.state.value.nearbyLocation, vm.map.value.myLocation)
    }

    @Test fun revokedPermissionRejectsMapAndSortCallbacksBeforeResume() = runTest {
        val fix = CompletableDeferred<GeoPoint>()
        every { location.hasPermission() } returns true
        coEvery { location.current() } coAnswers { fix.await() }
        val vm = viewModel()
        vm.locateOnMap()
        vm.sort(CourtSearchSort.NEAREST)
        runCurrent()
        val count = repo.searches.size
        every { location.hasPermission() } returns false
        fix.complete(GeoPoint(10.799, 106.648))
        runCurrent()
        assertEquals(count, repo.searches.size)
        assertEquals(CourtSearchSort.RATING, vm.state.value.criteria.sort)
        assertNull(vm.map.value.focus)
        assertNull(vm.map.value.myLocation)
        assertNull(vm.state.value.nearbyLocation)
    }

    @Test fun securityExceptionDuringLocationLookupDoesNotCrashOrStartSearch() = runTest {
        every { location.hasPermission() } returns true
        coEvery { location.current() } throws SecurityException("Permission changed")
        val vm = viewModel()
        runCurrent()
        val count = repo.searches.size
        vm.startNearby()
        vm.locateOnMap()
        runCurrent()
        assertEquals(count, repo.searches.size)
        assertEquals(NearbyStatus.UNAVAILABLE, vm.state.value.nearbyStatus)
        assertEquals(SearchNotice.LOCATION_UNAVAILABLE, vm.state.value.notice)
        assertNull(vm.map.value.myLocation)
    }

    @Test fun revokedPermissionClearsTheLocationOnResume() = runTest {
        every { location.hasPermission() } returns true
        coEvery { location.current() } returns GeoPoint(10.81, 106.62)
        val vm = viewModel()
        vm.startNearby()
        runCurrent()
        assertEquals(NearbyStatus.READY, vm.state.value.nearbyStatus)
        every { location.hasPermission() } returns false
        vm.refreshLocationPermission()
        assertNull(vm.state.value.nearbyLocation)
        assertNull(vm.map.value.myLocation)
        assertEquals(NearbyStatus.NEED_LOCATION, vm.state.value.nearbyStatus)
    }

    @Test
    fun swipingMovesCameraButKeepsInitialRegionAndDoesNotReadAgain() = runTest {
        val next = LatLng(10.802, 106.653)
        repo.venues = listOf(HomeVenue("k3", "K3", null, null, 50_000, 0.0, 0, position = next))
        val vm = viewModel()
        runCurrent()
        val reads = repo.searches.size
        vm.showMap(true)
        vm.mapMoved(viewport, byUser = false)
        vm.selectVenue("909")
        vm.selectVenue("k3", fromCard = true)
        assertEquals(next, vm.map.value.focus?.center)
        assertEquals(viewport.zoom, vm.map.value.focus!!.zoom, 0.0)
        vm.mapMoved(viewport.copy(north = 10.84), byUser = false)
        assertEquals(viewport, vm.map.value.cardViewport)
        assertEquals("909", vm.map.value.cardAnchorId)
        assertFalse(vm.map.value.moved)
        vm.selectVenue(null)
        assertNull(vm.map.value.cardViewport)
        assertEquals(reads, repo.searches.size)
    }

    @Test
    fun wideRegionKeepsDistrictAndDoesNotLoadUntilZoomedIn() = runTest {
        val vm = viewModel()
        runCurrent()
        vm.district("q12")
        runCurrent()
        val reads = repo.searches.size
        vm.showMap(true)
        vm.mapMoved(MapViewport(11.0, 10.7, 106.9, 106.4, 10.0), byUser = true)
        vm.searchThisArea()
        runCurrent()
        assertEquals(SearchNotice.MAP_TOO_WIDE, vm.state.value.notice)
        assertEquals(reads, repo.searches.size)
        assertEquals("q12", vm.state.value.criteria.districtId)
        vm.mapMoved(viewport, byUser = true)
        assertNull(vm.state.value.notice)
        vm.searchThisArea()
        runCurrent()
        assertNull(vm.state.value.criteria.districtId)
        assertEquals(reads + 1, repo.searches.size)
    }

    @Test
    fun restoredMapKeepsCameraAndMarkerWithoutRestoringLocationOrRequerying() = runTest {
        val vm = viewModel()
        vm.restoreMap(viewport, "k3")
        runCurrent()
        assertTrue(vm.map.value.visible)
        assertEquals(viewport, vm.map.value.viewport)
        assertEquals("k3", vm.map.value.selectedId)
        assertEquals("k3", vm.map.value.cardAnchorId)
        assertNull(vm.map.value.myLocation)
        assertNull(vm.state.value.nearbyLocation)
        assertEquals(1, repo.searches.size)
        vm.mapMoved(viewport.copy(zoom = 17.0), byUser = true)
        vm.restoreMap(viewport, "909")
        assertEquals(17.0, vm.map.value.viewport!!.zoom, 0.0)
        assertEquals("k3", vm.map.value.selectedId)
        vm.district("q12")
        assertNull(vm.map.value.selectedId)
    }
}
