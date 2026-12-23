package ua.stozhar.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ua.stozhar.app.navigation.StozharApp
import ua.stozhar.core.ui.theme.StozharTheme

/**
 * Verifies the navigation shell and About screen stay usable at a 200% system
 * font scale (the accessibility setting the acceptance criteria call out).
 */
@RunWith(AndroidJUnit4::class)
class StozharFontScaleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setDoubleFontScaleContent() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 2f),
            ) {
                StozharTheme {
                    StozharApp()
                }
            }
        }
    }

    @Test
    fun bottomTabsRemainVisibleAndSwitchableAtDoubleFontScale() {
        val tabTags = listOf("tab_home", "tab_map", "tab_library", "tab_assistant", "tab_tools")
        tabTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        composeRule.onNodeWithTag("tab_library").performClick()
        composeRule.onNodeWithTag("screen_library").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_library").assertIsSelected()

        composeRule.onNodeWithTag("tab_tools").performClick()
        composeRule.onNodeWithTag("screen_tools").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_tools").assertIsSelected()

        composeRule.onNodeWithTag("tab_home").performClick()
        composeRule.onNodeWithTag("screen_home").assertIsDisplayed()
        composeRule.onNodeWithTag("tab_home").assertIsSelected()
    }

    @Test
    fun aboutScreenRemainsReachableAtDoubleFontScale() {
        composeRule.onNodeWithText("Про додаток").performScrollTo().performClick()
        composeRule.onNodeWithTag("screen_about").assertIsDisplayed()
        composeRule.onNodeWithText("Версія:", substring = true).assertExists()
        composeRule.onNodeWithText("GNU General Public License v3.0 (GPLv3)").assertExists()
        composeRule.onNodeWithText("https://github.com/MrYurchik/stozhar").assertExists()
        composeRule.onNodeWithText("Відкрити вихідний код на GitHub").assertExists()
    }
}
