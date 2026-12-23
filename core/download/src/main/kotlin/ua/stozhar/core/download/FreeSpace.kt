package ua.stozhar.core.download

import android.annotation.SuppressLint
import java.io.File

/** Reports free bytes available on the volume that holds a directory. */
fun interface FreeSpaceChecker {
    fun usableBytes(directory: File): Long
}

/** Default checker backed by [File.usableSpace] of the pack directory. */
class FileFreeSpaceChecker : FreeSpaceChecker {
    // The download policy needs the plain free bytes next to the .part file;
    // allocatable-bytes APIs operate on storage volumes and cannot be faked in
    // JVM tests, so the check stays on the File API with extra headroom.
    @SuppressLint("UsableSpace")
    override fun usableBytes(directory: File): Long = directory.usableSpace.coerceAtLeast(0L)
}
