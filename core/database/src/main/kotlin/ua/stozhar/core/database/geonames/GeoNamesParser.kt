package ua.stozhar.core.database.geonames

import ua.stozhar.core.database.entity.SettlementEntity
import ua.stozhar.core.database.search.UkrainianTextNormalizer
import ua.stozhar.core.model.GeoPoint
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.zip.ZipFile

/**
 * Parses GeoNames tab-separated country dumps (specifically `UA.txt` inside
 * `UA.zip`) into [SettlementEntity] rows.
 *
 * Only populated places (`feature_class = 'P'`) with valid WGS84 coordinates
 * are kept. Display names prefer Ukrainian alternate names over GeoNames'
 * default Latin transliteration, while `searchText` retains normalized,
 * apostrophe-folded forms across Ukrainian and alternate names.
 */
object GeoNamesParser {
    /** Default source identifier written into imported settlement rows. */
    const val DEFAULT_SOURCE_ID = "geonames_ua"

    /** Entry name inside the GeoNames Ukraine archive. */
    const val UA_TXT_ENTRY = "UA.txt"

    private const val MIN_COLUMNS = 15
    private const val COL_GEONAME_ID = 0
    private const val COL_NAME = 1
    private const val COL_ASCII_NAME = 2
    private const val COL_ALTERNATE_NAMES = 3
    private const val COL_LATITUDE = 4
    private const val COL_LONGITUDE = 5
    private const val COL_FEATURE_CLASS = 6
    private const val COL_FEATURE_CODE = 7
    private const val COL_ADMIN1_CODE = 10
    private const val COL_POPULATION = 14

    private const val POPULATED_PLACE_CLASS = "P"

    private val UKRAINIAN_SPECIFIC_LETTERS = setOf('і', 'ї', 'є', 'ґ', 'І', 'Ї', 'Є', 'Ґ')
    private val RUSSIAN_ONLY_LETTERS = setOf('ы', 'э', 'ё', 'ъ', 'Ы', 'Э', 'Ё', 'Ъ')

    /** Parses populated places from a GeoNames zip archive such as `UA.zip`. */
    fun readFromZip(
        zipFile: File,
        sourceId: String = DEFAULT_SOURCE_ID,
        entryName: String = UA_TXT_ENTRY,
    ): List<SettlementEntity> {
        ZipFile(zipFile).use { zip ->
            val entry =
                zip.getEntry(entryName)
                    ?: throw IllegalArgumentException("GeoNames archive missing entry: $entryName")
            zip.getInputStream(entry).use { stream ->
                return parseStream(stream, sourceId)
            }
        }
    }

    /** Parses populated places from a UTF-8 tab-separated GeoNames stream. */
    fun parseStream(
        input: InputStream,
        sourceId: String = DEFAULT_SOURCE_ID,
    ): List<SettlementEntity> {
        val settlements = ArrayList<SettlementEntity>()
        BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { reader ->
            reader.forEachLine { line ->
                parseLine(line, sourceId)?.let(settlements::add)
            }
        }
        return settlements
    }

    /** Parses a single tab-separated line from GeoNames `UA.txt`, or returns `null` if skipped. */
    @Suppress("ReturnCount")
    fun parseLine(
        line: String,
        sourceId: String = DEFAULT_SOURCE_ID,
    ): SettlementEntity? {
        if (line.isBlank()) return null
        val fields = line.split('\t')
        if (fields.size < MIN_COLUMNS) return null
        if (fields[COL_FEATURE_CLASS] != POPULATED_PLACE_CLASS) return null

        val id = fields[COL_GEONAME_ID].toLongOrNull() ?: return null
        val primaryName = fields[COL_NAME].trim()
        if (primaryName.isEmpty()) return null
        val asciiName = fields[COL_ASCII_NAME].trim().ifEmpty { primaryName }
        val lat = fields[COL_LATITUDE].toDoubleOrNull() ?: return null
        val lon = fields[COL_LONGITUDE].toDoubleOrNull() ?: return null
        val point = GeoPoint.ofOrNull(lat, lon) ?: return null

        val alternates =
            fields[COL_ALTERNATE_NAMES]
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        val displayName = pickDisplayName(primaryName, alternates)
        val searchParts =
            buildList {
                add(displayName)
                add(primaryName)
                add(asciiName)
                addAll(alternates.filter(::isPreferredAlternate))
            }
        val searchText = UkrainianTextNormalizer.buildNormalizedSearchText(searchParts)
        return SettlementEntity(
            id = id,
            name = displayName,
            asciiName = asciiName,
            searchText = searchText,
            latitude = point.latitude,
            longitude = point.longitude,
            featureCode = fields[COL_FEATURE_CODE].trim(),
            admin1Code = fields[COL_ADMIN1_CODE].trim(),
            population = fields[COL_POPULATION].toLongOrNull() ?: 0L,
            sourceId = sourceId,
        )
    }

    private fun pickDisplayName(
        primaryName: String,
        alternates: List<String>,
    ): String {
        val cyrillic = alternates.filter { name -> isCyrillic(name) && !hasRussianOnlyLetter(name) }
        val ukrainianSpecific = cyrillic.firstOrNull { name -> name.any { it in UKRAINIAN_SPECIFIC_LETTERS } }
        if (ukrainianSpecific != null) return ukrainianSpecific
        return cyrillic.firstOrNull() ?: primaryName
    }

    private fun isPreferredAlternate(name: String): Boolean =
        (isCyrillic(name) && !hasRussianOnlyLetter(name)) ||
            name.all { ch ->
                ch.isLetterOrDigit() || ch in ALLOWED_LATIN_CHARS
            }

    private fun isCyrillic(text: String): Boolean =
        text.any { ch -> Character.UnicodeBlock.of(ch) == Character.UnicodeBlock.CYRILLIC }

    private fun hasRussianOnlyLetter(text: String): Boolean = text.any { it in RUSSIAN_ONLY_LETTERS }

    private val ALLOWED_LATIN_CHARS = setOf(' ', '-', '\'', '’', 'ʼ', '.')
}
