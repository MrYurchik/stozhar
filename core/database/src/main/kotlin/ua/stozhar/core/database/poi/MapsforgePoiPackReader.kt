package ua.stozhar.core.database.poi

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.database.entity.PoiEntity
import ua.stozhar.core.model.GeoPoint
import ua.stozhar.core.model.PoiCategory
import java.io.File

/** Result of reading selected categories from a Mapsforge `.poi` pack. */
data class PoiPackReadResult(
    val pois: List<PoiEntity>,
    val matchedCategories: Set<PoiCategory>,
    val skippedRows: Int,
)

/**
 * Reads POIs of the categories required by the map layer from an offline
 * Mapsforge `.poi` pack (`<filesDir>/packs/poi-ukraine/ukraine.poi`).
 *
 * Mapsforge v5 POI packs are SQLite databases with fixed tables:
 * - `poi_categories(id, name, parent)` — localized category names,
 * - `poi_category_map(id, category)` — category membership,
 * - `poi_data(id, data)` — `key=value` tags separated by `\r`,
 * - `poi_index(id, minLat, maxLat, minLon, maxLon)` — R-Tree coordinates.
 *
 * Categories are resolved by their English name inside `poi_categories` (so
 * numeric ids are never hardcoded) and rows are mapped through [PoiTagMapper].
 * The file is opened read-only and never modified.
 */
