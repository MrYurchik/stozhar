package ua.stozhar.app.version

import org.junit.Assert.assertEquals
import org.junit.Test

class AppVersionTest {
    @Test
    fun `formats version name and code`() {
        assertEquals("0.1.0 (1)", formatAppVersion(AppVersion(name = "0.1.0", code = 1)))
    }

    @Test
    fun `formats multi digit version codes`() {
        assertEquals("1.4.2 (42)", formatAppVersion(AppVersion(name = "1.4.2", code = 42)))
    }
}
