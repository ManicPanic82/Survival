package com.manicpanic.survival.data.ai

import android.content.Context
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.SurvivalRepository
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Manages the local on-device AI model lifecycle and answer routing.
 *
 * Current state:
 *  - A placeholder GGUF asset is bundled (`assets/gguf/model.gguf`).
 *  - On first launch the asset is copied to the app's private files directory.
 *  - If the model file is present, answers are prefixed with an “AI active”
 *    banner; otherwise the pure offline knowledge fallback is used.
 *  - Real inference (llama.cpp / GGUF runtime) is not yet wired; the offline
 *    knowledge repository still provides the substantive answer.
 *
 * Future work: replace the placeholder with real model inference, add model
 * download / integrity checks, and tune based on device tier.
 */
object AiAssistantManager {

    private const val ASSET_MODEL = "gguf/model.gguf"
    private const val LOCAL_MODEL = "model.gguf"

    /** Copies the bundled model asset into internal storage on first launch. */
    fun initialize(context: Context) {
        val target = File(context.filesDir, LOCAL_MODEL)
        if (target.exists()) return
        try {
            context.assets.open(ASSET_MODEL).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
        } catch (e: IOException) {
            // Asset missing or unreadable – model will simply be treated as absent.
            target.delete()
        }
    }

    /** True when the local model file exists in internal storage. */
    fun modelExists(context: Context): Boolean = File(context.filesDir, LOCAL_MODEL).exists()

    /**
     * Very simple device-tier heuristic used for future inference tuning.
     * Returns "LOW", "MID", or "HIGH".
     */
    fun deviceTier(): String {
        val maxMemMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            maxMemMb < 128 -> "LOW"
            maxMemMb < 256 -> "MID"
            else -> "HIGH"
        }
    }

    /**
     * Answers a user query using the local model if available, otherwise
     * delegating to the offline knowledge repository.
     *
     * @param query the user's text query
     * @param records the set of offline knowledge records
     * @param context used to check for the model file
     * @return the answer string to display in the UI
     */
    fun answerQuery(query: String, records: List<KnowledgeEntity>, context: Context): String {
        val offlineAnswer = SurvivalRepository.answerOfflineQuery(
            query,
            records,
            includePendingReview = true
        ).answer

        if (modelExists(context)) {
            val tier = deviceTier()
            return "🧠 Local AI model active (device tier: $tier). " +
                "(Placeholder – real inference not yet wired.)\n\n$offlineAnswer"
        }

        return offlineAnswer
    }
}