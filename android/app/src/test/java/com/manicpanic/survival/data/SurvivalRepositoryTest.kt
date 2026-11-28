package com.manicpanic.survival.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SurvivalRepositoryTest {
    @Test
    fun seedKnowledgeRecordsAreHonestlyPendingReviewWithSourceCatalogue() {
        assertTrue(SurvivalSeedData.knowledgeRecords.isNotEmpty())
        val sourceIds = SurvivalSeedData.sources.map { it.sourceId }.toSet()
        SurvivalSeedData.knowledgeRecords.forEach { record ->
            assertEquals("PENDING_REVIEW", record.reviewStatus)
            assertNull(record.reviewedAtEpochDay)
            assertEquals("UK", record.jurisdiction)
            assertTrue(record.title.isNotBlank())
            assertTrue(record.summary.isNotBlank())
            assertTrue(record.content.isNotBlank())
            assertTrue(record.sourceId in sourceIds)
            assertTrue(record.sourceUrl.startsWith("https://"))
        }
    }

    @Test
    fun seedPreparednessItemsArePopulated() {
        assertTrue(SurvivalSeedData.preparednessItems.isNotEmpty())
        SurvivalSeedData.preparednessItems.forEach { item ->
            assertTrue(item.id.isNotBlank())
            assertTrue(item.title.isNotBlank())
            assertTrue(item.category.isNotBlank())
        }
    }

    @Test
    fun buildFtsQuerySanitizesAndAppendsPrefixWildcards() {
        assertNull(SurvivalRepository.buildFtsQuery("   "))
        assertNull(SurvivalRepository.buildFtsQuery("?!"))
        assertEquals("bleed* water*", SurvivalRepository.buildFtsQuery("bleed, water!"))
    }

    @Test
    fun offlineQueryExcludesPendingReviewWhenStrictApprovedOnly() {
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "severe bleeding",
            records = SurvivalSeedData.knowledgeRecords,
            includePendingReview = false
        )
        assertTrue(reply.matchedTitles.isEmpty())
    }

    @Test
    fun offlineQueryMatchesApprovedRecordsAndFlagsUrgency() {
        val approved = SurvivalSeedData.knowledgeRecords.map {
            it.copy(reviewStatus = "APPROVED", reviewedAtEpochDay = 20001L)
        }
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "severe bleeding",
            records = approved,
            includePendingReview = false
        )
        assertTrue(reply.matchedTitles.contains("Severe Bleeding Control"))
        assertTrue(reply.answer.contains("direct pressure"))
        assertTrue(reply.isUrgentOrCritical)
    }

    @Test
    fun offlineQueryLabelsUnreviewedPrototypeMatchesClearly() {
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "severe bleeding",
            records = SurvivalSeedData.knowledgeRecords,
            includePendingReview = true
        )
        assertTrue(reply.matchedTitles.contains("Severe Bleeding Control"))
        assertTrue(reply.answer.contains("PENDING_REVIEW"))
    }

    @Test
    fun offlineQueryHandlesUnmatchedInputSafely() {
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "quantum teleportation",
            records = SurvivalSeedData.knowledgeRecords,
            includePendingReview = true
        )
        assertTrue(reply.matchedTitles.isEmpty())
        assertFalse(reply.answer.isBlank())
    }
}
