package com.manicpanic.survival.data

import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.manicpanic.survival.data.knowledge.KnowledgeDao
import com.manicpanic.survival.data.knowledge.KnowledgeEntity
import com.manicpanic.survival.data.knowledge.KnowledgePackageDao
import com.manicpanic.survival.data.knowledge.KnowledgePackageEntity
import com.manicpanic.survival.data.knowledge.KnowledgePackageManifest
import com.manicpanic.survival.data.knowledge.KnowledgePackageService
import com.manicpanic.survival.data.knowledge.PackageReviewMetadata
import com.manicpanic.survival.data.knowledge.SourceEntity
import com.manicpanic.survival.data.preparedness.PreparednessDao
import com.manicpanic.survival.data.preparedness.PreparednessItemEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KnowledgePackageServiceTest {

    private lateinit var database: RoomDatabase
    private lateinit var knowledgeDao: KnowledgeDao
    private lateinit var packageDao: KnowledgePackageDao
    private lateinit var preparednessDao: PreparednessDao
    private lateinit var service: KnowledgePackageService

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<android.content.Context>(),
            SurvivalDatabase::class.java
        ).build()
        knowledgeDao = (database as SurvivalDatabase).knowledgeDao()
        packageDao = (database as SurvivalDatabase).knowledgePackageDao()
        preparednessDao = (database as SurvivalDatabase).preparednessDao()
        service = KnowledgePackageService(packageDao, knowledgeDao, database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun stageAndActivatePackageMakesRecordsVisible() = runBlocking {
        val manifest = KnowledgePackageManifest(
            packageId = "test-pkg-1",
            schemaVersion = 1,
            contentVersion = "1.0.0",
            locale = "en-GB",
            jurisdiction = "UK",
            createdAtIso = "2026-11-29T00:00:00Z",
            reviewMetadata = PackageReviewMetadata(reviewStatus = "APPROVED")
        )

        val records = listOf(
            KnowledgeEntity(
                id = "test-rec-1",
                category = "Test",
                topic = "Testing",
                scenario = "Test scenario",
                title = "Test Record",
                summary = "Test summary",
                content = "Test content",
                warnings = "",
                escalation = "",
                priority = "NORMAL",
                jurisdiction = "UK",
                language = "en",
                sourceId = "src-1",
                sourceTitle = "Test Source",
                sourceUrl = "https://example.com",
                reviewedAtEpochDay = 21000L,
                reviewStatus = "APPROVED",
                version = 1
            )
        )

        val sources = listOf(
            SourceEntity(
                sourceId = "src-1",
                title = "Test Source",
                authority = "Test Authority",
                url = "https://example.com",
                jurisdiction = "UK",
                licenceNote = "Test",
                retrievedAtIso = "2026-11-29"
            )
        )

        // Stage
        val stageResult = service.stagePackage(manifest, records, sources)
        assertTrue(stageResult is com.manicpanic.survival.data.knowledge.PackageResult.Success)

        // Verify package is STAGED
        val stagedPackage = packageDao.getPackageById("test-pkg-1")
        assertNotNull(stagedPackage)
        assertEquals("STAGED", stagedPackage?.status)

        // Verify records are NOT yet visible through approved query (package not active)
        val approvedBeforeActivation = knowledgeDao.observeApprovedRecordsForActivePackage("UK").first()
        assertEquals(0, approvedBeforeActivation.size)

        // Activate
        val activateResult = service.activatePackage("test-pkg-1")
        assertTrue(activateResult is com.manicpanic.survival.data.knowledge.PackageResult.Success)

        // Verify package is ACTIVE
        val activePackage = packageDao.getPackageById("test-pkg-1")
        assertNotNull(activePackage)
        assertEquals("ACTIVE", activePackage?.status)

        // Verify records are now visible
        val approvedAfterActivation = knowledgeDao.observeApprovedRecordsForActivePackage("UK").first()
        assertEquals(1, approvedAfterActivation.size)
        assertEquals("Test Record", approvedAfterActivation[0].title)
    }

    @Test
    fun rollbackRevertsToPreviousActivePackage() = runBlocking {
        // Create and activate first package
        val manifest1 = KnowledgePackageManifest(
            packageId = "pkg-1",
            schemaVersion = 1,
            contentVersion = "1.0.0",
            locale = "en-GB",
            jurisdiction = "UK",
            createdAtIso = "2026-11-28T00:00:00Z",
            reviewMetadata = PackageReviewMetadata(reviewStatus = "APPROVED")
        )
        val records1 = listOf(
            KnowledgeEntity(
                id = "rec-1",
                category = "Test",
                topic = "Testing",
                scenario = "Test",
                title = "Package 1 Record",
                summary = "Summary",
                content = "Content",
                warnings = "",
                escalation = "",
                priority = "NORMAL",
                jurisdiction = "UK",
                language = "en",
                sourceId = "src-1",
                sourceTitle = "Source",
                sourceUrl = "https://example.com",
                reviewedAtEpochDay = 21000L,
                reviewStatus = "APPROVED",
                version = 1
            )
        )

        service.stagePackage(manifest1, records1, emptyList())
        service.activatePackage("pkg-1")

        // Create and activate second package
        val manifest2 = KnowledgePackageManifest(
            packageId = "pkg-2",
            schemaVersion = 1,
            contentVersion = "2.0.0",
            locale = "en-GB",
            jurisdiction = "UK",
            createdAtIso = "2026-11-29T00:00:00Z",
            reviewMetadata = PackageReviewMetadata(reviewStatus = "APPROVED")
        )
        val records2 = listOf(
            KnowledgeEntity(
                id = "rec-2",
                category = "Test",
                topic = "Testing",
                scenario = "Test",
                title = "Package 2 Record",
                summary = "Summary",
                content = "Content",
                warnings = "",
                escalation = "",
                priority = "NORMAL",
                jurisdiction = "UK",
                language = "en",
                sourceId = "src-1",
                sourceTitle = "Source",
                sourceUrl = "https://example.com",
                reviewedAtEpochDay = 21001L,
                reviewStatus = "APPROVED",
                version = 1
            )
        )

        service.stagePackage(manifest2, records2, emptyList())
        service.activatePackage("pkg-2")

        // Verify pkg-2 is active
        val activeBeforeRollback = packageDao.getActivePackage().first()
        assertEquals("pkg-2", activeBeforeRollback?.packageId)

        // Rollback pkg-2
        val rollbackResult = service.rollbackPackage("pkg-2")
        assertTrue(rollbackResult is com.manicpanic.survival.data.knowledge.PackageResult.Success)

        // Verify pkg-1 is active again (last-known-good)
        val activeAfterRollback = packageDao.getActivePackage().first()
        assertEquals("pkg-1", activeAfterRollback?.packageId)
    }

    @Test
    fun cannotActivateNonStagedPackage() = runBlocking {
        val result = service.activatePackage("nonexistent-pkg")
        assertTrue(result is com.manicpanic.survival.data.knowledge.PackageResult.Failure)
    }

    @Test
    fun getActivePackageReturnsNullWhenNoneActive() = runBlocking {
        val active = packageDao.getActivePackage().first()
        assertNull(active)
    }
}
