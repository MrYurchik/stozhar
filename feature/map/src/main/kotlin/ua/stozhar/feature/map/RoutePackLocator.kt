package ua.stozhar.feature.map

import android.content.Context
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption

/**
 * Resolves installed Ukraine BRouter `.rd5` segments from app-private pack
 * storage (`<filesDir>/packs/routes-<tile>/<tile>.rd5`), matching the layout
 * produced by `DownloadStorage` in `:core:download` and `sources.json`.
 */
class RoutePackLocator(
    val packsRootDir: File,
) {
    /** Expected installed file path for [tile]. */
    fun tileFile(tile: BRouterTile): File = File(File(packsRootDir, tile.packId), tile.fileName)

    /** Expected path for any canonical tile name (e.g. `E30_N50`). */
    fun expectedPathFor(tileName: String): String {
        val tile = BRouterTiles.tileForName(tileName)
        return if (tile != null) {
            tileFile(tile).absolutePath
        } else {
            File(segmentsDir(), "${tileName.removeSuffix(".rd5").uppercase()}.rd5").absolutePath
        }
    }

    /** Flat directory of `.rd5` symlinks passed to BRouter's `NodesCache`. */
    fun segmentsDir(): File =
        File(
            File(packsRootDir, RoutingDefaults.BROUTER_DIR_NAME),
            RoutingDefaults.SEGMENTS_DIR_NAME,
        )

    /** Directory containing extracted `.brf` profiles and `lookups.dat`. */
    fun profilesDir(): File =
        File(
            File(packsRootDir, RoutingDefaults.BROUTER_DIR_NAME),
            RoutingDefaults.PROFILES_DIR_NAME,
        )

    /** Returns all Ukraine tiles currently installed and non-empty on disk. */
    fun installedTiles(): List<BRouterTile> =
        BRouterTiles.ukraineTiles.filter { tile ->
            val file = tileFile(tile)
            file.isFile && file.length() > 0L
        }

    /** Returns true when [tileName] exists on disk as a non-empty file. */
    fun isTileInstalled(tileName: String): Boolean {
        val normalized = tileName.removeSuffix(".rd5").uppercase()
        val known = BRouterTiles.tileForName(normalized)
        if (known != null) {
            val file = tileFile(known)
            return file.isFile && file.length() > 0L
        }
        val fallback = File(segmentsDir(), "$normalized.rd5")
        return fallback.isFile && fallback.length() > 0L
    }

    /** Returns the subset of [requiredTileNames] that are missing or empty locally. */
    fun missingTileNames(requiredTileNames: List<String>): List<String> =
        requiredTileNames.filterNot { isTileInstalled(it) }

    /**
     * Synchronizes a flat segment directory so BRouter's `NodesCache` sees every
     * installed `<tile>.rd5` without duplicating ~478 MiB of segment data.
     * Stale symlinks for removed packs are pruned automatically.
     */
    fun prepareSegmentDir(targetDir: File = segmentsDir()): File {
        if (!targetDir.exists()) {
            targetDir.mkdirs()
        }
        val installedByFileName =
            installedTiles().associateBy { it.fileName }

        targetDir.listFiles()?.forEach { entry ->
            val path = entry.toPath()
            if (Files.isSymbolicLink(path) && entry.name !in installedByFileName) {
                entry.delete()
            }
        }

        installedByFileName.forEach { (fileName, tile) ->
            val source = tileFile(tile)
            val link = File(targetDir, fileName)
            linkOrFallback(source = source, link = link)
        }
        return targetDir
    }

    private fun linkOrFallback(
        source: File,
        link: File,
    ) {
        val linkPath = link.toPath()
        val sourcePath = source.toPath()
        if (Files.isSymbolicLink(linkPath)) {
            val currentTarget = runCatching { Files.readSymbolicLink(linkPath) }.getOrNull()
            if (currentTarget == sourcePath) return
            link.delete()
        } else if (Files.exists(linkPath, LinkOption.NOFOLLOW_LINKS)) {
            return
        }
        try {
            Files.createSymbolicLink(linkPath, sourcePath)
        } catch (_: IOException) {
            // Fallback for filesystems that disallow symlinks.
            source.copyTo(link, overwrite = true)
        } catch (_: UnsupportedOperationException) {
            source.copyTo(link, overwrite = true)
        }
    }

    companion object {
        /** Creates a locator pointing at `<context.filesDir>/packs`. */
        fun from(context: Context): RoutePackLocator =
            RoutePackLocator(File(context.applicationContext.filesDir, MapDefaults.PACKS_DIRECTORY))

        /**
         * Ensures bundled `lookups.dat` and profile `.brf` files exist under
         * [targetDir], copying from APK assets when missing or changed in size.
         */
        fun ensureBundledAssets(
            context: Context,
            targetDir: File,
        ): File {
            if (!targetDir.exists()) {
                targetDir.mkdirs()
            }
            val assets = context.applicationContext.assets
            RoutingDefaults.BUNDLED_ASSETS.forEach { fileName ->
                val destination = File(targetDir, fileName)
                val assetBytes =
                    assets.open("${RoutingDefaults.ASSETS_DIR}/$fileName").use { it.readBytes() }
                if (!destination.isFile || destination.length() != assetBytes.size.toLong()) {
                    destination.writeBytes(assetBytes)
                }
            }
            return targetDir
        }
    }
}
