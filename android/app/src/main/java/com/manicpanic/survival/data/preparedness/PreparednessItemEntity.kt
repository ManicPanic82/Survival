package com.manicpanic.survival.data.preparedness

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "preparedness_items")
data class PreparednessItemEntity(
    @PrimaryKey val id: String,
    val category: String,
    val title: String,
    val detail: String,
    val isChecked: Boolean
)
