package ua.stozhar.feature.tools.coordinates

import androidx.compose.runtime.saveable.SaverScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.MgrsConverter
import ua.stozhar.core.model.MgrsCoordinate
import ua.stozhar.feature.tools.R

class CoordinatesStateTest {
    @Test
    fun defaultStateShowsKyivInWgs84AndMgrs() {
        val state = CoordinatesUiState()
        assertEquals(CoordinateInputMode.WGS84, state.inputMode)
        assertEquals(CoordinatesUiState.DEFAULT_POINT, state.point)
        assertEquals("50.45010, 30.52340", state.wgs84Decimal)
        assertTrue(state.mgrs.startsWith("36U UA"))
        assertNull(state.errorMessageRes)
    }

    @Test
    fun switchModeToMgrsAndBackPreservesLocation() {
        val initial = CoordinatesUiState()
        val mgrsState = initial.withInputMode(CoordinateInputMode.MGRS)
        assertEquals(CoordinateInputMode.MGRS, mgrsState.inputMode)
        assertEquals(initial.mgrs, mgrsState.inputText)
        assertNull(mgrsState.errorMessageRes)

        val backToWgs84 = mgrsState.withInputMode(CoordinateInputMode.WGS84)
        assertEquals(CoordinateInputMode.WGS84, backToWgs84.inputMode)
        assertEquals(initial.wgs84Decimal, backToWgs84.wgs84Decimal)
    }

    @Test
    fun invalidInputsSetAppropriateErrorResource() {
        val wgsError = CoordinatesUiState().withConvertedInput("99.0, 30.5")
        assertNull(wgsError.point)
        assertEquals(R.string.coordinates_error_invalid_wgs84, wgsError.errorMessageRes)

        val mgrsError =
            CoordinatesUiState().withConvertedInput(
                input = "invalid",
                mode = CoordinateInputMode.MGRS,
            )
        assertNull(mgrsError.point)
        assertEquals(R.string.coordinates_error_invalid_mgrs, mgrsError.errorMessageRes)
    }

    @Test
    fun polarCoordinateShowsPolarErrorAndKeepsWgs84() {
        val polar = CoordinatesUiState().withConvertedInput("85.0, 10.0")
        assertNotNull(polar.point)
        assertEquals("", polar.mgrs)
        assertEquals(R.string.coordinates_error_polar_unsupported, polar.errorMessageRes)
    }

    @Test
    fun changingPrecisionReformatsMgrsOutput() {
        val initial = CoordinatesUiState()
        val p3 = initial.withPrecision(3)
        assertEquals(3, p3.precision)
        assertEquals(MgrsConverter.formatMgrs(GeoPoint(50.4501, 30.5234), precision = 3), p3.mgrs)
        assertEquals(4, p3.mgrs.split(" ").size)
        assertEquals(3, p3.mgrs.split(" ")[2].length)
    }

    @Test
    fun restoreRecomputesOutputsFromSavedInputs() {
        val typed =
            CoordinatesUiState()
                .withConvertedInput("49.8397, 24.0297")
                .withPrecision(4)
        val restored =
            restoreCoordinatesUiState(
                inputMode = typed.inputMode,
                inputText = typed.inputText,
                precision = typed.precision,
            )
        assertEquals(typed, restored)
        assertEquals("49.83970, 24.02970", restored.wgs84Decimal)
        assertEquals("35U KR 8643 2504", restored.mgrs)
    }

    @Test
    fun restoreKeepsMgrsModeAndNonDefaultPrecision() {
        val typed =
            CoordinatesUiState()
                .withConvertedInput("56H LH 34368 50948", CoordinateInputMode.MGRS)
                .withPrecision(3)
        val fromTextOnly = restoreCoordinatesUiState(typed.inputMode, typed.inputText, typed.precision)
        assertEquals(CoordinateInputMode.MGRS, fromTextOnly.inputMode)
        assertEquals(3, fromTextOnly.precision)
        assertEquals(typed.inputText, fromTextOnly.inputText)
        assertEquals(typed.mgrs, fromTextOnly.mgrs)
        assertNull(fromTextOnly.errorMessageRes)
    }

    @Test
    fun restoreWithSavedPointKeepsFullPrecisionWgs84AfterPrecisionReformat() {
        // Changing precision in MGRS mode rewrites the input field to a
        // truncated grid reference while the parsed full-precision point stays
        // in the WGS84 outputs. Recreation must reproduce that state exactly.
        val typed =
            CoordinatesUiState()
                .withConvertedInput("56H LH 34368 50948", CoordinateInputMode.MGRS)
                .withPrecision(3)
        assertEquals("56H LH 343 509", typed.inputText)
        assertEquals("-33.86880, 151.20930", typed.wgs84Decimal)
        val restored =
            restoreCoordinatesUiState(
                inputMode = typed.inputMode,
                inputText = typed.inputText,
                precision = typed.precision,
                point = typed.point,
            )
        assertEquals(typed, restored)
    }

