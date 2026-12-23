package ua.stozhar.core.download

import java.io.File

/**
 * File layout of downloaded packs.
 *
 * Every pack owns one directory `<root>/<packId>/` with three file roles:
 *
 * - `<fileName>` — the installed version, readable offline by other modules;
 * - `<fileName>.part` — bytes currently being downloaded or verified;
 * - `<fileName>.old` — short-lived backup used only by the non-atomic
 *   replacement fallback (see [AtomicReplace]).
 *
 * The `.part` file is always on the same volume as the target, so the final
 * rename is an atomic same-file-system move. [DownloadSpec] validation guards
 * against path traversal through `packId` and `fileName`.
 */
class DownloadStorage(
    val rootDir: File,
) {
    /** Directory that holds every file of [packId]. */
    fun packDir(packId: String): File = File(rootDir, packId)

    /** Final installed location of the file described by [spec]. */
    fun targetFile(spec: DownloadSpec): File = File(packDir(spec.packId), spec.fileName)

    /** Temporary download location (`<fileName>.part`) of [spec]. */
    fun partFile(spec: DownloadSpec): File = File(packDir(spec.packId), partFileName(spec.fileName))

    /** Backup used while replacing the target when atomic move is unavailable. */
    fun backupFile(spec: DownloadSpec): File = File(packDir(spec.packId), backupFileName(spec.fileName))

    /** Size of the `.part` file in bytes, or `0` when it does not exist. */
    fun partSize(spec: DownloadSpec): Long = partFile(spec).let { if (it.isFile) it.length() else 0L }

    /** Deletes the `.part` file, returning whether it is gone afterwards. */
    fun deletePart(spec: DownloadSpec): Boolean = partFile(spec).let { !it.exists() || it.delete() }

    companion object {
        /** Suffix of the temporary download file. */
        const val PART_SUFFIX: String = ".part"

        /** Suffix of the fallback backup file. */
        const val BACKUP_SUFFIX: String = ".old"

        /** Name of the `.part` file for a target [fileName]. */
        fun partFileName(fileName: String): String = fileName + PART_SUFFIX

        /** Name of the backup file for a target [fileName]. */
        fun backupFileName(fileName: String): String = fileName + BACKUP_SUFFIX
    }
}
