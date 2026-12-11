package com.richard.survival.data

import java.text.Normalizer
import java.util.Locale

/**
 * In-memory keyword index over the corpus chunks.
 *
 * The index is built once in [load] and then queried by [search]: only chunks that share at
 * least one query token are scored, so search cost scales with the number of candidates
 * instead of the whole corpus.
 */
class KeywordIndex {
    private val chunksById = LinkedHashMap<Int, Chunk>()
    private val titleTokensById = HashMap<Int, Set<String>>()
    private val inverted = HashMap<String, MutableSet<Int>>()

    @Synchronized
    fun load(allChunks: List<Chunk>) {
        chunksById.clear()
        titleTokensById.clear()
        inverted.clear()
        allChunks.forEach { chunk ->
            chunksById[chunk.id] = chunk
            val title = tokenize(chunk.title).filterNot { it in STOP_WORDS }.toSet()
            titleTokensById[chunk.id] = title
            val terms = title.asSequence() +
                tokenize(chunk.body).asSequence() +
                tokenize(chunk.source).asSequence()
            terms.filterNot { it in STOP_WORDS }.forEach { term ->
                inverted.getOrPut(term) { HashSet() }.add(chunk.id)
            }
        }
    }

    @Synchronized
    fun size(): Int = chunksById.size

    /** Rank chunks whose title/body/source shares query tokens. Returns (chunk, score) pairs. */
    @Synchronized
    fun search(query: String, topK: Int): List<Pair<Chunk, Double>> {
        if (topK <= 0) return emptyList()
        val qSet = tokenize(query).filterNot { it in STOP_WORDS }.toSet()
        if (qSet.isEmpty()) return emptyList()

        val candidateIds = HashSet<Int>()
        for (term in qSet) inverted[term]?.let { candidateIds.addAll(it) }

        return candidateIds.mapNotNull { id ->
            val chunk = chunksById[id] ?: return@mapNotNull null
            val title = titleTokensById[id].orEmpty()
            val matched = qSet.count { term -> inverted[term]?.contains(id) == true }
            val titleHits = qSet.count { term -> term in title }
            // Coverage in [0,1], rewarded up to +50% when the match is in the title.
            val coverage = matched.toDouble() / qSet.size
            val titleCoverage = titleHits.toDouble() / qSet.size
            chunk to coverage * (1.0 + TITLE_BOOST * titleCoverage)
        }
            .sortedWith(compareByDescending<Pair<Chunk, Double>> { it.second }.thenBy { it.first.id })
            .take(topK)
    }

    @Synchronized
    fun chunk(id: Int): Chunk? = chunksById[id]

    internal fun tokenize(text: String): List<String> {
        val norm = Normalizer.normalize(text.lowercase(Locale.US), Normalizer.Form.NFD)
            .replace(NON_ALNUM, " ")
        return norm.split(WHITESPACE).filter { it.length >= 2 }.distinct()
    }

    private companion object {
        const val TITLE_BOOST = 0.5

        val NON_ALNUM = Regex("[^A-Za-z0-9\\s]")
        val WHITESPACE = Regex("\\s+")
        val STOP_WORDS = setOf(
            "the", "a", "an", "to", "of", "how", "and", "or", "for", "do", "in", "is",
        )
    }
}
