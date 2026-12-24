package ua.stozhar.core.database.poi

import ua.stozhar.core.database.entity.PoiEntity
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.PoiCategory

/**
 * Maps raw OpenStreetMap tags from a Mapsforge `.poi` pack to Stozhar POI
 * rows.
 *
 * Mapsforge stores tags as `key=value` pairs separated by `\r` inside the
 * `poi_data.data` column. Only the categories required by the map POI layer
 * are recognized: hospitals (including clinics), pharmacies, drinking water,
 * fuel stations, police stations and DSNS fire stations. Values are kept
 * verbatim from OpenStreetMap — no translation or normalization happens.
 */
object PoiTagMapper {
    private const val TAG_SEPARATOR = '\r'
    private const val LINE_SEPARATOR = '\n'
    private const val KEY_VALUE_SEPARATOR = '='
    private const val LIST_SEPARATOR = ';'
    private const val ADDRESS_PART_SEPARATOR = ", "

    private const val KEY_NAME_UK = "name:uk"
    private const val KEY_NAME = "name"
    private const val KEY_OFFICIAL_NAME = "official_name"
    private const val KEY_BRAND = "brand"
    private const val KEY_OPERATOR = "operator"
    private const val KEY_AMENITY = "amenity"
    private const val KEY_HEALTHCARE = "healthcare"
    private const val KEY_MAN_MADE = "man_made"
    private const val KEY_ADDR_STREET = "addr:street"
    private const val KEY_ADDR_HOUSENUMBER = "addr:housenumber"
    private const val KEY_ADDR_CITY = "addr:city"
    private const val KEY_ADDR_FULL = "addr:full"
    private const val KEY_PHONE = "phone"
    private const val KEY_CONTACT_PHONE = "contact:phone"
    private const val KEY_OPENING_HOURS = "opening_hours"

    private const val AMENITY_HOSPITAL = "hospital"
    private const val AMENITY_CLINIC = "clinic"
    private const val AMENITY_DOCTORS = "doctors"
    private const val AMENITY_PHARMACY = "pharmacy"
    private const val AMENITY_POLICE = "police"
    private const val AMENITY_FIRE_STATION = "fire_station"
    private const val AMENITY_FUEL = "fuel"
    private const val AMENITY_DRINKING_WATER = "drinking_water"
    private const val AMENITY_WATER_POINT = "water_point"
    private const val MAN_MADE_WATER_TAP = "water_tap"
    private const val HEALTHCARE_DOCTOR = "doctor"

    private val HOSPITAL_AMENITIES = setOf(AMENITY_HOSPITAL, AMENITY_CLINIC, AMENITY_DOCTORS)
    private val HOSPITAL_HEALTHCARE = setOf(AMENITY_HOSPITAL, AMENITY_CLINIC, HEALTHCARE_DOCTOR)
    private val PHARMACY_AMENITIES = setOf(AMENITY_PHARMACY)
    private val WATER_AMENITIES = setOf(AMENITY_DRINKING_WATER, AMENITY_WATER_POINT)

    /** Splits the Mapsforge tag payload into a key/value map, keeping the first occurrence. */
    fun parseTags(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val tags = LinkedHashMap<String, String>()
        raw.split(TAG_SEPARATOR, LINE_SEPARATOR).forEach { entry ->
            val separator = entry.indexOf(KEY_VALUE_SEPARATOR)
            if (separator <= 0) return@forEach
            val key = entry.substring(0, separator).trim()
            val value = entry.substring(separator + 1).trim()
            if (key.isNotEmpty() && value.isNotEmpty() && key !in tags) {
                tags[key] = value
            }
        }
        return tags
    }

