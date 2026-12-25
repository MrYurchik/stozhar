package ua.stozhar.feature.map

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.Shelter
import ua.stozhar.core.model.ShelterKind
import ua.stozhar.core.model.ShelterSource
import ua.stozhar.core.model.ShelterSourceFormat

/**
 * Pure Kotlin parsers for every CP-3 approved open-data shelter format.
 *
 * Records missing valid finite WGS84 coordinates are skipped because the map
 * layer only displays geolocated entries. All values are kept verbatim from
 * the original dataset (no translation or invention).
 */
@Suppress("TooManyFunctions")
object ShelterParsers {
    private const val MIN_LAT = -90.0
    private const val MAX_LAT = 90.0
    private const val MIN_LON = -180.0
    private const val MAX_LON = 180.0
    private const val MIN_GEOJSON_COORDS = 2
    private const val DEFAULT_DATE_LENGTH = 10
    private const val HTML_PREFIX_LENGTH = 64
    private val DEFAULT_CKAN_FORMATS = setOf("geojson", "json", "csv")
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses [raw] according to [source]'s declared format. */
    fun parse(
        source: ShelterSource,
        raw: String,
        datasetDate: String = source.defaultDatasetDate,
    ): List<Shelter> {
        if (raw.isBlank()) return emptyList()
        require(!looksLikeHtml(raw)) { "HTML payload is not valid shelter data for ${source.id}" }
        return when (source.format) {
            ShelterSourceFormat.ARCGIS_JSON -> parseArcGis(source, raw, datasetDate)
            ShelterSourceFormat.LVIV_PROTECTIVE_CSV -> parseLvivProtectiveCsv(source, raw, datasetDate)
            ShelterSourceFormat.LVIV_SIMPLE_CSV -> parseLvivSimpleCsv(source, raw, datasetDate)
            ShelterSourceFormat.LVIV_DUAL_USE_CSV -> parseLvivDualUseCsv(source, raw, datasetDate)
            ShelterSourceFormat.CHERNIVTSI_JSON -> parseChernivtsiJson(source, raw, datasetDate)
            ShelterSourceFormat.ZAKARPATTIA_GEOJSON -> parseZakarpattiaGeoJson(source, raw, datasetDate)
            ShelterSourceFormat.MINISTRY_GEOJSON -> parseMinistryGeoJson(source, raw, datasetDate)
        }
    }

    /** Returns true when [raw] starts like an HTML document rather than structured data. */
    fun looksLikeHtml(raw: String): Boolean {
        val prefix =
            raw
                .removePrefix("\uFEFF")
                .trimStart()
                .take(HTML_PREFIX_LENGTH)
                .lowercase()
        return prefix.startsWith("<!doctype html") ||
            prefix.startsWith("<html") ||
            prefix.startsWith("<head")
    }

    /** Returns true when [contentType] indicates an HTML/XHTML response. */
    fun isHtmlContentType(contentType: String?): Boolean {
        val normalized =
            contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase()
                .orEmpty()
        return normalized == "text/html" || normalized == "application/xhtml+xml"
    }

    /**
     * Extracts a direct machine-readable resource URL from a CKAN `package_show`
     * wrapper if [raw] matches that envelope, otherwise returns `null`.
     */
    internal fun resolveCkanResourceUrl(
        raw: String,
        preferredFormats: Set<String> = DEFAULT_CKAN_FORMATS,
    ): String? {
        val root = runCatching { json.parseToJsonElement(raw) as? JsonObject }.getOrNull()
        val resources = (root?.get("result") as? JsonObject)?.get("resources") as? JsonArray
        return resources
            ?.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val url = obj.str("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
                val format = obj.str("format")?.lowercase().orEmpty()
                val modified = obj.str("last_modified") ?: obj.str("created") ?: ""
                Triple(url, format, modified)
            }?.filter { (_, format, _) -> format in preferredFormats }
            ?.sortedByDescending { (_, _, modified) -> modified }
            ?.firstOrNull()
            ?.first
    }

    private fun parseArcGis(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val features = json.parseToJsonElement(raw).jsonObject["features"]?.jsonArray ?: return emptyList()
        val isInvincibility = source.id == ShelterSourceRegistry.ID_KYIV_INVINCIBILITY
        return features.mapIndexedNotNull { index, element ->
            parseArcGisFeature(source, element.jsonObject, index, isInvincibility, datasetDate)
        }
    }

