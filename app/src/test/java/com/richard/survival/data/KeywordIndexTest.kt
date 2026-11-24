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
    fun titleBoost_prefersTitleChunk() {
        val c1 = Chunk(1, "a", "Dehydration Treatment", "body text with treatment info")
        val c2 = Chunk(2, "b", "Water Treatment Steps", "add water and evaporate")
        val i = idx(c1, c2)
        val hits = i.search("dehydration", 5)
        // Only c1 mentions "dehydration"; c2 doesn't mention it.
        assertEquals(1, hits.size)
        assertEquals(1, hits[0].first.id)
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
    }
}
