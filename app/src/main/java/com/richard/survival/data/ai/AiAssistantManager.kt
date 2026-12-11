package com.richard.survival.data.ai

import com.richard.survival.data.SurvivalRepository
import com.richard.survival.data.knowledge.KnowledgeEntity

/**
 * Answer routing for the assistant.
 *
 * Real on-device generation lives in [LlamaEngine]; this object keeps the deterministic
 * offline-knowledge fallback and a rough device tier hint for the UI.
 */
object AiAssistantManager {

    /** Very rough device-tier heuristic (heap size proxy) used only for display. */
    fun deviceTier(): String {
        val maxMemMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            maxMemMb < 128 -> "LOW"
            maxMemMb < 256 -> "MID"
            else -> "HIGH"
        }
    }

    /** Deterministic answer from the reviewed offline library (no model involved). */
    fun answerOffline(query: String, records: List<KnowledgeEntity>): String =
        SurvivalRepository.answerOfflineQuery(
            query,
            records,
            includePendingReview = true,
        ).answer
}
