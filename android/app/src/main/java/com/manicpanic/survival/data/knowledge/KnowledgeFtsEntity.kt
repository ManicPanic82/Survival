package com.manicpanic.survival.data.knowledge

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = KnowledgeEntity::class)
@Entity(tableName = "knowledge_fts")
data class KnowledgeFtsEntity(
    val category: String,
    val topic: String,
    val scenario: String,
    val title: String,
    val summary: String,
    val content: String,
    val warnings: String
)
