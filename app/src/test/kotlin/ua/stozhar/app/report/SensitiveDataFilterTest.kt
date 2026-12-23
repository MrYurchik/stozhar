package ua.stozhar.app.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveDataFilterTest {
    @Test
    fun redactsGeoUri() {
        val result = SensitiveDataFilter.redact("open geo:50.4501,30.5234 now")

        assertEquals("open <redacted-coordinates> now", result)
    }

    @Test
    fun redactsLabeledCoordinates() {
        val result = SensitiveDataFilter.redact("lat=50.4501 lon=30.5234 lat: 49.8397")

        assertEquals("lat=<redacted> lon=<redacted> lat=<redacted>", result)
    }

    @Test
    fun redactsDecimalCoordinatePairs() {
        val result = SensitiveDataFilter.redact("point 50.4501, 30.5234 saved")

        assertEquals("point <redacted-coordinates> saved", result)
    }

    @Test
    fun keepsNormalMessagesIntact() {
        val message = "report export completed in 42 ms"

        assertEquals(message, SensitiveDataFilter.redact(message))
    }

    @Test
    fun collapsesControlCharactersIntoSpaces() {
        val result = SensitiveDataFilter.redact("line one\nline two\r\nline three\tend")

        assertFalse(result.contains('\n'))
        assertFalse(result.contains('\r'))
        assertFalse(result.contains('\t'))
        assertTrue(result.startsWith("line one line two"))
        assertTrue(result.endsWith("line three end"))
    }

    @Test
    fun leavesVersionNumbersUntouched() {
        val result = SensitiveDataFilter.redact("version 0.1.0 api 37.0")

        assertEquals("version 0.1.0 api 37.0", result)
    }
}
