package ua.stozhar.core.rag

import java.security.MessageDigest

/**
 * Deterministic heading-based Markdown chunker shared in logic with
 * `content/rag/tools/build_guide_embeddings.py`.
 *
 * Splits verbatim guide Markdown by ATX headings (`#`..`######`), maintaining
 * a hierarchical breadcrumb stack (`headingPath`). Sections longer than
 * [maxChunkChars] are split on blank-line paragraph boundaries so each chunk
 * stays well within the `multilingual-e5-small` token budget while preserving
 * every word, number, dose and punctuation mark verbatim.
 */
object MarkdownHeadingChunker {
    /** Default maximum character length of a single chunk body. */
    const val DEFAULT_MAX_CHUNK_CHARS = 1200

    /** Separator between nested headings in [RagChunk.headingPath]. */
    const val HEADING_PATH_SEPARATOR = " > "

    private val HEADING_REGEX = Regex("""^(#{1,6})\s+(.*)$""")
    private const val FRONTMATTER_DELIMITER = "---"

    /**
     * Splits [document] into ordered, verbatim [RagChunk] items with
     * deterministic IDs (`"${document.id}#$ordinal"`).
     */
    fun chunk(
        document: RagSourceDocument,
        maxChunkChars: Int = DEFAULT_MAX_CHUNK_CHARS,
    ): List<RagChunk> {
        require(maxChunkChars > 0) { "maxChunkChars must be positive" }
        val body = stripFrontmatter(document.bodyMarkdown)
        val sections = splitIntoSections(body)
        val chunks = mutableListOf<RagChunk>()
        var ordinal = 0
        for (section in sections) {
            val parts = splitLongText(section.body, maxChunkChars)
            for (part in parts) {
                val content = part.trim()
                if (content.isEmpty()) continue
                chunks.add(
                    RagChunk(
                        id = "${document.id}#$ordinal",
                        sourceId = document.id,
                        sourceTitle = document.title,
                        domain = document.domain,
                        critical = document.critical,
                        heading = section.heading,
                        headingPath = section.headingPath,
                        content = content,
                        ordinal = ordinal,
                        sourceUrl = document.sourceUrl,
                        sourceDate = document.sourceDate,
                        sourceSha256 = document.sourceSha256,
                    ),
                )
                ordinal++
            }
        }
        return chunks
    }

    /**
     * Returns the lowercase hex SHA-256 of [text] encoded as UTF-8.
     */
    fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (byte in digest) {
                append(HEX_CHARS[(byte.toInt() shr NIBBLE_SHIFT) and NIBBLE_MASK])
                append(HEX_CHARS[byte.toInt() and NIBBLE_MASK])
            }
        }
    }

    /**
     * Removes a leading YAML frontmatter block (`--- ... ---`) if present,
     * normalizing CRLF/CR line endings to LF.
     */
    fun stripFrontmatter(markdown: String): String {
        val normalized = markdown.replace("\r\n", "\n").replace("\r", "\n")
        val lines = normalized.split('\n')
        val endIndex =
            if (lines.firstOrNull()?.trim() == FRONTMATTER_DELIMITER) {
                lines.drop(1).indexOfFirst { it.trim() == FRONTMATTER_DELIMITER }
            } else {
                -1
            }
        return if (endIndex < 0) normalized else lines.drop(endIndex + 2).joinToString("\n")
    }

    private fun splitIntoSections(body: String): List<RawSection> {
        val lines = body.split('\n')
        val headingStack = mutableListOf<Pair<Int, String>>()
        val buffer = mutableListOf<String>()
        val sections = mutableListOf<RawSection>()

        fun currentHeading(): String = headingStack.lastOrNull()?.second.orEmpty()

        fun currentPath(): String = headingStack.joinToString(HEADING_PATH_SEPARATOR) { it.second }

        fun flushSection() {
            val text = buffer.joinToString("\n").trim()
            if (text.isNotEmpty()) {
                sections.add(
                    RawSection(
                        heading = currentHeading(),
                        headingPath = currentPath(),
                        body = text,
                    ),
                )
            }
            buffer.clear()
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            val match = HEADING_REGEX.matchEntire(trimmed)
            if (match != null) {
                flushSection()
                val level = match.groupValues[1].length
                val title = match.groupValues[2].trim()
                while (headingStack.isNotEmpty() && headingStack.last().first >= level) {
                    headingStack.removeAt(headingStack.lastIndex)
                }
                if (title.isNotEmpty()) {
                    headingStack.add(level to title)
                }
            } else {
                buffer.add(rawLine)
            }
        }
        flushSection()
        return sections
    }

    private fun splitLongText(
        text: String,
        maxChunkChars: Int,
    ): List<String> {
        val trimmed = text.trim()
        if (trimmed.length <= maxChunkChars) return listOf(trimmed)

        val paragraphs =
            trimmed
                .split(PARAGRAPH_SPLIT)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        return if (paragraphs.size <= 1) {
            listOf(trimmed)
        } else {
            groupParagraphs(paragraphs, maxChunkChars)
        }
    }

    private fun groupParagraphs(
        paragraphs: List<String>,
        maxChunkChars: Int,
    ): List<String> {
        val parts = mutableListOf<String>()
        val current = StringBuilder()
        for (paragraph in paragraphs) {
            val candidateLength =
                if (current.isEmpty()) paragraph.length else current.length + 2 + paragraph.length
            if (current.isNotEmpty() && candidateLength > maxChunkChars) {
                parts.add(current.toString())
                current.clear()
            }
            if (current.isNotEmpty()) {
                current.append("\n\n")
            }
            current.append(paragraph)
        }
        if (current.isNotEmpty()) {
            parts.add(current.toString())
        }
        return parts
    }

    private data class RawSection(
        val heading: String,
        val headingPath: String,
        val body: String,
    )

    private val PARAGRAPH_SPLIT = Regex("\n{2,}")
    private const val HEX_CHARS = "0123456789abcdef"
    private const val NIBBLE_SHIFT = 4
    private const val NIBBLE_MASK = 0x0F
}
