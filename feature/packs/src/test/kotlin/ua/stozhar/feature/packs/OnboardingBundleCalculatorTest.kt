package ua.stozhar.feature.packs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.download.PackUpdateStatus
import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackState
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal
import ua.stozhar.core.sources.BundledEntry
import ua.stozhar.core.sources.HttpFileEntry
import ua.stozhar.core.sources.HuggingFaceEntry
import ua.stozhar.core.sources.KiwixEntry
import ua.stozhar.core.sources.SourceEntry

class OnboardingBundleCalculatorTest {
    @Test
    fun `computes sizes from source entries and tracks unknown kiwix sizes`() {
        val entries = sampleRegistry()
        val bundles =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = emptyList(),
                updates = emptyList(),
                freeStorageBytes = 20L * 1024 * 1024 * 1024,
                headroomBytes = 100L,
            )

        val minimal = bundles.first { it.id == OnboardingBundleId.MINIMAL }
        assertEquals(876_383_286L, minimal.totalKnownBytes)
        assertEquals(876_383_286L, minimal.remainingDownloadBytes)
        assertEquals(876_383_386L, minimal.requiredStorageBytes)
        assertEquals(0, minimal.unknownSizeCount)
        assertTrue(minimal.missingPackIds.isEmpty())
        assertTrue(minimal.fitsStorage)

        val recommended = bundles.first { it.id == OnboardingBundleId.RECOMMENDED }
        assertEquals(2_980_260_566L, recommended.totalKnownBytes)
        assertEquals(1, recommended.unknownSizeCount)
        assertTrue(recommended.missingPackIds.isEmpty())
        assertTrue(recommended.fitsStorage)

