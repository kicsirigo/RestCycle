package com.restcycle.app.unit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.restcycle.app.MainActivity
import com.restcycle.app.domain.calculator.SleepCycleCalculator
import com.restcycle.app.domain.model.SleepMode
import com.restcycle.app.ui.RestCycleTestTags
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class CompactScreenNoScrollTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun dismissOnboardingIfShown() {
        composeRule.waitForIdle()
        runCatching {
            composeRule.onNodeWithTag(RestCycleTestTags.ONBOARDING_SKIP_BTN).performClick()
            composeRule.waitForIdle()
        }
    }

    @Test
    fun compactPhone_allFourCyclesAndAllThreeNapsVisibleWithoutScrolling() {
        val upperBounds = composeRule.onNodeWithTag(RestCycleTestTags.UPPER_RESULTS_ZONE)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()

        listOf("wake_6", "wake_5", "wake_4", "wake_3").forEach { id ->
            val cardBounds = composeRule.onNodeWithTag(RestCycleTestTags.optionCard(id))
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("Expected $id bottom <= upperZone bottom on compact screen", cardBounds.bottom <= upperBounds.bottom + 1.dp)
        }

        // Switch to Power Nap: all 3 presets + inertia tooltip fit without scrolling
        composeRule.onNodeWithTag(RestCycleTestTags.modeTab(SleepMode.POWER_NAP)).performClick()
        composeRule.waitForIdle()
        val napUpperBounds = composeRule.onNodeWithTag(RestCycleTestTags.UPPER_RESULTS_ZONE)
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        listOf(
            SleepCycleCalculator.NAP_QUICK_ID,
            SleepCycleCalculator.NAP_CLASSIC_ID,
            SleepCycleCalculator.NAP_FULL_ID
        ).forEach { id ->
            val cardBounds = composeRule.onNodeWithTag(RestCycleTestTags.optionCard(id))
                .assertIsDisplayed()
                .getUnclippedBoundsInRoot()
            assertTrue("Expected $id bottom <= upperZone bottom on compact screen", cardBounds.bottom <= napUpperBounds.bottom + 1.dp)
        }
        composeRule.onNodeWithTag(RestCycleTestTags.INERTIA_TOOLTIP).assertIsDisplayed()
    }
}
