package com.example

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `launch MainActivity and navigate across all tabs without crashing`() {
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_debloat").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_boost").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_thermal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nav_adb_shell").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("top_history_button").performClick()
        composeRule.waitForIdle()
    }
}
