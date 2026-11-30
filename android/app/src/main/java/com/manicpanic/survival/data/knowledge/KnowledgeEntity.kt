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
        Index(value = ["packageId"])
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
