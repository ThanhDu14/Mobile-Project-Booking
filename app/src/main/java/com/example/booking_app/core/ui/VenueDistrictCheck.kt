package com.example.booking_app.core.ui

import android.annotation.SuppressLint
import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.widget.TextView
import androidx.core.view.isVisible
import com.example.booking_app.R
import com.example.booking_app.core.catalog.CatalogRepository
import com.example.booking_app.core.location.DistrictComparison
import com.example.booking_app.core.location.VenueArea
import com.example.booking_app.core.location.compareDistrict
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Keeps the entered district and coordinates intact while checking the pin. */
internal class VenueDistrictCheck(
    private val label: TextView,
    private val scope: CoroutineScope,
    private val catalogue: CatalogRepository,
) {
    private var key: Pair<String, GeoPoint>? = null
    private var result: DistrictComparison? = null
    private var lookup: Job? = null
    private var previousPoint: GeoPoint? = null
    private var previousNames = emptyList<String>()

    fun update(districtId: String, pin: GeoPoint?) {
        val next = pin?.takeIf { districtId.isNotBlank() && VenueArea.contains(it.latitude, it.longitude) }
            ?.let { districtId to it }
        if (next == key) return
        key = next
        result = null
        lookup?.cancel()
        label.isVisible = next != null
        if (next == null) return
        label.setText(R.string.form_district_checking)
        lookup = scope.launch {
            val comparison = try {
                val districts = catalogue.districts()
                if (previousPoint != next.second) {
                    delay(350)
                    previousNames = withTimeoutOrNull(5_000) { districtNames(label.context, next.second) }.orEmpty()
                    previousPoint = next.second.takeIf { previousNames.isNotEmpty() }
                }
                compareDistrict(next.first, districts, previousNames)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                DistrictComparison.Unavailable()
            }
            if (key != next) return@launch
            result = comparison
            label.text = when (comparison) {
                is DistrictComparison.Match -> label.context.getString(R.string.form_district_match, comparison.name)
                is DistrictComparison.Mismatch -> label.context.getString(R.string.form_district_mismatch, comparison.selected, comparison.mapped)
                is DistrictComparison.Unavailable -> comparison.mapped?.let {
                    label.context.getString(R.string.form_district_unrecognized, it)
                } ?: label.context.getString(R.string.form_district_unavailable)
            }
        }
    }

    fun confirm(onConfirmed: () -> Unit) {
        val selected = key
        if (selected != null && result == null) {
            MaterialAlertDialogBuilder(label.context)
                .setMessage(R.string.form_district_checking)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        } else if (result is DistrictComparison.Mismatch) {
            MaterialAlertDialogBuilder(label.context)
                .setTitle(R.string.form_district_confirm_title)
                .setMessage(label.text)
                .setNegativeButton(R.string.form_district_review, null)
                .setPositiveButton(R.string.form_district_confirm) { _, _ -> if (key == selected) onConfirmed() }
                .show()
        } else {
            onConfirmed()
        }
    }

    fun cancelLookup() { lookup?.cancel() }
}

@Suppress("DEPRECATION")
@SuppressLint("NewApi")
private suspend fun districtNames(context: Context, point: GeoPoint): List<String> {
    if (!Geocoder.isPresent()) return emptyList()
    val geocoder = Geocoder(context.applicationContext, Locale.forLanguageTag("vi-VN"))
    val results: List<Address> = if (Build.VERSION.SDK_INT >= 33) {
        suspendCancellableCoroutine { continuation ->
            geocoder.getFromLocation(point.latitude, point.longitude, 1, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) { continuation.resume(addresses) }
                override fun onError(errorMessage: String?) { continuation.resume(emptyList()) }
            })
        }
    } else {
        withContext(Dispatchers.IO) { geocoder.getFromLocation(point.latitude, point.longitude, 1).orEmpty() }
    }
    return results.filter { it.countryCode == null || it.countryCode.equals("VN", ignoreCase = true) }
        .flatMap { listOfNotNull(it.subAdminArea, it.locality, it.subLocality) }
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
}
