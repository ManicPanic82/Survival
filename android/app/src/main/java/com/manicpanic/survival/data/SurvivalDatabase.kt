package com.manicpanic.survival.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.manicpanic.survival.data.knowledge.KnowledgeDao
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.knowledge.KnowledgeFtsEntity
import com.manicpanic.survival.data.knowledge.KnowledgePackageDao
import com.manicpanic.survival.data.knowledge.KnowledgePackageEntity
import com.manicpanic.survival.data.knowledge.SourceEntity
import com.manicpanic.survival.data.preparedness.PreparednessDao
import com.manicpanic.survival.data.preparedness.PreparednessItemEntity

@Database(
    entities = [
        KnowledgeEntity::class,
        KnowledgeFtsEntity::class,
        KnowledgePackageEntity::class,
        SourceEntity::class,
        PreparednessItemEntity::class
    ],
    version = 6,
    exportSchema = true
)
abstract class SurvivalDatabase : RoomDatabase() {
    abstract fun knowledgeDao(): KnowledgeDao
    abstract fun knowledgePackageDao(): KnowledgePackageDao
    abstract fun preparednessDao(): PreparednessDao

    companion object {
        @Volatile
        private var instance: SurvivalDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `preparedness_items` (
                        `id` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `isChecked` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `topic` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `scenario` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `summary` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `warnings` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `escalation` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NORMAL'")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `sourceTitle` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `version` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_knowledge_records_priority` ON `knowledge_records` (`priority`)")
                db.execSQL(
                    """
                    CREATE VIRTUAL TABLE IF NOT EXISTS `knowledge_fts`
                    USING FTS4(
                        `category` TEXT NOT NULL,
                        `topic` TEXT NOT NULL,
                        `scenario` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `content` TEXT NOT NULL,
                        `warnings` TEXT NOT NULL,
                        content=`knowledge_records`
                    )
                    """.trimIndent()
                )
                db.execSQL("INSERT INTO `knowledge_fts`(`knowledge_fts`) VALUES('rebuild')")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `sourceUrl` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `knowledge_sources` (
                        `sourceId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `authority` TEXT NOT NULL,
                        `url` TEXT NOT NULL,
                        `jurisdiction` TEXT NOT NULL,
                        `licenceNote` TEXT NOT NULL,
                        `retrievedAtIso` TEXT NOT NULL,
                        PRIMARY KEY(`sourceId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE `knowledge_records`
                    SET `reviewStatus` = 'PENDING_REVIEW', `reviewedAtEpochDay` = NULL
                    WHERE `reviewedAtEpochDay` = 20000
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add packageId column to knowledge_records
                db.execSQL("ALTER TABLE `knowledge_records` ADD COLUMN `packageId` TEXT")

                // Create knowledge_packages table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `knowledge_packages` (
                        `packageId` TEXT NOT NULL,
                        `contentVersion` TEXT NOT NULL,
                        `schemaVersion` INTEGER NOT NULL,
                        `locale` TEXT NOT NULL,
                        `jurisdiction` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `installedAtEpochDay` INTEGER NOT NULL,
                        `fileHash` TEXT,
                        `isLastKnownGood` INTEGER NOT NULL DEFAULT 0,
                        PRIMARY KEY(`packageId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_knowledge_packages_status`
                    ON `knowledge_packages` (`status`)
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_knowledge_records_packageId`
                    ON `knowledge_records` (`packageId`)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """CREATE INDEX IF NOT EXISTS `index_knowledge_records_jurisdiction_reviewStatus`
                    ON `knowledge_records` (`jurisdiction`, `reviewStatus`)
                    """.trimIndent()
                )
                db.execSQL(
                    """CREATE INDEX IF NOT EXISTS `index_knowledge_records_category_reviewStatus`
                    ON `knowledge_records` (`category`, `reviewStatus`)
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): SurvivalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SurvivalDatabase::class.java,
                    "survival.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
