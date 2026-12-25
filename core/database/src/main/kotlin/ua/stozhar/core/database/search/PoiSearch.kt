package ua.stozhar.core.database.search

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * Builds FTS5 queries over `pois` and its external content index `pois_fts`.
 *
 * Results are ordered by BM25 relevance (lower is better in SQLite's `bm25()`
 * helper), then by name and id so equal scores are deterministic.
 */
object PoiSearch {
    /** Upper bound for a single POI search response. */
    const val DEFAULT_LIMIT = 50

    private const val SQL =
        "SELECT pois.* FROM pois JOIN pois_fts ON pois_fts.rowid = pois.rowid " +
            "WHERE pois_fts MATCH ? ORDER BY bm25(pois_fts), pois.name, pois.id LIMIT ?"

    /**
     * Returns a search query for [text] over POI names and addresses, or
     * `null` when [text] has no searchable terms (the caller should show an
     * empty result instead of running SQL).
     */
    fun query(
        text: String,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = FtsQuery.match(text) ?: return null
        return SimpleSQLiteQuery(SQL, arrayOf<Any>(match, limit))
    }

    /**
     * Returns a search query restricted strictly to POI names (no address
     * search in MVP), matching apostrophe-folded `nameSearchText` across all
     * recognized apostrophe variants (`'`, `’`, `ʼ`, etc.) and omitted
     * apostrophes.
     */
    fun queryByName(
        text: String,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = UkrainianTextNormalizer.nameOnlyFtsMatch(text) ?: return null
        return SimpleSQLiteQuery(SQL, arrayOf<Any>(match, limit))
    }
}
