package ua.stozhar.core.database.search

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * Builds FTS5 queries over `settlements` and its external content index
 * `settlements_fts`.
 *
 * Duplicate settlement names exist in GeoNames UA, so results are ranked by
 * administrative feature code first (`PPLC` -> `PPLA` -> `PPLA2` -> `PPLA3` ->
 * `PPLA4` -> `PPL`), then population descending, then BM25 relevance, and
 * finally name and id for deterministic ties.
 */
object SettlementSearch {
    /** Upper bound for a single settlement search response. */
    const val DEFAULT_LIMIT = 30

    private const val SQL =
        "SELECT settlements.* FROM settlements " +
            "JOIN settlements_fts ON settlements_fts.rowid = settlements.rowid " +
            "WHERE settlements_fts MATCH ? " +
            "ORDER BY " +
            "CASE settlements.featureCode " +
            "WHEN 'PPLC' THEN 0 " +
            "WHEN 'PPLA' THEN 1 " +
            "WHEN 'PPLA2' THEN 2 " +
            "WHEN 'PPLA3' THEN 3 " +
            "WHEN 'PPLA4' THEN 4 " +
            "WHEN 'PPLX' THEN 6 " +
            "ELSE 5 " +
            "END ASC, " +
            "settlements.population DESC, " +
            "bm25(settlements_fts), " +
            "settlements.name ASC, " +
            "settlements.id ASC " +
            "LIMIT ?"

    /**
     * Returns a ranked FTS5 search query for [text], or `null` when [text]
     * has no searchable terms.
     */
    fun query(
        text: String,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = UkrainianTextNormalizer.ftsMatch(text) ?: return null
        return SimpleSQLiteQuery(SQL, arrayOf<Any>(match, limit))
    }
}
