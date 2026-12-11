package com.richard.survival.data.ai

import com.richard.survival.data.knowledge.AiRecord
import com.richard.survival.data.knowledge.KnowledgeEntity
import com.richard.survival.data.knowledge.toAiRecord

/**
 * Retrieval and prompt construction for grounded assistant answers.
 *
 * Only APPROVED records are ever retrieved, and the prompt forbids the model from
 * answering beyond the supplied passages. Citations map [n] to the n-th passage.
 */
object AssistantRag {
    const val DEFAULT_LIMIT = 3
    const val MAX_CONTEXT_CHARS = 2400
    /** A single weak token match is not enough to claim a guide is relevant. */
    const val MIN_SCORE = 3
    private const val MAX_PASSAGE_CHARS = 700

    data class Grounding(
        val passages: List<AiRecord>,
        val prompt: String,
    )

    fun ground(query: String, records: List<KnowledgeEntity>, limit: Int = DEFAULT_LIMIT): Grounding {
        val passages = retrieve(query, records, limit)
        return Grounding(passages, buildPrompt(query, passages))
    }

    /** Ranks approved records by title/topic/body token overlap. */
    fun retrieve(query: String, records: List<KnowledgeEntity>, limit: Int = DEFAULT_LIMIT): List<AiRecord> {
        val tokens = tokenize(query)
        if (tokens.isEmpty() || limit <= 0) return emptyList()
        return records.asSequence()
            .filter { it.reviewStatus == "APPROVED" }
            .map { record -> record to score(tokens, record) }
            .filter { it.second >= MIN_SCORE }
            .sortedWith(
                compareByDescending<Pair<KnowledgeEntity, Int>> { it.second }
                    .thenBy { priorityRank(it.first.priority) }
                    .thenBy { it.first.id }
            )
            .take(limit)
            .map { it.first.toAiRecord() }
            .toList()
    }

    fun buildPrompt(query: String, passages: List<AiRecord>): String {
        if (passages.isEmpty()) {
            return "Question: $query\n" +
                "No reviewed knowledge passage matched this question. Answer it from general " +
                "knowledge in one to three short sentences. Do not claim a source. If the " +
                "situation may be life-threatening, tell the user to contact emergency services."
        }
        val context = buildString {
            passages.forEachIndexed { index, passage ->
                append("[${index + 1}] ${passage.question}\n")
                append(passage.answer.take(MAX_PASSAGE_CHARS))
                if (passage.warnings.isNotBlank()) append("\nWarning: ${passage.warnings.take(200)}")
                if (!passage.escalation.isNullOrBlank()) append("\nEscalate: ${passage.escalation.take(200)}")
                append("\n\n")
            }
        }.take(MAX_CONTEXT_CHARS)
        return "Reviewed knowledge passages:\n\n$context" +
            "Question: $query\n\n" +
            "Answer using only the passages above. Cite each claim with [1], [2], ... matching the passage numbers. " +
            "If the passages do not answer it, say \"No reviewed source matched\" and then answer in one to three " +
            "sentences from general knowledge without citing a source. Do not invent facts."
    }

    private fun score(tokens: List<String>, record: KnowledgeEntity): Int {
        val title = record.title.lowercase()
        val topic = "${record.category} ${record.topic} ${record.scenario}".lowercase()
        val body = "${record.summary} ${record.content} ${record.warnings}".lowercase()
        return tokens.sumOf { token ->
            when {
                title.contains(token) -> 4
                topic.contains(token) -> 2
                body.contains(token) -> 1
                else -> 0
            }
        }
    }

    private fun priorityRank(priority: String): Int = when (priority) {
        "CRITICAL" -> 0
        "URGENT" -> 1
        else -> 2
    }

    internal fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .distinct()

    private val STOP_WORDS = setOf(
        "the", "a", "an", "to", "of", "how", "and", "or", "for", "do", "in", "is",
        "what", "i", "my", "can", "should", "with", "on", "at", "it", "if", "you",
    )
}
