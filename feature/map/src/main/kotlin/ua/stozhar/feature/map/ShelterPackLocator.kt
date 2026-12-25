package ua.stozhar.feature.map

import android.content.Context
import ua.stozhar.core.model.ShelterSource
import java.io.File

/**
 * Resolves locally cached shelter dataset files under
 * `<filesDir>/packs/shelters/<source-id>.<ext>`.
 */
class ShelterPackLocator(
    private val packsRootDir: File,
) {
    /** Directory containing cached open-data shelter snapshot files. */
    fun sheltersDir(): File = File(packsRootDir, ShelterDefaults.PACKS_SUBDIR)

    /** Expected local file path for [source]. */
    fun fileFor(source: ShelterSource): File {
        val extension = ShelterSourceRegistry.fileExtensionFor(source.format)
        return File(sheltersDir(), "${source.id}.$extension")
    }

    /** Returns the cached file for [source] when present and non-empty. */
    fun findInstalledFile(source: ShelterSource): File? {
        val candidate = fileFor(source)
        return candidate.takeIf { it.isFile && it.length() > 0L }
    }

    companion object {
        /** Creates a locator pointing at `<context.filesDir>/packs`. */
        fun from(context: Context): ShelterPackLocator =
            ShelterPackLocator(File(context.applicationContext.filesDir, MapDefaults.PACKS_DIRECTORY))
    }
}
