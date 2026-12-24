package ua.stozhar.feature.map

import android.content.Context
import java.io.File

/**
 * Resolves the installed offline map file from app-private pack storage.
 *
 * The path `<filesDir>/packs/map-ukraine/ukraine.map` matches the layout
 * produced by `DownloadStorage` in `:core:download` and the `mapsforge-map-ukraine`
 * entry in `sources.json`.
 */
class MapPackLocator(
    private val packsRootDir: File,
) {
    /** Expected path of the offline Ukraine `.map` file. */
    fun ukraineMapFile(): File =
        File(
            File(packsRootDir, MapDefaults.PACK_ID),
            MapDefaults.MAP_FILE_NAME,
        )

    /**
     * Returns the Ukraine map file if it exists, is a regular file, and is
     * non-empty; otherwise returns `null`.
     */
    fun findInstalledUkraineMap(): File? {
        val candidate = ukraineMapFile()
        return candidate.takeIf { it.isFile && it.length() > 0L }
    }

    companion object {
        /** Creates a locator pointing at `<context.filesDir>/packs`. */
        fun from(context: Context): MapPackLocator =
            MapPackLocator(File(context.applicationContext.filesDir, MapDefaults.PACKS_DIRECTORY))
    }
}
