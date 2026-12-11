package com.richard.survival.data

import android.util.Log

/**
 * Search entry point.
 *
 * Phase 1: keyword-index search over the corpus via [KeywordIndex].
 * Phase 2: hybrid scoring - fused = VECTOR_WEIGHT * cosine + KEYWORD_WEIGHT * keywordScore,
 * with THRESHOLD; chunks below it are dropped. When the embedding model is unavailable the
 * keyword score alone is used, so search keeps working on every device.
 * Phase 3: adds checklists + LLM paths elsewhere.
 */
object HybridSearch {
    private const val TAG = "HybridSearch"
    private const val TOP_K = 5
    private const val VECTOR_WEIGHT = 0.6
    private const val KEYWORD_WEIGHT = 0.4
    private const val THRESHOLD = 0.5

    private val index = KeywordIndex()
    private val lock = Any()

    fun loadCorpus(): Int {
        synchronized(lock) {
            val chunks = DatabaseRepo.allChunks()
            index.load(chunks)
            Log.i(TAG, "corpus loaded: ${chunks.size} chunks, vectors=${VectorStore.size()}")
            return chunks.size
        }
    }

    fun search(query: String, topK: Int = TOP_K): List<SearchHit> {
        val q = query.trim()
        if (q.isEmpty() || topK <= 0) return emptyList()
        synchronized(lock) {
            val keywordHits = index.search(q, topK * 3)
            if (keywordHits.isEmpty()) return emptyList()

            val queryVec = if (BgeEngine.isLoaded() && VectorStore.size() > 0) {
                BgeEngine.embed(q)
            } else {
                null
            }
            val vectorsUsable = queryVec != null

            return keywordHits.map { (chunk, kwScore) ->
                val vScore = if (vectorsUsable) VectorStore.cosine(chunk.id, queryVec) else 0.0
                val score = if (vectorsUsable) fuseScores(kwScore, vScore) else kwScore
                SearchHit(
                    id = chunk.id,
                    source = chunk.source,
                    title = chunk.title,
                    body = chunk.body,
                    score = score,
                    vectorScore = vScore,
                    fusedScore = score,
                )
            }
                .filter { if (vectorsUsable) it.score >= THRESHOLD else it.score > 0.0 }
                .sortedByDescending { it.score }
                .take(topK)
        }
    }

    fun chunk(id: Int): Chunk? = DatabaseRepo.chunkById(id) ?: index.chunk(id)

    /**
     * Weighted fusion of a keyword score (coverage * title boost, can exceed 1) and a cosine
     * similarity in [-1, 1], clamped to [0, 1] so a single signal cannot dominate.
     */
    internal fun fuseScores(keyword: Double, vector: Double): Double =
        VECTOR_WEIGHT * vector.coerceIn(0.0, 1.0) + KEYWORD_WEIGHT * keyword.coerceIn(0.0, 1.0)
}
