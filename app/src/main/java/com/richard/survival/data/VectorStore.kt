package com.richard.survival.data

import kotlin.math.sqrt

/**
 * In-memory store of chunk embeddings (loaded at startup).
 * Used by [HybridSearch] for cosine similarity of the query vector.
 */
object VectorStore {
    private val embeddings = HashMap<Int, FloatArray>()

    fun loadEmbeddings(map: Map<Int, FloatArray>) {
        embeddings.clear()
        embeddings.putAll(map)
    }

    fun clear() = embeddings.clear()

    fun embeddingFor(id: Int): FloatArray? = embeddings[id]

    fun size(): Int = embeddings.size

    /** Cosine similarity in [-1, 1]; 0 when a vector is missing or zero-norm. */
    fun cosine(id: Int, query: FloatArray?): Double {
        if (query == null || query.isEmpty()) return 0.0
        val emb = embeddings[id] ?: return 0.0
        var dot = 0f
        var normA = 0f
        var normB = 0f
        val n = minOf(query.size, emb.size)
        for (i in 0 until n) {
            dot += query[i] * emb[i]
            normA += query[i] * query[i]
            normB += emb[i] * emb[i]
        }
        return if (normA > 0f && normB > 0f) (dot / (sqrt(normA) * sqrt(normB))).toDouble() else 0.0
    }

    private fun minOf(a: Int, b: Int) = if (a < b) a else b
}
