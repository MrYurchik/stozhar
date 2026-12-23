package ua.stozhar.core.model

/** The category of content a data pack provides. */
enum class PackType {
    MAP,
    POI,
    SETTLEMENTS,
    ROUTES,
    WIKIPEDIA,
    AI_MODEL,
    GUIDES,
    OTHER,
}

/**
 * A logical unit of downloadable offline data.
 *
 * [installedVersion] is the version currently usable on disk (also kept while
 * an update is in progress), while [availableVersion] is the latest version
 * reported by [source]. [updateAvailable] compares the two.
 */
data class DataPack(
    val id: String,
    val type: PackType,
    val source: DataSource,
    val state: PackState = PackState.NOT_INSTALLED,
    val installedVersion: PackVersion? = null,
    val availableVersion: PackVersion? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long? = null,
    val localPath: String? = null,
    val errorMessage: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Data pack id must not be blank" }
        require(downloadedBytes >= 0) { "Downloaded byte count must not be negative" }
        require(totalBytes == null || totalBytes >= 0) { "Total byte count must not be negative" }
        require(totalBytes == null || downloadedBytes <= totalBytes) {
            "Downloaded bytes must not exceed total bytes"
        }
        require(localPath == null || localPath.isNotBlank()) { "Local path must not be blank when present" }
        require(state != PackState.NOT_INSTALLED || installedVersion == null) {
            "A pack in NOT_INSTALLED state must not have an installed version"
        }
        require(state != PackState.INSTALLED || installedVersion != null) {
            "A pack in INSTALLED state requires an installed version"
        }
        require(state != PackState.FAILED || !errorMessage.isNullOrBlank()) {
            "A pack in FAILED state requires an error message"
        }
    }

    /** True when the source offers a version different from the installed one. */
    val updateAvailable: Boolean
        get() {
            val installed = installedVersion ?: return false
            val available = availableVersion ?: return false
            return available.differsFrom(installed)
        }
}
