package com.example.booking_app.feature.owner.ui.bookings

import androidx.navigation.fragment.findNavController
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.booking_app.R
import com.example.booking_app.core.format.bookingShortCode
import com.example.booking_app.core.ui.keepFormAboveKeyboard
import com.example.booking_app.databinding.FragmentOwnerBookingCheckinBinding
import com.example.booking_app.feature.owner.domain.OwnerVenueRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.mlkit.vision.codescanner.GmsBarcodeScanner
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class OwnerBookingCheckInFragment : Fragment(R.layout.fragment_owner_booking_checkin) {
    private val viewModel: BookingCheckInViewModel by viewModels()
    private var _binding: FragmentOwnerBookingCheckinBinding? = null
    private val binding get() = checkNotNull(_binding)
    private var scanner: GmsBarcodeScanner? = null
    @Inject lateinit var venueRepository: OwnerVenueRepository
    private var selectedVenueId: String? = null
    private var selectedVenueName: String? = null
    private var selectingVenue = false
    private var scannedCode: String? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.keepFormAboveKeyboard()
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentOwnerBookingCheckinBinding.bind(view)
        selectedVenueId = savedInstanceState?.getString("selectedVenueId")
        selectedVenueName = savedInstanceState?.getString("selectedVenueName")
        renderVenueSelection()
        binding.checkInVenue.setOnClickListener { chooseVenue() }
        binding.bookingCode.doAfterTextChanged {
            scannedCode = null
            binding.bookingCode.isSaveEnabled = true
            if (viewModel.uiState.value.checkInResult?.paymentConfirmationRequired == true) viewModel.clearResult()
        }
        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
        scanner = GmsBarcodeScanning.getClient(requireActivity(), options)
        binding.scanQr.setOnClickListener {
            scanner?.startScan()
                ?.addOnSuccessListener { barcode ->
                    barcode.rawValue?.let { code ->
                        _binding?.let { current ->
                            current.bookingCode.setText(R.string.owner_checkin_qr_ready)
                            scannedCode = code
                            current.bookingCode.isSaveEnabled = false
                        }
                    }
                }
                ?.addOnFailureListener { failure ->
                    _binding?.let { current ->
                        current.errorText.text = failure.localizedMessage ?: getString(R.string.owner_booking_checkin_scan_error)
                        current.errorText.isVisible = true
                    }
                }
        }
        binding.submitCheckIn.setOnClickListener {
            val token = scannedCode
            val code = token ?: binding.bookingCode.text?.toString().orEmpty()
            viewModel.submit(code, paymentCollected = false, venueId = selectedVenueId, exactCredential = token != null)
        }
        binding.paymentCollected.isVisible = false
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    binding.loading.isVisible = state.isSubmitting
                    binding.submitCheckIn.isEnabled = !state.isSubmitting
                    binding.scanQr.isEnabled = !state.isSubmitting
                    binding.bookingCode.isEnabled = !state.isSubmitting
                    binding.checkInVenue.isEnabled = !state.isSubmitting && !selectingVenue
                    binding.errorText.isVisible = state.error != null
                    binding.errorText.text = state.error
                    binding.successCard.isVisible = state.checkInResult != null
                    binding.successText.isVisible = state.checkInResult != null
                    state.checkInResult?.let { checked ->
                        binding.successTitle.setText(if (checked.paymentConfirmationRequired)
                            R.string.owner_checkin_payment_pending else R.string.owner_checkin_success_title)
                        val displayCode = bookingShortCode(checked.bookingId)
                        binding.successText.text = if (checked.paymentConfirmationRequired)
                            getString(R.string.owner_checkin_match_found, displayCode)
                            else getString(R.string.owner_booking_checkin_success, displayCode)
                        binding.remainingAmountText.text = checked.remainingAmountVnd?.let {
                            getString(R.string.owner_booking_remaining, java.text.NumberFormat.getIntegerInstance(java.util.Locale.forLanguageTag("vi")).format(it))
                        } ?: getString(R.string.owner_bookings_amount_unknown)
                        val time = java.time.format.DateTimeFormatter.ofPattern("HH:mm").withZone(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
                        binding.successDetails.text = listOfNotNull(
                            checked.courtNames.takeIf { it.isNotEmpty() }?.joinToString(", "),
                            if (checked.startAt != null && checked.endAt != null) "${time.format(checked.startAt)}–${time.format(checked.endAt)}" else null
                        ).joinToString(" · ")
                        binding.confirmPaymentButton.isVisible = checked.paymentConfirmationRequired
                        binding.confirmPaymentButton.isEnabled = checked.paymentConfirmationRequired && !state.isSubmitting
                        binding.confirmPaymentButton.setOnClickListener {
                            viewModel.submit(checked.bookingId, paymentCollected = true, venueId = selectedVenueId, exactCredential = true)
                        }
                        if (!checked.paymentConfirmationRequired) binding.bookingCode.text?.clear()
                    }
                }
            }
        }
    }

    private fun renderVenueSelection() {
        binding.checkInVenue.text = selectedVenueName ?: getString(R.string.owner_checkin_all_venues)
    }

    private fun chooseVenue() {
        selectingVenue = true
        binding.checkInVenue.isEnabled = false
        viewLifecycleOwner.lifecycleScope.launch {
            val result = venueRepository.getOwnedVenues()
            val current = _binding ?: return@launch
            selectingVenue = false
            current.checkInVenue.isEnabled = !viewModel.uiState.value.isSubmitting
            val venues = result.getOrElse {
                current.errorText.setText(R.string.owner_checkin_venues_error)
                current.errorText.isVisible = true
                return@launch
            }
            if (viewModel.uiState.value.isSubmitting) return@launch
            val labels = listOf(getString(R.string.owner_checkin_all_venues)) + venues.map { it.name }
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.owner_checkin_choose_venue)
                .setItems(labels.toTypedArray()) { _, index ->
                    if (viewModel.uiState.value.isSubmitting) return@setItems
                    val venue = venues.getOrNull(index - 1)
                    selectedVenueId = venue?.id
                    selectedVenueName = venue?.name
                    viewModel.clearResult()
                    renderVenueSelection()
                }
                .show()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("selectedVenueId", selectedVenueId)
        outState.putString("selectedVenueName", selectedVenueName)
    }

    override fun onDestroyView() {
        scanner = null
        scannedCode = null
        selectingVenue = false
        _binding = null
        super.onDestroyView()
    }
}
