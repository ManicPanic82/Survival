package com.richard.survival.data

import kotlin.math.sqrt

/**
 * In-memory store of chunk embeddings (loaded at startup).
 * Used by [HybridSearch] for cosine similarity of the query vector.
 *
 * The store can be written from a background loader while search reads it, so all access
 * is synchronized. Vector norms are precomputed once per stored embedding.
 */
object VectorStore {
    private val lock = Any()
    private val embeddings = HashMap<Int, FloatArray>()
    private val norms = HashMap<Int, Float>()

    fun loadEmbeddings(map: Map<Int, FloatArray>) = synchronized(lock) {
        embeddings.clear()
        norms.clear()
        map.forEach { (id, vector) ->
            embeddings[id] = vector
            norms[id] = norm(vector)
        }
    }

    fun clear() = synchronized(lock) {
        embeddings.clear()
        norms.clear()
    }

    fun embeddingFor(id: Int): FloatArray? = synchronized(lock) { embeddings[id] }

    fun size(): Int = synchronized(lock) { embeddings.size }

    /**
     * Cosine similarity in [-1, 1]; 0 when a vector is missing, empty, zero-norm, or has a
     * different dimension than the query (incomparable vectors must not be silently compared).
     */
    fun cosine(id: Int, query: FloatArray?): Double {
        if (query == null || query.isEmpty()) return 0.0
        val emb: FloatArray
        val normB: Float
        synchronized(lock) {
            emb = embeddings[id] ?: return 0.0
            normB = norms[id] ?: norm(emb)
        }
        if (emb.size != query.size) return 0.0
        var dot = 0f
        for (i in query.indices) dot += query[i] * emb[i]
        val normA = norm(query)
        return if (normA > 0f && normB > 0f) (dot / (normA * normB)).toDouble() else 0.0
    }

    private fun norm(vector: FloatArray): Float {
        var sum = 0f
        for (v in vector) sum += v * v
        return sqrt(sum)
    }
}
