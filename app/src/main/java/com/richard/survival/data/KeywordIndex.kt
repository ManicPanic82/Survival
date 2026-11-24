package com.richard.survival.data

import java.text.Normalizer
import java.util.Locale

/**
 * In-memory keyword index over the corpus chunks.
 *
 * Phase 1 ships this. Phase 2 adds [VectorStore] + hybrid scoring in [HybridSearch].
 */
class KeywordIndex {
    private val chunks = mutableListOf<Chunk>()
    private val inverted = HashMap<String, HashSet<Int>>()
    private val stopWords = setOf("the", "a", "an", "to", "of", "how", "and", "or", "for", "do", "in", "is")

    fun load(allChunks: List<Chunk>) {
        synchronized(this) {
            chunks.clear()
            chunks.addAll(allChunks)
            inverted.clear()
            chunks.forEach { chunk ->
                val haystack = chunk.title + " " + chunk.source + " " + chunk.body
                tokenize(haystack).forEach { w ->
                    inverted.getOrPut(w) { HashSet() }.add(chunk.id)
                }
            }
        }
    }

    fun size(): Int = chunks.size

    /** Rank chunks whose title/body shares query tokens. Returns (chunk, score) pairs. */
    fun search(query: String, topK: Int): List<Pair<Chunk, Double>> {
        val qTokens = tokenize(query).filterNot { it in stopWords }
        if (qTokens.isEmpty()) return emptyList()
        val qSet = qTokens.toSet()
        val titleTokensByChunk: Map<Int, List<String>> =
            chunks.associate { it.id to tokenize(it.title) }

        val scored = mutableMapOf<Int, Double>()
        chunks.forEach { chunk ->
            val bodyTokens = tokenize(chunk.body)
            val hits = qSet.count { it in bodyTokens || it in titleTokensByChunk.getValue(chunk.id) }
            if (hits > 0) {
                val titleBoost = if (titleTokensByChunk.getValue(chunk.id).isNotEmpty()) 1.5 else 0.5
                scored[chunk.id] = (hits.toDouble() / qSet.size) * titleBoost
            }
        }
        return scored.entries
            .mapNotNull { (id, score) -> chunks.find { it.id == id }?.let { it to score } }
            .sortedByDescending { it.second }
            .take(topK)
    }

    fun chunk(id: Int): Chunk? = chunks.find { it.id == id }

    internal fun tokenize(text: String): List<String> {
        val norm = Normalizer.normalize(text.lowercase(Locale.US), Normalizer.Form.NFD)
            .replace(Regex("[^A-Za-z0-9\\s]"), " ")
        return norm.split(Regex("\\s+")).filter { it.length >= 2 }.distinct()
    }
}
