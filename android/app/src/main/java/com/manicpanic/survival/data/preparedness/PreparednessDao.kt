package com.manicpanic.survival.data.preparedness

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PreparednessDao {
    @Query("SELECT * FROM preparedness_items ORDER BY category, title")
    fun observeAll(): Flow<List<PreparednessItemEntity>>

    @Query("SELECT COUNT(*) FROM preparedness_items")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<PreparednessItemEntity>)

    @Query("UPDATE preparedness_items SET isChecked = :checked WHERE id = :id")
    suspend fun setChecked(id: String, checked: Boolean)
}
