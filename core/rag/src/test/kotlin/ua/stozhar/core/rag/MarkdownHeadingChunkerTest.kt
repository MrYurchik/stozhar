package ua.stozhar.core.rag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class MarkdownHeadingChunkerTest {
    @Test
    fun splitsByNestedHeadingsAndTracksBreadcrumbPath() {
        val doc =
            RagSourceDocument(
                id = "blackout-safety",
                title = "Безпека під час блекауту",
                domain = GuideDomain.SAFETY,
                critical = true,
                sourceUrl = "https://example.org/blackout",
                sourceDate = "2026-01-01",
                sourceSha256 = "abc123",
                bodyMarkdown =
                    """
                    ---
                    id: blackout-safety
                    title: Безпека під час блекауту
                    domain: safety
                    ---
                    Вступ.

                    ## Джерела живлення

                    ### Генератори
                    Тримайте генератор на вулиці.

                    ### Зарядні станції
                    Не перекривайте вентиляцію.
                    """.trimIndent(),
            )

        val chunks = MarkdownHeadingChunker.chunk(doc)
        assertEquals(3, chunks.size)
        assertEquals("blackout-safety#0", chunks[0].id)
        assertEquals("", chunks[0].heading)
        assertEquals("", chunks[0].headingPath)
        assertEquals("Вступ.", chunks[0].content)
        assertEquals(GuideDomain.SAFETY, chunks[0].domain)

        assertEquals("Генератори", chunks[1].heading)
        assertEquals("Джерела живлення > Генератори", chunks[1].headingPath)
        assertEquals("Тримайте генератор на вулиці.", chunks[1].content)

        assertEquals("Зарядні станції", chunks[2].heading)
        assertEquals("Джерела живлення > Зарядні станції", chunks[2].headingPath)
    }

    @Test
    fun splitsOversizedSectionOnParagraphBoundaries() {
        val para = "А".repeat(80)
        val doc =
            RagSourceDocument(
                id = "water",
                title = "Вода",
                domain = GuideDomain.SURVIVAL,
                critical = true,
                sourceUrl = "https://example.org/water",
                sourceDate = "2026-01-01",
                sourceSha256 = "def456",
                bodyMarkdown = "## Кип'ятіння\n$para\n\n$para\n\n$para",
            )

        val chunks = MarkdownHeadingChunker.chunk(doc, maxChunkChars = 170)
        assertEquals(2, chunks.size)
        assertTrue(chunks.all { it.heading == "Кип'ятіння" })
        assertEquals(0, chunks[0].ordinal)
        assertEquals(1, chunks[1].ordinal)
    }

    @Test
    fun preservesVerbatimContentWithoutHeadings() {
        val doc =
            RagSourceDocument(
                id = "first-aid",
                title = "Домедична",
                domain = GuideDomain.MEDICINE,
                critical = true,
                sourceUrl = "https://example.org/fa",
                sourceDate = "2022-10-10",
                sourceSha256 = "hash",
                bodyMarkdown = "1. Зупиніть кровотечу.\n\n2. Викличте 103.",
            )

        val chunks = MarkdownHeadingChunker.chunk(doc)
        assertEquals(1, chunks.size)
        assertEquals("1. Зупиніть кровотечу.\n\n2. Викличте 103.", chunks[0].content)
    }
}