class MapsforgePoiPackReader(
    private val driver: SQLiteDriver = BundledSQLiteDriver(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    /** Reads all supported POIs from [packFile] on [ioDispatcher]. */
    suspend fun readPois(
        packFile: File,
        sourceId: String = DEFAULT_SOURCE_ID,
    ): PoiPackReadResult =
        withContext(ioDispatcher) {
            val connection = openConnection(packFile)
            try {
                readFromConnection(connection, sourceId)
            } finally {
                connection.close()
            }
        }

    private fun openConnection(packFile: File): SQLiteConnection {
        val activeDriver = driver
        return if (activeDriver is BundledSQLiteDriver) {
            activeDriver.open(packFile.absolutePath, SQLITE_OPEN_READONLY)
        } else {
            activeDriver.open(packFile.absolutePath)
        }
    }

    private fun readFromConnection(
        connection: SQLiteConnection,
        sourceId: String,
    ): PoiPackReadResult {
        val categoryIds = resolveCategoryIds(connection)
        if (categoryIds.isEmpty()) {
            return PoiPackReadResult(pois = emptyList(), matchedCategories = emptySet(), skippedRows = 0)
        }
        val orderedIds = categoryIds.toSortedMap()
        val pois = LinkedHashMap<String, PoiEntity>()
        var skipped = 0
        val placeholders = List(orderedIds.size) { "?" }.joinToString(", ")
        val sql =
            "SELECT m.id AS poi_id, m.category AS category_id, d.data AS tags, " +
                "i.minLat AS latitude, i.minLon AS longitude " +
                "FROM poi_category_map AS m " +
                "JOIN poi_data AS d ON d.id = m.id " +
                "JOIN poi_index AS i ON i.id = m.id " +
                "WHERE m.category IN ($placeholders) " +
                "ORDER BY m.id"
        connection.prepare(sql).use { statement ->
            orderedIds.keys.forEachIndexed { index, categoryId ->
                statement.bindLong(index + 1, categoryId.toLong())
            }
            while (statement.step()) {
                val entity = readRow(statement, sourceId, orderedIds)
                if (entity == null) {
                    skipped += 1
                } else if (entity.id !in pois) {
                    pois[entity.id] = entity
                }
            }
        }
        return PoiPackReadResult(
            pois = pois.values.toList(),
            matchedCategories = orderedIds.values.toSet(),
            skippedRows = skipped,
        )
    }

    private fun readRow(
        statement: SQLiteStatement,
        sourceId: String,
        categoryIds: Map<Int, PoiCategory>,
    ): PoiEntity? {
        val tags = if (statement.isNull(COLUMN_TAGS)) null else statement.getText(COLUMN_TAGS)
        val location =
            GeoPoint.ofOrNull(
                statement.getDouble(COLUMN_LATITUDE),
                statement.getDouble(COLUMN_LONGITUDE),
            )
        return if (tags == null || location == null) {
            null
        } else {
            PoiTagMapper.toEntity(
                id = "$sourceId/${statement.getLong(COLUMN_POI_ID)}",
                sourceId = sourceId,
                location = location,
                tags = PoiTagMapper.parseTags(tags),
                fallbackCategory = categoryIds[statement.getLong(COLUMN_CATEGORY_ID).toInt()],
            )
        }
    }

    /** Maps pack category ids to app categories using the English category names. */
    private fun resolveCategoryIds(connection: SQLiteConnection): Map<Int, PoiCategory> {
        val resolved = LinkedHashMap<Int, PoiCategory>()
        connection.prepare("SELECT id, name FROM poi_categories").use { statement ->
            while (statement.step()) {
                registerCategoryRow(statement, resolved)
            }
        }
        return resolved
    }

    private fun registerCategoryRow(
        statement: SQLiteStatement,
        resolved: MutableMap<Int, PoiCategory>,
    ) {
        if (statement.isNull(COLUMN_CATEGORY_ROW_NAME)) return
        val categoryId = statement.getLong(COLUMN_CATEGORY_ROW_ID).toInt()
        val category = matchCategory(englishNames(statement.getText(COLUMN_CATEGORY_ROW_NAME)))
        if (category != null && categoryId !in resolved) {
            resolved[categoryId] = category
        }
    }

    private fun matchCategory(englishNames: List<String>): PoiCategory? =
        CATEGORY_NAMES.entries
            .firstOrNull { (_, names) ->
                names.any { expected -> englishNames.any { actual -> actual.equals(expected, ignoreCase = true) } }
            }?.key

    private fun englishNames(localized: String): List<String> {
        val entries =
            localized
                .split(TAG_SEPARATOR, LINE_SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        val english =
            entries
                .filter { it.startsWith(ENGLISH_PREFIX, ignoreCase = true) }
                .map { it.substringAfter(KEY_VALUE_SEPARATOR).trim() }
                .filter { it.isNotEmpty() }
        return english.ifEmpty { listOf(localized.trim()) }
    }

    companion object {
        /** Default provenance id; matches the `mapsforge-poi-ukraine` source entry. */
        const val DEFAULT_SOURCE_ID: String = "mapsforge-poi-ukraine"

        /** SQLite `SQLITE_OPEN_READONLY` flag passed to the bundled driver. */
        internal const val SQLITE_OPEN_READONLY: Int = 0x00000001

        /**
         * Mapsforge category English names mapped to Stozhar categories.
         * The pack classifies medical facilities (hospitals and clinics)
         * under `Hospitals` and emergency fire/rescue stations under
         * `Fire stations` (DSNS in Ukraine).
         */
        val CATEGORY_NAMES: Map<PoiCategory, List<String>> =
            mapOf(
                PoiCategory.HOSPITAL to listOf("Hospitals"),
                PoiCategory.PHARMACY to listOf("Pharmacies"),
                PoiCategory.DRINKING_WATER to listOf("Drinking water sources"),
                PoiCategory.FUEL to listOf("Fuel stations"),
                PoiCategory.POLICE to listOf("Police stations"),
                PoiCategory.DSNS to listOf("Fire stations"),
            )

        private const val TAG_SEPARATOR = '\r'
        private const val LINE_SEPARATOR = '\n'
        private const val KEY_VALUE_SEPARATOR = '='
        private const val ENGLISH_PREFIX = "en="

        private const val COLUMN_POI_ID = 0
        private const val COLUMN_CATEGORY_ID = 1
        private const val COLUMN_TAGS = 2
        private const val COLUMN_LATITUDE = 3
        private const val COLUMN_LONGITUDE = 4
        private const val COLUMN_CATEGORY_ROW_ID = 0
        private const val COLUMN_CATEGORY_ROW_NAME = 1
    }
}
