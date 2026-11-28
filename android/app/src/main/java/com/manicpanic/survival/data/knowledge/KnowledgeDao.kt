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
        ORDER BY category, title
        """
    )
    fun observeApprovedRecords(): Flow<List<KnowledgeEntity>>

    @Query(
        """
        SELECT * FROM knowledge_records
        WHERE id = :recordId AND reviewStatus = 'APPROVED'
        LIMIT 1
        """
    )
    suspend fun getApprovedRecord(recordId: String): KnowledgeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<KnowledgeEntity>)

    @Query("DELETE FROM knowledge_records WHERE id = :recordId")
    suspend fun deleteById(recordId: String)
}
