package ua.stozhar.core.database.search

/**
 * Builds safe FTS5 `MATCH` expressions from untrusted user input.
 *
 * Every term is wrapped in double quotes, so FTS5 operators (`AND`, `OR`,
 * `NOT`, `NEAR`, column filters, parentheses) cannot change the query shape or
 * make SQLite raise a syntax error. Terms without any letter or digit are
 * dropped, because FTS5 cannot tokenize them. The last term is matched as a
 * prefix, which makes search-as-you-type find words that are still being
 * typed in Ukrainian or Latin text.
 */
object FtsQuery {
    private val WHITESPACE = Regex("\\s+")

    /**
     * Returns an FTS5 expression matching all [input] terms, or `null` when
     * the input contains nothing searchable.
     */
    fun match(input: String): String? {
        val terms = input.trim().split(WHITESPACE).filter { term -> term.any { it.isLetterOrDigit() } }
        if (terms.isEmpty()) return null
        return terms
            .mapIndexed { index, term ->
                val quoted = "\"" + term.replace("\"", "\"\"") + "\""
                if (index == terms.lastIndex) "$quoted*" else quoted
            }.joinToString(separator = " ")
    }
}
