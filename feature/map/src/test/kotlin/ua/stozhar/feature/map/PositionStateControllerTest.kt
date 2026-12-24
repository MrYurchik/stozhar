package ua.stozhar.feature.map

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint

class PositionStateControllerTest {
    private val kyiv = GeoPoint(latitude = 50.4501, longitude = 30.5234)
    private val lviv = GeoPoint(latitude = 49.8397, longitude = 24.0297)

    @Test
    fun classifyAccuracyMapsThresholdsAndInvalidValues() {
        assertEquals(AccuracyLevel.HIGH, classifyAccuracy(5f))
        assertEquals(AccuracyLevel.HIGH, classifyAccuracy(PositionDefaults.HIGH_ACCURACY_METERS))
        assertEquals(AccuracyLevel.MEDIUM, classifyAccuracy(20.1f))
        assertEquals(AccuracyLevel.MEDIUM, classifyAccuracy(PositionDefaults.MEDIUM_ACCURACY_METERS))
        assertEquals(AccuracyLevel.LOW, classifyAccuracy(150f))
        assertEquals(AccuracyLevel.UNKNOWN, classifyAccuracy(null))
        assertEquals(AccuracyLevel.UNKNOWN, classifyAccuracy(-1f))
        assertEquals(AccuracyLevel.UNKNOWN, classifyAccuracy(Float.NaN))
        assertEquals(AccuracyLevel.UNKNOWN, classifyAccuracy(Float.POSITIVE_INFINITY))
    }

    @Test
    fun normalizeAccuracyMetersDropsNegativeAndNonFiniteValues() {
        assertEquals(12.5f, normalizeAccuracyMeters(12.5f))
        assertEquals(0f, normalizeAccuracyMeters(0f))
        assertNull(normalizeAccuracyMeters(-3f))
        assertNull(normalizeAccuracyMeters(Float.NaN))
        assertNull(normalizeAccuracyMeters(Float.NEGATIVE_INFINITY))
        assertNull(normalizeAccuracyMeters(null))
    }

    @Test
    fun formatCoordinatesUsesFiveDecimalPlaces() {
        assertEquals("50.45010, 30.52340", formatCoordinates(kyiv))
    }

    @Test
    fun permissionDeniedSetsCleanStateAndStopsFollowGps() {
        val controller = PositionStateController()
        controller.setFollowGps(true)
        controller.onPermissionDenied()

        val state = controller.state.value
        assertEquals(GpsStatus.PermissionDenied, state.gpsStatus)
        assertFalse(state.followGps)
        assertNull(state.effectivePosition)
    }

    @Test
    fun providerLifecycleTransitionsCleanly() {
        val controller = PositionStateController()
        controller.onProviderDisabled()
        assertEquals(GpsStatus.ProviderDisabled, controller.state.value.gpsStatus)
        assertFalse(controller.state.value.followGps)

        controller.onProviderEnabled()
        assertEquals(GpsStatus.Searching, controller.state.value.gpsStatus)

        controller.onUnavailable("no hardware")
        assertEquals(GpsStatus.Unavailable("no hardware"), controller.state.value.gpsStatus)
    }

    @Test
    fun locationFixUpdatesTrackingAndSanitizesAccuracy() {
        val controller = PositionStateController()
        controller.onSearching()
        assertEquals(GpsStatus.Searching, controller.state.value.gpsStatus)

        controller.onLocationFix(
            LocationFix(
                point = kyiv,
                accuracyMeters = Float.NaN,
                timestampMillis = 1_000L,
                provider = "gps",
            ),
        )
        val noAccState = controller.state.value
        assertTrue(noAccState.gpsStatus is GpsStatus.Tracking)
        assertNull(noAccState.currentAccuracyMeters)
        assertEquals(AccuracyLevel.UNKNOWN, noAccState.currentAccuracyLevel)
        assertEquals(kyiv, noAccState.effectivePosition)

        controller.onLocationFix(
            LocationFix(
                point = kyiv,
                accuracyMeters = 14f,
                timestampMillis = 2_000L,
                provider = "gps",
            ),
        )
        val accState = controller.state.value
        assertEquals(14f, accState.currentAccuracyMeters)
        assertEquals(AccuracyLevel.HIGH, accState.currentAccuracyLevel)
    }

    @Test
    fun manualPinOverridesGpsAndDisablesFollowDuringJamming() {
        val controller = PositionStateController()
        controller.setFollowGps(true)
        controller.onLocationFix(
            LocationFix(
                point = kyiv,
                accuracyMeters = 180f,
                timestampMillis = 3_000L,
                provider = "gps",
            ),
        )
        assertEquals(kyiv, controller.state.value.effectivePosition)
        assertEquals(AccuracyLevel.LOW, controller.state.value.currentAccuracyLevel)

        controller.setManualPinMode(true)
        assertTrue(controller.state.value.isManualPinMode)

        controller.placeManualPosition(lviv)
        val pinned = controller.state.value
        assertFalse(pinned.isManualPinMode)
        assertFalse(pinned.followGps)
        assertTrue(pinned.isUsingManualPosition)
        assertEquals(lviv, pinned.effectivePosition)

        // Even if GPS keeps updating with jammed coordinates, manual pin stays authoritative.
        controller.onLocationFix(
            LocationFix(
                point = GeoPoint(latitude = 0.0, longitude = 0.0),
                accuracyMeters = 900f,
                timestampMillis = 4_000L,
                provider = "gps",
            ),
        )
        assertEquals(lviv, controller.state.value.effectivePosition)

        controller.setFollowGps(true)
        assertFalse(controller.state.value.followGps)

        controller.clearManualPosition()
        val cleared = controller.state.value
        assertFalse(cleared.isUsingManualPosition)
        assertEquals(GeoPoint(latitude = 0.0, longitude = 0.0), cleared.effectivePosition)
    }

    @Test
    fun onSearchingDoesNotDowngradeActiveTracking() {
        val controller = PositionStateController()
        val fix = LocationFix(kyiv, 10f, 1_000L, "gps")
        controller.onLocationFix(fix)
        controller.onSearching()
        assertEquals(GpsStatus.Tracking(fix), controller.state.value.gpsStatus)
    }
}
