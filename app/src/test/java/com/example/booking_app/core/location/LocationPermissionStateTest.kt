package com.example.booking_app.core.location

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationPermissionStateTest {
    @Test fun onlyOfferSettingsAfterPermanentDenial() {
        assertEquals(LocationPermissionState.NeedRationale, LocationPermissionState.from(false, false, false))
        assertEquals(LocationPermissionState.DeniedCanAsk, LocationPermissionState.from(false, true, true))
        assertEquals(LocationPermissionState.DeniedPermanently, LocationPermissionState.from(false, true, false))
        assertEquals(LocationPermissionState.Granted, LocationPermissionState.from(true, true, false))
    }
}
