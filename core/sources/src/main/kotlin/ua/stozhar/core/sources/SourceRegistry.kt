package ua.stozhar.core.sources

import android.content.res.AssetManager
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import java.io.IOException
import java.io.InputStream

/** Thrown when the bundled `sources.json` is missing, malformed or invalid. */
class SourceRegistryException(
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)

/**
 * Immutable view of the bundled source registry.
 *
 * `sources.json` lives in the module assets and describes every download source
 * verified in APP-201 (see `docs/SOURCES.md`). Parsing is strict: unknown
 * fields, unknown enum values and duplicated ids are rejected so a typo in the
 * registry fails fast instead of silently dropping a source.
 */
class SourceRegistry internal constructor(
    /** Date of the last live verification of the bundled URLs. */
    val verifiedAt: String?,
    /** All registry entries in file order. */
    val entries: List<SourceEntry>,
) {
    private val entriesById: Map<String, SourceEntry> = entries.associateBy { it.id }

    private val entriesByPackId: Map<String, SourceEntry> = entries.associateBy { it.packId }

    /** Looks up a source entry by its source id. */
    fun byId(id: String): SourceEntry? = entriesById[id]

    /** Looks up a source entry by the data pack id it feeds. */
    fun byPackId(packId: String): SourceEntry? = entriesByPackId[packId]

    /** Returns every entry that uses the given source type. */
    fun byType(type: SourceType): List<SourceEntry> = entries.filter { it.dataSource.type == type }

    /** Returns every entry that belongs to the given pack category. */
    fun byPackType(type: PackType): List<SourceEntry> = entries.filter { it.packType == type }

    companion object {
        /** Schema version understood by this parser. */
        const val SCHEMA_VERSION: Int = 1

        /** Asset path of the registry inside the application package. */
        const val ASSET_PATH: String = "sources.json"

        /**
         * Parses and validates a registry document.
         *
         * @throws SourceRegistryException when the document is malformed or
         *   violates the registry invariants.
         */
        fun parse(jsonText: String): SourceRegistry = SourceRegistryParser.parse(jsonText)

        /** Reads a registry document from a UTF-8 stream, closing the stream. */
        fun load(input: InputStream): SourceRegistry = input.bufferedReader(Charsets.UTF_8).use { parse(it.readText()) }

        /**
         * Loads the registry bundled in the application assets.
         *
         * @throws SourceRegistryException when the asset cannot be opened.
         */
        fun load(
            assets: AssetManager,
            assetPath: String = ASSET_PATH,
        ): SourceRegistry =
            try {
                assets.open(assetPath).use { load(it) }
            } catch (e: IOException) {
                throw SourceRegistryException("Cannot read bundled source registry '$assetPath'", e)
            }
    }
}
