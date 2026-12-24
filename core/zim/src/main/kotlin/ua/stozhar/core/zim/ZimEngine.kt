package ua.stozhar.core.zim

import android.content.Context
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

/**
 * Thread-safe handle to an opened offline ZIM archive.
 *
 * All native libkiwix calls are serialized under [lock] and run on
 * [ioDispatcher], so concurrent reads, searches and [close] never race on
 * native pointers.
 */
class ZimArchive internal constructor(
    private val handle: ZimArchiveHandle,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : Closeable {
    private val lock = Any()
    private var closed = false

    /** Metadata snapshot captured when the archive was opened. */
    val info: ZimArchiveInfo = handle.info

    /** True after [close] has been called. */
    val isClosed: Boolean
        get() = synchronized(lock) { closed }

    /** Reads the archive's main entry, following redirects. */
    suspend fun readMainEntry(): ZimItem = withOpenHandle { it.readMainEntry() }

    /** Reads an entry by its ZIM [path], following redirects. */
    suspend fun readByPath(path: String): ZimItem {
        require(path.isNotBlank()) { "path must not be blank" }
        return withOpenHandle { it.readByPath(path) }
    }

    /** Reads an entry by its exact [title], following redirects. */
    suspend fun readByTitle(title: String): ZimItem {
        require(title.isNotBlank()) { "title must not be blank" }
        return withOpenHandle { it.readByTitle(title) }
    }

    /** Returns `true` when an entry with [path] exists in the archive. */
    suspend fun hasPath(path: String): Boolean {
        require(path.isNotBlank()) { "path must not be blank" }
        return withOpenHandle { it.hasPath(path) }
    }

    /** Returns `true` when an entry with [title] exists in the archive. */
    suspend fun hasTitle(title: String): Boolean {
        require(title.isNotBlank()) { "title must not be blank" }
        return withOpenHandle { it.hasTitle(title) }
    }

    /**
     * Searches the archive's embedded full-text index.
     *
     * Blank queries return an empty [ZimSearchResult] without invoking libzim.
     * Archives without a full-text index throw [ZimSearchUnavailableException].
     */
    suspend fun search(
        query: String,
        offset: Int = 0,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): ZimSearchResult {
        require(offset >= 0) { "offset must be non-negative" }
        require(limit in 1..MAX_PAGE_SIZE) { "limit must be in 1..$MAX_PAGE_SIZE" }
        if (query.isBlank()) {
            return withOpenHandle {
                ZimSearchResult(
                    query = query,
                    estimatedMatches = 0L,
                    hits = emptyList(),
                    hasMore = false,
                )
            }
        }
        return withOpenHandle { it.search(query.trim(), offset, limit) }
    }

    /**
     * Returns title-based autocomplete suggestions for [query].
     *
     * Blank queries return an empty list without invoking libzim.
     */
    suspend fun suggest(
        query: String,
        offset: Int = 0,
        limit: Int = DEFAULT_SUGGEST_LIMIT,
    ): List<ZimSuggestion> {
        require(offset >= 0) { "offset must be non-negative" }
        require(limit in 1..MAX_PAGE_SIZE) { "limit must be in 1..$MAX_PAGE_SIZE" }
        if (query.isBlank()) {
            return withOpenHandle { emptyList() }
        }
        return withOpenHandle { it.suggest(query.trim(), offset, limit) }
    }

    /**
     * Runs libzim's embedded checksum verification over the archive.
     *
     * On large archives this reads the whole file and can take seconds.
     */
    suspend fun verifyIntegrity(): Boolean = withOpenHandle { it.verifyIntegrity() }

    /** Closes the archive and releases its native libkiwix/libzim resources. */
    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            handle.close()
        }
    }

    private suspend fun <T> withOpenHandle(block: (ZimArchiveHandle) -> T): T =
        withContext(ioDispatcher) {
            synchronized(lock) {
                if (closed) {
                    throw ZimClosedException("ZIM archive is closed: ${info.path}")
                }
                block(handle)
            }
        }

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 20
        const val DEFAULT_SUGGEST_LIMIT = 10
        const val MAX_PAGE_SIZE = 100
    }
}

/**
 * Offline ZIM archive engine backed by `org.kiwix:libkiwix`.
 *
 * This module has no network permissions and operates exclusively on local
 * ZIM files already downloaded to the device.
 */
class ZimEngine internal constructor(
    private val runtime: ZimRuntime,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    constructor(context: Context) : this(LibkiwixRuntime(context))

    /**
     * Opens [file] as a [ZimArchive].
     *
     * @throws ZimOpenException when [file] does not exist, is not a file or
     *   fails libzim format validation.
     */
    suspend fun open(file: File): ZimArchive = open(file.path)

    /**
     * Opens the ZIM archive at [path] as a [ZimArchive].
     *
     * @throws ZimOpenException when [path] is blank, missing, a directory or
     *   fails libzim format validation.
     */
    suspend fun open(path: String): ZimArchive {
        if (path.isBlank()) {
            throw ZimOpenException("ZIM path must not be blank")
        }
        val file = File(path)
        if (!file.isFile) {
            throw ZimOpenException("ZIM file not found: $path")
        }
        val handle =
            withContext(ioDispatcher) {
                runtime.open(file.absolutePath)
            }
        return ZimArchive(handle, ioDispatcher)
    }

    /**
     * Opens [file], reads its metadata snapshot and closes it immediately.
     *
     * @throws ZimOpenException when [file] cannot be opened as a valid ZIM archive.
     */
    suspend fun probe(file: File): ZimArchiveInfo = open(file).use { it.info }

    /**
     * Returns `true` when [file] opens cleanly as a valid ZIM archive.
     *
     * Intended for post-download verification of ZIM packs.
     */
    suspend fun isValidZim(file: File): Boolean =
        try {
            probe(file)
            true
        } catch (_: ZimOpenException) {
            false
        }
}
