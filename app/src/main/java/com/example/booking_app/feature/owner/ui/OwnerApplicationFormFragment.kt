package com.example.booking_app.feature.owner.ui

import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import java.time.LocalTime
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.net.toUri
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.booking_app.R
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.ui.VenueDistrictCheck
import com.example.booking_app.core.ui.bindTimeInput
import com.example.booking_app.core.ui.readFormTime
import com.example.booking_app.core.ui.showFormError
import com.example.booking_app.core.ui.keepFormAboveKeyboard
import com.example.booking_app.databinding.FragmentOwnerApplicationFormBinding
import com.example.booking_app.feature.owner.domain.OwnerApplicationState
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class OwnerApplicationFormFragment : Fragment(R.layout.fragment_owner_application_form) {
    private var _binding: FragmentOwnerApplicationFormBinding? = null
    private val binding get() = checkNotNull(_binding)
    private val viewModel: OwnerApplicationViewModel by viewModels(
        ownerProducer = { findNavController().getBackStackEntry(R.id.nav_account) },
        factoryProducer = { defaultViewModelProviderFactory },
    )
    private var bindingFields = false
    private var redirected = false
    private var flowStarted = false
    @Inject lateinit var catalog: CatalogRepository
    private var districtCheck: VenueDistrictCheck? = null
    private var locationMap: OwnerLocationMapController? = null
    private var renderedDistricts: List<com.example.booking_app.feature.account.domain.model.District>? = null
    private val photos = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> handlePicked(uris, document = false) }
    private val documents = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris -> handlePicked(uris, document = true) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.keepFormAboveKeyboard()
        _binding = FragmentOwnerApplicationFormBinding.bind(view)
        renderedDistricts = null
        districtCheck = VenueDistrictCheck(binding.districtCheckStatus, viewLifecycleOwner.lifecycleScope, catalog)
        com.example.booking_app.core.ui.LocationPickerDialog.bind(this) { point -> viewModel.updateLocation(point.latitude,point.longitude) }
        locationMap = OwnerLocationMapController(binding.locationPreview,viewLifecycleOwner,::showCoordinateDialog)
        val mode = arguments?.getString("mode") ?: "new"
        viewModel.initialize(resubmit = mode == "resubmit", forceNew = !flowStarted && savedInstanceState == null && (mode == "new" || mode == "addition"), additionalVenue = mode == "addition")
        flowStarted = true
        wireTextFields()
        binding.formHeader.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.changePin.setOnClickListener { showCoordinateDialog() }
        val chooseDistrict = {
            if (viewModel.uiState.value.districts.isEmpty()) viewModel.refreshStatus()
            else binding.district.showDropDown()
            Unit
        }
        // Chạm một lần là mở danh sách (không cần lấy focus trước).
        binding.district.isFocusableInTouchMode = false
        binding.district.setOnClickListener { chooseDistrict() }
        binding.districtLayout.setEndIconOnClickListener { chooseDistrict() }
        binding.formMessage.setOnClickListener { viewModel.refreshStatus() }
        bindTimeInput(binding.openTime, LocalTime.of(5, 30))
        bindTimeInput(binding.closeTime, LocalTime.of(22, 0))
        binding.addPhoto.setOnClickListener { photos.launch("image/*") }
        binding.addDocument.setOnClickListener { documents.launch("image/*") }
        binding.reviewButton.setOnClickListener {
            val open = binding.openTime.readFormTime()
            val close = binding.closeTime.readFormTime()
            if (open == null || close == null) return@setOnClickListener
            if (close <= open) {
                binding.closeTime.showFormError(R.string.form_invalid_time_range)
                return@setOnClickListener
            }
            if (!viewModel.validate()) {
                binding.root.post { scrollToFirstError() }
                return@setOnClickListener
            }
            val state = viewModel.uiState.value
            districtCheck?.update(state.draft.venue.districtId, state.draft.venue.location)
            districtCheck?.confirm {
                findNavController().navigate(R.id.action_ownerApplicationForm_to_review, Bundle().apply {
                    putBoolean("additionalVenue", state.additionalVenue)
                    putString("applicationId", state.applicationId)
                })
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect(::render)
            }
        }
    }

    private fun wireTextFields() {
        binding.venueName.doAfterTextChanged { if (!bindingFields) viewModel.update("venueName", it?.toString().orEmpty()) }
        binding.address.doAfterTextChanged { if (!bindingFields) viewModel.update("address", it?.toString().orEmpty()) }
        binding.venuePhone.doAfterTextChanged { if (!bindingFields) viewModel.update("venuePhone", it?.toString().orEmpty()) }
        binding.courtCount.doAfterTextChanged { if (!bindingFields) viewModel.update("courtCount", it?.toString().orEmpty()) }
        binding.openTime.doAfterTextChanged { if (!bindingFields) viewModel.update("openTime", it?.toString().orEmpty()) }
        binding.closeTime.doAfterTextChanged { if (!bindingFields) viewModel.update("closeTime", it?.toString().orEmpty()) }
        binding.representativeName.doAfterTextChanged { if (!bindingFields) viewModel.update("representativeName", it?.toString().orEmpty()) }
        binding.representativePhone.doAfterTextChanged { if (!bindingFields) viewModel.update("representativePhone", it?.toString().orEmpty()) }
    }

    private fun render(state: OwnerApplicationUiState) {
        if (_binding == null) return
        binding.formHeader.setTitle(if (state.additionalVenue) R.string.owner_venue_add else R.string.owner_apply_title)
        binding.applicationRights.setText(if (state.additionalVenue) R.string.owner_additional_rights else R.string.owner_apply_player_rights)
        val editable = !state.loading && !state.busy && state.statusFresh
        locationMap?.setEditable(editable)
        listOf(binding.venueName, binding.address, binding.venuePhone, binding.courtCount,
            binding.openTime, binding.closeTime, binding.representativeName, binding.representativePhone,
            binding.district, binding.changePin).forEach { it.isEnabled = editable }
        binding.uploadProgress.isVisible = state.busy
        binding.reviewButton.isEnabled = !state.busy && !state.loading && state.statusFresh && state.uploads.isEmpty()
        binding.addPhoto.isEnabled = !state.busy && !state.loading && state.statusFresh
        binding.addDocument.isEnabled = !state.busy && !state.loading && state.statusFresh
        val summary = state.message ?: if (state.errors.isNotEmpty() && state.invalidCount > 0)
            getString(R.string.owner_form_errors_summary, state.errors.map { it.field }.distinct().size) else null
        binding.formMessage.isVisible = summary != null
        binding.formMessage.text = summary.orEmpty()
        val draft = state.draft
        bindingFields = true
        if (binding.venueName.text?.toString() != draft.venue.name) binding.venueName.setText(draft.venue.name)
        if (binding.address.text?.toString() != draft.venue.address) binding.address.setText(draft.venue.address)
        if (binding.venuePhone.text?.toString() != draft.venue.phone) binding.venuePhone.setText(draft.venue.phone)
        if (binding.courtCount.text?.toString() != draft.venue.courtCount?.toString().orEmpty()) binding.courtCount.setText(draft.venue.courtCount?.toString().orEmpty())
        if (binding.openTime.text?.toString() != draft.venue.openTime) binding.openTime.setText(draft.venue.openTime)
        if (binding.closeTime.text?.toString() != draft.venue.closeTime) binding.closeTime.setText(draft.venue.closeTime)
        if (binding.representativeName.text?.toString() != draft.representativeName) binding.representativeName.setText(draft.representativeName)
        if (binding.representativePhone.text?.toString() != draft.representativePhone) binding.representativePhone.setText(draft.representativePhone)
        if (renderedDistricts != state.districts) {
            renderedDistricts = state.districts
            binding.district.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, state.districts.map { it.name }))
        }
        state.districts.firstOrNull { it.id == draft.venue.districtId }?.let { district ->
            if (binding.district.text?.toString() != district.name) binding.district.setText(district.name, false)
        }
        binding.district.setOnItemClickListener { _, _, position, _ -> state.districts.getOrNull(position)?.let { viewModel.update("districtId", it.id) } }
        val locationError = state.errors.firstOrNull { it.field == "location" }?.message
        binding.locationValue.text = locationError
            ?: draft.venue.location?.let { "%.5f, %.5f".format(java.util.Locale.US, it.latitude, it.longitude) }
            ?: getString(R.string.owner_location_not_selected)
        binding.locationValue.setTextColor(androidx.core.content.ContextCompat.getColor(requireContext(),
            if (locationError != null) R.color.sn_danger else R.color.sn_ink_muted))
        binding.photoError.text = state.errors.firstOrNull { it.field == "photoPaths" }?.message
        binding.photoError.isVisible = !binding.photoError.text.isNullOrEmpty()
        binding.documentError.text = state.errors.firstOrNull { it.field == "documentPaths" || it.field == "evidence" }?.message
        binding.documentError.isVisible = !binding.documentError.text.isNullOrEmpty()
        locationMap?.show(draft.venue.location,draft.venue.name)
        districtCheck?.update(draft.venue.districtId, draft.venue.location)
        renderAttachments(binding.photoList, draft.venue.photoPaths, document = false)
        renderAttachments(binding.documentList, draft.documentPaths, document = true)
        renderUploadRows(binding.photoList, state.uploads.filterNot { it.document })
        renderUploadRows(binding.documentList, state.uploads.filter { it.document })
        binding.venueNameLayout.error = state.errors.firstOrNull { it.field == "venueName" }?.message
        binding.addressLayout.error = state.errors.firstOrNull { it.field == "address" }?.message
        binding.districtLayout.error = if (!state.loading && state.districts.isEmpty())
            getString(R.string.owner_district_retry) else state.errors.firstOrNull { it.field == "districtId" }?.message
        binding.venuePhoneLayout.error = state.errors.firstOrNull { it.field == "venuePhone" }?.message
        binding.courtCountLayout.error = state.errors.firstOrNull { it.field == "courtCount" }?.message
        binding.openTimeLayout.error = state.errors.firstOrNull { it.field == "openTime" }?.message
        binding.closeTimeLayout.error = state.errors.firstOrNull { it.field == "closeTime" }?.message
        binding.representativeNameLayout.error = state.errors.firstOrNull { it.field == "representativeName" }?.message
        binding.representativePhoneLayout.error = state.errors.firstOrNull { it.field == "representativePhone" }?.message
        bindingFields = false
        val ownerStatus = state.applicationState
        if (!redirected && ownerStatus == OwnerApplicationState.PENDING) {
            redirected = true
            findNavController().navigate(R.id.action_ownerApplicationForm_to_status, Bundle().apply {
                putString("mode", "current")
                if (state.additionalVenue) putString("applicationId", state.applicationId)
            })
        } else if (!redirected && !state.additionalVenue && ownerStatus == OwnerApplicationState.APPROVED && state.status?.role == "OWNER") {
            redirected = true
            findNavController().navigate("smashnow://owner/venues".toUri())
        }
    }

    /** Cuộn tới mục lỗi đầu tiên theo thứ tự trên form để người dùng thấy ngay chỗ cần sửa. */
    private fun scrollToFirstError() {
        if (_binding == null) return
        val fields = viewModel.uiState.value.errors.map { it.field }.toSet()
        val target = listOf(
            "venueName" to binding.venueNameLayout, "address" to binding.addressLayout,
            "districtId" to binding.districtLayout, "venuePhone" to binding.venuePhoneLayout,
            "location" to binding.locationPreview.root, "courtCount" to binding.courtCountLayout,
            "openTime" to binding.openTimeLayout, "closeTime" to binding.closeTimeLayout,
            "representativeName" to binding.representativeNameLayout, "representativePhone" to binding.representativePhoneLayout,
            "photoPaths" to binding.photoList, "documentPaths" to binding.documentList,
        ).firstOrNull { it.first in fields }?.second ?: return
        val rect = android.graphics.Rect()
        target.getDrawingRect(rect)
        binding.formScroll.offsetDescendantRectToMyCoords(target, rect)
        binding.formScroll.smoothScrollTo(0, (rect.top - resources.getDimensionPixelSize(R.dimen.space_6)).coerceAtLeast(0))
    }

    private fun renderAttachments(container: LinearLayout, paths: List<String>, document: Boolean) {
        container.removeAllViews()
        if (paths.isEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = getString(if (document) R.string.owner_no_documents else R.string.owner_no_photos)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                minHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                gravity = android.view.Gravity.CENTER_VERTICAL
            })
            return
        }
        paths.forEach { path ->
            val row = LinearLayout(requireContext()).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL; minimumHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min) }
            row.addView(TextView(requireContext()).apply {
                text = path.substringAfterLast('/')
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                setCompoundDrawablesRelativeWithIntrinsicBounds(if (document) R.drawable.ic_description_24 else R.drawable.ic_add_photo_24, 0, 0, 0)
                compoundDrawablePadding = resources.getDimensionPixelSize(R.dimen.space_2)
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyLarge)
                contentDescription = path.substringAfterLast('/')
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(MaterialButton(requireContext(), null, androidx.appcompat.R.attr.borderlessButtonStyle).apply {
                text = getString(R.string.owner_remove_file)
                minHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                contentDescription = getString(R.string.owner_remove_file_named, path.substringAfterLast('/'))
                setOnClickListener { viewModel.removeAttachment(path, document) }
            })
            container.addView(row)
        }
    }

    private fun renderUploadRows(container: LinearLayout, uploads: List<OwnerPendingUpload>) {
        uploads.forEach { upload ->
            val row = LinearLayout(requireContext()).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                minimumHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                setPadding(resources.getDimensionPixelSize(R.dimen.space_3), 0, 0, 0)
            }
            row.addView(TextView(requireContext()).apply {
                text = upload.fileName
                setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium)
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.MIDDLE
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (upload.failed) {
                row.addView(MaterialButton(requireContext()).apply {
                    text = getString(R.string.owner_retry_upload)
                    minHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                    contentDescription = getString(R.string.owner_retry_upload_named, upload.fileName)
                    setOnClickListener { viewModel.retryAttachment(upload.id) }
                })
                row.addView(android.widget.ImageButton(requireContext()).apply {
                    setImageResource(android.R.drawable.ic_menu_delete)
                    contentDescription = getString(R.string.owner_remove_file_named, upload.fileName)
                    minimumWidth = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                    minimumHeight = resources.getDimensionPixelSize(R.dimen.touch_target_min)
                    background = requireContext().getDrawable(android.R.drawable.list_selector_background)
                    setOnClickListener { viewModel.discardFailedAttachment(upload.id) }
                })
            } else {
                row.addView(TextView(requireContext()).apply {
                    text = getString(R.string.owner_uploading)
                    setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall)
                    setPadding(resources.getDimensionPixelSize(R.dimen.space_2), 0, 0, 0)
                    contentDescription = getString(R.string.owner_uploading_file, upload.fileName)
                })
            }
            container.addView(row)
            if (!upload.failed) {
                val progress = com.google.android.material.progressindicator.LinearProgressIndicator(requireContext()).apply {
                    isIndeterminate = true
                    contentDescription = getString(R.string.owner_uploading_file, upload.fileName)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (4 * resources.displayMetrics.density).toInt(),
                    )
                }
                container.addView(progress)
            }
        }
    }

    private fun handlePicked(uris: List<Uri>, document: Boolean) {
        if (uris.isEmpty()) return
        viewLifecycleOwner.lifecycleScope.launch {
            for (uri in uris) {
                val type = requireContext().contentResolver.getType(uri).orEmpty().lowercase()
                val name = displayName(uri)
                val bytes = runCatching { requireContext().contentResolver.openInputStream(uri)?.use(::readBounded) }.getOrNull()
                if (bytes == null || bytes.size > 2 * 1024 * 1024) {
                    Snackbar.make(binding.root, R.string.owner_file_invalid, Snackbar.LENGTH_LONG).show()
                    continue
                }
                viewModel.addAttachment(name, type, bytes, document).join()
            }
        }
    }

    private fun displayName(uri: Uri): String {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
        val cursor: Cursor? = requireContext().contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        cursor?.use { if (it.moveToFirst()) name = it.getString(0) ?: name }
        return name
    }

    private fun readBounded(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > 2 * 1024 * 1024) return ByteArray(total)
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }

    private fun showCoordinateDialog() {
        val state=viewModel.uiState.value
        if(state.loading || state.busy || !state.statusFresh)return
        com.example.booking_app.core.ui.LocationPickerDialog.show(this, state.draft.venue.location, state.draft.venue.districtId)
    }

    override fun onDestroyView() { locationMap=null;districtCheck = null;renderedDistricts = null;_binding = null; super.onDestroyView() }
}
