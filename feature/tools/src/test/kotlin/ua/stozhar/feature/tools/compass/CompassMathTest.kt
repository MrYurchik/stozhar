package ua.stozhar.feature.tools.compass

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassMathTest {
    @Test
    fun normalizeAzimuthWrapsIntoHalfOpenRange() {
        assertEquals(0f, CompassMath.normalizeAzimuth(0f), EPSILON)
        assertEquals(0f, CompassMath.normalizeAzimuth(360f), EPSILON)
        assertEquals(350f, CompassMath.normalizeAzimuth(-10f), EPSILON)
        assertEquals(5f, CompassMath.normalizeAzimuth(725f), EPSILON)
        assertEquals(180f, CompassMath.normalizeAzimuth(-180f), EPSILON)
    }

    @Test
    fun normalizeAzimuthOrNullRejectsNonFiniteValues() {
        assertNull(CompassMath.normalizeAzimuthOrNull(Float.NaN))
        assertNull(CompassMath.normalizeAzimuthOrNull(Float.POSITIVE_INFINITY))
        assertNull(CompassMath.normalizeAzimuthOrNull(Float.NEGATIVE_INFINITY))
        assertEquals(0f, CompassMath.normalizeAzimuth(Float.NaN), EPSILON)
    }

    @Test
    fun cardinalDirectionMapsAllEightSectorsAndBoundaries() {
        assertEquals(CardinalDirection.N, CompassMath.cardinalDirection(0f))
        assertEquals(CardinalDirection.N, CompassMath.cardinalDirection(22.4f))
        assertEquals(CardinalDirection.NE, CompassMath.cardinalDirection(22.5f))
        assertEquals(CardinalDirection.NE, CompassMath.cardinalDirection(45f))
        assertEquals(CardinalDirection.E, CompassMath.cardinalDirection(90f))
        assertEquals(CardinalDirection.SE, CompassMath.cardinalDirection(135f))
        assertEquals(CardinalDirection.S, CompassMath.cardinalDirection(180f))
        assertEquals(CardinalDirection.SW, CompassMath.cardinalDirection(225f))
        assertEquals(CardinalDirection.W, CompassMath.cardinalDirection(270f))
        assertEquals(CardinalDirection.NW, CompassMath.cardinalDirection(315f))
        assertEquals(CardinalDirection.N, CompassMath.cardinalDirection(337.5f))
        assertEquals(CardinalDirection.N, CompassMath.cardinalDirection(359.9f))
    }

    @Test
    fun shortestAngleDeltaCrossesNorthBoundary() {
        assertEquals(20f, CompassMath.shortestAngleDelta(350f, 10f), EPSILON)
        assertEquals(-20f, CompassMath.shortestAngleDelta(10f, 350f), EPSILON)
        assertEquals(90f, CompassMath.shortestAngleDelta(0f, 90f), EPSILON)
        assertEquals(-90f, CompassMath.shortestAngleDelta(90f, 0f), EPSILON)
        assertEquals(0f, CompassMath.shortestAngleDelta(45f, 405f), EPSILON)
    }

    @Test
    fun smoothAzimuthWrapsSmoothlyAcrossZero() {
        assertEquals(354f, CompassMath.smoothAzimuth(currentDegrees = 350f, targetDegrees = 10f, alpha = 0.2f), EPSILON)
        assertEquals(6f, CompassMath.smoothAzimuth(currentDegrees = 10f, targetDegrees = 350f, alpha = 0.2f), EPSILON)
        assertEquals(10f, CompassMath.smoothAzimuth(currentDegrees = 350f, targetDegrees = 10f, alpha = 1f), EPSILON)
        assertEquals(350f, CompassMath.smoothAzimuth(currentDegrees = 350f, targetDegrees = 10f, alpha = 0f), EPSILON)
    }

    @Test
    fun formatAzimuthDegreesWrapsRoundingAtThreeSixty() {
        assertEquals(0, CompassMath.formatAzimuthDegrees(359.6f))
        assertEquals(0, CompassMath.formatAzimuthDegrees(0.4f))
        assertEquals(180, CompassMath.formatAzimuthDegrees(180.4f))
        assertEquals(359, CompassMath.formatAzimuthDegrees(-0.6f))
    }

    @Test
    fun compassAccuracyMapsSensorStatusAndCalibrationFlag() {
        assertEquals(CompassAccuracy.UNRELIABLE, CompassAccuracy.fromSensorAccuracy(0))
        assertEquals(CompassAccuracy.LOW, CompassAccuracy.fromSensorAccuracy(1))
        assertEquals(CompassAccuracy.MEDIUM, CompassAccuracy.fromSensorAccuracy(2))
        assertEquals(CompassAccuracy.HIGH, CompassAccuracy.fromSensorAccuracy(3))
        assertEquals(CompassAccuracy.UNKNOWN, CompassAccuracy.fromSensorAccuracy(-1))
        assertEquals(CompassAccuracy.UNKNOWN, CompassAccuracy.fromSensorAccuracy(99))

        assertTrue(CompassAccuracy.UNRELIABLE.needsCalibration)
        assertTrue(CompassAccuracy.LOW.needsCalibration)
        assertTrue(CompassAccuracy.UNKNOWN.needsCalibration)
        assertFalse(CompassAccuracy.MEDIUM.needsCalibration)
        assertFalse(CompassAccuracy.HIGH.needsCalibration)
    }

    @Test
    fun readingToUiStateNormalizesAzimuthAndFiltersNonFiniteFieldStrength() {
        val active =
            CompassReading(
                azimuthDegrees = -45f,
                accuracy = CompassAccuracy.HIGH,
                fieldStrengthMicroTesla = Float.NaN,
            ).toUiState()

        assertEquals(315f, active.azimuthDegrees, EPSILON)
        assertEquals(CardinalDirection.NW, active.cardinal)
        assertEquals(CompassAccuracy.HIGH, active.accuracy)
        assertNull(active.fieldStrengthMicroTesla)
    }

    private companion object {
        const val EPSILON = 0.001f
    }
}
