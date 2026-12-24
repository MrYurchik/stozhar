package ua.stozhar.feature.guides.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class GuideAssetRepositoryTest {
    @Test
    fun resolveAssetPathDoesNotDoublePrefixGuidesDir() {
        assertEquals(
            "guides/first-aid-basic.md",
            GuideAssetRepository.resolveAssetPath("guides/first-aid-basic.md"),
        )
        assertEquals(
            "guides/blackout-safety.md",
            GuideAssetRepository.resolveAssetPath("guides/blackout-safety.md"),
        )
    }

    @Test
    fun resolveAssetPathPrependsGuidesDirWhenMissing() {
        assertEquals(
            "guides/first-aid-basic.md",
            GuideAssetRepository.resolveAssetPath("first-aid-basic.md"),
        )
        assertEquals(
            "guides/first-aid-basic.md",
            GuideAssetRepository.resolveAssetPath("/first-aid-basic.md"),
        )
    }

    @Test
    fun resolveAssetPathNormalizesLeadingSlashWithGuidesPrefix() {
        assertEquals(
            "guides/first-aid-basic.md",
            GuideAssetRepository.resolveAssetPath("/guides/first-aid-basic.md"),
        )
    }

    @Test
    fun resolveAssetPathMatchesRealIndexJsonContract() {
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

        val entry = GuideIndexParser.parseIndex(json).single()
        val resolved = GuideAssetRepository.resolveAssetPath(entry.file)

        assertEquals("guides/first-aid-basic.md", resolved)
        assertFalse(resolved.startsWith("guides/guides/"))
    }
}
