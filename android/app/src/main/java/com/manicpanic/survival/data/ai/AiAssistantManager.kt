package com.manicpanic.survival.data.ai

import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.SurvivalRepository

/**
 * Simple AI assistant manager that attempts to use a local on-device model.
 * Currently it only supports a stub: if a model file exists at the expected
 * location it pretends the model is loaded and returns a placeholder answer;
 * otherwise it falls back to the offline knowledge repository.
 *
 * Future work: integrate GGUF/llama.cpp runtime, device‑tier profiling,
 * model download & verification, and actual inference.
 */
object AiAssistantManager {

    /** Path (within the app's internal files) where the GGUF model would be stored. */
    private const val MODEL_FILE = "model.gguf"

    /**
     * Try to answer a user query using a local model if one is available,
     * otherwise delegate to the offline knowledge repository.
     *
     * @param query the user's text query
     * @param records the set of offline knowledge records (approved + pending‑review)
     * @return the answer string to display in the UI
     */
    fun answerQuery(query: String, records: List<KnowledgeEntity>): String {
        // Check whether a model binary exists in the app's private files.
        // In a real build the model would be packaged and extracted at install time.
        val modelAvailable = modelExists()

        if (modelAvailable) {
            // TODO: call actual model inference (e.g., llama.cpp binding).
            // For now return a placeholder that indicates the model is active
            // and also include the offline knowledge answer as fallback.
            val offlineAnswer = SurvivalRepository.answerOfflineQuery(query, records, includePendingReview = true).answer
            return "🧠 Local AI model active. (Placeholder – real inference not yet wired.)\n\n$offlineAnswer"
        }

        // No model – fall back to pure offline knowledge.
        return SurvivalRepository.answerOfflineQuery(query, records, includePendingReview = true).answer
    }

    /** Simple check for the model file; in production this would be more robust. */
    private fun modelExists(): Boolean {
        // For this prototype we always return false until a model is actually bundled.
        return false
    }
}