package com.manicpanic.survival.data.knowledge

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "knowledge_records",
    indices = [
        Index(value = ["category"]),
        Index(value = ["jurisdiction", "language"]),
        Index(value = ["reviewStatus"])
    ]
)
data class KnowledgeEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val content: String,
    val jurisdiction: String,
    val language: String,
    val sourceId: String,
    val reviewedAtEpochDay: Long?,
    val reviewStatus: String
)
