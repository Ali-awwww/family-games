package com.aistudio.familygames

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

/**
 * SPEC §8.1 — home -> picker -> game flow (instrumented).
 * Runs on a device/emulator only; never blocks the release if no device
 * exists (recorded in BUILD-1.0.0.md).
 */
class HomeNavigationTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun home_showsAppTitle_andGameCards() {
        composeRule.onNodeWithText("تحدي العائلة").assertIsDisplayed()
        composeRule.onNodeWithText("كرة القدم").assertIsDisplayed()
        composeRule.onNodeWithText("البطولة").assertIsDisplayed()
    }

    @Test
    fun tappingGameCard_opensPlayerCountPicker() {
        composeRule.onNodeWithText("كرة القدم").performClick()
        composeRule.onNodeWithText("كم لاعباً؟").assertIsDisplayed()
    }

    @Test
    fun tournamentCard_opensTournamentSetup() {
        composeRule.onNodeWithText("البطولة").performClick()
        composeRule.onNodeWithText("إعداد البطولة").assertIsDisplayed()
    }
}
