package com.manicpanic.survival.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.manicpanic.survival.data.knowledge.KnowledgeDao
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.knowledge.KnowledgeFtsEntity
import com.manicpanic.survival.data.preparedness.PreparednessDao
import com.manicpanic.survival.data.preparedness.PreparednessItemEntity

@Database(
    entities = [KnowledgeEntity::class, KnowledgeFtsEntity::class, PreparednessItemEntity::class],
    version = 3,
    exportSchema = true
)
abstract class SurvivalDatabase : RoomDatabase() {
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun preparednessDao(): PreparednessDao

    companion object {
        @Volatile
        private var instance: SurvivalDatabase? = null

        fun getInstance(context: Context): SurvivalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SurvivalDatabase::class.java,
                    "survival.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
