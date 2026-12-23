package ua.stozhar.core.sources

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * JSON decoding and cross-entry validation for `sources.json`.
 *
 * Kept apart from [SourceRegistry] and [SourceEntryFactory] so each file stays
 * focused and within the project's static-analysis thresholds.
 */
internal object SourceRegistryParser {
    private val registryJson =
        Json {
            ignoreUnknownKeys = false
            isLenient = false
        }

    fun parse(jsonText: String): SourceRegistry {
        val dto = decode(jsonText)
        if (dto.schemaVersion != SourceRegistry.SCHEMA_VERSION) {
            throw SourceRegistryException(
                "Unsupported source registry schema ${dto.schemaVersion}; expected ${SourceRegistry.SCHEMA_VERSION}",
            )
        }
        if (dto.sources.isEmpty()) {
            throw SourceRegistryException("Source registry contains no sources")
        }
        val entries = dto.sources.map(SourceEntryFactory::toEntry)
        requireUnique(entries, "source id") { it.id }
        requireUnique(entries, "pack id") { it.packId }
        return SourceRegistry(verifiedAt = dto.verifiedAt, entries = entries)
    }

    inline fun <reified E : Enum<E>> parseEnum(
        name: String,
        field: String,
        sourceId: String,
    ): E =
        enumValues<E>().firstOrNull { it.name == name }
            ?: throw SourceRegistryException("Source '$sourceId' has unknown $field '$name'")

    private fun decode(jsonText: String): RegistryDto =
        try {
            registryJson.decodeFromString(RegistryDto.serializer(), jsonText)
        } catch (e: SerializationException) {
            throw SourceRegistryException("Malformed source registry JSON", e)
        } catch (e: IllegalArgumentException) {
            throw SourceRegistryException("Malformed source registry JSON", e)
        }

    private fun requireUnique(
        entries: List<SourceEntry>,
        field: String,
        selector: (SourceEntry) -> String,
    ) {
        val duplicates =
            entries
                .groupBy(selector)
                .filterValues { it.size > 1 }
                .keys
                .sorted()
        if (duplicates.isNotEmpty()) {
            throw SourceRegistryException("Duplicate $field values: ${duplicates.joinToString()}")
        }
    }

    @Serializable
    data class RegistryDto(
        val schemaVersion: Int,
        val verifiedAt: String? = null,
        val sources: List<SourceDto>,
    )

    @Serializable
    data class SourceDto(
        val id: String,
        val packId: String,
        val packType: String,
        val type: String,
        val updateSignal: String,
        val license: String,
        val attribution: String,
        val url: String? = null,
        val mirrors: List<String> = emptyList(),
        val fileName: String? = null,
        val expectedSizeBytes: Long? = null,
        val catalogName: String? = null,
        val flavour: String? = null,
        val checksumSidecar: Boolean = false,
        val repoId: String? = null,
        val revision: String? = null,
        val endpoints: List<String> = emptyList(),
        val probeQuery: String? = null,
    )
}