    private fun parseArcGisFeature(
        source: ShelterSource,
        obj: JsonObject,
        index: Int,
        isInvincibility: Boolean,
        datasetDate: String,
    ): Shelter? {
        val props = (obj["properties"] ?: obj["attributes"])?.jsonObject ?: return null
        val coords =
            geoPointFromGeoJson(obj["geometry"])
                ?: geoPointFromDoubles(props.double("lat"), props.double("long") ?: props.double("lon"))
        return coords?.let { point ->
            val rawId = props.str("globalid") ?: props.str("guid") ?: props.str("objectid") ?: "$index"
            val type = props.str("type")
            Shelter(
                id = "${source.id}:$rawId",
                name = props.str("name_po") ?: type ?: "",
                kind = if (isInvincibility) ShelterKind.INVINCIBILITY_POINT else classifyKyivKind(type),
                location = point,
                address = joinNonBlank(props.str("district"), props.str("address")),
                phone = props.str("tel") ?: props.str("phonenumb"),
                workingHours = props.str("working_time"),
                capacity = props.int("count_people"),
                areaSqm = props.double("square"),
                accessible = parseBooleanFlag(props.str("pandus") ?: props.str("rampant")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
                isStale = source.isStale,
                isMonitoringSnapshot = source.isMonitoringSnapshot,
            )
        }
    }

    private fun parseLvivProtectiveCsv(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val rows = parseCsvRows(raw)
        return rows.mapIndexedNotNull { index, row ->
            val point =
                geoPointFromDoubles(row.double("latitude"), row.double("longitude"))
                    ?: return@mapIndexedNotNull null
            val street = joinNonBlank(row.str("street_type"), row.str("street_name"), row.str("housenumber"), " ")
            val address = joinNonBlank(row.str("settlement"), row.str("district"), street)
            Shelter(
                id = "${source.id}:$index",
                name = row.str("object_type") ?: "",
                kind = ShelterKind.PROTECTIVE_STRUCTURE,
                location = point,
                address = address,
                capacity = row.int("capacity"),
                areaSqm = row.double("area"),
                access24h = parseBooleanFlag(row.str("24/7_access")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
            )
        }
    }

    private fun parseLvivSimpleCsv(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val rows = parseCsvRows(raw)
        return rows.mapIndexedNotNull { index, row ->
            val point =
                geoPointFromDoubles(row.double("lat"), row.double("lon"))
                    ?: return@mapIndexedNotNull null
            val rawId = row.str("uid") ?: "$index"
            val street =
                joinNonBlank(
                    row.str("addressThoroughfare"),
                    row.str("addressLocatorDesignator"),
                    row.str("addressLocatorBuilding"),
                    " ",
                )
            val address = joinNonBlank(row.str("addressPostName"), street)
            Shelter(
                id = "${source.id}:$rawId",
                name = row.str("object") ?: "",
                kind = ShelterKind.SIMPLE_SHELTER,
                location = point,
                address = address,
                capacity = row.int("capacity"),
                areaSqm = row.double("area"),
                access24h = parseBooleanFlag(row.str("allDayAccess")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
            )
        }
    }

    private fun parseLvivDualUseCsv(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val rows = parseCsvRows(raw)
        return rows.mapIndexedNotNull { index, row ->
            val point =
                geoPointFromDoubles(
                    lat = row.double("lat") ?: row.double("latitude"),
                    lon = row.double("lon") ?: row.double("longitude"),
                ) ?: return@mapIndexedNotNull null
            val street =
                joinNonBlank(
                    row.str("addressThoroughfare"),
                    row.str("addressLocatorDesignator"),
                    row.str("addressLocatorBuilding"),
                    " ",
                ) ?: joinNonBlank(
                    row.str("street_type"),
                    row.str("street_name"),
                    row.str("housenumber"),
                    " ",
                )
            val address = joinNonBlank(row.str("addressPostName") ?: row.str("settlement"), street)
            Shelter(
                id = "${source.id}:$index",
                name = row.str("object_type") ?: row.str("object") ?: "",
                kind = ShelterKind.DUAL_USE,
                location = point,
                address = address,
                capacity = row.int("capacity"),
                areaSqm = row.double("area"),
                access24h = parseBooleanFlag(row.str("24/7_access") ?: row.str("allDayAccess")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
            )
        }
    }

    private fun parseChernivtsiJson(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val root = json.parseToJsonElement(raw)
        val array =
            when (root) {
                is JsonArray -> root
                is JsonObject -> root["features"]?.jsonArray ?: root["items"]?.jsonArray
                else -> null
            } ?: return emptyList()
        return array.mapIndexedNotNull { index, element ->
            val obj = element.jsonObject
            val props = obj["properties"]?.jsonObject ?: obj
            val point =
                geoPointFromDoubles(
                    props.double("Lat") ?: props.double("lat"),
                    props.double("Long") ?: props.double("long") ?: props.double("lon"),
                ) ?: geoPointFromGeoJson(obj["geometry"])
                    ?: return@mapIndexedNotNull null
            val address =
                joinNonBlank(
                    props.str("addressPostName") ?: props.str("addressAdminUnitL2"),
                    props.str("addressThoroughfare"),
                    props.str("addressLocatorDesignator"),
                )
            Shelter(
                id = "${source.id}:$index",
                name = props.str("name") ?: "",
                kind = ShelterKind.INVINCIBILITY_POINT,
                location = point,
                address = address,
                workingHours = props.str("timeWork"),
                capacity = props.int("capacityPeople"),
                areaSqm = props.double("area"),
                accessible = parseBooleanFlag(props.str("accessibilityPeople")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
            )
        }
    }

    private fun parseZakarpattiaGeoJson(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val root = json.parseToJsonElement(raw).jsonObject
        val isCkanEnvelope = root["result"] is JsonObject && root["success"] != null
        require(!isCkanEnvelope) { "CKAN package_show envelope is not a GeoJSON FeatureCollection" }
        val features = root["features"]?.jsonArray ?: return emptyList()
        return features.mapIndexedNotNull { index, element ->
            val obj = element.jsonObject
            val props = obj["properties"]?.jsonObject ?: return@mapIndexedNotNull null
            val point = geoPointFromGeoJson(obj["geometry"]) ?: return@mapIndexedNotNull null
            val rawId = props.str("Number") ?: "$index"
            val address = joinNonBlank(props.str("Rajon"), props.str("City"), props.str("Adress"))
            Shelter(
                id = "${source.id}:$rawId:$index",
                name = props.str("Name") ?: "",
                kind = ShelterKind.PROTECTIVE_STRUCTURE,
                location = point,
                address = address,
                capacity = props.int("People"),
                areaSqm = props.double("Area"),
                accessible = parseBooleanFlag(props.str("Bezbar")),
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = datasetDate,
                isStale = true,
            )
        }
    }

    private fun parseMinistryGeoJson(
        source: ShelterSource,
        raw: String,
        datasetDate: String,
    ): List<Shelter> {
        val root = json.parseToJsonElement(raw).jsonObject
        val features = root["features"]?.jsonArray ?: return emptyList()
        return features.mapIndexedNotNull { index, element ->
            val obj = element.jsonObject
            val props = obj["properties"]?.jsonObject ?: return@mapIndexedNotNull null
            val point =
                geoPointFromDoubles(props.double("lat"), props.double("lon"))
                    ?: geoPointFromGeoJson(obj["geometry"])
                    ?: return@mapIndexedNotNull null
            val rawId = props.str("id") ?: "$index"
            val street = joinNonBlank(props.str("addressThoroughfare"), props.str("addressLocatorDesignator"), " ")
            val address = joinNonBlank(props.str("addressPostName"), street)
            val surveyDate = props.str("updateDate")?.take(DEFAULT_DATE_LENGTH) ?: datasetDate
            Shelter(
                id = "${source.id}:$rawId",
                name = props.str("title") ?: "",
                kind = ShelterKind.MONITORING_SHELTER,
                location = point,
                address = address,
                accessible = (props.double("rating") ?: 0.0) > 0.0,
                sourceId = source.id,
                sourcePublisher = source.publisher,
                sourceUrl = source.pageUrl,
                datasetDate = surveyDate,
                isMonitoringSnapshot = true,
            )
        }
    }

    private fun classifyKyivKind(type: String?): ShelterKind {
        val value = type?.lowercase().orEmpty()
        return when {
            "найпрост" in value || "мобільн" in value -> ShelterKind.SIMPLE_SHELTER
            "подвійн" in value || "метро" in value -> ShelterKind.DUAL_USE
            "сховищ" in value || "пру" in value || "захисн" in value -> ShelterKind.PROTECTIVE_STRUCTURE
            else -> ShelterKind.SIMPLE_SHELTER
        }
    }

    private fun geoPointFromGeoJson(geometry: JsonElement?): GeoPoint? {
        val coords = (geometry as? JsonObject)?.get("coordinates") as? JsonArray
        return if (coords != null && coords.size >= MIN_GEOJSON_COORDS) {
            val lon = (coords[0] as? JsonPrimitive)?.doubleOrNull
            val lat = (coords[1] as? JsonPrimitive)?.doubleOrNull
            geoPointFromDoubles(lat, lon)
        } else {
            null
        }
    }

    private fun geoPointFromDoubles(
        lat: Double?,
        lon: Double?,
    ): GeoPoint? {
        val validLat = lat?.takeIf { it.isFinite() && it in MIN_LAT..MAX_LAT }
        val validLon = lon?.takeIf { it.isFinite() && it in MIN_LON..MAX_LON }
        return if (validLat != null && validLon != null) {
            GeoPoint(latitude = validLat, longitude = validLon)
        } else {
            null
        }
    }

    private fun parseBooleanFlag(raw: String?): Boolean? {
        val normalized = raw?.trim()?.lowercase().orEmpty()
        return when (normalized) {
            "1", "true", "yes", "так", "є", "наявний", "+" -> true
            "0", "false", "no", "ні", "немає", "відсутній", "-" -> false
            else -> null
        }
    }

    private fun joinNonBlank(
        a: String?,
        b: String?,
        c: String? = null,
        separator: String = ", ",
    ): String? =
        listOfNotNull(a, b, c)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(separator)
            .ifBlank { null }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.ifBlank { null }

    private fun JsonObject.double(key: String): Double? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.doubleOrNull ?: primitive.contentOrNull
            ?.trim()
            ?.replace(',', '.')
            ?.toDoubleOrNull()
    }

    private fun JsonObject.int(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.contentOrNull?.trim()?.toIntOrNull()
    }

    private fun Map<String, String>.str(key: String): String? =
        this[key]?.trim()?.takeUnless { it.isEmpty() || it.equals("null", ignoreCase = true) }

    private fun Map<String, String>.double(key: String): Double? =
        this[key]?.trim()?.replace(',', '.')?.toDoubleOrNull()

    private fun Map<String, String>.int(key: String): Int? = this[key]?.trim()?.toIntOrNull()

    /** Minimal RFC-4180 CSV parser returning rows keyed by header column name. */
    internal fun parseCsvRows(raw: String): List<Map<String, String>> {
        val cleaned = raw.removePrefix("\uFEFF")
        val records = splitCsvRecords(cleaned)
        if (records.size < 2) return emptyList()
        val header = records.first().map { it.trim() }
        return records.drop(1).mapNotNull { fields ->
            if (fields.all { it.isBlank() }) return@mapNotNull null
            LinkedHashMap<String, String>().apply {
                header.forEachIndexed { index, column ->
                    if (column.isNotEmpty()) {
                        put(column, fields.getOrElse(index) { "" })
                    }
                }
            }
        }
    }

    private fun splitCsvRecords(text: String): List<List<String>> {
        val state = CsvParserState()
        var index = 0
        while (index < text.length) {
            index += state.consume(text, index)
        }
        state.finish()
        return state.rows
    }

    private class CsvParserState {
        val rows = mutableListOf<List<String>>()
        private var currentRow = mutableListOf<String>()
        private val currentField = StringBuilder()
        private var inQuotes = false

        fun consume(
            text: String,
            index: Int,
        ): Int {
            val ch = text[index]
            val next = text.getOrNull(index + 1)
            return when {
                ch == '"' -> {
                    consumeQuote(next)
                }

                ch == ',' && !inQuotes -> {
                    flushField()
                    1
                }

                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    consumeNewline(ch, next)
                }

                else -> {
                    currentField.append(ch)
                    1
                }
            }
        }

        fun finish() {
            if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
                flushRow()
            }
        }

        private fun consumeQuote(next: Char?): Int =
            if (inQuotes && next == '"') {
                currentField.append('"')
                2
            } else {
                inQuotes = !inQuotes
                1
            }

        private fun consumeNewline(
            ch: Char,
            next: Char?,
        ): Int {
            flushRow()
            return if (ch == '\r' && next == '\n') 2 else 1
        }

        private fun flushField() {
            currentRow.add(currentField.toString())
            currentField.setLength(0)
        }

        private fun flushRow() {
            flushField()
            rows.add(currentRow)
            currentRow = mutableListOf()
        }
    }
}
