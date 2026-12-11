package com.richard.survival.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KeywordIndexTest {

    private fun idx(vararg chunks: Chunk): KeywordIndex {
        val i = KeywordIndex()
        i.load(chunks.toList())
        return i
    }

    @Test
    fun emptyIndex_returnsNothing() {
        val i = KeywordIndex()
        assertTrue(i.search("purify water", 5).isEmpty())
    }

    @Test
    fun bodyMatch_found() {
        val c1 = Chunk(1, "water", "Boiling Water", "Boiling kills most waterborne pathogens.")
        val c2 = Chunk(2, "water", "Gathering", "Avoid heavy clouds, smell water first.")
        val i = idx(c1, c2)
        val hits = i.search("boiling water", 5)
        // "water" matches both chunks (c1 title+body, c2 body); "boiling" is only in c1, which ranks first
        assertEquals(2, hits.size)
        assertEquals(1, hits[0].first.id)
    }

    @Test
    fun titleMatch_ranksAboveBodyMatch() {
        val titleMatch = Chunk(1, "s", "Water Purification", "boil")
        val bodyMatch = Chunk(2, "s", "Other Topic", "water purification details")
        val hits = idx(titleMatch, bodyMatch).search("water purification", 5)
        assertEquals(2, hits.size)
        assertEquals(1, hits[0].first.id)
        assertTrue(hits[0].second > hits[1].second)
    }

    @Test
    fun sourceToken_matches() {
        val i = idx(Chunk(3, "water-procurement", "Purify", "boil it"))
        assertEquals(3, i.search("procurement", 5).single().first.id)
    }

    @Test
    fun emptyQuery_returnsNothing() {
        val i = idx(Chunk(1, "a", "A", "a a"))
        assertTrue(i.search("", 5).isEmpty())
        assertTrue(i.search("  the  a ", 5).isEmpty()) // all stopwords
    }

    @Test
    fun tokenize_stripsPunctuationAndCase() {
        val i = KeywordIndex()
        val toks = i.tokenize("Purifying water — H2O + heat (boiling)")
        assertTrue(toks.contains("purifying"))
        assertTrue(toks.contains("water"))
        assertTrue(toks.contains("boiling"))
        assertEquals(0, toks.count { it == "" })
    }

    @Test
    fun stopwords_notScored() {
        val c = Chunk(1, "w", "Snow Melt", "snow melts fast")
        val i = idx(c)
        // Every token here is a stopword, so nothing should match.
        val hits = i.search("how to do from the", 5)
        assertTrue(hits.isEmpty())
    }

    @Test
    fun search_respectsTopK() {
        val chunks = (1..10).map { Chunk(it, "s", "topic $it", "water treatment $it water") }
        val i = idx(*chunks.toTypedArray())
        assertEquals(5, i.search("water", 5).size)
        assertTrue(i.search("water", 0).isEmpty())
    }

    @Test
    fun duplicateQueryTerms_doNotInflateScore() {
        val single = idx(Chunk(1, "s", "Water", "boil")).search("water", 5).single().second
        val repeated = idx(Chunk(1, "s", "Water", "boil")).search("water water water", 5).single().second
        assertEquals(single, repeated, 1e-9)
    }

    @Test
    fun equalScores_tieBreakById() {
        val i = idx(Chunk(5, "s", "A", "water"), Chunk(3, "s", "B", "water"))
        val hits = i.search("water", 5)
        assertEquals(listOf(3, 5), hits.map { it.first.id })
    }

    @Test
    fun reload_replacesOldCorpus() {
        val i = idx(Chunk(1, "s", "Water", "boil"))
        i.load(listOf(Chunk(2, "s", "Fire", "spark")))
        assertEquals(1, i.size())
        assertTrue(i.search("water", 5).isEmpty())
        assertEquals(2, i.search("spark", 5).single().first.id)
    }
}
