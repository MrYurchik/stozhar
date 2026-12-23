package ua.stozhar.core.sources

import ua.stozhar.core.model.PackVersion

/**
 * Adapter for data bundled inside the application package (verified guides).
 *
 * No network request is made: the version is the application version supplied
 * by [appVersionProvider], so bundled content changes only with an app update.
 */
class BundledSourceAdapter(
    private val appVersionProvider: () -> String,
) : SourceAdapter<BundledEntry> {
    override suspend fun check(
        entry: BundledEntry,
        installed: PackVersion?,
    ): SourceVersion {
        val appVersion = appVersionProvider().trim()
        require(appVersion.isNotEmpty()) { "Application version must not be blank" }
        return SourceVersion(
            version = PackVersion(value = appVersion),
            url = null,
            fileName = entry.fileName,
        )
    }
}
