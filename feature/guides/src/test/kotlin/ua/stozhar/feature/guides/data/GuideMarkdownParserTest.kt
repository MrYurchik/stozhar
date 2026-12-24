package ua.stozhar.feature.guides.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GuideMarkdownParserTest {
    @Test
    fun parsesHeadingsStepsBulletsAndParagraphsVerbatim() {
        val markdown =
            """
            Вступний абзац.

            ## Алгоритм дій

            1. Оцініть власну безпеку.

            2. Зателефонуйте 103.

            - Не залишайте постраждалого.
            - Фіксуйте час накладення.
            """.trimIndent()

        val blocks = GuideMarkdownParser.parse(markdown)
        assertEquals(6, blocks.size)
        assertEquals(GuideContentBlock.Paragraph("Вступний абзац."), blocks[0])
        assertEquals(GuideContentBlock.Heading(2, "Алгоритм дій"), blocks[1])
        assertEquals(GuideContentBlock.StepCard("1", "Оцініть власну безпеку."), blocks[2])
        assertEquals(GuideContentBlock.StepCard("2", "Зателефонуйте 103."), blocks[3])
        assertEquals(GuideContentBlock.BulletItem("Не залишайте постраждалого."), blocks[4])
        assertEquals(GuideContentBlock.BulletItem("Фіксуйте час накладення."), blocks[5])
    }
}
