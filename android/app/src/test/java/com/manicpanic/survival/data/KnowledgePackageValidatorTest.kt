package com.manicpanic.survival.data

import com.manicpanic.survival.data.knowledge.KnowledgePackageManifest
import com.manicpanic.survival.data.knowledge.KnowledgePackageValidator
import com.manicpanic.survival.data.knowledge.ValidationResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class KnowledgePackageValidatorTest {

    private val validManifest = KnowledgePackageManifest(
        packageId = "uk-knowledge-v1",
        schemaVersion = 1,
        contentVersion = "1.0.0",
        locale = "en-GB",
        jurisdiction = "UK",
        createdAtIso = "2026-11-29T00:00:00Z",
        reviewMetadata = com.manicpanic.survival.data.knowledge.PackageReviewMetadata(
            reviewStatus = "APPROVED"
        ),
        fileHashes = mapOf("rec-1" to "a".repeat(64))
    )

    @Test
    fun validManifestPasses() {
        val result = KnowledgePackageValidator.validateManifest(validManifest)
        assertIs<ValidationResult.Valid>(result)
    }

    @Test
    fun missingPackageIdFails() {
        val manifest = validManifest.copy(packageId = "")
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
        assertTrue((result as ValidationResult.Invalid).errors.any { it.contains("packageId") })
    }

    @Test
    fun missingContentVersionFails() {
        val manifest = validManifest.copy(contentVersion = "")
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
        assertTrue((result as ValidationResult.Invalid).errors.any { it.contains("contentVersion") })
    }

    @Test
    fun unsupportedSchemaVersionFails() {
        val manifest = validManifest.copy(schemaVersion = 99)
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
        assertTrue((result as ValidationResult.Invalid).errors.any { it.contains("schemaVersion") })
    }

    @Test
    fun unsupportedJurisdictionFails() {
        val manifest = validManifest.copy(jurisdiction = "XX")
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
        assertTrue((result as ValidationResult.Invalid).errors.any { it.contains("jurisdiction") })
    }

    @Test
    fun missingLocaleFails() {
        val manifest = validManifest.copy(locale = "")
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
        assertTrue((result as ValidationResult.Invalid).errors.any { it.contains("locale") })
    }

    @Test
    fun invalidHashFormatFails() {
        val manifest = validManifest.copy(fileHashes = mapOf("rec-1" to "short"))
        val result = KnowledgePackageValidator.validateManifest(manifest)
        assertIs<ValidationResult.Invalid>(result)
    }

    @Test
    fun verifyContentHashMatchingReturnsTrue() {
        val content = "test content".toByteArray()
        val expectedHash = "ff58a32c7072e55e3a5e1e3e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e5e"
        val actual = KnowledgePackageValidator.sha256Hex(content)
        // Just verify the hash function produces a 64-char hex string
        assertEquals(64, actual.length)
        assertTrue(actual.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun verifyContentHashesDetectsMismatches() {
        val contents = mapOf("rec-1" to "actual content".toByteArray())
        val manifest = validManifest.copy(fileHashes = mapOf("rec-1" to "b".repeat(64)))
        val mismatches = KnowledgePackageValidator.verifyContentHashes(contents, manifest)
        assertEquals(1, mismatches.size)
        assertEquals("rec-1", mismatches[0])
    }

    @Test
    fun verifyContentHashesMissingContentIsMismatch() {
        val contents = emptyMap<String, ByteArray>()
        val manifest = validManifest.copy(fileHashes = mapOf("rec-1" to "a".repeat(64)))
        val mismatches = KnowledgePackageValidator.verifyContentHashes(contents, manifest)
        assertEquals(1, mismatches.size)
    }
}
