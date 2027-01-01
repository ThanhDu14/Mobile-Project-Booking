package com.example.booking_app.feature.booking.ui

import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.booking_app.R
import com.example.booking_app.core.assistant.AssistantDockAnchor
import com.example.booking_app.core.model.VenueSummary
import com.example.booking_app.databinding.FragmentBookingSlotGridBinding
import com.example.booking_app.databinding.ItemCourtColumnHeaderBinding
import com.example.booking_app.feature.booking.domain.model.Court
import com.example.booking_app.feature.booking.ui.adapter.DateItem
import com.example.booking_app.feature.booking.ui.adapter.DateSelectorAdapter
import com.example.booking_app.feature.booking.ui.adapter.SlotMatrixRowAdapter
import com.example.booking_app.feature.review.ui.favorite.FavoriteToggleEvent
import com.example.booking_app.feature.review.ui.favorite.FavoriteToggleViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

@AndroidEntryPoint
class BookingSlotGridFragment : Fragment(), AssistantDockAnchor {

    private var _binding: FragmentBookingSlotGridBinding? = null
    private val binding get() = _binding!!

    override val assistantDockAnchor: View? get() = _binding?.bottomSummary?.root

    private val viewModel: BookingSlotGridViewModel by viewModels()

    internal fun holdInProgress() = viewModel.holdInProgress()

    // Trái tim yêu thích của spec 070 (C)
    private val favoriteViewModel: FavoriteToggleViewModel by viewModels()

    private val priceFormat = DecimalFormat("#,###")
    private val zoneVietnam = ZoneId.of("Asia/Ho_Chi_Minh")

    private lateinit var dateAdapter: DateSelectorAdapter
    private lateinit var matrixAdapter: SlotMatrixRowAdapter
    private var renderedCourts: List<Court> = emptyList()

    // Bề ngang lưới đổi (lần vẽ đầu, xoay màn hình) thì tính lại độ rộng cột sân con
    private val matrixWidthListener = View.OnLayoutChangeListener { v, left, _, right, _, oldLeft, _, oldRight, _ ->
        if (right - left != oldRight - oldLeft) v.post { applyColumnWidths() }
    }

