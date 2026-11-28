package com.manicpanic.survival

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
    fun allSixNavigationDestinationsAreVisible() {
        listOf("Home", "Emergency", "AI Assistant", "Knowledge", "First Aid", "Preparedness")
            .forEach { label ->
                composeRule.onNodeWithText(label).assertIsDisplayed()
            }
    }
}
