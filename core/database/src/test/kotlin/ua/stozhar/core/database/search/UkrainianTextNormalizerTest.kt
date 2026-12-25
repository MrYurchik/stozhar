package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UkrainianTextNormalizerTest {
    @Test
    fun `folds all ukrainian apostrophe variants identically`() {
        val expected = "камянець подільський"
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Кам'янець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Кам’янець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Камʼянець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Кам‘янець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Кам`янець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Кам′янець-Подільський"))
        assertEquals(expected, UkrainianTextNormalizer.normalizeForSearch("Камянець Подільський"))
    }

    @Test
    fun `preserves ukrainian-specific letters during normalization`() {
        assertEquals(
            "київ львів євпаторія ґрунт",
            UkrainianTextNormalizer.normalizeForSearch("Київ, Львів, Євпаторія, Ґрунт!"),
        )
    }

    @Test
    fun `ftsMatch normalizes apostrophes and prefixes last token`() {
        assertEquals("\"камянець\" \"подільськ\"*", UkrainianTextNormalizer.ftsMatch("Кам'янець-Подільськ"))
        assertEquals("\"словянськ\"*", UkrainianTextNormalizer.ftsMatch("Слов’янськ"))
        assertEquals("\"словянськ\"*", UkrainianTextNormalizer.ftsMatch("Словʼянськ"))
        assertEquals("\"словянськ\"*", UkrainianTextNormalizer.ftsMatch("Словянськ"))
    }

    @Test
    fun `ftsMatch returns null for blank or punctuation-only input`() {
        assertNull(UkrainianTextNormalizer.ftsMatch(""))
        assertNull(UkrainianTextNormalizer.ftsMatch("   "))
        assertNull(UkrainianTextNormalizer.ftsMatch("--- ''' «»"))
    }

    @Test
    fun `nameOnlyFtsMatch parenthesizes terms on nameSearchText and folds apostrophes`() {
        val expected = "nameSearchText : (\"аптека\" \"здоровя\"*)"
        assertEquals(expected, UkrainianTextNormalizer.nameOnlyFtsMatch("Аптека Здоров'я"))
        assertEquals(expected, UkrainianTextNormalizer.nameOnlyFtsMatch("Аптека Здоров’я"))
        assertEquals(expected, UkrainianTextNormalizer.nameOnlyFtsMatch("Аптека Здоровʼя"))
        assertEquals(expected, UkrainianTextNormalizer.nameOnlyFtsMatch("Аптека Здоровя"))
        assertNull(UkrainianTextNormalizer.nameOnlyFtsMatch("   ---   "))
    }

    @Test
    fun `buildNormalizedSearchText deduplicates tokens and respects maxLength`() {
        val text =
            UkrainianTextNormalizer.buildNormalizedSearchText(
                listOf("Кам'янець-Подільський", "Кам’янець-Подільський", "Kamyanets-Podilskyy"),
            )
        assertEquals("камянець подільський kamyanets podilskyy", text)

        val capped =
            UkrainianTextNormalizer.buildNormalizedSearchText(
                listOf("alpha beta gamma delta"),
                maxLength = 10,
            )
        assertEquals("alpha beta", capped)
    }
}