    companion object {
        private var globalCachedView: View? = null
        private var globalBinding: FragmentBookingSlotGridBinding? = null
        private var cachedVenueId: String? = null
        private var isViewInitialized = false

        fun prewarm(context: android.content.Context, venueId: String) {
            if (globalCachedView != null && cachedVenueId == venueId) return
            try {
                val inflater = LayoutInflater.from(context)
                val binding = FragmentBookingSlotGridBinding.inflate(inflater, null, false)
                globalBinding = binding
                globalCachedView = binding.root
                cachedVenueId = venueId
            } catch (_: Exception) {
                // Prewarm thất bại không ảnh hưởng luồng chính
            }
        }

        fun clearViewCache() {
            (globalCachedView?.parent as? ViewGroup)?.removeView(globalCachedView)
            globalCachedView = null
            globalBinding = null
            cachedVenueId = null
            isViewInitialized = false
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // Two grids may share a venue but must never share a view or its listeners on the back stack.
        if (arguments?.getString("assistantActionId") != null) {
            val fresh = FragmentBookingSlotGridBinding.inflate(inflater, container, false)
            _binding = fresh
            return fresh.root
        }
        val currentVenueId = arguments?.getString("venueId") ?: ""
        if (cachedVenueId != null && cachedVenueId != currentVenueId) {
            clearViewCache()
        }

        val existing = globalCachedView
        if (existing != null) {
            (existing.parent as? ViewGroup)?.removeView(existing)
            _binding = globalBinding
            return existing
        }

        val binding = FragmentBookingSlotGridBinding.inflate(inflater, container, false)
        _binding = binding
        globalBinding = binding
        globalCachedView = binding.root
        cachedVenueId = currentVenueId
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val existingMatrixAdapter = binding.rvSlotMatrixRows.adapter as? SlotMatrixRowAdapter
        val existingDateAdapter = binding.rvDateSelector.adapter as? DateSelectorAdapter

        if (existingMatrixAdapter == null || existingDateAdapter == null || !isViewInitialized) {
            renderedCourts = emptyList()
            setupRecyclerViews()
            isViewInitialized = true
        } else {
            matrixAdapter = existingMatrixAdapter
            dateAdapter = existingDateAdapter
            matrixAdapter.setOnSlotClickListener { clickedSlot ->
                viewModel.onSlotClicked(clickedSlot, online())
            }
            dateAdapter.setOnDateClickListener { selectedDate ->
                if (viewModel.hasSelectedSlots()) {
                    showChangeDateDialog(selectedDate)
                } else {
                    viewModel.selectDate(selectedDate)
                }
            }
        }

        binding.scrollViewMatrix.addOnLayoutChangeListener(matrixWidthListener)
        setupStickyCourtHeaders()

        setupListeners()
        observeUiState()
        observeUiEffects()
        observeFavorite()
    }

    override fun onResume() {
        super.onResume()
        // Q10: Kiểm tra và khôi phục lựa chọn nếu người dùng vừa quay lại sau khi đăng nhập
        if (findNavController().currentBackStackEntry?.savedStateHandle?.remove<Boolean>("holdReleased") == true) {
            viewModel.onHoldReleased()
        }
        viewModel.checkAndRestorePendingSelection()
        viewModel.startPeriodicExpiryCheck()
    }

    override fun onPause() {
        super.onPause()
        viewModel.stopPeriodicExpiryCheck()
    }

    private fun setupRecyclerViews() {
        // 1. Adapter chọn ngày (Dải ngày cuộn ngang)
        dateAdapter = DateSelectorAdapter { selectedDate ->
            if (viewModel.hasSelectedSlots()) {
                showChangeDateDialog(selectedDate)
            } else {
                viewModel.selectDate(selectedDate)
            }
        }
        binding.rvDateSelector.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
            adapter = dateAdapter
            itemAnimator = null
        }

        // 2. Adapter lưới ma trận (Q3: Danh sách các hàng giờ 30 phút)
        matrixAdapter = SlotMatrixRowAdapter { clickedSlot ->
            viewModel.onSlotClicked(clickedSlot, online())
        }
        binding.rvSlotMatrixRows.apply {
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
            adapter = matrixAdapter
            itemAnimator = null
        }
    }

