package com.richard.survival.data

import android.util.Log

/**
 * Search entry point.
 *
 * Phase 1: keyword-index search over the corpus via [KeywordIndex].
 * Phase 2 adds vector search via the bge-small embedder + [SearchHit.fusedScore].
 */
object HybridSearch {
    private const val TAG = "HybridSearch"
    private const val TOP_K = 5

    private val index = KeywordIndex()
    private val lock = Any()

    fun loadCorpus(): Int {
        synchronized(lock) {
            val chunks = DatabaseRepo.allChunks()
            index.load(chunks)
            Log.i(TAG, "corpus loaded: ${chunks.size} chunks")
            return chunks.size
        }
    }

    fun search(query: String, topK: Int = TOP_K): List<SearchHit> {
        synchronized(lock) {
            // ask for extra candidates because some get deduped/filtered later
            return index.search(query, topK * 3)
                .map { (chunk, score) ->
                    SearchHit(id = chunk.id, source = chunk.source, title = chunk.title, body = chunk.body, score = score)
                }
                .take(topK)
        }
    }

    fun chunk(id: Int): Chunk? = DatabaseRepo.chunkById(id)
}
