package ua.stozhar.core.model

/** Kind of shelter or emergency support point shown on the map. */
enum class ShelterKind {
    /** Protective civil-defence structure (storage or radiation shelter). */
    PROTECTIVE_STRUCTURE,

    /** Simplest or primary mobile shelter (often a residential basement). */
    SIMPLE_SHELTER,

    /** Dual-use facility (e.g. underground parking, metro station, basement). */
    DUAL_USE,

    /** Point of Invincibility (heated emergency support point). */
    INVINCIBILITY_POINT,

    /** Shelter-like point from the 2025 Ministry barrier-free monitoring sample. */
    MONITORING_SHELTER,

    /** Fallback for unrecognized values from newer datasets. */
    UNKNOWN,
}

/** Source authority priority used when merging duplicate shelter records. */
enum class ShelterSourcePriority {
    /** Official municipal or regional open-data dataset (preferred on conflict). */
    MUNICIPAL,

    /** Supplementary nationwide accessibility monitoring sample (2025). */
    MINISTRY_MONITORING,
}

/** Data serialization format of an approved open-data shelter source. */
enum class ShelterSourceFormat {
    ARCGIS_JSON,
    LVIV_PROTECTIVE_CSV,
    LVIV_SIMPLE_CSV,
    LVIV_DUAL_USE_CSV,
    CHERNIVTSI_JSON,
    ZAKARPATTIA_GEOJSON,
    MINISTRY_GEOJSON,
}

/**
 * Metadata describing one CP-3 approved open-data shelter source.
 *
 * Only sources approved at owner checkpoint CP-3 (Variant A) may appear in
 * the app allowlist. OSM `amenity=shelter`, DSNS endpoints without permission
 * and `nezlamnist.gov.ua` chatbot scraping are explicitly excluded.
 */
data class ShelterSource(
    val id: String,
    val name: String,
    val publisher: String,
    val license: String,
    val pageUrl: String,
    val downloadUrl: String,
    val format: ShelterSourceFormat,
    val priority: ShelterSourcePriority,
    val defaultDatasetDate: String,
    val isStale: Boolean = false,
    val isMonitoringSnapshot: Boolean = false,
    val requiresBrowserUserAgent: Boolean = false,
    val isEnabledByDefault: Boolean = true,
) {
    init {
        require(id.isNotBlank()) { "Shelter source id must not be blank" }
        require(pageUrl.startsWith("https://")) { "Shelter source pageUrl must use HTTPS" }
        require(downloadUrl.startsWith("https://")) { "Shelter source downloadUrl must use HTTPS" }
    }
}

/**
 * A shelter or Point of Invincibility record from an approved open-data source.
 *
 * Records are deduplicated by proximity and normalized address, preferring
 * municipal datasets over the Ministry barrier-free monitoring snapshot.
 */
data class Shelter(
    val id: String,
    val name: String,
    val kind: ShelterKind,
    val location: GeoPoint,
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
    val mergedSourceIds: List<String> = emptyList(),
) {
    init {
        require(id.isNotBlank()) { "Shelter id must not be blank" }
        require(sourceId.isNotBlank()) { "Shelter sourceId must not be blank" }
        require(sourceUrl.isNotBlank()) { "Shelter sourceUrl must not be blank" }
        require(datasetDate.isNotBlank()) { "Shelter datasetDate must not be blank" }
    }
}