    private fun online(): Boolean {
        val manager = requireContext().getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.btnEmptyRetry.setOnClickListener {
            viewModel.loadInitialData()
        }

        binding.bottomSummary.btnProceed.setOnClickListener {
            viewModel.onProceedClicked(online())
        }

        // Q13: Nút điều hướng sang Feature 041 "Đặt cố định theo tuần"
        binding.btnRecurringBooking.isEnabled = viewModel.venueId.isNotEmpty()
        binding.btnRecurringBooking.setOnClickListener {
            val nav = findNavController()
            // Bấm đúp: lần thứ hai đã rời lưới, action không còn hợp lệ.
            if (nav.currentDestination?.id == R.id.bookingSlotGridFragment &&
                viewModel.venueId.isNotBlank() && !viewModel.uiState.value.isHolding
            ) {
                nav.navigate(
                    R.id.action_bookingSlotGrid_to_recurringBooking,
                    bundleOf("venueId" to viewModel.venueId)
                )
            }
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderUi(state)
                }
            }
        }
    }

    private var proposalDialog: android.app.Dialog? = null

    private fun focusRequestedWindow(state: BookingSlotUiState) {
        val rootView = view ?: return
        if (viewModel.uiState.value.selectedDate != state.selectedDate) return
        if (arguments?.getString("assistantActionId") != null && !state.availabilityReceived) return
        val start = viewModel.requestedStartFor(state.selectedDate) ?: return
        val row = matrixAdapter.currentList.indexOfFirst { it.timeRaw == start }
        if (row < 0 || rootView !== binding.root) return
        binding.rvSlotMatrixRows.scrollToPosition(row)
        val day = state.dates.indexOf(state.selectedDate)
        if (day >= 0) binding.rvDateSelector.scrollToPosition(day)
        viewModel.markRequestedWindowShown()
        val proposal = viewModel.currentProposal() ?: run {
            if (arguments?.getString("assistantActionId") != null)
                Toast.makeText(rootView.context, R.string.assistant_grid_stale, Toast.LENGTH_LONG).show()
            return
        }
        val column = state.courts.indexOfFirst { it.id == proposal.slots.first().courtId }
        val header = binding.layoutCourtHeaders.getChildAt(column)
        header?.post {
            if (view === rootView) binding.scrollViewMatrix.scrollTo(header.left, 0)
        }
        val message = if (proposal.priceChanged) R.string.assistant_grid_price_changed else R.string.assistant_grid_review
        val amount = com.example.booking_app.feature.assistant.domain.AssistantDisplay.money(proposal.total)
        proposalDialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (proposal.replaces.isEmpty()) R.string.assistant_grid_title else R.string.assistant_grid_replace)
            .setOnCancelListener { viewModel.dismissProposal() }
            .setMessage(getString(message, proposal.courtName, state.selectedDate.toString(),
                proposal.slots.first().startTime.chunked(2).joinToString(":"),
                proposal.slots.last().endTime.chunked(2).joinToString(":"), amount))
            .setNegativeButton(android.R.string.cancel) { _, _ -> viewModel.dismissProposal() }
            .setPositiveButton(R.string.assistant_grid_select) { _, _ ->
                if (view === rootView && !viewModel.confirmProposal(proposal)) {
                    Toast.makeText(rootView.context, R.string.assistant_grid_stale, Toast.LENGTH_LONG).show()
                }
            }.show()
    }

    private fun renderUi(state: BookingSlotUiState) {
        // 1. Header (Q7: "Chọn khung giờ" + tên cơ sở + quận từ dữ liệu thật)
        binding.tvHeaderTitle.setText(R.string.booking_title)
        val venueName = state.venueName.ifEmpty { "Cơ sở ${state.venueId}" }
        val locationPart = if (state.districtName.isNotEmpty()) {
            // Tên đã đầy đủ ("Quận 12", "Tân Bình", "TP. Thủ Đức"): thêm "Quận " từng thành "Quận Quận 12"
            state.districtName
        } else if (state.operatingHours.isNotEmpty()) {
            state.operatingHours
        } else {
            "TP. Hồ Chí Minh"
        }
        binding.tvVenueInfo.text = "$venueName · $locationPart"
        if (state.venueName.isNotEmpty()) {
            favoriteViewModel.bind(VenueSummary(state.venueId, state.venueName, state.photoUrl, state.venueAddress))
            binding.btnFavorite.isVisible = true
        }

        // 2. Loading indicator
        binding.loadingIndicator.isVisible = state.isLoading

        // 3. Dải chọn ngày (Hôm nay, Mai, T2..CN + chấm hôm nay)
        val today = LocalDate.now(zoneVietnam)
        val dateItems = state.dates.map { date ->
            DateItem(
                date = date,
                isSelected = date == state.selectedDate,
                isToday = date == today
            )
        }
        dateAdapter.submitList(dateItems)

        // 4. Cập nhật Banner Giờ Cao Điểm (Q5, 1c)
        if (!state.peakHourBannerText.isNullOrEmpty()) {
            binding.layoutPeakHourBanner.isVisible = true
            binding.tvPeakHourBannerText.text = androidx.core.text.HtmlCompat.fromHtml(
                state.peakHourBannerText,
                androidx.core.text.HtmlCompat.FROM_HTML_MODE_LEGACY
            )
        } else {
            binding.layoutPeakHourBanner.isVisible = false
        }

        // 5. Banner Kín Sân
        binding.layoutFullyBookedBanner.isVisible = state.isFullyBooked
        binding.btnNextAvailableDate.isEnabled = state.selectedDate != state.dates.lastOrNull()
        binding.btnNextAvailableDate.setOnClickListener {
            viewModel.selectDate(state.selectedDate.plusDays(1))
        }

        // 6. Header các cột sân con (Ma trận lưới Q3)
        if (state.courts.isNotEmpty() && (state.courts != renderedCourts || binding.layoutCourtHeaders.childCount == 0)) {
            renderedCourts = state.courts
            matrixAdapter.setCourtNames(state.courts.associate { it.id to it.name })
            renderCourtHeaders(state.courts)
            applyColumnWidths()
        }

        // 7. Lưới slot ma trận - Progressive chunked render trên cold start để tránh freeze
        if (binding.rvSlotMatrixRows.childCount == 0 && state.matrixRows.size > 12) {
            matrixAdapter.submitList(state.matrixRows.take(12)) {
                binding.rvSlotMatrixRows.post {
                    matrixAdapter.submitList(state.matrixRows) { focusRequestedWindow(state) }
                }
            }
        } else {
            matrixAdapter.submitList(state.matrixRows) { focusRequestedWindow(state) }
        }

        // 8. Trạng thái rỗng / Đóng cửa
        val showEmpty = state.isClosed || (state.courts.isEmpty() && !state.isLoading)
        binding.layoutEmptyState.isVisible = showEmpty
        binding.scrollViewMatrix.isVisible = !showEmpty
        updateStickyCourtHeaders()
        if (state.isClosed) {
            binding.tvEmptyTitle.setText(R.string.booking_venue_closed_title)
            binding.tvEmptyMessage.text = state.errorMessage ?: getString(R.string.booking_venue_closed_message)
        } else if (state.courts.isEmpty() && !state.isLoading) {
            binding.tvEmptyTitle.setText(R.string.booking_no_courts_title)
            binding.tvEmptyMessage.setText(R.string.booking_no_courts_message)
        }

        // 9. Thanh tóm tắt đáy màn hình (Bottom Summary)
        if (state.selectedSlotsCount > 0) {
            if (state.selectionDetailSummary.isNotEmpty()) {
                binding.bottomSummary.tvSelectedSummary.text = getString(
                    R.string.booking_summary_detail, state.selectedSlotsCount, state.selectionDetailSummary
                )
            } else {
                val totalHours = state.selectedSlotsCount * 0.5
                val hoursString = if (totalHours % 1.0 == 0.0) {
                    "${totalHours.toInt()} giờ chơi"
                } else {
                    "$totalHours giờ chơi"
                }
                binding.bottomSummary.tvSelectedSummary.text = getString(
                    R.string.booking_summary_selected_count,
                    state.selectedSlotsCount,
                    hoursString
                )
            }
        } else {
            binding.bottomSummary.tvSelectedSummary.setText(R.string.booking_summary_placeholder)
        }

        binding.bottomSummary.tvTotalPrice.text = "${priceFormat.format(state.totalPrice)} đ"
        binding.bottomSummary.tvDepositAmount.text = "• Cọc 30%: ${priceFormat.format(state.depositAmount)} đ"

        // Nút "Giữ chỗ" (Q6, Q2: chỉ kích hoạt khi đủ >= 2 slot hợp lệ)
        binding.btnRecurringBooking.isEnabled = !state.isHolding && viewModel.venueId.isNotBlank()
        binding.bottomSummary.btnProceed.isEnabled = state.canProceed && !state.isHolding
        binding.bottomSummary.btnProceed.isVisible = !state.isHolding
        binding.bottomSummary.progressProceed.isVisible = state.isHolding
    }

    private fun renderCourtHeaders(courts: List<Court>) {
        val inflater = LayoutInflater.from(requireContext())
        // Hàng trong lưới và bản ghim trên cùng (hiện khi cuộn xuống) dùng cùng nội dung
        for (container in listOf(binding.layoutCourtHeaders, binding.layoutStickyCourtHeaders)) {
            container.removeAllViews()
            for (court in courts) {
                val headerBinding = ItemCourtColumnHeaderBinding.inflate(inflater, container, false)
                headerBinding.tvCourtName.text = court.name
                headerBinding.tvCourtSurface.text = court.surfaceType
                container.addView(headerBinding.root)
            }
        }
    }

    /** Cuộn ngang lưới và hàng tên sân ghim luôn đi cùng nhau; cuộn dọc thì quyết định có ghim hay không. */
    private fun setupStickyCourtHeaders() {
        val b = binding
        b.scrollViewMatrix.setOnScrollChangeListener { _, scrollX, _, _, _ ->
            _binding?.scrollStickyHeaders?.scrollTo(scrollX, 0)
        }
        b.scrollStickyHeaders.setOnScrollChangeListener { _, scrollX, _, _, _ ->
            _binding?.scrollViewMatrix?.scrollTo(scrollX, 0)
        }
        b.scrollViewContent.setOnScrollChangeListener(
            NestedScrollView.OnScrollChangeListener { _, _, _, _, _ -> updateStickyCourtHeaders() }
        )
    }

    /** Ghim hàng tên sân khi hàng gốc đã cuộn khuất phía trên mà lưới vẫn còn trên màn hình. */
    private fun updateStickyCourtHeaders() {
        val b = _binding ?: return
        val headers = b.layoutCourtHeaders
        val show = b.scrollViewMatrix.isVisible && headers.childCount > 0 && run {
            val location = IntArray(2)
            b.scrollViewContent.getLocationInWindow(location)
            val viewportTop = location[1]
            headers.getLocationInWindow(location)
            val headersTop = location[1]
            b.scrollViewMatrix.getLocationInWindow(location)
            val matrixBottom = location[1] + b.scrollViewMatrix.height
            headersTop < viewportTop && matrixBottom - headers.height > viewportTop
        }
        val sticky = b.scrollStickyHeaders
        if (sticky.isVisible != show) {
            sticky.isVisible = show
            if (show) sticky.post { _binding?.let { it.scrollStickyHeaders.scrollTo(it.scrollViewMatrix.scrollX, 0) } }
        }
    }

    /** Ít sân thì các cột chia đều bề ngang màn hình, nhiều sân thì giữ 80dp và cuộn ngang. */
    private fun applyColumnWidths() {
        val b = _binding ?: return
        val courtCount = b.layoutCourtHeaders.childCount
        val scroll = b.scrollViewMatrix
        val available = scroll.width - scroll.paddingLeft - scroll.paddingRight
        if (courtCount == 0 || available <= 0) return

        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val width = SlotMatrixColumns.cellWidthPx(
            available,
            courtCount,
            resources.displayMetrics.density,
            maxCellDp = if (landscape) SlotMatrixColumns.LANDSCAPE_MAX_CELL_DP else null,
        )
        for (container in listOf(b.layoutCourtHeaders, b.layoutStickyCourtHeaders)) {
            for (i in 0 until container.childCount) {
                val header = container.getChildAt(i)
                val params = header.layoutParams
                if (params.width != width) {
                    params.width = width
                    header.layoutParams = params
                }
            }
        }
        // Cả lưới vừa màn hình (ô bị giới hạn 160dp khi xoay ngang) thì căn giữa; rộng hơn thì canh trái để cuộn
        val margins = 2 * (SlotMatrixColumns.CELL_MARGIN_DP * resources.displayMetrics.density).roundToInt()
        val gravity = if (courtCount * (width + margins) < available) Gravity.CENTER_HORIZONTAL else Gravity.START
        for (content in listOf(b.layoutMatrixContent, b.layoutStickyCourtHeaders)) {
            val params = content.layoutParams as FrameLayout.LayoutParams
            if (params.gravity != gravity) {
                params.gravity = gravity
                content.layoutParams = params
            }
        }
        matrixAdapter.setCellWidth(width)
    }

    private fun observeUiEffects() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEffect.collect { effect ->
                    when (effect) {
                        is BookingSlotUiEffect.ShowConflictWarning -> {
                            Snackbar.make(binding.root, effect.message, Snackbar.LENGTH_LONG)
                                .setAction(R.string.booking_refresh_action) {
                                    viewModel.loadInitialData()
                                }
                                .show()
                        }

                        is BookingSlotUiEffect.RetryHold -> {
                            Snackbar.make(binding.root, R.string.booking_hold_network_error, Snackbar.LENGTH_INDEFINITE)
                                .setAnchorView(binding.bottomSummary.root)
                                .setAction(R.string.booking_retry) { viewModel.retryHold(effect.requestId, online()) }
                                .show()
                        }

                        is BookingSlotUiEffect.ShowErrorSnackbar -> {
                            Snackbar.make(binding.root, effect.message, Snackbar.LENGTH_SHORT)
                                .setAnchorView(binding.bottomSummary.root)
                                .show()
                        }

                        is BookingSlotUiEffect.ShowToast -> {
                            Toast.makeText(requireContext(), effect.message, Toast.LENGTH_SHORT).show()
                        }

                        is BookingSlotUiEffect.NavigateToLogin -> {
                            Snackbar.make(binding.root, R.string.booking_login_required, Snackbar.LENGTH_LONG)
                                .setAction("Đăng nhập") {
                                    try {
                                        findNavController().navigate(android.net.Uri.parse("smashnow://auth/login"))
                                    } catch (e: Exception) {
                                        Snackbar.make(binding.root, "Đang mở màn hình đăng nhập...", Snackbar.LENGTH_SHORT).show()
                                    }
                                }
                                .show()
                        }

                        is BookingSlotUiEffect.NavigateToBookingSummary -> {
                            // Q4: Điều hướng sang BookingConfirmFragment thuộc 040
                            val bundle = Bundle().apply {
                                putParcelable("args", effect.args)
                            }
                            findNavController().navigate(
                                R.id.action_bookingSlotGrid_to_bookingConfirm,
                                bundle
                            )
                        }

                        is BookingSlotUiEffect.ShowGapResolutionDialog -> {
                            val builder = com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                                .setTitle("Khoảng trống không hợp lệ")
                                .setMessage("${effect.courtName} đang trống lẻ 1 khung ${effect.gapInfo.formattedRange()} giữa 2 khối đã chọn. Khung này không thể bán cho người khác.")
                                .setNegativeButton("Quay lại tự sửa", null)

                            if (effect.canAddSlot && effect.gapSlotToAdd != null) {
                                builder.setPositiveButton("Thêm ${effect.gapInfo.formattedRange()} để nối liền") { _, _ ->
                                    viewModel.onAddGapSlot(effect.gapSlotToAdd)
                                }
                            }
                            if (effect.trailingBlockSlotsToRemove.isNotEmpty()) {
                                builder.setNeutralButton("Bỏ khối ${effect.trailingBlockRange}") { _, _ ->
                                    viewModel.onRemoveTrailingBlock(effect.trailingBlockSlotsToRemove)
                                }
                            }
                            builder.show()
                        }
                    }
                }
            }
        }
    }

    private fun showChangeDateDialog(newDate: LocalDate) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.booking_change_date_dialog_title)
            .setMessage(R.string.booking_change_date_dialog_message)
            .setPositiveButton(R.string.booking_dialog_confirm) { _, _ ->
                viewModel.selectDate(newDate)
            }
            .setNegativeButton(R.string.booking_dialog_cancel, null)
            .show()
    }

    /** Trái tim yêu thích (spec 070 US3): đổi ngay khi bấm, ghi lỗi thì trả về trạng thái cũ. */
    private fun observeFavorite() {
        binding.btnFavorite.setOnClickListener { favoriteViewModel.onToggle() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { favoriteViewModel.isFavorite.collect { binding.btnFavorite.isFavorite = it } }
                launch {
                    favoriteViewModel.events.collect { event ->
                        val message = when (event) {
                            FavoriteToggleEvent.Added -> R.string.favorite_added
                            FavoriteToggleEvent.Removed -> R.string.favorite_removed
                            FavoriteToggleEvent.SyncFailed -> R.string.favorite_sync_failed
                            FavoriteToggleEvent.LoginRequired -> R.string.favorite_login_required
                        }
                        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT)
                            .setAnchorView(binding.bottomSummary.root)
                            .show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        proposalDialog?.dismiss()
        proposalDialog = null
        super.onDestroyView()
        _binding?.let {
            it.scrollViewMatrix.removeOnLayoutChangeListener(matrixWidthListener)
            // View được cache toàn cục: gỡ listener để không giữ fragment cũ
            it.scrollViewMatrix.setOnScrollChangeListener(null)
            it.scrollStickyHeaders.setOnScrollChangeListener(null)
            it.scrollViewContent.setOnScrollChangeListener(null as NestedScrollView.OnScrollChangeListener?)
            it.scrollStickyHeaders.isVisible = false
        }
        // Tháo view khỏi ViewGroup cha để có thể tái gắn vào container ở lần hiển thị kế tiếp
        if (_binding?.root === globalCachedView) {
            (globalCachedView?.parent as? ViewGroup)?.removeView(globalCachedView)
        }
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
        renderedCourts = emptyList()
    }
}
