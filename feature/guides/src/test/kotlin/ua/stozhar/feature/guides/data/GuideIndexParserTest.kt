package ua.stozhar.feature.guides.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class GuideIndexParserTest {
    @Test
    fun parsesIndexAndMapsEntity() {
        val json =
            """
            {
              "schema": 1,
              "guides": [
                {
                  "file": "guides/first-aid-basic.md",
                  "id": "first-aid-basic",
                  "title": "МОЗ нагадує: базові правила домедичної допомоги",
                  "domain": "medicine",
                  "critical": true,
                  "source_url": "https://moz.gov.ua/uk/moz-nagadue-bazovi-pravila-domedichnoi-dopomogi",
                  "source_date": "2022-10-10",
                  "retrieved_at": "2026-12-23",
                  "source_sha256": "daf124828a5062aeb6fe2caa3e1c620d519b9196abe30d5f132859b4f6e8cf8d",
                  "status": "source_verified"
                }
              ]
            }
            """.trimIndent()

        val entries = GuideIndexParser.parseIndex(json)
        assertEquals(1, entries.size)

        val rawMarkdown =
            """
            ---
            id: first-aid-basic
            status: source_verified
            ---
            1. Перший крок.

            2. Другий крок.
            """.trimIndent()

        val entity = GuideIndexParser.toEntity(entries.first(), rawMarkdown)
        assertEquals("first-aid-basic", entity.id)
        assertEquals(GuideDomain.MEDICINE, entity.domain)
        assertTrue(entity.critical)
        assertEquals("2022-10-10", entity.sourceDate)
        assertEquals("1. Перший крок.\n\n2. Другий крок.", entity.bodyMarkdown)
    }

    @Test
    fun stripFrontmatterPreservesBodyWithoutHeader() {
        val body = "1. Без заголовка."
        assertEquals(body, GuideIndexParser.stripFrontmatter(body))
    }
}
