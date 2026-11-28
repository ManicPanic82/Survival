package com.manicpanic.survival.data.knowledge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeDao {
    @Query(
        """
        SELECT * FROM knowledge_records
        WHERE reviewStatus = 'APPROVED'
          AND jurisdiction = :jurisdiction
        ORDER BY CASE priority
            WHEN 'CRITICAL' THEN 0
            WHEN 'URGENT' THEN 1
            ELSE 2
        END, category, title
        """
    )
    fun observeApprovedRecords(jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>>

    @Query(
        """
        SELECT knowledge_records.* FROM knowledge_records
        JOIN knowledge_fts ON knowledge_records.rowid = knowledge_fts.rowid
        WHERE knowledge_fts MATCH :ftsQuery
          AND knowledge_records.reviewStatus = 'APPROVED'
          AND knowledge_records.jurisdiction = :jurisdiction
        ORDER BY CASE knowledge_records.priority
            WHEN 'CRITICAL' THEN 0
            WHEN 'URGENT' THEN 1
            ELSE 2
        END, knowledge_records.category, knowledge_records.title
        """
    )
    fun searchApprovedFts(ftsQuery: String, jurisdiction: String = "UK"): Flow<List<KnowledgeEntity>>

    @Query(
        """
        SELECT * FROM knowledge_records
        WHERE id = :recordId AND reviewStatus = 'APPROVED'
        LIMIT 1
        """
    )
    suspend fun getApprovedRecord(recordId: String): KnowledgeEntity?

    @Query("SELECT COUNT(*) FROM knowledge_records")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<KnowledgeEntity>)

    @Query("DELETE FROM knowledge_records WHERE id = :recordId")
    suspend fun deleteById(recordId: String)
}
