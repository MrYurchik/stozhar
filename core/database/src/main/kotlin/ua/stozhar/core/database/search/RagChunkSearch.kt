package ua.stozhar.core.database.search

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import ua.stozhar.core.model.GuideDomain

/**
 * Builds FTS5 queries over `rag_chunks` and its external content index
 * `rag_chunks_fts`.
 *
 * Two query modes are provided:
 * - [query]: strict implicit-AND matching via [FtsQuery.match] for concise
 *   keyword searches.
 * - [queryAnyTerm]: OR matching over sanitized prefix tokens for
 *   natural-language questions where BM25 naturally ranks chunks matching the
 *   most terms highest.
 *
 * Weights favor section headings and titles over body text (`sourceTitle` 2.0,
 * `heading` 4.0, `headingPath` 2.0, `content` 1.0).
 */
object RagChunkSearch {
    /** Default maximum number of FTS5 candidates returned for hybrid fusion. */
    const val DEFAULT_LIMIT = 20

    private const val SQL_ALL_DOMAINS =
        "SELECT rag_chunks.* FROM rag_chunks " +
            "JOIN rag_chunks_fts ON rag_chunks_fts.rowid = rag_chunks.rowid " +
            "WHERE rag_chunks_fts MATCH ? " +
            "ORDER BY bm25(rag_chunks_fts, 2.0, 4.0, 2.0, 1.0), rag_chunks.critical DESC, rag_chunks.id LIMIT ?"

    private const val SQL_WITH_DOMAIN =
        "SELECT rag_chunks.* FROM rag_chunks " +
            "JOIN rag_chunks_fts ON rag_chunks_fts.rowid = rag_chunks.rowid " +
            "WHERE rag_chunks_fts MATCH ? AND rag_chunks.domain = ? " +
            "ORDER BY bm25(rag_chunks_fts, 2.0, 4.0, 2.0, 1.0), rag_chunks.critical DESC, rag_chunks.id LIMIT ?"

    private val WORD_SPLIT = Regex("""[^\p{L}\p{N}'’]+""")
    private const val MIN_TOKEN_LENGTH = 2
    private const val MIN_STEM_LENGTH = 5
    private const val MAX_TOKENS = 24

    /**
     * Returns a strict AND FTS5 query for [text], optionally filtered by
     * [domain], or `null` when [text] contains nothing searchable.
     */
    fun query(
        text: String,
        domain: GuideDomain? = null,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = FtsQuery.match(text) ?: return null
        return buildQuery(match, domain, limit)
    }

    /**
     * Returns an OR FTS5 query over sanitized terms from natural-language
     * [text], optionally filtered by [domain], or `null` when no searchable
     * terms remain.
     */
    fun queryAnyTerm(
        text: String,
        domain: GuideDomain? = null,
        limit: Int = DEFAULT_LIMIT,
    ): SupportSQLiteQuery? {
        require(limit > 0) { "Search limit must be positive" }
        val match = matchAnyTerm(text) ?: return null
        return buildQuery(match, domain, limit)
    }

    /**
     * Builds a safe `OR`-joined FTS5 `MATCH` expression from untrusted
     * natural-language [input]. Short stop-length tokens are ignored unless
     * they are the only tokens available.
     */
    fun matchAnyTerm(input: String): String? {
        val rawTokens =
            input
                .lowercase()
                .split(WORD_SPLIT)
                .map { it.trim('\'', '’') }
                .filter { token -> token.any { it.isLetterOrDigit() } }
        if (rawTokens.isEmpty()) return null
        val filtered = rawTokens.filter { it.length >= MIN_TOKEN_LENGTH }.ifEmpty { rawTokens }
        val unique = filtered.distinct().take(MAX_TOKENS)
        return unique.joinToString(separator = " OR ") { token ->
            val stem =
                if (token.length >= MIN_STEM_LENGTH && token.all { it.isLetter() }) {
                    token.dropLast(1)
                } else {
                    token
                }
            val quoted = "\"" + stem.replace("\"", "\"\"") + "\""
            "$quoted*"
        }
    }

    private fun buildQuery(
        match: String,
        domain: GuideDomain?,
        limit: Int,
    ): SupportSQLiteQuery =
        if (domain == null) {
            SimpleSQLiteQuery(SQL_ALL_DOMAINS, arrayOf<Any>(match, limit))
        } else {
            SimpleSQLiteQuery(SQL_WITH_DOMAIN, arrayOf<Any>(match, domain.key, limit))
        }
}
