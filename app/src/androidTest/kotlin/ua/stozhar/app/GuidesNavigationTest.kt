package ua.stozhar.app

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuidesNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun criticalGuideOpensInTwoTapsAndShowsSourceDateAndSteps() {
        // Tap 1: Home -> Emergency Guides
        composeRule.onNodeWithTag("home_guides_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("screen_guides").assertIsDisplayed()
        composeRule.onNodeWithTag("guides_emergency_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_dial_112").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_dial_101").assertIsDisplayed()
        composeRule.onNodeWithTag("emergency_dial_103").assertIsDisplayed()

        waitForAnyGuideCard()

        // Tap 2: Guides -> Critical guide detail (scroll in case of smaller viewports / large font)
        composeRule.onNodeWithTag("screen_guides").performScrollToNode(hasTestTag("guide_card_first-aid-basic"))
        composeRule.onNodeWithTag("guide_card_first-aid-basic").performClick()
        composeRule.onNodeWithTag("screen_guide_detail").assertIsDisplayed()
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule
                .onAllNodes(hasTestTag("guide_source_card"))
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.onNodeWithTag("guide_source_card").assertIsDisplayed()
        composeRule.onNodeWithText("2022-10-10", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("guide_step_1").assertExists()
    }

    @Test
    fun ftsSearchFiltersGuidesInUkrainian() {
        composeRule.onNodeWithTag("home_guides_button").performClick()
        waitForAnyGuideCard()
        composeRule.onNodeWithTag("guides_search_input").performTextInput("турнікет")
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule
                .onAllNodes(hasTestTag("guide_card_first-aid-basic"))
                .fetchSemanticsNodes()
                .isNotEmpty() &&
                composeRule
                    .onAllNodes(hasTestTag("guide_card_mine-safety"))
                    .fetchSemanticsNodes()
                    .isEmpty()
        }
        composeRule.onNodeWithTag("screen_guides").performScrollToNode(hasTestTag("guide_card_first-aid-basic"))
        composeRule.onNodeWithTag("guide_card_first-aid-basic").assertIsDisplayed()
    }

    private fun waitForAnyGuideCard() {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule
                .onAllNodes(hasAnyGuideCard())
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    private fun hasAnyGuideCard(): SemanticsMatcher =
        SemanticsMatcher("has guide card tag") { node ->
            node.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("guide_card_") == true
        }
}
