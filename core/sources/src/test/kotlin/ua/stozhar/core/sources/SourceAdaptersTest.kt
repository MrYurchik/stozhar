package ua.stozhar.core.sources

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal

class SourceAdaptersTest {
    private val adapters =
        SourceAdapters.create(
            client = OkHttpClient(),
            userAgent = "Stozhar/0.1.0 (Android)",
            appVersionProvider = { "0.1.0" },
        )

    private fun bundledEntry(): BundledEntry =
        BundledEntry(
            id = "bundled-guides",
            packId = "guides",
            packType = PackType.GUIDES,
            dataSource =
                DataSource(
                    id = "bundled-guides",
                    type = SourceType.BUNDLED,
                    updateSignal = UpdateSignal.APP_VERSION,
                    license = "Per guide source",
                    attribution = "MoH Ukraine",
                ),
        )

    @Test
    fun `dispatches bundled entries to the app version adapter`() {
        val result = runBlocking { adapters.check(bundledEntry()) }

        assertEquals("0.1.0", result.version.value)
        assertNull(result.version.sizeBytes)
        assertNull(result.url)
    }

    @Test
    fun `rejects a blank app version for bundled entries`() {
        val blankVersion =
            SourceAdapters.create(
                client = OkHttpClient(),
                userAgent = "Stozhar/0.1.0 (Android)",
                appVersionProvider = { " " },
            )

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { blankVersion.check(bundledEntry()) }
        }
    }
}
