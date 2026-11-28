package com.manicpanic.survival.data.knowledge

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "knowledge_sources")
data class SourceEntity(
    @PrimaryKey val sourceId: String,
    val title: String,
    val authority: String,
    val url: String,
    val jurisdiction: String,
    val licenceNote: String,
    val retrievedAtIso: String
)