    @Test
    fun restoreRecomputesErrorEmptyPolarAndClampsPrecision() {
        val invalid = restoreCoordinatesUiState(CoordinateInputMode.WGS84, "99.0, 30.5", 5)
        assertEquals(R.string.coordinates_error_invalid_wgs84, invalid.errorMessageRes)
        assertNull(invalid.point)

        val empty = restoreCoordinatesUiState(CoordinateInputMode.WGS84, "", 5)
        assertNull(empty.point)
        assertEquals("", empty.mgrs)
        assertEquals("", empty.inputText)

        val polar = restoreCoordinatesUiState(CoordinateInputMode.WGS84, "85.0, 10.0", 5)
        assertEquals(R.string.coordinates_error_polar_unsupported, polar.errorMessageRes)
        assertEquals("85.0, 10.0", polar.inputText)

        val clamped = restoreCoordinatesUiState(CoordinateInputMode.WGS84, "49.8397, 24.0297", 9)
        assertEquals(MgrsCoordinate.MAX_PRECISION, clamped.precision)
    }

    @Test
    fun saverRoundTripKeepsInputsAndDropsTransientCopyConfirmation() {
        val typed =
            CoordinatesUiState()
                .withConvertedInput("49.8397, 24.0297")
                .withPrecision(4)
                .copy(copiedCoordinate = CopiedCoordinate.WGS84_DMS)
        val saved = with(CoordinatesUiStateSaver) { SaverScope { true }.save(typed) }
        assertNotNull(saved)
        val restored = CoordinatesUiStateSaver.restore(saved!!)
        assertNotNull(restored)
        assertNull(restored!!.copiedCoordinate)
        assertEquals(typed.inputMode, restored.inputMode)
        assertEquals(typed.inputText, restored.inputText)
        assertEquals(typed.precision, restored.precision)
        assertEquals(typed.wgs84Decimal, restored.wgs84Decimal)
        assertEquals(typed.wgs84Dms, restored.wgs84Dms)
        assertEquals(typed.mgrs, restored.mgrs)
    }

    @Test
    fun saverRoundTripReproducesPrecisionReformattedMgrsStateExactly() {
        val typed =
            CoordinatesUiState()
                .withConvertedInput("56H LH 34368 50948", CoordinateInputMode.MGRS)
                .withPrecision(4)
                .copy(copiedCoordinate = CopiedCoordinate.MGRS)
        val saved = with(CoordinatesUiStateSaver) { SaverScope { true }.save(typed) }
        assertNotNull(saved)
        val restored = CoordinatesUiStateSaver.restore(saved!!)
        assertEquals(typed.copy(copiedCoordinate = null), restored)
    }

    @Test
    fun saverRoundTripKeepsEmptyAndInvalidStates() {
        val empty = CoordinatesUiState().withConvertedInput("")
        val emptySaved = with(CoordinatesUiStateSaver) { SaverScope { true }.save(empty) }
        assertNotNull(emptySaved)
        assertEquals(empty, CoordinatesUiStateSaver.restore(emptySaved!!))

        val invalid = CoordinatesUiState().withConvertedInput("99.0, 30.5")
        val invalidSaved = with(CoordinatesUiStateSaver) { SaverScope { true }.save(invalid) }
        assertNotNull(invalidSaved)
        assertEquals(invalid, CoordinatesUiStateSaver.restore(invalidSaved!!))
    }

    @Test
    fun dmsInputAndSouthernBoundaryMgrsConvertCleanly() {
        val dmsState = CoordinatesUiState().withConvertedInput("50°27′00.4″N 30°31′24.2″E")
        assertNotNull(dmsState.point)
        assertNull(dmsState.errorMessageRes)
        assertEquals("50.45011, 30.52339", dmsState.wgs84Decimal)

        val southern = CoordinatesUiState().withConvertedInput("10CES5043618403", CoordinateInputMode.MGRS)
        assertNotNull(southern.point)
        assertNull(southern.errorMessageRes)
        assertEquals("10C ES 50436 18403", southern.mgrs)
        assertEquals(-79.9900, southern.point!!.latitude, 0.0005)
        assertEquals(-120.4000, southern.point.longitude, 0.0005)
    }
}
