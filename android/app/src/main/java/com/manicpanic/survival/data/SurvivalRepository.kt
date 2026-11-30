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
        knowledgeDao.observeApprovedRecordsForActivePackage(jurisdiction)

    fun searchApprovedKnowledge(query: String, jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> {
        val ftsQuery = buildFtsQuery(query)
        return if (ftsQuery == null) {
            knowledgeDao.observeApprovedRecordsForActivePackage(jurisdiction)
        } else {
            knowledgeDao.searchApprovedFtsForActivePackage(ftsQuery, jurisdiction)
        }
    }

    fun observeDisplayableKnowledge(jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> =
        knowledgeDao.observeDisplayableForPrototype(jurisdiction)

    fun searchDisplayableKnowledge(query: String, jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> {
        val ftsQuery = buildFtsQuery(query)
        return if (ftsQuery == null) {
            knowledgeDao.observeDisplayableForPrototype(jurisdiction)
        } else {
            knowledgeDao.searchDisplayableForPrototypeFts(ftsQuery, jurisdiction)
        }
    }

    /**
     * Returns knowledge records that are APPROVED and visible under the active package,
     * excluding PENDING_REVIEW, DRAFT, EXPIRED, and WITHDRAWN records.
     */
    fun observeApprovedOnlyKnowledge(jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> =
        knowledgeDao.observeApprovedRecordsForActivePackage(jurisdiction)

    /**
     * Returns all records (including PENDING_REVIEW) for prototype/display purposes,
     * with review status clearly visible in the UI.
     */
    fun observeAllDisplayableKnowledge(jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>> =
        knowledgeDao.observeDisplayableForPrototype(jurisdiction)

    suspend fun ensureSeeded() {
        knowledgeDao.insertSources(SurvivalSeedData.sources)
        if (knowledgeDao.countAll() == 0) {
            knowledgeDao.insertAll(SurvivalSeedData.knowledgeRecords)
        }
        if (preparednessDao.countAll() == 0) {
            preparednessDao.insertAll(SurvivalSeedData.preparednessItems)
        }
    }

    fun observePreparednessItems(): Flow<List<PreparednessItemEntity>> =
        preparednessDao.observeAll()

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
            records: List<KnowledgeEntity>,
            includePendingReview: Boolean = false
        ): OfflineAssistantReply {
            val tokens = query.lowercase()
                .split(Regex("[^a-z0-9]+"))
                .filter { it.length >= 3 && it !in ftsStopWords }
                .distinct()

            val eligible = if (includePendingReview) {
                records.filter { it.reviewStatus == "APPROVED" || it.reviewStatus == "PENDING_REVIEW" }
            } else {
                records.filter { it.reviewStatus == "APPROVED" }
            }

            if (tokens.isEmpty() || eligible.isEmpty()) {
                return OfflineAssistantReply(
                    answer = if (eligible.isEmpty() && records.isNotEmpty()) {
                        "No clinically/editorially approved offline records are available for this query yet. For any immediate danger in the UK, call 999 or 112."
                    } else {
                        "Ask about UK emergency numbers (999/112/111), water purification, shelter, fire safety, severe bleeding, burns, hypothermia, heatstroke, or distress signalling."
                    },
                    matchedTitles = emptyList()
                )
            }

            val ranked = eligible.mapNotNull { record ->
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
                compareBy<Pair<KnowledgeEntity, Int>> {
                    if (it.first.reviewStatus == "APPROVED") 0 else 1
                }.thenByDescending { it.second }.thenBy {
                    when (it.first.priority) {
                        "CRITICAL" -> 0
                        "URGENT" -> 1
                        else -> 2
                    }
                }
            ).take(2)

            if (ranked.isEmpty()) {
                return OfflineAssistantReply(
                    answer = "No offline guide matched \"$query\". Try keywords such as 999, bleeding, burn, hypothermia, heatstroke, water, bleach, shelter, fire, or signal—or open the Emergency tab if someone is in immediate danger.",
                    matchedTitles = emptyList()
                )
            }

            val top = ranked.map { it.first }
            val isUrgent = top.any { it.priority == "CRITICAL" || it.priority == "URGENT" }
            val hasUnreviewed = top.any { it.reviewStatus != "APPROVED" }
            val body = top.joinToString("\n\n") { rec ->
                buildString {
                    append("${rec.title} [${rec.jurisdiction} · ${rec.priority} · ${rec.reviewStatus}]\n")
                    append(rec.content)
                    if (rec.warnings.isNotBlank()) append("\nWarning: ${rec.warnings}")
                    if (rec.escalation.isNotBlank()) append("\nEscalation: ${rec.escalation}")
                }
            }
            val footer = if (hasUnreviewed) {
                "[Offline prototype reference — PENDING_REVIEW, not yet clinically/editorially approved. No AI model active.]"
            } else {
                "[Retrieved from reviewed offline knowledge — no AI model active.]"
            }
            return OfflineAssistantReply(
                answer = "$body\n\n$footer",
                matchedTitles = top.map { it.title },
                isUrgentOrCritical = isUrgent
            )
        }
    }
}