    /** Resolves the Stozhar category from OSM tags, or `null` for unrelated objects. */
    fun categoryFromTags(tags: Map<String, String>): PoiCategory? {
        val amenities = tokenSet(tags[KEY_AMENITY])
        val healthcare = tokenSet(tags[KEY_HEALTHCARE])
        val manMade = tokenSet(tags[KEY_MAN_MADE])
        return when {
            amenities.any { it in HOSPITAL_AMENITIES } ||
                healthcare.any { it in HOSPITAL_HEALTHCARE } -> PoiCategory.HOSPITAL

            amenities.any { it in PHARMACY_AMENITIES } ||
                healthcare.any { it in PHARMACY_AMENITIES } -> PoiCategory.PHARMACY

            AMENITY_POLICE in amenities -> PoiCategory.POLICE

            AMENITY_FIRE_STATION in amenities -> PoiCategory.DSNS

            AMENITY_FUEL in amenities -> PoiCategory.FUEL

            amenities.any { it in WATER_AMENITIES } || MAN_MADE_WATER_TAP in manMade -> PoiCategory.DRINKING_WATER

            else -> null
        }
    }

    /**
     * Returns the best display name: the Ukrainian `name:uk`, then `name`,
     * then official/brand/operator fallbacks, or an empty string when the
     * object is unnamed (the UI resolves a category label instead).
     */
    fun displayName(tags: Map<String, String>): String =
        listOf(KEY_NAME_UK, KEY_NAME, KEY_OFFICIAL_NAME, KEY_BRAND, KEY_OPERATOR)
            .firstNotNullOfOrNull { key -> tags[key]?.trim()?.takeIf { it.isNotEmpty() } }
            ?: ""

    /** Builds a single-line street address, or `null` when no address tags exist. */
    fun address(tags: Map<String, String>): String? {
        val street = tags[KEY_ADDR_STREET]?.trim().orEmpty()
        val houseNumber = tags[KEY_ADDR_HOUSENUMBER]?.trim().orEmpty()
        val city = tags[KEY_ADDR_CITY]?.trim().orEmpty()
        val full = tags[KEY_ADDR_FULL]?.trim().orEmpty()
        val streetLine =
            when {
                street.isNotEmpty() && houseNumber.isNotEmpty() -> "$street$ADDRESS_PART_SEPARATOR$houseNumber"
                street.isNotEmpty() -> street
                full.isNotEmpty() -> full
                else -> ""
            }
        if (streetLine.isEmpty()) return city.ifEmpty { null }
        return if (city.isNotEmpty() && !streetLine.contains(city)) {
            streetLine + ADDRESS_PART_SEPARATOR + city
        } else {
            streetLine
        }
    }

    /** Returns the primary phone number from `phone` or `contact:phone`. */
    fun phone(tags: Map<String, String>): String? =
        listOf(KEY_PHONE, KEY_CONTACT_PHONE)
            .firstNotNullOfOrNull { key -> tags[key]?.trim()?.takeIf { it.isNotEmpty() } }

    /** Returns the raw OpenStreetMap `opening_hours` expression, if present. */
    fun openingHours(tags: Map<String, String>): String? = tags[KEY_OPENING_HOURS]?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * Builds a [PoiEntity] from [tags] or returns `null` when the object
     * belongs to an unsupported category.
     *
     * [fallbackCategory] is used when the tags themselves do not identify one
     * of the supported categories (for example a pack category that groups
     * related features). [location] must already be a valid [GeoPoint].
     */
    fun toEntity(
        id: String,
        sourceId: String,
        location: GeoPoint,
        tags: Map<String, String>,
        fallbackCategory: PoiCategory? = null,
    ): PoiEntity? {
        val category = categoryFromTags(tags) ?: fallbackCategory ?: return null
        return PoiEntity(
            id = id,
            name = displayName(tags),
            category = category,
            latitude = location.latitude,
            longitude = location.longitude,
            sourceId = sourceId,
            address = address(tags),
            phone = phone(tags),
            openingHours = openingHours(tags),
        )
    }

    private fun tokenSet(value: String?): Set<String> =
        value
            ?.lowercase()
            ?.split(LIST_SEPARATOR)
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.toSet()
            ?: emptySet()
}
