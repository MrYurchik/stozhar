package ua.stozhar.feature.map

import ua.stozhar.core.database.search.NearestPoiSearch
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import ua.stozhar.core.model.ShelterSourcePriority
import java.util.Locale
import kotlin.math.floor

/** Result of deduplicating and merging shelter records across approved sources. */
data class ShelterDeduplicationResult(
    val shelters: List<Shelter>,
    val mergedDuplicateCount: Int,
)

/**
 * Pure Kotlin deduplicator for shelter records from multiple approved sources.
 *
 * Two records are treated as duplicates when they have the same kind group
 * (shelter vs Point of Invincibility) AND either:
 * - are within [ShelterDefaults.DEDUPE_DISTANCE_METERS] (~50 m) with matching
 *   normalized address, OR
 * - are within [ShelterDefaults.DEDUPE_STRICT_DISTANCE_METERS] (~15 m) when
 *   at least one record lacks an address.
 *
 * On conflict, municipal datasets take priority over the Ministry barrier-free
 * monitoring snapshot. Missing optional fields on the primary record are
 * filled from the duplicate, and all contributing source ids are preserved.
 */
object ShelterDeduplicator {
    // 0.001 deg longitude is >= 68.5 m E-W across Ukraine (44.5N–52.0N) and ~111 m N-S,
    // strictly exceeding ShelterDefaults.DEDUPE_DISTANCE_METERS (50.0 m) so the -1..1
    // neighborhood always contains every pair within merge range.
    private const val CELL_DEGREES = 0.001
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val PUNCTUATION_REGEX = Regex("[^\\p{L}\\p{N}\\s]")
    private val STREET_PREFIX_TOKENS =
        setOf(
            "вулиця",
            "вул",
            "проспект",
            "просп",
            "провулок",
            "пров",
            "бульвар",
            "бульв",
            "площа",
            "пл",
            "буд",
            "б",
        )

    /** Merges duplicate records in [records] deterministically. */
    fun deduplicate(records: List<Shelter>): ShelterDeduplicationResult {
        if (records.size <= 1) {
            return ShelterDeduplicationResult(shelters = records, mergedDuplicateCount = 0)
        }
        // Sort highest authority first so the primary record is always preferred.
        val ordered =
            records.sortedWith(
                compareBy<Shelter> { priorityRank(it.sourceId) }
                    .thenByDescending { it.datasetDate }
                    .thenBy { it.sourceId }
                    .thenBy { it.id },
            )

        val index = DedupeIndex(ordered.size)
        var duplicateCount = 0

        for (candidate in ordered) {
            val candidateAddress = normalizeAddress(candidate.address)
            val cell = gridCell(candidate)
            val matchIndex = index.findMatch(candidate, candidateAddress, cell)
            if (matchIndex >= 0) {
                index.merged[matchIndex] = mergePair(primary = index.merged[matchIndex], secondary = candidate)
                if (index.normalizedAddresses[matchIndex].isEmpty() && candidateAddress.isNotEmpty()) {
                    index.normalizedAddresses[matchIndex] = candidateAddress
                }
                duplicateCount += 1
            } else {
                index.add(candidate, candidateAddress, cell)
            }
        }
        return ShelterDeduplicationResult(shelters = index.merged, mergedDuplicateCount = duplicateCount)
    }

    /** Normalizes an address string for duplicate comparison. */
    fun normalizeAddress(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .lowercase(Locale.ROOT)
            .let { PUNCTUATION_REGEX.replace(it, " ") }
            .split(WHITESPACE_REGEX)
            .filter { token -> token.isNotEmpty() && token !in STREET_PREFIX_TOKENS }
            .joinToString(" ")
    }

    private class DedupeIndex(
        initialCapacity: Int,
    ) {
        val buckets = HashMap<GridCell, MutableList<Int>>()
        val merged = ArrayList<Shelter>(initialCapacity)
        val normalizedAddresses = ArrayList<String>(initialCapacity)

        fun add(
            shelter: Shelter,
            normalizedAddress: String,
            cell: GridCell,
        ) {
            val newIndex = merged.size
            merged.add(shelter)
            normalizedAddresses.add(normalizedAddress)
            buckets.getOrPut(cell) { mutableListOf() }.add(newIndex)
        }

        fun findMatch(
            candidate: Shelter,
            candidateAddress: String,
            cell: GridCell,
        ): Int {
            for (dLat in -1..1) {
                for (dLon in -1..1) {
                    val indices = buckets[GridCell(cell.lat + dLat, cell.lon + dLon)] ?: continue
                    val hit = firstDuplicateInBucket(indices, candidate, candidateAddress)
                    if (hit >= 0) return hit
                }
            }
            return -1
        }

        private fun firstDuplicateInBucket(
            indices: List<Int>,
            candidate: Shelter,
            candidateAddress: String,
        ): Int =
            indices.firstOrNull { index ->
                areDuplicates(merged[index], normalizedAddresses[index], candidate, candidateAddress)
            } ?: -1
    }

    private fun areDuplicates(
        existing: Shelter,
        existingAddress: String,
        candidate: Shelter,
        candidateAddress: String,
    ): Boolean {
        val sameGroup = isInvincibilityPoint(existing.kind) == isInvincibilityPoint(candidate.kind)
        if (!sameGroup) return false
        val distance = NearestPoiSearch.haversineMeters(existing.location, candidate.location)
        val bothHaveAddress = existingAddress.isNotEmpty() && candidateAddress.isNotEmpty()
        return if (distance > ShelterDefaults.DEDUPE_DISTANCE_METERS) {
            false
        } else if (bothHaveAddress) {
            existingAddress == candidateAddress
        } else {
            distance <= ShelterDefaults.DEDUPE_STRICT_DISTANCE_METERS
        }
    }

    private fun mergePair(
        primary: Shelter,
        secondary: Shelter,
    ): Shelter {
        val combinedSources =
            buildList {
                add(primary.sourceId)
                addAll(primary.mergedSourceIds)
                if (secondary.sourceId != primary.sourceId) {
                    add(secondary.sourceId)
                }
                addAll(secondary.mergedSourceIds)
            }.distinct().filter { it != primary.sourceId }

        return primary.copy(
            name = primary.name.ifBlank { secondary.name },
            address = primary.address?.takeIf { it.isNotBlank() } ?: secondary.address,
            phone = primary.phone?.takeIf { it.isNotBlank() } ?: secondary.phone,
            workingHours = primary.workingHours?.takeIf { it.isNotBlank() } ?: secondary.workingHours,
            capacity = primary.capacity ?: secondary.capacity,
            areaSqm = primary.areaSqm ?: secondary.areaSqm,
            access24h = primary.access24h ?: secondary.access24h,
            accessible = primary.accessible ?: secondary.accessible,
            mergedSourceIds = combinedSources,
        )
    }

    private fun priorityRank(sourceId: String): Int =
        when (ShelterSourceRegistry.priorityOf(sourceId)) {
            ShelterSourcePriority.MUNICIPAL -> 0
            ShelterSourcePriority.MINISTRY_MONITORING -> 1
        }

    private fun isInvincibilityPoint(kind: ShelterKind): Boolean = kind == ShelterKind.INVINCIBILITY_POINT

    private fun gridCell(shelter: Shelter): GridCell =
        GridCell(
            lat = floor(shelter.location.latitude / CELL_DEGREES).toLong(),
            lon = floor(shelter.location.longitude / CELL_DEGREES).toLong(),
        )

    private data class GridCell(
        val lat: Long,
        val lon: Long,
    )
}