        val full = bundles.first { it.id == OnboardingBundleId.FULL }
        assertEquals(3_643_114_806L + FULL_ROUTES_BYTES, full.totalKnownBytes)
        assertEquals(3, full.unknownSizeCount)
        assertTrue(full.missingPackIds.isEmpty())
        assertTrue(full.fitsStorage)
    }

    @Test
    fun `uses live update size when available and excludes installed packs`() {
        val entries = sampleRegistry()
        val downloads =
            listOf(
                DownloadRecord(
                    packId = "map-ukraine",
                    sourceId = "mapsforge-map-ukraine",
                    url = "https://example.org/ukraine.map",
                    fileName = "ukraine.map",
                    versionValue = "v1",
                    totalBytes = 873_985_569L,
                    downloadedBytes = 873_985_569L,
                    state = PackState.INSTALLED,
                ),
            )
        val updates =
            listOf(
                PackUpdateInfo(
                    packId = "wikipedia-uk-medicine-mini",
                    sourceId = "kiwix-wikipedia-uk-medicine-mini",
                    status = PackUpdateStatus.UP_TO_DATE,
                    availableSizeBytes = 27_038_867L,
                ),
            )

        val bundles =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = downloads,
                updates = updates,
                freeStorageBytes = 10L * 1024 * 1024 * 1024,
                headroomBytes = 0L,
            )

        val minimal = bundles.first { it.id == OnboardingBundleId.MINIMAL }
        assertEquals(2_397_717L, minimal.remainingDownloadBytes)
        assertEquals(listOf("settlements-ukraine"), minimal.downloadablePackIds)

        val recommended = bundles.first { it.id == OnboardingBundleId.RECOMMENDED }
        assertEquals(0, recommended.unknownSizeCount)
        assertEquals(
            2_397_717L + 269_451_264L + 27_038_867L + 1_834_426_016L,
            recommended.remainingDownloadBytes,
        )
    }

    @Test
    fun `blocks bundles exceeding free storage at exact boundary`() {
        val entries = sampleRegistry()
        val headroom = 32L * 1024 * 1024
        val minimalNeeded = 876_383_286L + headroom

        val exactFit =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = emptyList(),
                updates = emptyList(),
                freeStorageBytes = minimalNeeded,
                headroomBytes = headroom,
            )
        assertTrue(exactFit.first { it.id == OnboardingBundleId.MINIMAL }.fitsStorage)
        assertFalse(exactFit.first { it.id == OnboardingBundleId.RECOMMENDED }.fitsStorage)
        assertFalse(exactFit.first { it.id == OnboardingBundleId.FULL }.fitsStorage)
        assertEquals(OnboardingBundleId.MINIMAL, OnboardingBundleCalculator.recommendedSelection(exactFit))

        val oneByteShort =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = emptyList(),
                updates = emptyList(),
                freeStorageBytes = minimalNeeded - 1L,
                headroomBytes = headroom,
            )
        val minimalBlocked = oneByteShort.first { it.id == OnboardingBundleId.MINIMAL }
        assertFalse(minimalBlocked.fitsStorage)
        assertEquals(1L, minimalBlocked.shortfallBytes)
        assertNull(OnboardingBundleCalculator.recommendedSelection(oneByteShort))
    }

    @Test
    fun `all installed bundle requires zero extra storage`() {
        val entries = sampleRegistry()
        val downloads =
            listOf("settlements-ukraine", "map-ukraine").map { packId ->
                DownloadRecord(
                    packId = packId,
                    sourceId = "src-$packId",
                    url = "https://example.org/$packId",
                    fileName = "$packId.bin",
                    versionValue = "v1",
                    totalBytes = 100L,
                    downloadedBytes = 100L,
                    state = PackState.INSTALLED,
                )
            }
        val bundles =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = downloads,
                updates = emptyList(),
                freeStorageBytes = 0L,
                headroomBytes = 32L * 1024 * 1024,
            )
        val minimal = bundles.first { it.id == OnboardingBundleId.MINIMAL }
        assertTrue(minimal.allInstalled)
        assertEquals(0L, minimal.requiredStorageBytes)
        assertTrue(minimal.fitsStorage)
    }

    @Test
    fun `all unknown size downloadable bundle requires headroom storage`() {
        val entries = sampleRegistry()
        val headroom = 32L * 1024 * 1024
        val downloads =
            listOf(
                "settlements-ukraine",
                "map-ukraine",
                "poi-ukraine",
                "ai-model-qwen3-1-7b-q8",
            ).map { packId ->
                DownloadRecord(
                    packId = packId,
                    sourceId = "src-$packId",
                    url = "https://example.org/$packId",
                    fileName = "$packId.bin",
                    versionValue = "v1",
                    totalBytes = 100L,
                    downloadedBytes = 100L,
                    state = PackState.INSTALLED,
                )
            }

        val insufficient =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = downloads,
                updates = emptyList(),
                freeStorageBytes = 0L,
                headroomBytes = headroom,
            )
        val recommendedInsufficient = insufficient.first { it.id == OnboardingBundleId.RECOMMENDED }
        assertFalse(recommendedInsufficient.allInstalled)
        assertEquals(0L, recommendedInsufficient.remainingDownloadBytes)
        assertEquals(1, recommendedInsufficient.unknownSizeCount)
        assertEquals(headroom, recommendedInsufficient.requiredStorageBytes)
        assertFalse(recommendedInsufficient.fitsStorage)
        assertEquals(headroom, recommendedInsufficient.shortfallBytes)

        val sufficient =
            OnboardingBundleCalculator.buildBundles(
                entries = entries,
                downloads = downloads,
                updates = emptyList(),
                freeStorageBytes = headroom,
                headroomBytes = headroom,
            )
        val recommendedSufficient = sufficient.first { it.id == OnboardingBundleId.RECOMMENDED }
        assertEquals(headroom, recommendedSufficient.requiredStorageBytes)
        assertTrue(recommendedSufficient.fitsStorage)
        assertEquals(0L, recommendedSufficient.shortfallBytes)
    }

    private fun sampleRegistry(): List<SourceEntry> {
        val routes =
            listOf(
                "routes-e20-n50" to 69_232_785L,
                "routes-e25-n50" to 29_141_288L,
                "routes-e30-n50" to 22_923_326L,
                "routes-e35-n50" to 25_536_130L,
                "routes-e40-n50" to 14_156_576L,
                "routes-e20-n45" to 68_322_399L,
                "routes-e25-n45" to 41_085_178L,
                "routes-e30-n45" to 21_595_170L,
                "routes-e35-n45" to 24_036_647L,
                "routes-e40-n45" to 14_529_354L,
                "routes-e20-n40" to 67_060_075L,
                "routes-e25-n40" to 38_363_291L,
                "routes-e30-n40" to 16_045_853L,
                "routes-e35-n40" to 18_943_915L,
                "routes-e40-n40" to 30_989_556L,
            ).map { (packId, size) -> httpEntry(packId, PackType.ROUTES, size) }

        return listOf(
            BundledEntry(
                id = "bundled-guides",
                packId = "guides",
                packType = PackType.GUIDES,
                dataSource =
                    DataSource(
                        id = "bundled-guides",
                        type = SourceType.BUNDLED,
                        updateSignal = UpdateSignal.APP_VERSION,
                        url = null,
                        license = "MoH/DSNS",
                        attribution = "MoH/DSNS",
                    ),
            ),
            httpEntry("settlements-ukraine", PackType.SETTLEMENTS, 2_397_717L),
            httpEntry("map-ukraine", PackType.MAP, 873_985_569L),
            httpEntry("poi-ukraine", PackType.POI, 269_451_264L),
            kiwixEntry("wikipedia-uk-medicine-mini", "wikipedia_uk_medicine", "mini"),
            kiwixEntry("wikipedia-uk-medicine-nopic", "wikipedia_uk_medicine", "nopic"),
            kiwixEntry("wikipedia-uk-top-nopic", "wikipedia_uk_top", "nopic"),
            kiwixEntry("wikipedia-uk-all-mini", "wikipedia_uk_all", "mini"),
            hfEntry("ai-model-qwen3-1-7b-q8", 1_834_426_016L),
            hfEntry("ai-model-qwen3-4b-q4-k-m", 2_497_280_256L),
        ) + routes
    }

    private fun httpEntry(
        packId: String,
        packType: PackType,
        sizeBytes: Long,
    ): HttpFileEntry =
        HttpFileEntry(
            id = "src-$packId",
            packId = packId,
            packType = packType,
            dataSource =
                DataSource(
                    id = "src-$packId",
                    type = SourceType.HTTP_FILE,
                    updateSignal = UpdateSignal.HTTP_ETAG,
                    url = "https://example.org/$packId",
                    license = "ODbL",
                    attribution = "OSM",
                ),
            fileName = "$packId.bin",
            expectedSizeBytes = sizeBytes,
        )

    private fun kiwixEntry(
        packId: String,
        catalogName: String,
        flavour: String,
    ): KiwixEntry =
        KiwixEntry(
            id = "kiwix-$packId",
            packId = packId,
            packType = PackType.WIKIPEDIA,
            dataSource =
                DataSource(
                    id = "kiwix-$packId",
                    type = SourceType.KIWIX_CATALOG,
                    updateSignal = UpdateSignal.CATALOG_DATE,
                    url = "https://library.kiwix.org/catalog/v2/entries",
                    license = "CC BY-SA 4.0",
                    attribution = "Wikipedia",
                ),
            catalogName = catalogName,
            flavour = flavour,
        )

    private fun hfEntry(
        packId: String,
        sizeBytes: Long,
    ): HuggingFaceEntry =
        HuggingFaceEntry(
            id = "hf-$packId",
            packId = packId,
            packType = PackType.AI_MODEL,
            dataSource =
                DataSource(
                    id = "hf-$packId",
                    type = SourceType.HUGGING_FACE,
                    updateSignal = UpdateSignal.REVISION_SHA256,
                    url = "https://huggingface.co/Qwen/repo/resolve/abc/model.gguf",
                    license = "Apache-2.0",
                    attribution = "Qwen",
                ),
            repoId = "Qwen/repo",
            revision = "abc",
            fileName = "model.gguf",
            expectedSizeBytes = sizeBytes,
        )

    private companion object {
        const val FULL_ROUTES_BYTES = 501_961_543L
    }
}
