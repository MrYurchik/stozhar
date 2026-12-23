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
    private val headingRegex = Regex("^(#{1,6})\s+(.*)$")
    private val stepRegex = Regex("^(\d+)\.\s+(.*)$")
    private val bulletRegex = Regex("^[-*+]\s+(.*)$")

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
            if (line.isEmpty()) {
                flushParagraph()
                continue
            }
            val headingMatch = headingRegex.matchEntire(line)
            if (headingMatch != null) {
                flushParagraph()
                blocks.add(
                    GuideContentBlock.Heading(
                        level = headingMatch.groupValues[1].length,
                        text = headingMatch.groupValues[2].trim(),
                    ),
                )
                continue
            }
            val stepMatch = stepRegex.matchEntire(line)
            if (stepMatch != null) {
                flushParagraph()
                blocks.add(
                    GuideContentBlock.StepCard(
                        number = stepMatch.groupValues[1],
                        text = stepMatch.groupValues[2].trim(),
                    ),
                )
                continue
            }
            val bulletMatch = bulletRegex.matchEntire(line)
            if (bulletMatch != null) {
                flushParagraph()
                blocks.add(GuideContentBlock.BulletItem(bulletMatch.groupValues[1].trim()))
                continue
            }
            paragraphBuffer.add(line)
        }
        flushParagraph()
        return blocks
    }
}
