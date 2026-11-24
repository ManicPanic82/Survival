package com.richard.survival.data

/** A chunk of vetted survival/first-aid content from the corpus. */
data class Chunk(
    val id: Int,
    val source: String,
    val title: String,
    val body: String,
)

/**
 * A single ranked hit for a search query.
 *
 * Phase 1: [score] is the keyword score.
 * Phase 2 adds [vectorScore] and [fusedScore] when hybrid retrieval lands.
 */
data class SearchHit(
    val id: Int,
    val source: String,
    val title: String,
    val body: String,
    val score: Double,
    val vectorScore: Double = 0.0,
    val fusedScore: Double = 0.0,
) {
    companion object {
        /** [Source] as it should be shown to the user, e.g. "FM 21-76 — Hull Map, p. 14". */
        fun sourceLabel(source: String, title: String) = "$source — $title"
    }
}
