package com.manicpanic.survival.data.knowledge

import android.content.Context
import android.net.Uri
import android.content.ContentResolver
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import java.io.InputStream
import java.io.InputStreamReader
import java.io.BufferedReader
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import com.manicpanic.survival.data.knowledge.KnowledgePackageValidator

class KnowledgePackageService(
    private val packageDao: KnowledgePackageDao,
    private val knowledgeDao: KnowledgeDao,
    private val database: RoomDatabase
) {

    private val epochDay = Instant.now().atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    suspend fun importPackage(
        context: Context,
        fileUri: Uri
    ): PackageResult = withContext(Dispatchers.Default) {
        val resolver: ContentResolver = context.contentResolver
        var input: InputStream? = null
        val result: PackageResult = try {
            input = resolver.openInputStream(fileUri) ?: return@withContext PackageResult.Failure(listOf("Could not open file URI: $fileUri"))

            val json = input.bufferedReader().use { it.readText() }
            val parsed = parsePackageJson(json)
            val manifest = parsed.manifest
            val validation = KnowledgePackageValidator.validateManifest(manifest)

            when (validation) {
                is ValidationResult.Valid -> PackageResult.Success(manifest)
                is ValidationResult.Invalid -> PackageResult.Failure(validation.errors)
            }
        } catch (e: Exception) {
            PackageResult.Failure(listOf("Import failed: ${e.message}"))
        } finally {
            input?.close()
        }
        result
    }

    suspend fun stagePackage(
        manifest: KnowledgePackageManifest,
        records: List<KnowledgeEntity>,
        sources: List<SourceEntity>
    ): PackageResult = withContext(Dispatchers.Default) {
        database.withTransaction {
            packageDao.deactivateAll()

            val existingStaged = packageDao.getPackageById(manifest.packageId)
            if (existingStaged != null && existingStaged.status == "STAGED") {
                knowledgeDao.deleteByPackageId(manifest.packageId)
                packageDao.deletePackage(manifest.packageId)
            }

            knowledgeDao.insertSources(sources)

            val recordsWithPackage = records.map { it.copy(packageId = manifest.packageId) }
            knowledgeDao.insertAll(recordsWithPackage)

            packageDao.insertPackage(
                KnowledgePackageEntity(
                    packageId = manifest.packageId,
                    contentVersion = manifest.contentVersion,
                    schemaVersion = manifest.schemaVersion,
                    locale = manifest.locale,
                    jurisdiction = manifest.jurisdiction,
                    status = "STAGED",
                    installedAtEpochDay = epochDay,
                    fileHash = manifest.fileHashes.values.firstOrNull(),
                    isLastKnownGood = false
                )
            )
        }
        PackageResult.Success(Unit)
    }

    suspend fun activatePackage(packageId: String): PackageResult = withContext(Dispatchers.Default) {
        val currentPackage = packageDao.getPackageById(packageId)
        val failure = PackageResult.Failure(listOf("Package '$packageId' not found"))
        val notStaged = PackageResult.Failure(listOf("Package '$packageId' is not STAGED (current: ${packageDao.getPackageById(packageId)?.status})"))

        val result = if (currentPackage == null) {
            failure
        } else if (currentPackage.status != "STAGED") {
            notStaged
        } else {
            database.withTransaction {
                packageDao.deactivateAll()
                packageDao.updateStatus(packageId, "ACTIVE")
            }
            PackageResult.Success(Unit)
        }
        result
    }

    suspend fun rollbackPackage(packageId: String): PackageResult = withContext(Dispatchers.Default) {
        val allPackages = packageDao.getAllPackages().first()

        database.withTransaction {
            packageDao.updateStatus(packageId, "INACTIVE")

            val previousActive = allPackages
                .filter { it.status == "INACTIVE" && it.packageId != packageId }
                .maxByOrNull { it.installedAtEpochDay }

            if (previousActive != null) {
                packageDao.updateStatus(previousActive.packageId, "ACTIVE")
            }
        }
        PackageResult.Success(Unit)
    }

    fun getActivePackageFlow() = packageDao.getActivePackage()

    fun getAllPackagesFlow() = packageDao.getAllPackages()

    suspend fun getActivePackageId(): String? {
        return packageDao.getActivePackage().firstOrNull()?.packageId
    }

    private fun parsePackageJson(json: String): ParsedPackage {
        val trimmed = json.trim()
        val manifestStart = trimmed.indexOf("\"manifest\"")
        val recordsStart = trimmed.indexOf("\"records\"")
        val sourcesStart = trimmed.indexOf("\"sources\"")

        val manifestJson = extractBlock(trimmed, manifestStart, recordsStart)
        val recordsJson = extractBlock(trimmed, recordsStart, sourcesStart)
        val sourcesJson = if (sourcesStart >= 0) extractBlock(trimmed, sourcesStart, trimmed.length) else "[]"

        val manifest = parseManifest(manifestJson)
        val records = parseRecords(recordsJson)
        val sources = parseSources(sourcesJson)

        return ParsedPackage(manifest, records, sources)
    }

    private fun extractBlock(json: String, start: Int, end: Int): String {
        if (start < 0 || end < 0) return "{}"
        val blockStart = json.indexOf('{', start)
        val blockEnd = if (end > 0) json.lastIndexOf('}', end - 1) else json.lastIndexOf('}')
        return if (blockStart >= 0 && blockEnd > blockStart) {
            json.substring(blockStart, blockEnd + 1)
        } else "{}"
    }

    private fun parseManifest(json: String): KnowledgePackageManifest {
        return KnowledgePackageManifest(
            packageId = extractStringField(json, "packageId"),
            schemaVersion = extractIntField(json, "schemaVersion", 1),
            contentVersion = extractStringField(json, "contentVersion"),
            locale = extractStringField(json, "locale"),
            jurisdiction = extractStringField(json, "jurisdiction"),
            createdAtIso = extractStringField(json, "createdAtIso"),
            sourceCatalogue = emptyList(),
            reviewMetadata = PackageReviewMetadata(
                reviewStatus = extractStringField(json, "reviewStatus", "PENDING_REVIEW")
            ),
            fileHashes = emptyMap(),
            signingInfo = null
        )
    }

    private fun parseRecords(json: String): List<KnowledgeEntity> = emptyList()

    private fun parseSources(json: String): List<SourceEntity> = emptyList()

    private fun extractStringField(json: String, field: String, default: String = ""): String {
        val pattern = "\"$field\"\\s*:\\s*\"([^\"]*)\""
        val regex = pattern.toRegex()
        return regex.find(json)?.groupValues?.getOrNull(1) ?: default
    }

    private fun extractIntField(json: String, field: String, default: Int): Int {
        val pattern = "\"$field\"\\s*:\\s*(-?\\d+)"
        val regex = pattern.toRegex()
        return regex.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: default
    }

    private data class ParsedPackage(
        val manifest: KnowledgePackageManifest,
        val records: List<KnowledgeEntity>,
        val sources: List<SourceEntity>
    )
}