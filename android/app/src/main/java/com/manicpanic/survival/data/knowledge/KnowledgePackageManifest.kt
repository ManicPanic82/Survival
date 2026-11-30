package com.manicpanic.survival.data.knowledge

/**
 * Manifest for a knowledge package. Describes package identity, versioning,
 * jurisdiction, source catalogue, review metadata, file integrity hashes,
 * and signing information.
 *
 * This is the authoritative descriptor that is validated before any package
 * content is staged or activated.
 */
data class KnowledgePackageManifest(
    /** Globally unique package identifier. */
    val packageId: String,
    /** Schema version of the package format. */
    val schemaVersion: Int,
    /** Content version (semver-style string). */
    val contentVersion: String,
    /** Content locale (e.g. "en-GB"). */
    val locale: String,
    /** Jurisdiction the content applies to (e.g. "UK"). */
    val jurisdiction: String,
    /** ISO-8601 timestamp when the package was created. */
    val createdAtIso: String,
    /** Source catalogue entries referenced by this package. */
    val sourceCatalogue: List<PackageSourceEntry> = emptyList(),
    /** Review metadata (reviewer, review date, review due, etc.). */
    val reviewMetadata: PackageReviewMetadata = PackageReviewMetadata(),
    /** Map of record ID to expected SHA-256 hash for integrity verification. */
    val fileHashes: Map<String, String> = emptyMap(),
    /** Signing information (key ID, algorithm, signature). */
    val signingInfo: PackageSigningInfo? = null
)

/** A source catalogue entry referenced by a package. */
data class PackageSourceEntry(
    val sourceId: String,
    val title: String,
    val authority: String,
    val jurisdiction: String,
    val licenceNote: String,
    val retrievedAtIso: String
)

/** Review metadata for a package. */
data class PackageReviewMetadata(
    val reviewerRole: String? = null,
    val reviewedAtIso: String? = null,
    val reviewDueIso: String? = null,
    val reviewStatus: String = "PENDING_REVIEW" // DRAFT, PENDING_REVIEW, APPROVED, EXPIRED, WITHDRAWN
)

/** Signing information for package integrity. */
data class PackageSigningInfo(
    val keyId: String,
    val algorithm: String,
    val signature: String
)

/** Result of package manifest validation. */
sealed class ValidationResult {
    data class Valid(val manifest: KnowledgePackageManifest) : ValidationResult()
    data class Invalid(val errors: List<String>) : ValidationResult()
}

/** Result of package import / activation operations. */
sealed class PackageResult {
    data class Success(val data: Any) : PackageResult()
    data class Failure(val errors: List<String>) : PackageResult()
}