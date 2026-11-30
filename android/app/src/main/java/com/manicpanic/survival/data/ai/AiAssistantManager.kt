@file:Suppress("Deprecation")
package com.manicpanic.survival.data.ai

import android.content.Context
import android.util.Log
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
 *  - If the model file is present, answers are generated using a very simple
 *    in‑process keyword‑matching fallback (since a real GGUF runtime is not
 *    linked yet). The fallback picks the best‑matching knowledge record and
 *    returns its content prefixed with "AI:".
 *  - When no model file is present the pure offline knowledge repository is used.
 *  - Real inference (llama.cpp / GGUF runtime) can be added later by implementing
 *    the `runInference` native method.
 *
 * Future work:
 *  • Replace the simple matching logic with a real GGUF inference call.
 *  • Add model download / integrity verification.
 *  • Tune generation based on device tier.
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

    /** Simple device‑tier heuristic (used for future inference tuning). */
    fun deviceTier(): String {
        val maxMemMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            maxMemMb < 128 -> "LOW"
            maxMemMb < 256 -> "MID"
            else -> "HIGH"
        }
    }

    /**
     * Very small keyword‑matching generator. It looks through the supplied
     * records and returns the content of the first record that contains at least
     * two of the query's lower‑cased tokens (minimum token length 3).
     * If no record matches, it returns an empty string.
     */
    private fun generateAnswerFromRecords(query: String, records: List<KnowledgeEntity>): String {
        val tokens = query.lowercase().split("\\s+").filter { it.length >= 3 }
        if (tokens.isEmpty()) return ""

        for (record in records) {
            val text = "$${record.title} ${record.summary} ${record.content}".lowercase()
            var matches = 0
            for (token in tokens) {
                if (text.contains(token)) matches++
            }
            if (matches >= 2) {
                // Return a concise answer using the record's content.
                return "AI (retrieved from offline library):\n\n${record.content?.take(300) ?: ""}"
            }
        }
        return ""
    }

    /**
     * Answers a user query using the local model if available, otherwise
     * delegating to the offline knowledge repository.
     *
     * @param query the user's text query
     * @param records the set of offline knowledge records (approved + pending‑review)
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
            // Try a very simple in‑process generation first.
            val generated = generateAnswerFromRecords(query, records)
            if (!generated.isEmpty()) {
                return "🧠 Local AI model active (device tier: ${deviceTier()}).\n\n$generated"
            }
            // Fallback to the offline repository when the simple matcher does not find a match.
            return "🧠 Local AI model active (device tier: ${deviceTier()}). (Fallback to offline knowledge.)\n\n$offlineAnswer"
        }

        // No model – use pure offline knowledge.
        return offlineAnswer
    }
}