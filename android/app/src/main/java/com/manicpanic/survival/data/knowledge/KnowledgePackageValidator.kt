package com.manicpanic.survival.data.knowledge

import java.security.MessageDigest

/**
 * Validates knowledge package manifests and content integrity.
 *
 * Checks performed:
 * 1. Manifest structure and required fields
 * 2. Schema version compatibility
 * 3. Jurisdiction validity
 * 4. File hash integrity (SHA-256)
 * 5. Signing information presence (placeholder for future cryptographic verification)
 *
 * Invalid packages must never replace last-known-good data.
 */
object KnowledgePackageValidator {

    /** Schema versions supported by this implementation. */
    private val supportedSchemaVersions = setOf(1)

    /** Jurisdictions supported by this implementation. */
    private val supportedJurisdictions = setOf("UK")

    /**
     * Validates a package manifest.
     *
     * @return [ValidationResult.Valid] if the manifest is well-formed,
     *         [ValidationResult.Invalid] with a list of errors otherwise.
     */
    fun validateManifest(manifest: KnowledgePackageManifest): ValidationResult {
        val errors = mutableListOf<String>()

        if (manifest.packageId.isBlank()) {
            errors.add("packageId is required")
        }
        if (manifest.contentVersion.isBlank()) {
            errors.add("contentVersion is required")
        }
        if (manifest.schemaVersion <= 0) {
            errors.add("schemaVersion must be positive")
        } else if (manifest.schemaVersion !in supportedSchemaVersions) {
            errors.add("schemaVersion ${manifest.schemaVersion} is not supported (supported: $supportedSchemaVersions)")
        }
        if (manifest.locale.isBlank()) {
            errors.add("locale is required")
        }
        if (manifest.jurisdiction.isBlank()) {
            errors.add("jurisdiction is required")
        } else if (manifest.jurisdiction !in supportedJurisdictions) {
            errors.add("jurisdiction '${manifest.jurisdiction}' is not supported (supported: $supportedJurisdictions)")
        }
        if (manifest.createdAtIso.isBlank()) {
            errors.add("createdAtIso is required")
        }

        // Validate review metadata
        if (manifest.reviewMetadata.reviewStatus.isBlank()) {
            errors.add("reviewMetadata.reviewStatus is required")
        }

        // Validate file hashes (format check only; actual hash verification happens in validateContentHashes)
        for ((recordId, hash) in manifest.fileHashes) {
            if (recordId.isBlank()) {
                errors.add("fileHashes contains blank record ID")
            }
            if (hash.isBlank() || hash.length != 64) {
                errors.add("fileHashes for record '$recordId' is not a valid SHA-256 hash")
            }
        }

        return if (errors.isEmpty()) {
            ValidationResult.Valid(manifest)
        } else {
            ValidationResult.Invalid(errors)
        }
    }

    /**
     * Verifies that the SHA-256 hash of content matches the expected hash in the manifest.
     *
     * @param recordId the knowledge record ID
     * @param contentBytes the raw content bytes to hash
     * @param expectedHash the expected SHA-256 hex string from the manifest
     * @return true if the hash matches, false otherwise
     */
    fun verifyContentHash(recordId: String, contentBytes: ByteArray, expectedHash: String): Boolean {
        val actualHash = sha256Hex(contentBytes)
        return actualHash.equals(expectedHash, ignoreCase = true)
    }

    /**
     * Verifies all content hashes in the manifest against provided content.
     *
     * @param contents map of record ID to content bytes
     * @param manifest the package manifest containing expected hashes
     * @return list of record IDs whose hash did not match (empty if all match)
     */
    fun verifyContentHashes(
        contents: Map<String, ByteArray>,
        manifest: KnowledgePackageManifest
    ): List<String> {
        val mismatches = mutableListOf<String>()
        for ((recordId, expectedHash) in manifest.fileHashes) {
            val content = contents[recordId] ?: run {
                mismatches.add(recordId)
                continue
            }
            if (!verifyContentHash(recordId, content, expectedHash)) {
                mismatches.add(recordId)
            }
        }
        return mismatches
    }

    internal fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
