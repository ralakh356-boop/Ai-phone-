package com.vijay.aiphone

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * Instrumentation Compose UI smoke tests.
 * NOTE: Not executed in this web-only container (no Android SDK/emulator available).
 * Run on device/emulator via: ./gradlew :app:connectedDebugAndroidTest
 */
class MainActivityUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun homeScreenDisplaysBrandStopAllAndQuickActions() {
        composeRule.onNodeWithText("VIJAY AI PHONE").assertIsDisplayed()
        composeRule.onNodeWithText("STOP ALL").assertIsDisplayed()
        composeRule.onNodeWithText("Battery / बैटरी").assertIsDisplayed()
        composeRule.onNodeWithText("Coming Soon").assertIsDisplayed()
    }

    @Test
    fun stopAllButtonUpdatesStatusHonestFeedback() {
        composeRule.onNodeWithText("STOP ALL").performClick()
        composeRule.onNodeWithText("STOP ALL activated", substring = true).assertIsDisplayed()
    }

    @Test
    fun lockScreenQuickActionShowsL3ConfirmationAndCancelsCleanly() {
        composeRule.onNodeWithText("Lock Screen").performClick()
        composeRule.onNodeWithText("Confirm L3 Action").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithText("cancelled", substring = true, ignoreCase = true).assertIsDisplayed()
    }

    @Test
    fun tabNavigationOpensSecurityAndSettingsAndSurvivesRecreation() {
        composeRule.onNodeWithText("Security").performClick()
        composeRule.onNodeWithText("Permission Dashboard").assertIsDisplayed()

        composeRule.activityRule.scenario.recreate()
        composeRule.onNodeWithText("Permission Dashboard").assertIsDisplayed()

        composeRule.onNodeWithText("Settings").performClick()
        composeRule.onNodeWithText("Known Android Limitations").assertIsDisplayed()
        composeRule.onNodeWithText("Screen Vision — Coming Soon").assertIsDisplayed()
    }
}
