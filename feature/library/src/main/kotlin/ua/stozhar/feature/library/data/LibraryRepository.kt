package ua.stozhar.feature.library.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ua.stozhar.core.zim.ZimArchive
import ua.stozhar.core.zim.ZimEngine
import ua.stozhar.core.zim.ZimEntryNotFoundException
import ua.stozhar.core.zim.ZimException
import ua.stozhar.core.zim.ZimOpenException
import ua.stozhar.core.zim.ZimSearchUnavailableException
import ua.stozhar.core.zim.ZimSuggestion
import java.io.Closeable
import java.io.File

/**
 * Data source backing the offline Library screen and article reader.
 */
interface LibraryDataSource : Closeable {
    suspend fun listArchives(): List<LibraryArchive>

    suspend fun openMainEntry(archiveId: String): LibraryArticle

    suspend fun readArticle(
        archiveId: String,
        path: String,
    ): LibraryArticle

    suspend fun readResource(
        archiveId: String,
        path: String,
    ): LibraryResource?

    suspend fun search(
        query: String,
        archiveId: String? = null,
        limit: Int = DEFAULT_SEARCH_LIMIT,
    ): LibrarySearchOutcome

    suspend fun suggest(
        query: String,
        archiveId: String? = null,
        limit: Int = DEFAULT_SUGGEST_LIMIT,
    ): List<LibrarySearchHit>

    companion object {
        const val DEFAULT_SEARCH_LIMIT = 30
        const val DEFAULT_SUGGEST_LIMIT = 10
    }
}

/**
 * [LibraryDataSource] backed by local `.zim` files on device storage and
 * [ZimEngine].
 */
