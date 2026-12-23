package ua.stozhar.core.download

import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Replaces an installed file with a verified download without ever exposing
 * a half-written file.
 *
 * The primary path is a single `rename(2)`-style move
 * (`ATOMIC_MOVE` + `REPLACE_EXISTING`) of `<fileName>.part` onto
 * `<fileName>`: readers see either the old file or the new file, never a
 * mixture, and a failure before the rename leaves the old version intact.
 *
 * On file systems that do not support atomic moves the fallback stages the
 * old file as `<fileName>.old`, moves the new file into place and removes the
 * backup. If moving the new file fails, the old file is restored from the
 * backup; if even the restore fails, the old bytes remain on disk as
 * `<fileName>.old` so nothing is lost.
 */
object AtomicReplace {
    /**
     * Moves [part] onto [target], preserving any existing [target] when the
     * replacement cannot complete.
     *
     * @throws IOException when the replacement fails before the new file is in
     *   place. In that case [target] (when it existed) still holds the old
     *   bytes and [part] is left untouched.
     */
    @Throws(IOException::class)
    fun replace(
        part: File,
        target: File,
        backup: File = File(target.parentFile, target.name + DownloadStorage.BACKUP_SUFFIX),
    ) {
        val parent = requireParent(target)
        ensureDirectory(parent)
        ensureStaged(part, parent)
        val movedAtomically = tryAtomicMove(part, target)
        if (!movedAtomically) {
            stagedReplace(part, target, backup)
        }
    }

    private fun requireParent(target: File): File =
        target.parentFile ?: throw IOException("Target has no parent directory: ${target.path}")

    private fun ensureDirectory(parent: File) {
        if (!parent.isDirectory && !parent.mkdirs()) {
            throw IOException("Cannot create pack directory: ${parent.path}")
        }
    }

    private fun ensureStaged(
        part: File,
        parent: File,
    ) {
        if (!part.isFile) {
            throw IOException("Staged file is missing: ${part.path}")
        }
        if (part.canonicalFile.parentFile != parent.canonicalFile) {
            throw IOException("Staged file must be in the target directory to be replaced atomically")
        }
    }

    private fun tryAtomicMove(
        part: File,
        target: File,
    ): Boolean =
        try {
            Files.move(
                part.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING,
            )
            true
        } catch (ignored: AtomicMoveNotSupportedException) {
            false
        } catch (ignored: UnsupportedOperationException) {
            false
        }

    /**
     * Non-atomic replacement fallback: stage the old file as [backup], move
     * [part] into place and restore the backup if the move fails.
     */
    internal fun stagedReplace(
        part: File,
        target: File,
        backup: File,
    ) {
        removeStaleBackup(backup)
        val hadTarget = target.exists()
        if (hadTarget && !target.renameTo(backup)) {
            throw IOException("Cannot back up the installed file: ${target.name}")
        }
        if (!part.renameTo(target)) {
            restoreBackup(target, backup, hadTarget)
            throw IOException("Cannot move the downloaded file into place: ${part.name}")
        }
        if (hadTarget) {
            backup.delete()
        }
    }

    private fun removeStaleBackup(backup: File) {
        if (backup.exists() && !backup.delete()) {
            throw IOException("Cannot remove stale backup: ${backup.path}")
        }
    }

    private fun restoreBackup(
        target: File,
        backup: File,
        hadTarget: Boolean,
    ) {
        if (hadTarget && backup.exists() && !backup.renameTo(target)) {
            // The old version stays on disk under the backup name instead of
            // being deleted; the caller still gets the original IOException.
            target.delete()
            backup.renameTo(target)
        }
    }
}
