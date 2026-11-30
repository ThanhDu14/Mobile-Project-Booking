package com.example.booking_app.feature.owner.ui

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.databinding.FragmentOwnerApplicationReviewBinding
import com.example.booking_app.feature.account.domain.model.District
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class OwnerApplicationReviewFragment : Fragment(R.layout.fragment_owner_application_review) {
    private var _binding: FragmentOwnerApplicationReviewBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: OwnerApplicationViewModel by viewModels(
        ownerProducer = { findNavController().getBackStackEntry(R.id.nav_account) },
        factoryProducer = { defaultViewModelProviderFactory },
    )
    private var navigating = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        _binding = FragmentOwnerApplicationReviewBinding.bind(view)
        viewModel.initialize(additionalVenue = arguments?.getBoolean("additionalVenue") == true, applicationId = arguments?.getString("applicationId"))
        binding.reviewHeader.setNavigationOnClickListener { findNavController().navigateUp() }
        val edit = View.OnClickListener { findNavController().popBackStack() }
        binding.editVenue.setOnClickListener(edit)
        binding.editRepresentative.setOnClickListener(edit)
        binding.editFiles.setOnClickListener(edit)
        binding.submitButton.setOnClickListener { viewModel.submit() }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    if (_binding == null) return@collect
                    val draft = state.draft
                    val district = state.districts.firstOrNull { it.id == draft.venue.districtId }?.name ?: draft.venue.districtId
                    val location = draft.venue.location?.let { "%.5f, %.5f".format(java.util.Locale.US, it.latitude, it.longitude) }.orEmpty()
                    binding.venueSummary.text = summary(
                        "Tên cơ sở" to draft.venue.name,
                        "Địa chỉ" to draft.venue.address,
                        "Quận/huyện" to district,
                        "SĐT cơ sở" to draft.venue.phone,
                        "Vị trí" to location,
                        "Số sân" to (draft.venue.courtCount?.toString() ?: ""),
                        "Giờ mở cửa" to "${draft.venue.openTime} – ${draft.venue.closeTime}",
                    )
                    binding.representativeSummary.text = summary(
                        "Họ tên" to draft.representativeName,
                        "Điện thoại" to draft.representativePhone,
                    )
                    binding.filesSummary.text = summary(
                        "Ảnh cơ sở" to if (draft.venue.photoPaths.isEmpty()) "Chưa có ảnh" else "${draft.venue.photoPaths.size} ảnh đã tải lên",
                        "Giấy tờ chứng minh" to if (draft.documentPaths.isEmpty()) "Chưa có giấy tờ" else "${draft.documentPaths.size} tệp đã tải lên",
                    )
                    binding.reviewProgress.isVisible = state.busy
                    binding.submitButton.isEnabled = !state.busy && !state.loading
                    binding.reviewMessage.isVisible = state.message != null || state.errors.isNotEmpty()
                    binding.reviewMessage.text = state.message ?: state.errors.firstOrNull()?.message.orEmpty()
                    if (!navigating && !state.busy && state.applicationState == com.example.booking_app.feature.owner.domain.OwnerApplicationState.PENDING) {
                        navigating = true
                        findNavController().navigate(R.id.action_ownerApplicationReview_to_status, Bundle().apply {
                            putString("mode", "current")
                            if (state.additionalVenue) putString("applicationId", state.applicationId)
                        })
                    }
                }
            }
        }
    }

    /** Mỗi mục: nhãn nhỏ màu xám ở trên, giá trị ở dưới — dễ đọc và không bị dính chữ. */
    private fun summary(vararg rows: Pair<String, String>): CharSequence {
        val muted = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.sn_ink_muted)
        val out = android.text.SpannableStringBuilder()
        rows.forEachIndexed { index, (label, value) ->
            if (index > 0) out.append("\n\n")
            val start = out.length
            out.append(label)
            out.setSpan(android.text.style.ForegroundColorSpan(muted), start, out.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            out.setSpan(android.text.style.RelativeSizeSpan(0.85f), start, out.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            out.append("\n").append(value.ifBlank { "—" })
        }
        return out
    }

    override fun onDestroyView() { _binding = null; super.onDestroyView() }
}