class ZimLibraryDataSource(
    private val scanDirectories: List<File>,
    private val zimEngine: ZimEngine,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LibraryDataSource {
    private val lock = Any()
    private val openArchives = LinkedHashMap<String, ZimArchive>()
    private var archiveIndex: Map<String, LibraryArchive> = emptyMap()

    override suspend fun listArchives(): List<LibraryArchive> =
        withContext(ioDispatcher) {
            val files = discoverZimFiles(scanDirectories)
            val discovered = mutableListOf<LibraryArchive>()
            val nextIndex = LinkedHashMap<String, LibraryArchive>()
            val validPaths = mutableSetOf<String>()

            files.forEach { file ->
                val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                validPaths.add(canonical)
                val archive = openArchiveOrNull(canonical)
                if (archive != null) {
                    val info = archive.info
                    val model =
                        LibraryArchive(
                            id = canonical,
                            filePath = canonical,
                            fileName = file.name,
                            title = info.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
                            description = info.description?.takeIf { it.isNotBlank() },
                            language = info.mainLanguage?.takeIf { it.isNotBlank() },
                            articleCount = info.articleCount,
                            fileSizeBytes = info.fileSizeBytes,
                            hasFulltextIndex = info.hasFulltextIndex,
                            date = info.date?.takeIf { it.isNotBlank() },
                            mainEntryPath = info.mainEntryPath,
                        )
                    discovered.add(model)
                    nextIndex[canonical] = model
                }
            }

            synchronized(lock) {
                val staleKeys = openArchives.keys.filterNot { it in validPaths }
                staleKeys.forEach { key ->
                    runCatching { openArchives.remove(key)?.close() }
                }
                archiveIndex = nextIndex
            }

            discovered.sortedBy { it.title.lowercase() }
        }

    override suspend fun openMainEntry(archiveId: String): LibraryArticle {
        val archive = getOrOpenArchive(archiveId)
        val item = archive.readMainEntry()
        return LibraryArticle(
            archiveId = archiveId,
            archiveTitle = resolveArchiveTitle(archive),
            path = item.path,
            title = item.title.ifBlank { item.path },
            mimeType = item.mimeType,
            html = item.asUtf8Text(),
        )
    }

    override suspend fun readArticle(
        archiveId: String,
        path: String,
    ): LibraryArticle {
        val archive = getOrOpenArchive(archiveId)
        val item = archive.readByPath(path)
        return LibraryArticle(
            archiveId = archiveId,
            archiveTitle = resolveArchiveTitle(archive),
            path = item.path,
            title = item.title.ifBlank { item.path },
            mimeType = item.mimeType,
            html = item.asUtf8Text(),
        )
    }

    override suspend fun readResource(
        archiveId: String,
        path: String,
    ): LibraryResource? =
        runCatching {
            val archive = getOrOpenArchive(archiveId)
            val item = archive.readByPath(path)
            LibraryResource(mimeType = item.mimeType, content = item.content)
        }.getOrElse { error ->
            if (error is ZimEntryNotFoundException || error is ZimOpenException) {
                null
            } else {
                throw error
            }
        }

    override suspend fun search(
        query: String,
        archiveId: String?,
        limit: Int,
    ): LibrarySearchOutcome =
        withContext(ioDispatcher) {
            if (query.isBlank()) {
                return@withContext LibrarySearchOutcome(hits = emptyList(), unavailableArchiveTitles = emptyList())
            }
            val targets = targetArchives(archiveId)
            val hits = mutableListOf<LibrarySearchHit>()
            val unavailable = mutableListOf<String>()
            for (entry in targets) {
                val archive = openArchiveOrNull(entry.id) ?: continue
                try {
                    val result = archive.search(query = query, limit = limit)
                    result.hits.forEach { hit ->
                        hits.add(
                            LibrarySearchHit(
                                archiveId = entry.id,
                                archiveTitle = entry.title,
                                path = hit.path,
                                title = hit.title.ifBlank { hit.path },
                                snippet = LibraryUrlResolver.stripSnippetHtml(hit.snippet),
                            ),
                        )
                    }
                } catch (_: ZimSearchUnavailableException) {
                    unavailable.add(entry.title)
                }
            }
            LibrarySearchOutcome(hits = hits, unavailableArchiveTitles = unavailable)
        }

    override suspend fun suggest(
        query: String,
        archiveId: String?,
        limit: Int,
    ): List<LibrarySearchHit> =
        withContext(ioDispatcher) {
            if (query.isBlank()) return@withContext emptyList()
            val targets = targetArchives(archiveId)
            val suggestions = mutableListOf<LibrarySearchHit>()
            for (entry in targets) {
                val archive = openArchiveOrNull(entry.id) ?: continue
                val results =
                    try {
                        archive.suggest(query = query, limit = limit)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: ZimException) {
                        null
                    }
                results?.forEach { suggestion ->
                    suggestions.add(mapSuggestionToHit(entry, suggestion))
                }
            }
            suggestions.take(limit)
        }

    override fun close() {
        synchronized(lock) {
            openArchives.values.forEach { runCatching { it.close() } }
            openArchives.clear()
            archiveIndex = emptyMap()
        }
    }

    private suspend fun openArchiveOrNull(archiveId: String): ZimArchive? =
        try {
            getOrOpenArchive(archiveId)
        } catch (error: CancellationException) {
            throw error
        } catch (_: ZimException) {
            null
        }

    private suspend fun getOrOpenArchive(archiveId: String): ZimArchive {
        val cached =
            synchronized(lock) {
                openArchives[archiveId]?.takeIf { !it.isClosed }
                    ?: run {
                        openArchives.remove(archiveId)
                        null
                    }
            }
        if (cached != null) return cached

        val opened = zimEngine.open(archiveId)
        return synchronized(lock) {
            val existing = openArchives[archiveId]
            if (existing != null && !existing.isClosed) {
                opened.close()
                existing
            } else {
                openArchives[archiveId] = opened
                opened
            }
        }
    }

    private suspend fun targetArchives(archiveId: String?): List<LibraryArchive> {
        val current = synchronized(lock) { archiveIndex }
        val entries =
            if (current.isEmpty()) {
                listArchives()
            } else {
                current.values.toList()
            }
        return if (archiveId == null) entries else entries.filter { it.id == archiveId }
    }

    companion object {
        private fun resolveArchiveTitle(archive: ZimArchive): String =
            archive.info.title?.takeIf { it.isNotBlank() } ?: File(archive.info.path).nameWithoutExtension

        private const val PACKS_DIRECTORY = "packs"
        private const val ZIM_EXTENSION = "zim"
        private const val MAX_SCAN_DEPTH = 2

        private fun discoverZimFiles(scanDirectories: List<File>): List<File> {
            val found = LinkedHashMap<String, File>()
            scanDirectories.forEach { root ->
                if (!root.isDirectory) return@forEach
                root
                    .walkTopDown()
                    .maxDepth(MAX_SCAN_DEPTH)
                    .filter { it.isFile && it.extension.equals(ZIM_EXTENSION, ignoreCase = true) }
                    .forEach { file ->
                        val key = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                        found.putIfAbsent(key, file)
                    }
            }
            return found.values.toList()
        }

        /** Creates the default [ZimLibraryDataSource] backed by app-local pack directories. */
        fun createDefault(context: Context): LibraryDataSource {
            val appContext = context.applicationContext
            return ZimLibraryDataSource(
                scanDirectories = defaultDirectories(appContext),
                zimEngine = ZimEngine(appContext),
            )
        }

        /** Returns the default local directories scanned for downloaded ZIM packs. */
        fun defaultDirectories(context: Context): List<File> {
            val appContext = context.applicationContext
            return buildList {
                add(File(appContext.filesDir, PACKS_DIRECTORY))
                appContext.getExternalFilesDir(PACKS_DIRECTORY)?.let(::add)
            }
        }
    }
}

/**
 * Maps a raw ZIM title suggestion to a UI search hit.
 *
 * libzim wraps matched words in suggestion snippets with `<b>` highlight tags;
 * they are stripped here exactly like full-text search snippets so the UI
 * never shows raw markup.
 */
internal fun mapSuggestionToHit(
    archive: LibraryArchive,
    suggestion: ZimSuggestion,
): LibrarySearchHit =
    LibrarySearchHit(
        archiveId = archive.id,
        archiveTitle = archive.title,
        path = suggestion.path,
        title = suggestion.title.ifBlank { suggestion.path },
        snippet = LibraryUrlResolver.stripSnippetHtml(suggestion.snippet.orEmpty()),
    )
