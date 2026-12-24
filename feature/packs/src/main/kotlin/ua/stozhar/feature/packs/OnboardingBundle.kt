package ua.stozhar.feature.packs

import ua.stozhar.core.download.DownloadPolicy
import ua.stozhar.core.download.DownloadRecord
import ua.stozhar.core.download.PackUpdateInfo
import ua.stozhar.core.model.PackState
import ua.stozhar.core.sources.BundledEntry
import ua.stozhar.core.sources.OverpassEntry
import ua.stozhar.core.sources.SourceEntry

/** Identifiers for the three first-run preset data bundles. */
enum class OnboardingBundleId {
    MINIMAL,
    RECOMMENDED,
    FULL,
}

/** Static preset definition mapping a bundle tier to its source-registry pack ids. */
data class OnboardingBundleSpec(
    val id: OnboardingBundleId,
    val packIds: List<String>,
)

/**
 * Preset bundles offered during first-run onboarding.
 *
 * Every pack id references an entry in `core/sources/src/main/assets/sources.json`.
 * AI model picks stay on Apache-2.0 Qwen3 models until the owner decides on Gemma licensing.
 */
object OnboardingBundles {
    val ROUTING_TILE_PACK_IDS: List<String> =
        listOf(
            "routes-e20-n50",
            "routes-e25-n50",
            "routes-e30-n50",
            "routes-e35-n50",
            "routes-e40-n50",
            "routes-e20-n45",
            "routes-e25-n45",
            "routes-e30-n45",
            "routes-e35-n45",
            "routes-e40-n45",
            "routes-e20-n40",
            "routes-e25-n40",
            "routes-e30-n40",
            "routes-e35-n40",
            "routes-e40-n40",
        )

    val MINIMAL: OnboardingBundleSpec =
        OnboardingBundleSpec(
            id = OnboardingBundleId.MINIMAL,
            packIds =
                listOf(
                    "guides",
                    "settlements-ukraine",
                    "map-ukraine",
                ),
        )

    val RECOMMENDED: OnboardingBundleSpec =
        OnboardingBundleSpec(
            id = OnboardingBundleId.RECOMMENDED,
            packIds =
                listOf(
                    "guides",
                    "settlements-ukraine",
                    "map-ukraine",
                    "poi-ukraine",
                    "wikipedia-uk-medicine-mini",
                    "ai-model-qwen3-1-7b-q8",
                ),
        )

    val FULL: OnboardingBundleSpec =
        OnboardingBundleSpec(
            id = OnboardingBundleId.FULL,
            packIds =
                listOf(
                    "guides",
                    "settlements-ukraine",
                    "map-ukraine",
                    "poi-ukraine",
                ) +
                    ROUTING_TILE_PACK_IDS +
                    listOf(
                        "wikipedia-uk-medicine-nopic",
                        "wikipedia-uk-top-nopic",
                        "wikipedia-uk-all-mini",
                        "ai-model-qwen3-4b-q4-k-m",
                    ),
        )

    val ALL: List<OnboardingBundleSpec> = listOf(MINIMAL, RECOMMENDED, FULL)
}

/** Computed storage summary and eligibility for one preset bundle. */
data class OnboardingBundleUiModel(
    val id: OnboardingBundleId,
    val packIds: List<String>,
    val downloadablePackIds: List<String>,
    val totalKnownBytes: Long,
    val remainingDownloadBytes: Long,
    val requiredStorageBytes: Long,
    val unknownSizeCount: Int,
    val missingPackIds: List<String>,
    val fitsStorage: Boolean,
    val shortfallBytes: Long,
    val allInstalled: Boolean,
)

/**
 * Computes preset bundle sizes strictly from `:core:sources` entries and any
 * live [PackUpdateInfo] snapshots, without inventing fallback byte sizes.
 */
object OnboardingBundleCalculator {
    fun buildBundles(
        entries: List<SourceEntry>,
        downloads: List<DownloadRecord>,
        updates: List<PackUpdateInfo>,
        freeStorageBytes: Long,
        headroomBytes: Long = DownloadPolicy.DEFAULT_HEADROOM_BYTES,
    ): List<OnboardingBundleUiModel> {
        val safeFreeBytes = freeStorageBytes.coerceAtLeast(0L)
        val safeHeadroomBytes = headroomBytes.coerceAtLeast(0L)
        val entriesByPackId = entries.associateBy { it.packId }
        val downloadsByPackId = downloads.associateBy { it.packId }
        val updatesByPackId = updates.associateBy { it.packId }

        return OnboardingBundles.ALL.map { spec ->
            val missingPackIds = mutableListOf<String>()
            val downloadablePackIds = mutableListOf<String>()
            var totalKnownBytes = 0L
            var remainingDownloadBytes = 0L
            var unknownSizeCount = 0

            for (packId in spec.packIds) {
                val entry = entriesByPackId[packId]
                if (entry == null) {
                    missingPackIds += packId
                } else if (entry !is BundledEntry && entry !is OverpassEntry) {
                    val sizeBytes = resolveSizeBytes(entry, updatesByPackId[packId])
                    if (sizeBytes != null) {
                        totalKnownBytes += sizeBytes
                    }
                    val isInstalled = downloadsByPackId[packId]?.state == PackState.INSTALLED
                    if (!isInstalled) {
                        downloadablePackIds += packId
                        if (sizeBytes != null) {
                            remainingDownloadBytes += sizeBytes
                        } else {
                            unknownSizeCount += 1
                        }
                    }
                }
            }

            val allInstalled = downloadablePackIds.isEmpty()
            val requiredStorageBytes =
                when {
                    allInstalled -> 0L
                    remainingDownloadBytes > 0L -> remainingDownloadBytes + safeHeadroomBytes
                    unknownSizeCount > 0 -> safeHeadroomBytes
                    else -> 0L
                }
            val fitsStorage = requiredStorageBytes <= safeFreeBytes
            val shortfallBytes = (requiredStorageBytes - safeFreeBytes).coerceAtLeast(0L)

            OnboardingBundleUiModel(
                id = spec.id,
                packIds = spec.packIds,
                downloadablePackIds = downloadablePackIds,
                totalKnownBytes = totalKnownBytes,
                remainingDownloadBytes = remainingDownloadBytes,
                requiredStorageBytes = requiredStorageBytes,
                unknownSizeCount = unknownSizeCount,
                missingPackIds = missingPackIds,
                fitsStorage = fitsStorage,
                shortfallBytes = shortfallBytes,
                allInstalled = allInstalled,
            )
        }
    }

    /** Picks the best default preset that fits device free storage, or `null` if none fit. */
    fun recommendedSelection(bundles: List<OnboardingBundleUiModel>): OnboardingBundleId? {
        val fitting = bundles.filter { it.fitsStorage }
        return fitting.firstOrNull { it.id == OnboardingBundleId.RECOMMENDED }?.id
            ?: fitting.firstOrNull { it.id == OnboardingBundleId.MINIMAL }?.id
            ?: fitting.firstOrNull()?.id
    }

    private fun resolveSizeBytes(
        entry: SourceEntry,
        update: PackUpdateInfo?,
    ): Long? =
        update?.availableSizeBytes?.takeIf { it > 0L }
            ?: entry.expectedSizeBytes?.takeIf { it > 0L }
}
