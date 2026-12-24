package ua.stozhar.feature.packs

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnboardingFeedbackVisibilityTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun offlineFeedbackAfterStartTapIsVisibleWithoutScrollingBackToTop() {
        var dismissed = false
        var state by mutableStateOf(loadedState())
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 480.dp)) {
                    OnboardingScreenContent(
                        state = state,
                        actions =
                            defaultActions(
                                onDismissMessage = { dismissed = true },
                            ),
                    )
                }
            }
        }

        // The user scrolls down to the primary CTA before tapping it.
        composeRule.onNodeWithTag("onboarding_list").performScrollToNode(hasTestTag("onboarding_start_button"))
        composeRule.onNodeWithTag("onboarding_start_button").assertIsDisplayed()

        // Tapping the CTA while offline publishes the offline feedback message.
        composeRule.runOnIdle {
            state = state.copy(isOffline = true, message = OnboardingMessage.Offline)
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("onboarding_message_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_message_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Закрити").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun startFailureFeedbackIsVisibleAfterTappingStartAtTheFooter() {
        var state by mutableStateOf(loadedState())
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 480.dp)) {
                    OnboardingScreenContent(state = state, actions = defaultActions())
                }
            }
        }
        composeRule.onNodeWithTag("onboarding_list").performScrollToNode(hasTestTag("onboarding_start_button"))

        composeRule.runOnIdle {
            state =
                state.copy(
                    message =
                        OnboardingMessage.StartPartialFailure(
                            startedCount = 2,
                            failedCount = 1,
                            offlineCount = 0,
                        ),
                )
        }
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("onboarding_message_banner").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("onboarding_message_banner").assertIsDisplayed()
    }

    @Test
    fun noStorageFeedbackStaysVisibleAtTheTopOfTheList() {
        var state by mutableStateOf(loadedState(message = OnboardingMessage.NoStorageAvailable))
        composeRule.setContent {
            MaterialTheme {
                Box(modifier = Modifier.size(width = 360.dp, height = 480.dp)) {
                    OnboardingScreenContent(state = state, actions = defaultActions())
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_message_banner").assertIsDisplayed()
        composeRule.runOnIdle { state = state.copy(message = null) }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_message_banner").assertDoesNotExist()
    }

    private fun loadedState(message: OnboardingMessage? = null): OnboardingUiState =
        OnboardingUiState(
            isLoading = false,
            loadFailed = false,
            freeStorageBytes = 8L * 1024 * 1024 * 1024,
            totalRamBytes = 6L * 1024 * 1024 * 1024,
            bundles = sampleBundles(),
            selectedBundleId = OnboardingBundleId.RECOMMENDED,
            message = message,
        )

    private fun defaultActions(onDismissMessage: () -> Unit = {}): OnboardingScreenActions =
        OnboardingScreenActions(
            onBack = {},
            onRetryLoad = {},
            onSelectBundle = {},
            onStartSelectedBundle = {},
            onSkip = {},
            onDismissMessage = onDismissMessage,
        )

    private fun sampleBundles(): List<OnboardingBundleUiModel> =
        OnboardingBundleId.entries.mapIndexed { index, id ->
            OnboardingBundleUiModel(
                id = id,
                packIds = List(3 + index) { "pack-$it" },
                downloadablePackIds = List(3 + index) { "pack-$it" },
                totalKnownBytes = (index + 1) * 900L * 1024 * 1024,
                remainingDownloadBytes = (index + 1) * 900L * 1024 * 1024,
                requiredStorageBytes = (index + 1) * 900L * 1024 * 1024,
                unknownSizeCount = 0,
                missingPackIds = emptyList(),
                fitsStorage = true,
                shortfallBytes = 0L,
                allInstalled = false,
            )
        }
}
