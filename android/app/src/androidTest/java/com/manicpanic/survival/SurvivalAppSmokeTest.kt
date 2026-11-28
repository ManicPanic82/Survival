package com.manicpanic.survival

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.manicpanic.survival.ui.AppDestination
import org.junit.Rule
import org.junit.Test

class SurvivalAppSmokeTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeDashboardRendersOnDevice() {
        composeRule.onNodeWithText("SURVIVAL AI").assertIsDisplayed()
        composeRule.onNodeWithText("Your safety starts here.").assertIsDisplayed()
        composeRule.onNodeWithText("Ask AI").assertIsDisplayed()
        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("SOS").assertIsDisplayed()
    }

    @Test
    fun allSixNavigationDestinationsAreVisibleAndNavigable() {
        AppDestination.entries.forEach { destination ->
            composeRule.onNodeWithTag("nav_${destination.name}").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("nav_${AppDestination.EMERGENCY.name}").performClick()
        composeRule.onNodeWithText("Priority Escalation Steps").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_${AppDestination.ASSISTANT.name}").performClick()
        composeRule.onNodeWithText("Purify water").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_${AppDestination.KNOWLEDGE.name}").performClick()
        composeRule.onNodeWithText("Survival Guidance").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_${AppDestination.FIRST_AID.name}").performClick()
        composeRule.onAllNodesWithText("Severe Bleeding Control").onFirst().assertIsDisplayed()

        composeRule.onNodeWithTag("nav_${AppDestination.PREPAREDNESS.name}").performClick()
        composeRule.onNodeWithText("Household Readiness").assertIsDisplayed()

        composeRule.onNodeWithTag("nav_${AppDestination.HOME.name}").performClick()
        composeRule.onNodeWithText("Your safety starts here.").assertIsDisplayed()
    }
}
