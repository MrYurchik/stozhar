package ua.stozhar.feature.map

import android.content.Context
import java.io.File

/**
 * Resolves the installed offline POI pack from app-private storage.
 *
 * The path `<filesDir>/packs/poi-ukraine/ukraine.poi` matches the layout
 * produced by `DownloadStorage` in `:core:download` and the
 * `mapsforge-poi-ukraine` entry in `sources.json`.
 */
class PoiPackLocator(
    private val packsRootDir: File,
) {
    /** Expected path of the offline Ukraine `.poi` pack. */
    fun ukrainePoiFile(): File = File(File(packsRootDir, PoiDefaults.PACK_ID), PoiDefaults.PACK_FILE_NAME)

    /** Marker recording which pack version was imported into the database. */
    fun importMarkerFile(): File = File(File(packsRootDir, PoiDefaults.PACK_ID), PoiDefaults.IMPORT_MARKER_FILE_NAME)

    /** Returns the POI pack if it exists, is a regular file and is non-empty. */
    fun findInstalledPoiPack(): File? {
        val candidate = ukrainePoiFile()
        return candidate.takeIf { it.isFile && it.length() > 0L }
    }

    companion object {
        /** Creates a locator pointing at `<context.filesDir>/packs`. */
        fun from(context: Context): PoiPackLocator =
            PoiPackLocator(File(context.applicationContext.filesDir, MapDefaults.PACKS_DIRECTORY))
    }
}
