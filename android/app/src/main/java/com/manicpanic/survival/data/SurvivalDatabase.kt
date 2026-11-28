package com.manicpanic.survival.data

import androidx.room.Database
import androidx.room.RoomDatabase
import com.manicpanic.survival.data.knowledge.KnowledgeDao
import com.manicpanic.survival.data.knowledge.KnowledgeEntity

@Database(
    entities = [KnowledgeEntity::class],
    version = 1,
    exportSchema = true
)
abstract class SurvivalDatabase : RoomDatabase() {
    abstract fun knowledgeDao(): KnowledgeDao
}
