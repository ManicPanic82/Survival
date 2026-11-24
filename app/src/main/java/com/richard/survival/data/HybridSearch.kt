package com.richard.survival.data

import android.util.Log
import com.richard.survival.native.NativeLib

/**
 * Search entry point.
 *
 * Phase 1: keyword-index search over the corpus via [KeywordIndex].
 * Phase 2: hybrid scoring — fused = VECTOR_WEIGHT * cosine(query, emb) + KEYWORD_WEIGHT * keywordScore,
 * with THRESHOLD; chunks below it are dropped.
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
        synchronized(lock) {
            val keywordHits = index.search(query, topK * 3)
            if (keywordHits.isEmpty()) return emptyList()

            val vectorsEnabled = VectorStore.size() > 0
            val queryVec = if (vectorsEnabled) NativeLib.embedQuery(query.trim()) else null

            return keywordHits.map { (chunk, kwScore) ->
                val vScore = if (vectorsEnabled) VectorStore.cosine(chunk.id, queryVec) else 0.0
                val fused = if (vectorsEnabled) {
                    VECTOR_WEIGHT * vScore + KEYWORD_WEIGHT * kwScore
                } else kwScore
                SearchHit(
                    id = chunk.id,
                    source = chunk.source,
                    title = chunk.title,
                    body = chunk.body,
                    score = fused,
                    vectorScore = vScore,
                )
            }.filter { if (vectorsEnabled) it.score >= THRESHOLD else it.score > 0.0 }
              .take(topK)
        }
    }

    fun chunk(id: Int): Chunk? = DatabaseRepo.chunkById(id)
}
