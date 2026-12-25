package ua.stozhar.core.database.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ua.stozhar.core.model.GuideDomain

class RagChunkSearchTest {
    @Test
    fun matchAnyTermHandlesUkrainianAndStripsPunctuation() {
        val expr = RagChunkSearch.matchAnyTerm("Як зупинити кровотечу турнікетом?")
        assertNotNull(expr)
        assertTrue(expr!!.contains(" OR "))
        assertTrue(expr.contains("\"турнікето\"*"))
        assertTrue(expr.contains("\"кровотеч\"*"))
    }

    @Test
    fun matchAnyTermReturnsNullForBlankOrPunctuationOnly() {
        assertNull(RagChunkSearch.matchAnyTerm("   "))
        assertNull(RagChunkSearch.matchAnyTerm("?!.,;:"))
    }

    @Test
    fun queryBuildsDomainFilteredSql() {
        val q = RagChunkSearch.query("турнікет", domain = GuideDomain.MEDICINE, limit = 5)
        assertNotNull(q)
        assertTrue(q!!.sql.contains("rag_chunks.domain = ?"))
        assertTrue(q.sql.contains("rag_chunks_fts MATCH ?"))
    }

    @Test
    fun queryAnyTermBuildsAllDomainSqlWhenDomainIsNull() {
        val q = RagChunkSearch.queryAnyTerm("обмороження рук", domain = null, limit = 10)
        assertNotNull(q)
        assertTrue(q!!.sql.contains("rag_chunks_fts MATCH ?"))
        assertEquals(false, q.sql.contains("rag_chunks.domain = ?"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun queryRejectsNonPositiveLimit() {
        RagChunkSearch.query("вода", limit = 0)
    }
}
