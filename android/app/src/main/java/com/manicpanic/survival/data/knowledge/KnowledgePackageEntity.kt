package com.manicpanic.survival.data.knowledge

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tracks installed knowledge packages and their activation status.
 *
 * A package is a versioned, integrity-checked bundle of knowledge records and sources.
 * Only one package may be ACTIVE at a time. The previous active package is retained
 * as last-known-good until the new package is confirmed valid.
 */
@Entity(
    tableName = "knowledge_packages",
    indices = [
        Index(value = ["status"]),
        Index(value = ["jurisdiction"]),
        Index(value = ["contentVersion"]),
        Index(value = ["status", "jurisdiction"]),
        Index(value = ["installedAtEpochDay"])
    ]
)
data class KnowledgePackageEntity(
    @PrimaryKey val packageId: String,
    val contentVersion: String,
    val schemaVersion: Int,
    val locale: String,
    val jurisdiction: String,
    val status: String, // ACTIVE, STAGED, INACTIVE, FAILED
    val installedAtEpochDay: Long,
    val fileHash: String?,
    val isLastKnownGood: Boolean = false
)
