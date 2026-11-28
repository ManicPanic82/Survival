package com.manicpanic.survival.data

import com.manicpanic.survival.data.knowledge.KnowledgeDao
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.preparedness.PreparednessDao
import com.manicpanic.survival.data.preparedness.PreparednessItemEntity
import kotlinx.coroutines.flow.Flow

data class OfflineAssistantReply(
    val answer: String,
    val matchedTitles: List<String>,
    val isUrgentOrCritical: Boolean = false
)

class SurvivalRepository(
    private val knowledgeDao: KnowledgeDao,
    private val preparednessDao: PreparednessDao
) {
    fun observeApprovedKnowledge(jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> =
        knowledgeDao.observeApprovedRecords(jurisdiction)

    fun searchApprovedKnowledge(query: String, jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> {
        val ftsQuery = buildFtsQuery(query)
        return if (ftsQuery == null) {
            knowledgeDao.observeApprovedRecords(jurisdiction)
        } else {
            knowledgeDao.searchApprovedFts(ftsQuery, jurisdiction)
        }
    }

    fun observePreparednessItems(): Flow<List<PreparednessItemEntity>> =
        preparednessDao.observeAll()

    suspend fun ensureSeeded() {
        if (knowledgeDao.countAll() == 0) {
            knowledgeDao.insertAll(SurvivalSeedData.knowledgeRecords)
        }
        if (preparednessDao.countAll() == 0) {
            preparednessDao.insertAll(SurvivalSeedData.preparednessItems)
        }
    }

    suspend fun togglePreparednessItem(id: String, checked: Boolean) {
        preparednessDao.setChecked(id, checked)
    }

    companion object {
        private val ftsStopWords = setOf("the", "and", "for", "with", "how", "what", "when", "can", "you")

        fun buildFtsQuery(rawQuery: String): String? {
            val tokens = rawQuery.lowercase()
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .split(Regex("\\s+"))
                .filter { it.length >= 2 }
                .distinct()
            if (tokens.isEmpty()) return null
            return tokens.joinToString(" ") { "$it*" }
        }

        fun answerOfflineQuery(
            query: String,
            records: List<KnowledgeEntity>
        ): OfflineAssistantReply {
            val tokens = query.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && it !in ftsStopWords }
                .distinct()

            if (tokens.isEmpty() || records.isEmpty()) {
                return OfflineAssistantReply(
                    answer = "Ask about UK emergency numbers (999/112/111), water purification, shelter, fire safety, severe bleeding, burns, hypothermia, heatstroke, or distress signalling. Responses are retrieved directly from reviewed offline guides.",
                    matchedTitles = emptyList()
                )
            }

            val approved = records.filter { it.reviewStatus == "APPROVED" }
            val ranked = approved.mapNotNull { record ->
                val titleLower = record.title.lowercase()
                val topicLower = "${record.category} ${record.topic} ${record.scenario}".lowercase()
                val bodyLower = "${record.summary} ${record.content} ${record.warnings}".lowercase()
                val score = tokens.sumOf { token ->
                    when {
                        titleLower.contains(token) -> 4
                        topicLower.contains(token) -> 2
                        bodyLower.contains(token) -> 1
                        else -> 0
                    }
                }
                if (score > 0) record to score else null
            }.sortedWith(
                compareByDescending<Pair<KnowledgeEntity, Int>> { it.second }
                    .thenBy {
                        when (it.first.priority) {
                            "CRITICAL" -> 0
                            "URGENT" -> 1
                            else -> 2
                        }
                    }
            ).take(2)

            if (ranked.isEmpty()) {
                return OfflineAssistantReply(
                    answer = "No approved offline guide matched \"$query\". Try keywords such as 999, bleeding, burn, hypothermia, heatstroke, water, bleach, shelter, fire, or signal—or open the Emergency tab if someone is in immediate danger.",
                    matchedTitles = emptyList()
                )
            }

            val top = ranked.map { it.first }
            val isUrgent = top.any { it.priority == "CRITICAL" || it.priority == "URGENT" }
            val body = top.joinToString("\n\n") { rec ->
                buildString {
                    append("${rec.title} [${rec.jurisdiction} · ${rec.priority}]\n")
                    append(rec.content)
                    if (rec.warnings.isNotBlank()) append("\nWarning: ${rec.warnings}")
                    if (rec.escalation.isNotBlank()) append("\nEscalation: ${rec.escalation}")
                }
            }
            return OfflineAssistantReply(
                answer = "$body\n\n[Retrieved from reviewed offline knowledge — no AI model active.]",
                matchedTitles = top.map { it.title },
                isUrgentOrCritical = isUrgent
            )
        }
    }
}
