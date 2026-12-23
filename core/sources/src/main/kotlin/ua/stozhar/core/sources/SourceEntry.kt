package ua.stozhar.core.sources

import ua.stozhar.core.model.DataSource
import ua.stozhar.core.model.PackType
import ua.stozhar.core.model.SourceType
import ua.stozhar.core.model.UpdateSignal

/**
 * One entry of the bundled source registry (`sources.json`).
 *
 * An entry pairs a [DataSource] (where the pack comes from and how updates are
 * detected) with the pack identity used by the pack manager ([packId] and
 * [packType]). Each subtype carries the configuration its adapter needs.
 */
sealed interface SourceEntry {
    /** Stable source id, unique across the registry. */
    val id: String

    /** Id of the [ua.stozhar.core.model.DataPack] this entry feeds. */
    val packId: String

    /** Category of the pack used by the UI and the pack sets. */
    val packType: PackType

    /** Shared description of the origin, validators, license and attribution. */
    val dataSource: DataSource

    /** Local file name of the downloaded payload, when the source fixes one. */
    val fileName: String?

    /**
     * Size observed during the APP-201 verification. Informational only:
     * adapters always report the live size from the source when it is available.
     */
    val expectedSizeBytes: Long?
}

/** A single file fetched with HTTP `HEAD`/`GET` (Mapsforge, GeoNames, BRouter). */
data class HttpFileEntry(
    override val id: String,
    override val packId: String,
    override val packType: PackType,
    override val dataSource: DataSource,
    override val fileName: String?,
    override val expectedSizeBytes: Long? = null,
    /** Additional URLs served with the same bytes, tried in order if the primary fails. */
    val mirrors: List<String> = emptyList(),
) : SourceEntry {
    init {
        require(dataSource.type == SourceType.HTTP_FILE) {
            "HttpFileEntry requires a HTTP_FILE data source"
        }
        require(
            dataSource.updateSignal == UpdateSignal.HTTP_ETAG ||
                dataSource.updateSignal == UpdateSignal.HTTP_LAST_MODIFIED,
        ) {
            "HttpFileEntry requires HTTP_ETAG or HTTP_LAST_MODIFIED update signal"
        }
    }
}

/** A ZIM snapshot selected from the Kiwix OPDS catalogue. */
data class KiwixEntry(
    override val id: String,
    override val packId: String,
    override val packType: PackType,
    override val dataSource: DataSource,
    /** Base ZIM name without flavour or date, for example `wikipedia_uk_top`. */
    val catalogName: String,
    /** Kiwix flavour (`mini`, `nopic`, `maxi`), or `null` to accept any flavour. */
    val flavour: String? = null,
    /** Whether to read the SHA-256 from the `.sha256` sidecar next to the ZIM. */
    val checksumSidecar: Boolean = false,
) : SourceEntry {
    override val fileName: String? = null

    override val expectedSizeBytes: Long? = null

    init {
        require(dataSource.type == SourceType.KIWIX_CATALOG) {
            "KiwixEntry requires a KIWIX_CATALOG data source"
        }
        require(dataSource.updateSignal == UpdateSignal.CATALOG_DATE) {
            "KiwixEntry requires a CATALOG_DATE update signal"
        }
        require(catalogName.isNotBlank()) { "Kiwix catalog name must not be blank" }
        require(flavour == null || flavour.isNotBlank()) { "Kiwix flavour must not be blank when present" }
    }
}

/** A single GGUF file pinned to a revision of a Hugging Face repository. */
data class HuggingFaceEntry(
    override val id: String,
    override val packId: String,
    override val packType: PackType,
    override val dataSource: DataSource,
    val repoId: String,
    val revision: String,
    override val fileName: String,
    override val expectedSizeBytes: Long? = null,
) : SourceEntry {
    init {
        require(dataSource.type == SourceType.HUGGING_FACE) {
            "HuggingFaceEntry requires a HUGGING_FACE data source"
        }
        require(dataSource.updateSignal == UpdateSignal.REVISION_SHA256) {
            "HuggingFaceEntry requires a REVISION_SHA256 update signal"
        }
        require(repoId.isNotBlank()) { "Hugging Face repository id must not be blank" }
        require(revision.isNotBlank()) { "Hugging Face revision must not be blank" }
        require(fileName.isNotBlank()) { "Hugging Face file name must not be blank" }
    }
}

/** The Overpass API, queried through one of several interchangeable endpoints. */
data class OverpassEntry(
    override val id: String,
    override val packId: String,
    override val packType: PackType,
    override val dataSource: DataSource,
    /** Endpoints tried in order until one answers with a valid data timestamp. */
    val endpoints: List<String>,
    /** Small Overpass QL query executed by version checks. */
    val probeQuery: String,
) : SourceEntry {
    override val fileName: String? = null

    override val expectedSizeBytes: Long? = null

    init {
        require(dataSource.type == SourceType.OVERPASS) {
            "OverpassEntry requires an OVERPASS data source"
        }
        require(dataSource.updateSignal == UpdateSignal.QUERY_DATE) {
            "OverpassEntry requires a QUERY_DATE update signal"
        }
        require(endpoints.isNotEmpty()) { "Overpass entry requires at least one endpoint" }
        require(probeQuery.isNotBlank()) { "Overpass probe query must not be blank" }
    }
}

/** Data shipped inside the application package, such as verified guides. */
data class BundledEntry(
    override val id: String,
    override val packId: String,
    override val packType: PackType,
    override val dataSource: DataSource,
) : SourceEntry {
    override val fileName: String? = null

    override val expectedSizeBytes: Long? = null

    init {
        require(dataSource.type == SourceType.BUNDLED) {
            "BundledEntry requires a BUNDLED data source"
        }
        require(dataSource.updateSignal == UpdateSignal.APP_VERSION) {
            "BundledEntry requires an APP_VERSION update signal"
        }
    }
}
