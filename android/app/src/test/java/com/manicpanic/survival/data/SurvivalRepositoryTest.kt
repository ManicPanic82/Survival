package com.manicpanic.survival.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SurvivalRepositoryTest {
    @Test
    fun seedKnowledgeRecordsAreUkApprovedWithProvenance() {
        assertTrue(SurvivalSeedData.knowledgeRecords.isNotEmpty())
        SurvivalSeedData.knowledgeRecords.forEach { record ->
            assertEquals("APPROVED", record.reviewStatus)
            assertEquals("UK", record.jurisdiction)
            assertTrue(record.title.isNotBlank())
            assertTrue(record.summary.isNotBlank())
            assertTrue(record.content.isNotBlank())
            assertTrue(record.sourceId.isNotBlank())
            assertTrue(record.sourceTitle.isNotBlank())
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
    fun offlineQueryMatchesRelevantGuidesAndFlagsUrgency() {
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "severe bleeding",
            records = SurvivalSeedData.knowledgeRecords
        )
        assertTrue(reply.matchedTitles.contains("Severe Bleeding Control"))
        assertTrue(reply.answer.contains("direct pressure"))
        assertTrue(reply.isUrgentOrCritical)
    }

    @Test
    fun offlineQueryExcludesDraftRecords() {
        val draftOnly = SurvivalSeedData.knowledgeRecords.map { it.copy(reviewStatus = "DRAFT") }
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "severe bleeding",
            records = draftOnly
        )
        assertTrue(reply.matchedTitles.isEmpty())
    }

    @Test
    fun offlineQueryHandlesUnmatchedInputSafely() {
        val reply = SurvivalRepository.answerOfflineQuery(
            query = "quantum teleportation",
            records = SurvivalSeedData.knowledgeRecords
        )
        assertTrue(reply.matchedTitles.isEmpty())
        assertFalse(reply.answer.isBlank())
    }
}
