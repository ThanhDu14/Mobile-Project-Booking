package com.example.booking_app.core.location

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.example.booking_app.R
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.IOException

enum class LocationPermissionState {
    NeedRationale, Granted, DeniedCanAsk, DeniedPermanently;

    companion object {
        fun from(granted: Boolean, everAsked: Boolean, shouldShowRationale: Boolean) = when {
            granted -> Granted
            !everAsked -> NeedRationale
            shouldShowRationale -> DeniedCanAsk
            else -> DeniedPermanently
        }
    }
}

class LocationPermissionHelper(private val fragment: Fragment, private val result: (Boolean) -> Unit) {
    private val asked = booleanPreferencesKey("location_permission_asked")
    private val permissions = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    private val launcher = fragment.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        result(it.values.any { granted -> granted })
    }

    fun request(store: DataStore<Preferences>, title: Int, explanation: Int) {
        fragment.viewLifecycleOwner.lifecycleScope.launch {
            val previous = try { store.data.first()[asked] == true } catch (_: IOException) { false }
            val context = fragment.requireContext()
            val state = LocationPermissionState.from(
                permissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED },
                previous, permissions.any(fragment::shouldShowRequestPermissionRationale),
            )
            if (state == LocationPermissionState.Granted) {
                result(true)
                return@launch
            }
            val dialog = MaterialAlertDialogBuilder(context).setTitle(title).setMessage(explanation)
                .setNegativeButton(R.string.common_cancel, null)
            if (state == LocationPermissionState.DeniedPermanently) {
                dialog.setPositiveButton(R.string.search_voice_open_settings) { _, _ -> openSettings() }
            } else {
                dialog.setPositiveButton(android.R.string.ok) { _, _ ->
                    fragment.viewLifecycleOwner.lifecycleScope.launch {
                        try { store.edit { it[asked] = true } } catch (_: IOException) { /* Ask again next time. */ }
                        launcher.launch(permissions)
                    }
                }
            }
            dialog.show()
        }
    }

    fun openSettings() {
        fragment.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", fragment.requireContext().packageName, null)))
    }
}
