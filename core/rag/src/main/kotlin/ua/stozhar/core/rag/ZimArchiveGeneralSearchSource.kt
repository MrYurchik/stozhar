package ua.stozhar.core.rag

import ua.stozhar.core.zim.ZimArchive
import ua.stozhar.core.zim.ZimClosedException
import ua.stozhar.core.zim.ZimSearchUnavailableException

/**
 * `:core:zim` implementation of [ZimGeneralSearchSource] backed by an opened
 * Wikipedia [ZimArchive].
 */
class ZimArchiveGeneralSearchSource(
    private val archive: ZimArchive,
) : ZimGeneralSearchSource {
    override val isInstalled: Boolean
        get() = !archive.isClosed && archive.info.hasFulltextIndex

    override suspend fun search(
        query: String,
        limit: Int,
    ): List<ZimGeneralHit> {
        if (!isInstalled || query.isBlank() || limit <= 0) return emptyList()
        val safeLimit = limit.coerceAtMost(ZimArchive.MAX_PAGE_SIZE)
        return try {
            archive
                .search(query = query, offset = 0, limit = safeLimit)
                .hits
                .map { hit ->
                    ZimGeneralHit(
                        title = hit.title,
                        path = hit.path,
                        snippet = hit.snippet,
                        score = hit.score,
                        zimId = hit.zimId,
                    )
                }
        } catch (_: ZimSearchUnavailableException) {
            emptyList()
        } catch (_: ZimClosedException) {
            emptyList()
        }
    }
}
