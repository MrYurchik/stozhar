package ua.stozhar.feature.map

import android.content.Context
import java.io.File

/**
 * Resolves the installed offline GeoNames Ukraine settlements pack from
 * app-private storage.
 *
 * The path `<filesDir>/packs/settlements-ukraine/UA.zip` matches the layout
 * produced by `DownloadStorage` in `:core:download` and the
 * `geonames-settlements-ukraine` entry in `sources.json`.
 */
class SettlementPackLocator(
    private val packsRootDir: File,
) {
    /** Expected path of the offline GeoNames `UA.zip` archive. */
    fun ukraineZipFile(): File =
        File(
            File(packsRootDir, PlaceSearchDefaults.PACK_ID),
            PlaceSearchDefaults.PACK_FILE_NAME,
        )

    /** Marker recording which archive version was imported into Room. */
    fun importMarkerFile(): File =
        File(File(packsRootDir, PlaceSearchDefaults.PACK_ID), PlaceSearchDefaults.IMPORT_MARKER_FILE_NAME)

    /** Returns the archive file when it exists, is a regular file and is non-empty. */
    fun findInstalledPack(): File? {
        val candidate = ukraineZipFile()
        return candidate.takeIf { it.isFile && it.length() > 0L }
    }

    companion object {
        /** Creates a locator pointing at `<context.filesDir>/packs`. */
        fun from(context: Context): SettlementPackLocator =
            SettlementPackLocator(File(context.applicationContext.filesDir, MapDefaults.PACKS_DIRECTORY))
    }
}
