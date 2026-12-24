package ua.stozhar.core.zim

import android.content.Context
import org.kiwix.libkiwix.JNIKiwix
import org.kiwix.libzim.Archive
import org.kiwix.libzim.Entry
import org.kiwix.libzim.Query
import org.kiwix.libzim.SearchIterator
import org.kiwix.libzim.Searcher
import org.kiwix.libzim.SuggestionSearcher
import java.io.Closeable

/** Low-level archive backend so [ZimEngine] and [ZimArchive] can be unit-tested on the JVM. */
internal interface ZimArchiveHandle : Closeable {
    val info: ZimArchiveInfo

    fun readMainEntry(): ZimItem

    fun readByPath(path: String): ZimItem

    fun readByTitle(title: String): ZimItem

    fun hasPath(path: String): Boolean

    fun hasTitle(title: String): Boolean

    fun search(
        query: String,
        offset: Int,
        limit: Int,
    ): ZimSearchResult

    fun suggest(
        query: String,
        offset: Int,
        limit: Int,
    ): List<ZimSuggestion>

    fun verifyIntegrity(): Boolean
}

/** Factory that initializes native bindings and opens [ZimArchiveHandle] instances. */
internal interface ZimRuntime {
    fun open(path: String): ZimArchiveHandle
}

/**
 * Production [ZimRuntime] backed by `org.kiwix:libkiwix` (GPLv3).
 *
 * Native libraries are loaded once via [JNIKiwix] using ReLinker.
 */
internal class LibkiwixRuntime(
    context: Context,
) : ZimRuntime {
    private val appContext: Context = context.applicationContext

    // libkiwix 2.7.0 JNI throws plain java.lang.Exception even though the Java
    // constructor declares ZimFileFormatException.
    @Suppress("TooGenericExceptionCaught")
    override fun open(path: String): ZimArchiveHandle {
        ensureNativeLoaded(appContext)
        val archive =
            try {
                Archive(path)
            } catch (e: UnsatisfiedLinkError) {
                throw ZimOpenException("Failed to load libkiwix native libraries", e)
            } catch (e: Exception) {
                throw ZimOpenException("Invalid ZIM archive: $path", e)
            }
        return LibkiwixArchiveHandle(archive, path)
    }

    private companion object {
        @Volatile
        private var nativeLoaded = false
        private val initLock = Any()

        fun ensureNativeLoaded(context: Context) {
            if (nativeLoaded) return
            synchronized(initLock) {
                if (nativeLoaded) return
                JNIKiwix(context)
                nativeLoaded = true
            }
        }
    }
}

private class LibkiwixArchiveHandle(
    private val archive: Archive,
    private val requestedPath: String,
) : ZimArchiveHandle {
    private var searcher: Searcher? = null
    private var suggestionSearcher: SuggestionSearcher? = null

    override val info: ZimArchiveInfo = readArchiveInfo(archive, requestedPath)

    override fun readMainEntry(): ZimItem =
        readEntryOrThrow("Archive has no main entry: $requestedPath") { archive.mainEntry }

    override fun readByPath(path: String): ZimItem =
        readEntryOrThrow("ZIM entry not found for path: $path") { archive.getEntryByPath(path) }

    override fun readByTitle(title: String): ZimItem =
        readEntryOrThrow("ZIM entry not found for title: $title") { archive.getEntryByTitle(title) }

    override fun hasPath(path: String): Boolean = archive.hasEntryByPath(path)

    override fun hasTitle(title: String): Boolean = archive.hasEntryByTitle(title)

    override fun search(
        query: String,
        offset: Int,
        limit: Int,
    ): ZimSearchResult {
        if (!info.hasFulltextIndex) {
            throw ZimSearchUnavailableException("Archive has no full-text index: $requestedPath")
        }
        val activeSearcher = searcher ?: createSearcher(archive).also { searcher = it }
        val nativeQuery = Query(query)
        try {
            return executeSearch(activeSearcher, nativeQuery, query, offset, limit)
        } finally {
            nativeQuery.dispose()
        }
    }

    override fun suggest(
        query: String,
        offset: Int,
        limit: Int,
    ): List<ZimSuggestion> {
        val activeSuggestionSearcher =
            suggestionSearcher ?: createSuggestionSearcher(archive).also { suggestionSearcher = it }
        return executeSuggest(activeSuggestionSearcher, query, offset, limit)
    }

    override fun verifyIntegrity(): Boolean = archive.check()

    // Isolate each native dispose() so an earlier failure cannot leak later handles.
    @Suppress("TooGenericExceptionCaught")
    override fun close() {
        val activeSearcher = searcher
        searcher = null
        val activeSuggestionSearcher = suggestionSearcher
        suggestionSearcher = null
        val closers =
            listOf<() -> Unit>(
                { activeSearcher?.dispose() },
                { activeSuggestionSearcher?.dispose() },
                { archive.dispose() },
            )
        var failure: Exception? = null
        for (closer in closers) {
            try {
                closer()
            } catch (e: Exception) {
                failure?.addSuppressed(e) ?: run { failure = e }
            }
        }
        if (failure != null) throw failure
    }
}

