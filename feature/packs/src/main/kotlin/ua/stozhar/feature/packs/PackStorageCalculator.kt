package ua.stozhar.feature.packs

import android.annotation.SuppressLint
import java.io.File

/**
 * Computes on-disk usage for downloaded pack directories.
 */
object PackStorageCalculator {
    /** Returns the recursive size in bytes of all regular files under [dir]. */
    fun directorySizeBytes(dir: File): Long =
        when {
            !dir.exists() -> 0L
            dir.isFile -> dir.length().coerceAtLeast(0L)
            else -> dir.listFiles()?.sumOf(::directorySizeBytes) ?: 0L
        }

    /** Returns a map of `packId -> bytes` for every pack in [packIds]. */
    fun sizesByPackId(
        rootDir: File,
        packIds: Collection<String>,
    ): Map<String, Long> =
        packIds.associateWith { packId ->
            directorySizeBytes(File(rootDir, packId))
        }

    /** Returns the total used bytes across [packSizes]. */
    fun totalUsedBytes(packSizes: Map<String, Long>): Long =
        packSizes.values.fold(0L) { acc, bytes -> acc + bytes.coerceAtLeast(0L) }

    /**
     * Returns available free space on the volume containing [rootDir].
     * Walks up to the nearest existing ancestor when [rootDir] does not yet exist.
     *
     * Display-only estimate; actual allocation headroom is enforced by :core:download.
     */
    @SuppressLint("UsableSpace")
    fun freeSpaceBytes(rootDir: File): Long {
        var current: File? = rootDir
        while (current != null && !current.exists()) {
            current = current.parentFile
        }
        return current?.usableSpace?.coerceAtLeast(0L) ?: 0L
    }
}
