package ua.stozhar.feature.tools.coordinates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.MgrsConverter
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
