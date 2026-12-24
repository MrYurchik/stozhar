package ua.stozhar.core.llm.benchmark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkPromptsTest {
    @Test
    fun suiteHasExactly50UniqueUkrainianPrompts() {
        val prompts = BenchmarkPrompts.all
        assertEquals(BenchmarkPrompts.EXPECTED_COUNT, prompts.size)
        assertEquals(prompts.size, prompts.map { it.id }.toSet().size)
        assertEquals(prompts.size, prompts.map { it.question }.toSet().size)
        prompts.forEach { prompt ->
            assertTrue("Prompt ${prompt.id} must not be blank", prompt.question.isNotBlank())
            assertTrue(
                "Prompt ${prompt.id} must contain Cyrillic characters",
                prompt.question.any { it in '\u0400'..'\u04FF' },
            )
        }
    }

    @Test
    fun suiteCoversEveryCategoryAndCriticalPrompts() {
        val categories = BenchmarkPrompts.all.map { it.category }.toSet()
        assertEquals(PromptCategory.entries.toSet(), categories)
        assertTrue(BenchmarkPrompts.all.count { it.critical } >= 10)
    }

    @Test
    fun quickSubsetContainsFivePromptsFromSuite() {
        assertEquals(BenchmarkPrompts.QUICK_SUBSET_COUNT, BenchmarkPrompts.quickSubset.size)
        val allIds = BenchmarkPrompts.all.map { it.id }.toSet()
        BenchmarkPrompts.quickSubset.forEach { prompt ->
            assertTrue(allIds.contains(prompt.id))
        }
    }

    @Test
    fun candidateCatalogFlagsGatedAndLicenseCompatibility() {
        assertTrue(BenchmarkCandidates.all.isNotEmpty())
        val anonymous = BenchmarkCandidates.anonymousDownloadable
        assertTrue(anonymous.none { it.gated })
        assertTrue(anonymous.all { it.expectedSha256 != null && it.expectedSha256.length == 64 })
        assertTrue(anonymous.any { it.family == ModelFamily.QWEN && it.license.gplV3Compatible })
        assertTrue(anonymous.any { it.family == ModelFamily.GEMMA && it.license.requiresOwnerDecision })
        assertFalse(BenchmarkCandidates.all.filter { it.gated }.isEmpty())
    }
}
