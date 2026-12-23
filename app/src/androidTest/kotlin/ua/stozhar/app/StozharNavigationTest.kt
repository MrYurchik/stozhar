package ua.stozhar.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StozharNavigationTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomBarShowsFiveAccessibleTabs() {
        val tabTags = listOf("tab_home", "tab_map", "tab_library", "tab_assistant", "tab_tools")
        tabTags.forEach { tag ->
            composeRule
                .onNodeWithTag(tag)
                .assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
        }
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
        composeRule.onNodeWithTag("tab_map").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_library").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_assistant").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_tools").assertIsDisplayed()
    }

    @Test
    fun tabsSwitchBetweenScreens() {
        composeRule.onNodeWithTag("tab_map").performClick()
        composeRule.onNodeWithTag("screen_map").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_map").assertIsSelected()

        composeRule.onNodeWithTag("tab_library").performClick()
        composeRule.onNodeWithTag("screen_library").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_assistant").performClick()
        composeRule.onNodeWithTag("screen_assistant").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_tools").performClick()
        composeRule.onNodeWithTag("screen_tools").assertIsDisplayed()

        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.onNodeWithTag("screen_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
    }

    @Test
    fun aboutScreenShowsVersionLicenseAndRepositoryLink() {
        composeRule.onNodeWithText("Про додаток").performClick()
        composeRule.onNodeWithTag("screen_about").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertDoesNotExist()
        composeRule.onNodeWithText("Версія:", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("GNU General Public License v3.0 (GPLv3)").assertIsDisplayed()
        composeRule.onNodeWithText("https://github.com/MrYurchik/stozhar").assertExists()
        composeRule.onNodeWithText("Відкрити вихідний код на GitHub").assertExists()
    }

    @Test
    fun aboutBackButtonReturnsToHome() {
        composeRule.onNodeWithText("Про додаток").performClick()
        composeRule.onNodeWithTag("screen_about").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Назад").performClick()
        composeRule.onNodeWithTag("screen_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
    }
}
