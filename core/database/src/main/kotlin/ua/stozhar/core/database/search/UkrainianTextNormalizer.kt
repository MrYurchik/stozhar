package ua.stozhar.core.database.search

import java.util.Locale

/**
 * Text normalization helpers for offline Ukrainian and Latin place search.
 *
 * Ukrainian place names frequently contain apostrophes written with different
 * Unicode code points (ASCII `'`, typographic `’`, modifier letter
 * `ʼ`, left quote `‘`, grave accent, prime). Folding those variants
 * consistently ensures queries match regardless of which keyboard apostrophe
 * the user types — or whether they omit it altogether.
 */
object UkrainianTextNormalizer {
    private val APOSTROPHE_CHARS =
        setOf(
            '\'',
            '’',
            'ʼ',
            '‘',
            '`',
            '′',
            '‛',
            'ʹ',
        )

    private val WHITESPACE = Regex("\\s+")

    /** Removes all recognized apostrophe characters from [text]. */
    fun stripApostrophes(text: String): String =
        buildString(text.length) {
            for (ch in text) {
                if (ch !in APOSTROPHE_CHARS) {
                    append(ch)
                }
            }
        }

    /**
     * Normalizes [text] for apostrophe-insensitive, case-insensitive full-text
     * indexing and querying.
     *
     * Apostrophes are removed so words like `Кам'янець` and `Камянець` produce
     * the same token (`камянець`). All other non-alphanumeric separators (such
     * as hyphens and quotes) become single spaces.
     */
    fun normalizeForSearch(text: String): String {
        val out = StringBuilder(text.length)
        var lastWasSpace = true
        for (ch in text.lowercase(Locale.ROOT)) {
            when {
                ch in APOSTROPHE_CHARS -> {
                    Unit
                }

                ch.isLetterOrDigit() -> {
                    out.append(ch)
                    lastWasSpace = false
                }

                !lastWasSpace -> {
                    out.append(' ')
                    lastWasSpace = true
                }
            }
        }
        return out.toString().trim()
    }

    /**
     * Joins normalized non-blank tokens from [parts], keeping unique tokens in
     * insertion order and capping the output at [maxLength] characters.
     */
    fun buildNormalizedSearchText(
        parts: Iterable<String>,
        maxLength: Int = DEFAULT_MAX_SEARCH_TEXT_LENGTH,
    ): String {
        val seen = LinkedHashSet<String>()
        val out = StringBuilder()
        for (part in parts) {
            val normalized = normalizeForSearch(part)
            if (normalized.isEmpty()) continue
            for (token in normalized.split(WHITESPACE)) {
                if (token.isEmpty() || !seen.add(token)) continue
                val separatorLength = if (out.isEmpty()) 0 else 1
                if (out.length + separatorLength + token.length > maxLength) {
                    return out.toString()
                }
                if (separatorLength == 1) out.append(' ')
                out.append(token)
            }
        }
        return out.toString()
    }

    /**
     * Builds an FTS5 `MATCH` expression from [input] using apostrophe-folded
     * normalization. The last token is matched as a prefix for
     * search-as-you-type. Returns `null` when nothing searchable remains.
     */
    fun ftsMatch(input: String): String? {
        val normalized = normalizeForSearch(input)
        val terms = normalized.split(WHITESPACE).filter { it.isNotEmpty() }
        return if (terms.isEmpty()) null else quoteTermsWithPrefix(terms)
    }

    /**
     * Builds a column-filtered FTS5 `MATCH` expression targeting only the
     * `name` column of `pois_fts` (no address search in MVP).
     *
     * Because `pois.name` is indexed verbatim by SQLite `unicode61`,
     * apostrophe variants are converted to spaces before quoting so any
     * apostrophe character typed by the user matches any stored variant.
     */
    fun nameOnlyFtsMatch(input: String): String? {
        val cleaned =
            buildString(input.length) {
                for (ch in input.lowercase(Locale.ROOT)) {
                    if (ch in APOSTROPHE_CHARS || !ch.isLetterOrDigit()) {
                        append(' ')
                    } else {
                        append(ch)
                    }
                }
            }
        val terms = cleaned.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return null
        return "name : " + quoteTermsWithPrefix(terms)
    }

    private fun quoteTermsWithPrefix(terms: List<String>): String =
        terms
            .mapIndexed { index, term ->
                val quoted = "\"" + term.replace("\"", "\"\"") + "\""
                if (index == terms.lastIndex) "$quoted*" else quoted
            }.joinToString(separator = " ")

    /** Default maximum length for a single settlement `searchText` field. */
    const val DEFAULT_MAX_SEARCH_TEXT_LENGTH = 512
}
