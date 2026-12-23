package ua.stozhar.core.model

/** The kind of external source an adapter knows how to talk to. */
enum class SourceType {
    /** A single file downloaded over HTTP(S), such as a Mapsforge map or GeoNames archive. */
    HTTP_FILE,

    /** The Kiwix catalog and its ZIM files. */
    KIWIX_CATALOG,

    /** A model repository on Hugging Face. */
    HUGGING_FACE,

    /** The Overpass API, queried per region. */
    OVERPASS,

    /** Data shipped inside the application package, such as verified guides. */
    BUNDLED,
}

/** How a source exposes enough information to detect a new version. */
enum class UpdateSignal {
    /** HTTP `Last-Modified` response header. */
    HTTP_LAST_MODIFIED,

    /** HTTP `ETag` response header. */
    HTTP_ETAG,

    /** Publication date in the Kiwix catalog. */
    CATALOG_DATE,

    /** Repository revision plus a SHA-256 checksum. */
    REVISION_SHA256,

    /** Date of the Overpass query for a region. */
    QUERY_DATE,

    /** Version of the application that bundles the data. */
    APP_VERSION,
}

/**
 * A first-party description of where a data pack comes from and how updates
 * are detected. One [DataSource] can feed one or more [DataPack] entries.
 *
 * [license] and [attribution] are source metadata shown to the user where
 * required; they are not localized UI labels.
 */
data class DataSource(
    val id: String,
    val type: SourceType,
    val updateSignal: UpdateSignal,
    val url: String? = null,
    val license: String? = null,
    val attribution: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Data source id must not be blank" }
        require(url == null || url.isNotBlank()) { "Data source URL must not be blank when present" }
        require(type == SourceType.BUNDLED || url != null) {
            "Remote data source of type $type requires a URL"
        }
    }
}
