package com.manicpanic.survival.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppDestinationTest {
    @Test
    fun allSixPrimarySectionsAreDefined() {
        assertEquals(6, AppDestination.entries.size)
    }

    @Test
    fun emergencySectionIsAvailable() {
        assertTrue(AppDestination.entries.contains(AppDestination.EMERGENCY))
    }

    @Test
    fun everyDestinationHasAUserFacingLabelAndDescription() {
        AppDestination.entries.forEach { destination ->
            assertTrue(destination.label.isNotBlank())
            assertTrue(destination.description.isNotBlank())
        }
    }
}
