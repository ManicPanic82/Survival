package com.manicpanic.survival.data.knowledge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgePackageDao {
    @Query(
        """
        SELECT * FROM knowledge_packages
        WHERE status = 'ACTIVE'
        LIMIT 1
        """
    )
    fun getActivePackage(): Flow<KnowledgePackageEntity?>

    @Query(
        """
        SELECT * FROM knowledge_packages
        ORDER BY installedAtEpochDay DESC
        """
    )
    fun getAllPackages(): Flow<List<KnowledgePackageEntity>>

    @Query(
        """
        SELECT * FROM knowledge_packages
        WHERE packageId = :packageId
        """
    )
    suspend fun getPackageById(packageId: String): KnowledgePackageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPackage(knowledgePackage: KnowledgePackageEntity)

    @Query(
        """
        UPDATE knowledge_packages
        SET status = 'INACTIVE'
        WHERE status = 'ACTIVE'
        """
    )
    suspend fun deactivateAll()

    @Query(
        """
        UPDATE knowledge_packages
        SET status = :status
        WHERE packageId = :packageId
        """
    )
    suspend fun updateStatus(packageId: String, status: String)

    @Query(
        """
        DELETE FROM knowledge_packages
        WHERE packageId = :packageId
        """
    )
    suspend fun deletePackage(packageId: String)
}