// Xapian estimatedMatches is approximate, so a short page means the iterator is exhausted.
internal fun computeHasMore(
    offset: Int,
    hitCount: Int,
    limit: Int,
    estimatedMatches: Long,
): Boolean = hitCount == limit && offset.toLong() + hitCount.toLong() < estimatedMatches

// libkiwix 2.7.0 JNI throws plain java.lang.Exception instead of EntryNotFoundException.
@Suppress("TooGenericExceptionCaught")
private inline fun readEntryOrThrow(
    errorMessage: String,
    lookup: () -> Entry,
): ZimItem =
    try {
        readItem(lookup())
    } catch (e: Exception) {
        throw ZimEntryNotFoundException(errorMessage, e)
    }

// libkiwix 2.7.0 JNI can throw plain java.lang.Exception during search execution.
@Suppress("TooGenericExceptionCaught")
private fun executeSearch(
    searcher: Searcher,
    nativeQuery: Query,
    query: String,
    offset: Int,
    limit: Int,
): ZimSearchResult {
    val search =
        try {
            searcher.search(nativeQuery)
        } catch (e: Exception) {
            throw ZimSearchUnavailableException("Failed to execute ZIM full-text search", e)
        }
    try {
        val estimated = search.estimatedMatches
        val iterator = search.getResults(offset, limit)
        try {
            val hits = drainSearchHits(iterator)
            val hasMore = computeHasMore(offset, hits.size, limit, estimated)
            return ZimSearchResult(
                query = query,
                estimatedMatches = estimated,
                hits = hits,
                hasMore = hasMore,
            )
        } finally {
            iterator.dispose()
        }
    } finally {
        search.dispose()
    }
}

private fun drainSearchHits(iterator: SearchIterator): List<ZimSearchHit> {
    val hits = mutableListOf<ZimSearchHit>()
    while (iterator.hasNext()) {
        hits.add(
            ZimSearchHit(
                path = iterator.path,
                title = iterator.title,
                snippet = iterator.snippet.orEmpty(),
                score = iterator.score,
                wordCount = iterator.wordCount,
                zimId = iterator.zimId.orEmpty(),
            ),
        )
        // Advance the native iterator after reading hit metadata.
        if (iterator.next() == null) break
    }
    return hits
}

