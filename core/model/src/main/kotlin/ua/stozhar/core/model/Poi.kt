package ua.stozhar.core.model

/** Categories of points of interest supported by the map layer. */
enum class PoiCategory {
    HOSPITAL,
    PHARMACY,
    DRINKING_WATER,
    FUEL,
    POLICE,
    DSNS,
    SHELTER,
    OTHER,
}

/**
 * A point of interest shown on the offline map.
 *
 * [sourceId] references a [DataSource.id] so the UI can show provenance.
 * [name] may be empty when the source has no name for the object; the UI then
 * resolves a localized label from string resources by [category].
 */
data class Poi(
    val id: String,
    val name: String,
    val category: PoiCategory,
    val location: GeoPoint,
    val sourceId: String? = null,
    val address: String? = null,
    val phone: String? = null,
    val openingHours: String? = null,
) {
    init {
        require(id.isNotBlank()) { "POI id must not be blank" }
        require(sourceId == null || sourceId.isNotBlank()) { "POI source id must not be blank when present" }
    }
}
