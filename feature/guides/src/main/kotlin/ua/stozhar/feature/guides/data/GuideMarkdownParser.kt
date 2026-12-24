package ua.stozhar.feature.guides.data

/**
 * Structured representation of a verbatim emergency guide body.
 *
 * Every block preserves the original wording, numbers, doses and punctuation
 * from the verified source document; only Markdown syntax markers are mapped
 * into display cards.
 */
sealed interface GuideContentBlock {
    data class Heading(
        val level: Int,
        val text: String,
    ) : GuideContentBlock

    data class StepCard(
        val number: String,
        val text: String,
    ) : GuideContentBlock

    data class BulletItem(
        val text: String,
    ) : GuideContentBlock

    data class Paragraph(
        val text: String,
    ) : GuideContentBlock
}

/**
 * Parses verbatim Markdown into headings, numbered step cards, bullet items
 * and paragraphs.
 */
object GuideMarkdownParser {
    private val headingRegex = Regex("""^(#{1,6})\s+(.*)$""")
    private val stepRegex = Regex("""^(\d+)\.\s+(.*)$""")
    private val bulletRegex = Regex("""^[-*+]\s+(.*)$""")

    fun parse(bodyMarkdown: String): List<GuideContentBlock> {
        val blocks = mutableListOf<GuideContentBlock>()
        val lines = bodyMarkdown.replace("\r\n", "\n").replace("\r", "\n").lines()
        val paragraphBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                blocks.add(GuideContentBlock.Paragraph(paragraphBuffer.joinToString(" ")))
                paragraphBuffer.clear()
            }
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            val block = if (line.isEmpty()) null else matchBlock(line)
            when {
                line.isEmpty() -> {
                    flushParagraph()
                }

                block != null -> {
                    flushParagraph()
                    blocks.add(block)
                }

                else -> {
                    paragraphBuffer.add(line)
                }
            }
        }
        flushParagraph()
        return blocks
    }

    private fun matchBlock(line: String): GuideContentBlock? {
        val headingMatch = headingRegex.matchEntire(line)
        val stepMatch = stepRegex.matchEntire(line)
        val bulletMatch = bulletRegex.matchEntire(line)
        return when {
            headingMatch != null -> {
                GuideContentBlock.Heading(
                    level = headingMatch.groupValues[1].length,
                    text = headingMatch.groupValues[2].trim(),
                )
            }

            stepMatch != null -> {
                GuideContentBlock.StepCard(
                    number = stepMatch.groupValues[1],
                    text = stepMatch.groupValues[2].trim(),
                )
            }

            bulletMatch != null -> {
                GuideContentBlock.BulletItem(bulletMatch.groupValues[1].trim())
            }

            else -> {
                null
            }
        }
    }
}
