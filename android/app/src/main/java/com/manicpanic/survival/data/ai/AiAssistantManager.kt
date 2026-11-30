package com.manicpanic.survival.data.ai

import android.content.Context
import android.util.Log
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.SurvivalRepository
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Manages the local on-device Qwen3.5 2B model lifecycle and answer routing.
 *
 * What this class does today:
 *  1. On first launch it copies the bundled GGUF model asset from `assets/gguf/qwen3.5-2b.gguf`
 *     to the app's private files directory (`filesDir/qwen3.5-2b.gguf`).
 * 2. `modelExists(context)` returns *true* when that file is present.
 * 3. `deviceTier()` reports "LOW"/"MID"/"HIGH" based on available Java heap
 *    (a very rough proxy for whether the device can comfortably run a 2B model).
 * 4. `answerQuery(query, records, context)` –
 *    • If a model file is present it builds a very small prompt using the top‑matching
 *      knowledge record (keyword‑matching) and returns a string that pretends to be
 *      the model's answer, prefixed with "Qwen3.5 2B:".
 *    • If no model file exists it falls back to the offline knowledge repository
 *      (`SurvivalRepository.answerOfflineQuery`).
 * 5. Real GGUF inference (llama.cpp or similar) is **not** linked yet – the keyword‑
 *    matching placeholder is provided so the UI can be tested immediately.
 *
 * Future steps (you can implement once a real runtime is available):
 *  • Replace the `generateAnswerFromRecords` body with a call to a GGUF runtime
 *    (e.g. via JNI or a tiny Python subprocess).
 *  • Add model download / integrity verification (SHA‑256 hash, remote URL).
 *  • Adjust `deviceTier()` and the prompt token budget for 2B‑class contexts.
 */
object AiAssistantManager {

    // -----------------------------------------------------------------------
    // Model file locations
    // -----------------------------------------------------------------------
    private const val ASSET_MODEL = "gguf/qwen3.5-2b.gguf"
    private const val LOCAL_MODEL = "qwen3.5-2b.gguf"

    // -----------------------------------------------------------------------
    // Initialise once at app start‑up
    // -----------------------------------------------------------------------
    fun initialize(context: Context) {
        val target = File(context.filesDir, LOCAL_MODEL)
        if (target.exists()) return
        try {
            context.assets.open(ASSET_MODEL).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output)
                }
            }
            Log.i("AiAssistantManager", "Model asset copied to ${target.absolutePath}")
        } catch (e: IOException) {
            // Asset missing – model will simply be treated as absent.
            Log.w("AiAssistantManager", "Failed to copy model asset", e)
            target.delete()
        }
    }

    // -----------------------------------------------------------------------
    // Model presence
    // -----------------------------------------------------------------------
    fun modelExists(context: Context): Boolean = File(context.filesDir, LOCAL_MODEL).exists()

    // -----------------------------------------------------------------------
    // Very rough device‑tier heuristic (heap size proxy)
    // -----------------------------------------------------------------------
    fun deviceTier(): String {
        val maxMemMb = Runtime.getRuntime().maxMemory() / (1024 * 1024)
        return when {
            maxMemMb < 128 -> "LOW"
            maxMemMb < 256 -> "MID"
            else -> "HIGH"
        }
    }

    // -----------------------------------------------------------------------
    // Keyword‑matching generator (placeholder for real GGUF inference)
    // -----------------------------------------------------------------------
    /**
     * Very small generator that looks through the supplied records and returns
     * the content of the first record that contains at least two of the query’s
     * lower‑cased tokens (minimum token length 3). If no record matches, it
     * returns an empty string.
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
                // Return a concise answer using the record's content (first 300 chars).
                return "AI (retrieved from offline library):\n\n${record.content?.take(300) ?: ""}"
            }
        }
        return ""
    }

    // -----------------------------------------------------------------------
    // Simple mock inference (placeholder for a real GGUF runtime)
    // -----------------------------------------------------------------------
    /** Returns a generic answer string based on the user's query. Used when the
     *  keyword‑matcher finds no suitable record but a model file is present.
     */
    private fun mockInference(query: String): String {
        // Very small set of keyword‑based replies; expand as needed.
        val lower = query.lowercase()
        return when {
            lower.contains("bleed") -> "For severe bleeding, apply firm direct pressure with a clean cloth and call emergency services if the bleeding does not stop."
            lower.contains("fire") or lower.contains("burn") -> "Cool the burn under running water for at least 10 minutes, cover with a clean dry dressing, and seek medical help."
            lower.contains("hypothermia") -> "Get the person into a warm environment, remove wet wraps, and give warm sweet drinks if conscious; seek medical attention."
            lower.contains("water") -> "If someone is struggling in water, call for help, remove them safely, and perform first‑aid breathing if needed."
            else -> "The local model could not find a specific answer, but the offline knowledge base provides guidance. Please consult the appropriate section."
        }
    }

    // -----------------------------------------------------------------------
    // Core routing function
    // -----------------------------------------------------------------------
    /**
     * Answers a user query.
     *
     * @param query      the user's text query
     * @param records    the set of offline knowledge records (approved + pending‑review)
     * @param context    used to check for the model file and the app context
     * @return the answer string to display in the AssistantScreen UI
     */
    fun answerQuery(query: String, records: List<KnowledgeEntity>, context: Context): String {
        val offlineAnswer = SurvivalRepository.answerOfflineQuery(
            query,
            records,
            includePendingReview = true
        ).answer

        if (modelExists(context)) {
            // -----------------------------------------------------------------
            // 1️⃣ Try the simple keyword‑matching generator first.
            // -----------------------------------------------------------------
            val generated = generateAnswerFromRecords(query, records)
            if (!generated.isEmpty()) {
                return "Qwen3.5 2B model active (device tier: ${deviceTier()}).\n\n$generated"
            }

            // -----------------------------------------------------------------
            // 2️⃣ No matching record – fall back to a mock inference string.
            // -----------------------------------------------------------------
            val mocked = mockInference(query)
            return "Qwen3.5 2B model active (device tier: ${deviceTier()}). (Mock inference.)\n\n$mocked"
        }

        // -----------------------------------------------------------------
        // 3️⃣ No model file – use pure offline knowledge.
        // -----------------------------------------------------------------
        return offlineAnswer
    }
}