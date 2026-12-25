package ua.stozhar.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import ua.stozhar.core.database.search.UkrainianTextNormalizer
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Poi
import ua.stozhar.core.model.PoiCategory

/**
 * Room representation of [Poi].
 *
 * [id] is the source-provided identifier (for example an OpenStreetMap node
 * id), so the table keeps SQLite's implicit `rowid` as the join key of the
 * external content FTS5 table `pois_fts`.
 *
 * [nameSearchText] stores the apostrophe-folded, lowercased version of [name]
 * so name-only FTS5 searches match across all Ukrainian apostrophe variants
 * (`'`, `’`, `ʼ`, etc.) and when the apostrophe is omitted.
 */
@Entity(tableName = "pois")
data class PoiEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: PoiCategory,
    val latitude: Double,
    val longitude: Double,
    val sourceId: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val openingHours: String? = null,
    val nameSearchText: String = UkrainianTextNormalizer.normalizeForSearch(name),
)

/** Converts a stored row into the shared domain model. */
fun PoiEntity.toModel(): Poi =
    Poi(
        id = id,
        name = name,
        category = category,
        location = GeoPoint(latitude = latitude, longitude = longitude),
        sourceId = sourceId,
        address = address,
        phone = phone,
        openingHours = openingHours,
    )

/** Converts a shared domain model into a storable row. */
fun Poi.toEntity(): PoiEntity =
    PoiEntity(
        id = id,
        name = name,
        category = category,
        latitude = location.latitude,
        longitude = location.longitude,
        sourceId = sourceId,
        address = address,
        phone = phone,
        openingHours = openingHours,
    )