// libkiwix 2.7.0 JNI can throw plain java.lang.Exception during suggestion lookup.
@Suppress("TooGenericExceptionCaught")
private fun executeSuggest(
    suggestionSearcher: SuggestionSearcher,
    query: String,
    offset: Int,
    limit: Int,
): List<ZimSuggestion> {
    val suggestionSearch =
        try {
            suggestionSearcher.suggest(query)
        } catch (e: Exception) {
            throw ZimSearchUnavailableException("Failed to execute ZIM suggestion search", e)
        }
    try {
        val iterator = suggestionSearch.getResults(offset, limit)
        try {
            val suggestions = mutableListOf<ZimSuggestion>()
            while (iterator.hasNext()) {
                val item = iterator.next() ?: break
                suggestions.add(
                    ZimSuggestion(
                        path = item.path,
                        title = item.title,
                        snippet = if (item.hasSnippet()) item.snippet else null,
                    ),
                )
            }
            return suggestions
        } finally {
            iterator.dispose()
        }
    } finally {
        suggestionSearch.dispose()
    }
}

// libkiwix declares `throws Exception` on Searcher(Archive).
@Suppress("TooGenericExceptionCaught")
private fun createSearcher(archive: Archive): Searcher =
    try {
        Searcher(archive)
    } catch (e: Exception) {
        throw ZimSearchUnavailableException("Failed to initialize ZIM full-text searcher", e)
    }

// libkiwix declares `throws Exception` on SuggestionSearcher(Archive).
@Suppress("TooGenericExceptionCaught")
private fun createSuggestionSearcher(archive: Archive): SuggestionSearcher =
    try {
        SuggestionSearcher(archive)
    } catch (e: Exception) {
        throw ZimSearchUnavailableException("Failed to initialize ZIM suggestion searcher", e)
    }

// libkiwix 2.7.0 JNI throws plain java.lang.Exception instead of EntryNotFoundException.
@Suppress("TooGenericExceptionCaught")
private fun readArchiveInfo(
    archive: Archive,
    requestedPath: String,
): ZimArchiveInfo {
    val mainEntryPath =
        if (archive.hasMainEntry()) {
            try {
                archive.mainEntry.path
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }
    return ZimArchiveInfo(
        uuid = archive.uuid.orEmpty(),
        path = archive.filename.orEmpty().ifBlank { requestedPath },
        fileSizeBytes = archive.filesize,
        title = archive.metadataOrNull(META_TITLE),
        description = archive.metadataOrNull(META_DESCRIPTION),
        creator = archive.metadataOrNull(META_CREATOR),
        publisher = archive.metadataOrNull(META_PUBLISHER),
        date = archive.metadataOrNull(META_DATE),
        name = archive.metadataOrNull(META_NAME),
        flavour = archive.metadataOrNull(META_FLAVOUR),
        mainLanguage = archive.mainLanguage?.takeIf { it.isNotBlank() },
        languages = archive.languages?.filter { it.isNotBlank() }.orEmpty(),
        articleCount = archive.articleCount,
        mediaCount = archive.mediaCount,
        entryCount = archive.entryCount,
        allEntryCount = archive.allEntryCount,
        hasFulltextIndex = archive.hasFulltextIndex(),
        hasTitleIndex = archive.hasTitleIndex(),
        hasChecksum = archive.hasChecksum(),
        checksum = if (archive.hasChecksum()) archive.checksum else null,
        mainEntryPath = mainEntryPath,
        isMultiPart = archive.isMultiPart,
    )
}

// libkiwix 2.7.0 JNI throws plain java.lang.Exception when a metadata entry is absent.
@Suppress("TooGenericExceptionCaught")
private fun Archive.metadataOrNull(key: String): String? =
    try {
        getMetadata(key)?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

private fun readItem(entry: Entry): ZimItem {
    val item = entry.getItem(true)
    val blob = item.data
    try {
        val data = blob.data ?: ByteArray(0)
        return ZimItem(
            path = item.path,
            title = item.title,
            mimeType = item.mimetype,
            content = data,
            sizeBytes = item.size,
        )
    } finally {
        blob.dispose()
    }
}

private const val META_TITLE = "Title"
private const val META_DESCRIPTION = "Description"
private const val META_CREATOR = "Creator"
private const val META_PUBLISHER = "Publisher"
private const val META_DATE = "Date"
private const val META_NAME = "Name"
private const val META_FLAVOUR = "Flavour"
