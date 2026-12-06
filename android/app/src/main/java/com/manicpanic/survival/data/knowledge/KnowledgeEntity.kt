package com.manicpanic.survival.data.knowledge

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "knowledge_records",
    indices = [
        Index(value = ["category"]),
        Index(value = ["jurisdiction", "language"]),
        Index(value = ["reviewStatus"]),
        Index(value = ["priority"]),
        Index(value = ["packageId"]),
        Index(value = ["jurisdiction", "reviewStatus"]),
        Index(value = ["category", "reviewStatus"])
    ]
)
data class KnowledgeEntity(
    @PrimaryKey val id: String,
    val category: String,
    val topic: String,
    val scenario: String,
    val title: String,
    val summary: String,
    val content: String,
    val warnings: String,
    val escalation: String,
    val priority: String,
    val jurisdiction: String,
    val language: String,
    val sourceId: String,
    val sourceTitle: String,
    val sourceUrl: String,
    val reviewedAtEpochDay: Long?,
    val reviewStatus: String,
    val version: Int,
    val packageId: String? = null
)

/** AI-friendly summary of a knowledge record, for grounded generation. */
data class AiRecord(
    /** Stable record identifier. */
    val recordId: String,
    /** The user scenario or question this record addresses. */
    val question: String,
    /** Source-backed answer content. */
    val answer: String,
    /** Source attribution (title or URL). */
    val source: String,
    /** Jurisdiction this guidance applies to. */
    val jurisdiction: String,
    /** Language of the content. */
    val language: String,
    /** Priority level (CRITICAL > URGENT > NORMAL). */
    val priority: String,
    /** When to escalate to emergency/professional help. */
    val escalation: String?,
    /** Important warnings and limitations. */
    val warnings: String,
    /** Review status (only APPROVED records should be used for AI). */
    val reviewStatus: String,
    /** Content schema version. */
    val schemaVersion: Int,
    /** Content record version. */
    val contentVersion: Int
)

/** Convert a KnowledgeEntity into an AiRecord suitable for AI grounding. */
fun KnowledgeEntity.toAiRecord(): AiRecord {
    return AiRecord(
        recordId = id,
        question = scenario,
        answer = content,
        source = sourceTitle ?: sourceUrl ?: "Unknown source",
        jurisdiction = jurisdiction,
        language = language,
        priority = priority,
        escalation = escalation,
        warnings = warnings,
        reviewStatus = reviewStatus,
        schemaVersion = version,
        contentVersion = 1
    )
}
