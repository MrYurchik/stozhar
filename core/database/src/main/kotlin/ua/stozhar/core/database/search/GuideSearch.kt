package ua.stozhar.core.database.search

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import ua.stozhar.core.model.GuideDomain

/**
 * Builds FTS5 queries over `guides` and its external content index `guides_fts`.
 *
 * Critical guides are always ordered first, followed by BM25 relevance (lower
 * is better in SQLite's `bm25()`), then title and id for deterministic order.
 */
object GuideSearch {
    /** Upper bound for a single guide search response. */
    const val DEFAULT_LIMIT = 50

    private const val SQL_ALL_DOMAINS =
        "SELECT guides.* FROM guides JOIN guides_fts ON guides_fts.rowid = guides.rowid " +
            "WHERE guides_fts MATCH ? ORDER BY guides.critical DESC, bm25(guides_fts), guides.title, guides.id LIMIT ?"

    private const val SQL_WITH_DOMAIN =
        "SELECT guides.* FROM guides JOIN guides_fts ON guides_fts.rowid = guides.rowid " +
            "WHERE guides_fts MATCH ? AND guides.domain = ? " +
            "ORDER BY guides.critical DESC, bm25(guides_fts), guides.title, guides.id LIMIT ?"

    /**
     * Returns a search query for [text] over guide titles and bodies, optionally
     * filtered by [domain], or `null` when [text] has no searchable terms.
     */
    fun query(
        text: String,
        domain: GuideDomain? = null,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = FtsQuery.match(text) ?: return null
        return if (domain == null) {
            SimpleSQLiteQuery(SQL_ALL_DOMAINS, arrayOf<Any>(match, limit))
        } else {
            SimpleSQLiteQuery(SQL_WITH_DOMAIN, arrayOf<Any>(match, domain.key, limit))
        }
    }
}
