package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind

private const val MERGED_SOURCE_SEPARATOR = "|"

/**
 * Room representation of a deduplicated [Shelter] from CP-3 approved sources.
 */
@Entity(tableName = "shelters")
data class ShelterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: ShelterKind,
    val latitude: Double,
    val longitude: Double,
    val address: String? = null,
    val phone: String? = null,
    val workingHours: String? = null,
    val capacity: Int? = null,
    val areaSqm: Double? = null,
    val access24h: Boolean? = null,
    val accessible: Boolean? = null,
    val sourceId: String,
    val sourcePublisher: String,
    val sourceUrl: String,
    val datasetDate: String,
    val isStale: Boolean = false,
    val isMonitoringSnapshot: Boolean = false,
    val mergedSourceIds: String = "",
)

/**
 * Durable conditional-HTTP sync metadata for one approved shelter source.
 */
@Entity(tableName = "shelter_sync_state")
data class ShelterSyncStateEntity(
    @PrimaryKey val sourceId: String,
    val etag: String? = null,
    val lastModified: String? = null,
    val datasetDate: String,
    val recordCount: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val lastStatus: String = "",
)

/** Converts a stored shelter row into the shared domain model. */
fun ShelterEntity.toModel(): Shelter =
    Shelter(
        id = id,
        name = name,
        kind = kind,
        location = GeoPoint(latitude = latitude, longitude = longitude),
        address = address,
        phone = phone,
        workingHours = workingHours,
        capacity = capacity,
        areaSqm = areaSqm,
        access24h = access24h,
        accessible = accessible,
        sourceId = sourceId,
        sourcePublisher = sourcePublisher,
        sourceUrl = sourceUrl,
        datasetDate = datasetDate,
        isStale = isStale,
        isMonitoringSnapshot = isMonitoringSnapshot,
        mergedSourceIds =
            if (mergedSourceIds.isBlank()) {
                emptyList()
            } else {
                mergedSourceIds.split(MERGED_SOURCE_SEPARATOR).filter { it.isNotBlank() }
            },
    )

/** Converts a shared domain shelter into a storable Room entity. */
fun Shelter.toEntity(): ShelterEntity =
    ShelterEntity(
        id = id,
        name = name,
        kind = kind,
        latitude = location.latitude,
        longitude = location.longitude,
        address = address,
        phone = phone,
        workingHours = workingHours,
        capacity = capacity,
        areaSqm = areaSqm,
        access24h = access24h,
        accessible = accessible,
        sourceId = sourceId,
        sourcePublisher = sourcePublisher,
        sourceUrl = sourceUrl,
        datasetDate = datasetDate,
        isStale = isStale,
        isMonitoringSnapshot = isMonitoringSnapshot,
        mergedSourceIds = mergedSourceIds.filter { it.isNotBlank() }.joinToString(MERGED_SOURCE_SEPARATOR),
    )
